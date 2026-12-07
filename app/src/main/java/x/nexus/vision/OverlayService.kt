package x.nexus.vision

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlin.math.abs
import kotlin.math.min

/**
 * Serviço em primeiro plano que mantém:
 *  - FxView: camada de efeitos de tela cheia, não tocável (toques passam para o app de baixo);
 *  - OrbView: bolha arrastável;
 *  - Painel de controle expansível (NEXUS VISUAL CONTROL CENTER).
 * Ao parar, remove todas as janelas e restaura a matriz de cor do sistema.
 */
class OverlayService : Service() {
    companion object {
        const val ACTION_STOP = "x.nexus.vision.STOP"
        private const val CH = "nexus_overlay"
        private const val NOTIF_ID = 77
    }

    private lateinit var wm: WindowManager
    private var fx: FxView? = null
    private var orb: OrbView? = null
    private var orbLp: WindowManager.LayoutParams? = null
    private var panel: View? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { GlobalFilter.push(applicationContext) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        if (intent?.action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (orb != null) return START_NOT_STICKY // já em execução

        Live.load(this)
        addFx()
        addOrb()
        Live.fxListener = {
            fx?.visibility = if (Live.fxOn) View.VISIBLE else View.GONE
            fx?.postInvalidate()
        }
        ContextCompat.registerReceiver(this, screenReceiver, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED)
        Live.running = true
        GlobalFilter.push(applicationContext)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Live.running = false
        Live.fxListener = null
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        closePanel()
        orb?.let { safeRemove(it) }
        fx?.let { safeRemove(it) }
        orb = null; fx = null
        GlobalFilter.reset()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- notificação
    private fun startForegroundCompat() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Nexus Vision X", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Nexus Vision X ativo")
            .setContentText("Toque para abrir. Use Desligar para encerrar e restaurar as cores.")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat), "Desligar", stop).build())
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, n, type)
    }

    // ---------------------------------------------------------------- janelas
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun safeRemove(v: View) { try { wm.removeViewImmediate(v) } catch (_: Exception) {} }

    private fun addFx() {
        val v = FxView(this)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        v.visibility = if (Live.fxOn) View.VISIBLE else View.GONE
        try { wm.addView(v, lp); fx = v } catch (e: Exception) { Live.globalMsg = "Falha ao criar camada de efeitos" }
    }

    private fun addOrb() {
        val size = dp(56)
        val dm = resources.displayMetrics
        val v = OrbView(this)
        val lp = WindowManager.LayoutParams(
            size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = Store.int(this, "orbX", dm.widthPixels - size - dp(6))
        lp.y = Store.int(this, "orbY", (dm.heightPixels * 0.4f).toInt())
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        v.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
            override fun onTouch(view: View, e: MotionEvent): Boolean {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y; moved = false }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt()
                        if (abs(dx) > slop || abs(dy) > slop) moved = true
                        if (moved) {
                            lp.x = (ox + dx).coerceIn(0, dm.widthPixels - size)
                            lp.y = (oy + dy).coerceIn(0, dm.heightPixels - size)
                            try { wm.updateViewLayout(view, lp) } catch (_: Exception) {}
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        if (moved) { Store.putInt(this@OverlayService, "orbX", lp.x); Store.putInt(this@OverlayService, "orbY", lp.y) }
                        else togglePanel()
                    }
                }
                return true
            }
        })
        try { wm.addView(v, lp); orb = v; orbLp = lp } catch (e: Exception) { stopSelf() }
    }

    private fun togglePanel() { if (panel == null) openPanel() else closePanel() }

    private fun closePanel() { panel?.let { safeRemove(it) }; panel = null }

    private fun openPanel() {
        val dm = resources.displayMetrics
        val content = buildPanel()
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(content)
            background = GradientDrawable().apply {
                setColor(0xF2120A20.toInt()); cornerRadius = dp(22).toFloat(); setStroke(dp(1), 0x668B35FF)
            }
            clipToOutline = true
            setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) closePanel(); false }
        }
        val w = min(dp(330), dm.widthPixels - dp(24))
        scroll.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val h = min(scroll.measuredHeight, (dm.heightPixels * 0.85f).toInt())
        val lp = WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.CENTER
        try { wm.addView(scroll, lp); panel = scroll } catch (_: Exception) {}
    }

    private fun refreshPanel() { closePanel(); openPanel() }

    // ---------------------------------------------------------------- painel
    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun buildPanel(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        root.addView(label("NEXUS VISUAL CONTROL CENTER", 11f, 0xFFC48AFF.toInt(), true))

        val real = Live.globalOk == true
        root.addView(label(
            if (real) "● Filtro de cor GLOBAL real (Shizuku)" else "◐ Sem filtro global: só efeitos de overlay",
            11f, if (real) 0xFF5CFFAA.toInt() else 0xFFFFB46B.toInt()
        ).apply { setPadding(0, dp(4), 0, dp(10)) })

        // presets
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        Presets.all.forEach { pr ->
            val sel = Live.presetName == pr.name
            row.addView(label(pr.name, 11f, if (sel) 0xFFFFFFFF.toInt() else 0xFFD6C2EB.toInt(), sel).apply {
                setPadding(dp(12), dp(8), dp(12), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(if (sel) 0xFF6323A0.toInt() else 0xFF170D24.toInt())
                    setStroke(dp(1), if (sel) 0xFFD28AFF.toInt() else 0xFF4A2A65.toInt())
                }
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.rightMargin = dp(6); layoutParams = lp
                setOnClickListener { Live.update(this@OverlayService, pr.p, pr.name); refreshPanel() }
            })
        }
        root.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) })

        fun p() = Live.params
        fun set(n: Params) = Live.update(this, n)
        slider(root, "Saturação", 0f, 3f, { p().sat }) { set(p().copy(sat = it)) }
        slider(root, "Contraste", 0.5f, 1.8f, { p().contrast }) { set(p().copy(contrast = it)) }
        slider(root, "Brilho digital", 0.6f, 1.5f, { p().brightness }) { set(p().copy(brightness = it)) }
        slider(root, "Temperatura", -1f, 1f, { p().temp }) { set(p().copy(temp = it)) }
        slider(root, "Vinheta", 0f, 1f, { p().vignette }) { set(p().copy(vignette = it)) }
        slider(root, "Glow de borda", 0f, 1f, { p().glow }) { set(p().copy(glow = it)) }
        if (Brightness.canWrite(this)) {
            slider(root, "Brilho do sistema", 1f, 255f, { Brightness.get(this).toFloat() }, "%.0f") { Brightness.set(this, it.toInt()) }
        }

        val btns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(14), 0, 0) }
        fun btn(t: String, bg: Int, onClick: () -> Unit) = label(t, 12f, 0xFFFFFFFF.toInt(), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(11), 0, dp(11))
            background = GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(bg) }
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) }
            setOnClickListener { onClick() }
        }
        btns.addView(btn("RECOLHER", 0xFF2A1A44.toInt()) { closePanel() })
        btns.addView(btn("RESET", 0xFF1F3A66.toInt()) { Live.update(this, Params(), "NATURAL"); refreshPanel() })
        btns.addView(btn("DESLIGAR", 0xFFB01E3C.toInt()) { stopSelf() })
        root.addView(btns)
        return root
    }

    private fun slider(
        parent: LinearLayout, name: String, min: Float, max: Float,
        get: () -> Float, fmt: String = "%.2f", set: (Float) -> Unit
    ) {
        val tv = label("", 12f, 0xFFD7CCE3.toInt()).apply { setPadding(0, dp(10), 0, 0) }
        fun show(v: Float) { tv.text = name + "   " + String.format(fmt, v) }
        show(get())
        val sb = SeekBar(this).apply {
            this.max = 1000
            progress = (((get() - min) / (max - min)) * 1000).toInt().coerceIn(0, 1000)
            progressTintList = ColorStateList.valueOf(0xFFB34CFF.toInt())
            thumbTintList = ColorStateList.valueOf(0xFFFFFFFF.toInt())
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val v = min + (max - min) * p / 1000f
                    set(v); show(v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        parent.addView(tv); parent.addView(sb)
    }
}
