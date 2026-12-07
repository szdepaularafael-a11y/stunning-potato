package x.nexus.vision

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import rikka.shizuku.Shizuku
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/** Persistência simples (SharedPreferences). */
object Store {
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("nexus", Context.MODE_PRIVATE)

    fun load(c: Context): Params {
        val s = sp(c)
        val d = Params()
        return Params(
            sat = s.getFloat("sat", d.sat), contrast = s.getFloat("contrast", d.contrast),
            brightness = s.getFloat("brightness", d.brightness), temp = s.getFloat("temp", d.temp),
            red = s.getFloat("red", d.red), green = s.getFloat("green", d.green), blue = s.getFloat("blue", d.blue),
            sharp = s.getFloat("sharp", d.sharp), vignette = s.getFloat("vignette", d.vignette),
            scan = s.getFloat("scan", d.scan), grain = s.getFloat("grain", d.grain),
            glow = s.getFloat("glow", d.glow), tint = s.getFloat("tint", d.tint),
            tintColor = s.getInt("tintColor", d.tintColor),
        ).clamped()
    }

    fun save(c: Context, p: Params) {
        sp(c).edit()
            .putFloat("sat", p.sat).putFloat("contrast", p.contrast).putFloat("brightness", p.brightness)
            .putFloat("temp", p.temp).putFloat("red", p.red).putFloat("green", p.green).putFloat("blue", p.blue)
            .putFloat("sharp", p.sharp).putFloat("vignette", p.vignette).putFloat("scan", p.scan)
            .putFloat("grain", p.grain).putFloat("glow", p.glow).putFloat("tint", p.tint)
            .putInt("tintColor", p.tintColor).apply()
    }

    fun bool(c: Context, k: String, def: Boolean) = sp(c).getBoolean(k, def)
    fun putBool(c: Context, k: String, v: Boolean) { sp(c).edit().putBoolean(k, v).apply() }
    fun int(c: Context, k: String, def: Int) = sp(c).getInt(k, def)
    fun putInt(c: Context, k: String, v: Int) { sp(c).edit().putInt(k, v).apply() }
    fun string(c: Context, k: String, def: String) = sp(c).getString(k, def) ?: def
    fun putString(c: Context, k: String, v: String) { sp(c).edit().putString(k, v).apply() }
}

/** Estado vivo compartilhado entre UI, serviço e overlay. */
object Live {
    var params by mutableStateOf(Params())
    var running by mutableStateOf(false)
    var globalOn by mutableStateOf(true)
    var fxOn by mutableStateOf(true)
    var nativeSat by mutableStateOf(false)
    var presetName by mutableStateOf("NATURAL")
    var globalOk by mutableStateOf<Boolean?>(null)
    var globalMsg by mutableStateOf("Filtro global ainda não aplicado")
    var fxListener: (() -> Unit)? = null

    fun load(c: Context) {
        params = Store.load(c)
        globalOn = Store.bool(c, "useGlobal", true)
        fxOn = Store.bool(c, "useFx", true)
        nativeSat = Store.bool(c, "nativeSat", false)
        presetName = Store.string(c, "preset", "NATURAL")
    }

    fun update(c: Context, p: Params, preset: String = "CUSTOM") {
        val app = c.applicationContext
        params = p.clamped()
        presetName = preset
        Store.save(app, params)
        Store.putString(app, "preset", preset)
        if (running) GlobalFilter.push(app)
        fxListener?.invoke()
    }

    fun setFlag(c: Context, key: String, v: Boolean) {
        val app = c.applicationContext
        Store.putBool(app, key, v)
        when (key) {
            "useGlobal" -> globalOn = v
            "useFx" -> fxOn = v
            "nativeSat" -> nativeSat = v
        }
        if (running) GlobalFilter.push(app)
        fxListener?.invoke()
    }
}

data class ExecResult(val ok: Boolean, val out: String)

