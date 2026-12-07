package x.nexus.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import android.view.View
import kotlin.math.hypot
import kotlin.random.Random

private val PURPLE = 0xFF8B35FF.toInt()
private val RED = 0xFFFF294D.toInt()
private val BLUE = 0xFF168BFF.toInt()
private val MAGENTA = 0xFFF32AFF.toInt()
private val BLACK = 0xFF000000.toInt()
private val CLEAR_BLACK = 0x00000000

/**
 * Camada de efeitos por cima de tudo (janela de sobreposição não-tocável).
 * É uma camada de mistura (alpha): tom, vinheta, scanlines, grão e glow de borda.
 * NÃO altera a saturação dos pixels de baixo — isso é feito pelo filtro global (Shizuku).
 */
class FxView(c: Context) : View(c) {
    private val tintP = Paint()
    private val vigP = Paint()
    private val glowP = Paint()
    private val scanP = Paint()
    private val grainP = Paint()

    init {
        val d = resources.displayMetrics.density
        val scanBmp = Bitmap.createBitmap(1, 4, Bitmap.Config.ARGB_8888).apply { setPixel(0, 0, BLACK) }
        scanP.shader = BitmapShader(scanBmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(d, d) })
        }
        val rnd = Random(11)
        val n = 128
        val grainBmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        for (y in 0 until n) for (x in 0 until n) {
            val v = if (rnd.nextBoolean()) 255 else 0
            grainBmp.setPixel(x, y, Color.argb(rnd.nextInt(256), v, v, v))
        }
        grainP.shader = BitmapShader(grainBmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val cx = w / 2f
        val cy = h / 2f
        val r = hypot(w.toFloat(), h.toFloat()) / 2f
        vigP.shader = RadialGradient(cx, cy, r, intArrayOf(CLEAR_BLACK, CLEAR_BLACK, BLACK), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        glowP.shader = RadialGradient(cx, cy, r, intArrayOf(0x00F32AFF, 0x00F32AFF, MAGENTA), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        val p = Live.params
        val w = width.toFloat()
        val h = height.toFloat()
        if (p.tint > 0f) {
            tintP.color = p.tintColor
            tintP.alpha = (p.tint * 255).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w, h, tintP)
        }
        if (p.glow > 0f) {
            glowP.alpha = (p.glow * 150).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w, h, glowP)
        }
        if (p.vignette > 0f) {
            vigP.alpha = (p.vignette * 230).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w, h, vigP)
        }
        if (p.scan > 0f) {
            scanP.alpha = (p.scan * 110).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w, h, scanP)
        }
        if (p.grain > 0f) {
            grainP.alpha = (p.grain * 70).toInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w, h, grainP)
        }
    }
}

/** Bolha flutuante: lente óptica + núcleo de luz + anel prismático (roxo, vermelho, azul). */
class OrbView(c: Context) : View(c) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B0714.toInt() }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val lens = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xCCF3F2FF.toInt() }
    private val core = Paint(Paint.ANTI_ALIAS_FLAG)
    private val n = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFFF3F2FF.toInt(); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val path = android.graphics.Path()

    var active: Boolean = true
        set(v) { field = v; invalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val cx = w / 2f
        val cy = h / 2f
        ring.strokeWidth = w * 0.07f
        lens.strokeWidth = w * 0.025f
        n.strokeWidth = w * 0.07f
        ring.shader = SweepGradient(cx, cy, intArrayOf(PURPLE, RED, BLUE, PURPLE), null)
        core.shader = RadialGradient(cx, cy, w * 0.2f, intArrayOf(0xFFFFFFFF.toInt(), MAGENTA, 0x00F32AFF), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        val s = w * 0.17f
        path.reset()
        path.moveTo(cx - s, cy + s); path.lineTo(cx - s, cy - s); path.lineTo(cx + s, cy + s); path.lineTo(cx + s, cy - s)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val c = w / 2f
        canvas.drawCircle(c, c, w * 0.45f, bg)
        ring.alpha = if (active) 255 else 110
        canvas.drawCircle(c, c, w * 0.42f, ring)
        canvas.drawCircle(c, c, w * 0.3f, lens)
        canvas.drawCircle(c, c, w * 0.2f, core)
        canvas.drawPath(path, n)
    }
}