/** Ponte com o Shizuku: executa comandos como "shell" (uid 2000) para falar com o SurfaceFlinger. */
object ShizukuBridge {
    const val REQUEST_CODE = 4242
    const val PKG = "moe.shizuku.privileged.api"

    fun installed(c: Context): Boolean = try {
        c.packageManager.getPackageInfo(PKG, 0); true
    } catch (e: Exception) { false }

    fun running(): Boolean = try { Shizuku.pingBinder() } catch (t: Throwable) { false }

    fun granted(): Boolean = try {
        running() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (t: Throwable) { false }

    fun requestPermission() {
        try { Shizuku.requestPermission(REQUEST_CODE) } catch (t: Throwable) { /* Shizuku parado */ }
    }

    /** Shizuku 13 deixou newProcess privado; usamos reflexão (padrão da comunidade). */
    fun exec(cmd: String): ExecResult = try {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        )
        m.isAccessible = true
        val proc = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val out = proc.inputStream.bufferedReader().readText()
        val err = proc.errorStream.bufferedReader().readText()
        val code = proc.waitFor()
        val all = (out + err).trim()
        val bad = all.contains("error", true) || all.contains("exception", true) || all.contains("not found", true)
        ExecResult(code == 0 && !bad, all)
    } catch (t: Throwable) {
        ExecResult(false, t.toString())
    }

    private fun f(v: Float) = String.format(Locale.US, "%.4f", v)

    /** service call SurfaceFlinger 1015 = setColorMatrix (4x4, coluna-major). */
    fun setMatrix(m: FloatArray): ExecResult =
        exec("service call SurfaceFlinger 1015 i32 1 " + m.joinToString(" ") { "f " + f(it) })

    /** service call SurfaceFlinger 1022 = saturação nativa do compositor. */
    fun setSaturation(s: Float): ExecResult = exec("service call SurfaceFlinger 1022 f ${f(s)}")

    fun reset(): ExecResult = exec("service call SurfaceFlinger 1015 i32 0; service call SurfaceFlinger 1022 f 1.0")
}

/** Aplica/retira o filtro global. Executa em thread própria e descarta valores antigos (sliders rápidos). */
object GlobalFilter {
    private val ex = Executors.newSingleThreadExecutor()
    private val dirty = AtomicReference(false)

    fun push(app: Context) {
        dirty.set(true)
        ex.execute {
            if (!dirty.getAndSet(false)) return@execute
            val p = Live.params
            if (!Live.globalOn) {
                Live.globalOk = null
                Live.globalMsg = "Filtro global desligado (só overlay)"
                return@execute
            }
            if (!ShizukuBridge.granted()) {
                Live.globalOk = false
                Live.globalMsg = "Sem Shizuku autorizado: cor global indisponível, só efeitos de overlay"
                return@execute
            }
            val native = Live.nativeSat
            val r = if (p.colorIsIdentity(includeSat = !native) && (!native || p.sat == 1f)) {
                ShizukuBridge.reset()
            } else {
                val a = ShizukuBridge.setMatrix(ColorMath.sfMatrix(p, includeSat = !native))
                if (native && a.ok) ShizukuBridge.setSaturation(p.sat) else a
            }
            Live.globalOk = r.ok
            Live.globalMsg = if (r.ok) "Filtro global REAL ativo (matriz de cor do compositor)"
            else "O aparelho recusou o comando: ${r.out.take(90)}"
        }
    }

    fun reset() {
        ex.execute {
            if (ShizukuBridge.granted()) ShizukuBridge.reset()
            Live.globalOk = null
            Live.globalMsg = "Filtro global removido"
        }
    }
}

/** Brilho do sistema — só com WRITE_SETTINGS concedido pelo usuário, sempre por ação explícita. */
object Brightness {
    fun canWrite(c: Context) = Settings.System.canWrite(c)

    fun get(c: Context): Int = try {
        Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    } catch (e: Exception) { 128 }

    fun set(c: Context, v: Int): Boolean = try {
        if (!canWrite(c)) false else {
            Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, v.coerceIn(1, 255))
            true
        }
    } catch (e: Exception) { false }
}
