package x.nexus.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.random.Random

/** Visualizador OpenGL ES 2.0: processamento REAL em GPU de imagens que o app controla. */
class LabView(ctx: Context) : GLSurfaceView(ctx) {
    var onError: ((String) -> Unit)? = null
    private val r = LabRenderer { msg -> post { onError?.invoke(msg) } }

    init {
        setEGLContextClientVersion(2)
        setRenderer(r)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun setBitmap(b: Bitmap) { r.setSource(b); requestRender() }

    /** split: 0 = tudo processado, 1 = tudo original. Esquerda = original, direita = processado. */
    fun setParams(p: Params, split: Float) { r.params = p; r.split = split; requestRender() }
}

class LabRenderer(private val onError: (String) -> Unit) : GLSurfaceView.Renderer {
    @Volatile var params = Params()
    @Volatile var split = 0.5f
    @Volatile private var source: Bitmap? = null
    @Volatile private var needUpload = true

    private var prog = 0
    private var tex = 0
    private var imgW = 1
    private var imgH = 1
    private var vw = 1
    private var vh = 1

    private val quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0)
    }

    fun setSource(b: Bitmap) { source = b; needUpload = true }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        prog = link(compile(GLES20.GL_VERTEX_SHADER, VS), compile(GLES20.GL_FRAGMENT_SHADER, FS))
        val t = IntArray(1)
        GLES20.glGenTextures(1, t, 0)
        tex = t[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        needUpload = true // contexto novo (inclui recuperação após perda de contexto)
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        vw = maxOf(1, w); vh = maxOf(1, h)
        GLES20.glViewport(0, 0, vw, vh)
    }

    private fun upload() {
        val b = source ?: DemoImage.make().also { source = it }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0)
        imgW = b.width; imgH = b.height
        needUpload = false
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClearColor(0.03f, 0.027f, 0.05f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        if (prog == 0) return
        if (needUpload) upload()
        val p = params
        GLES20.glUseProgram(prog)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        fun u(n: String) = GLES20.glGetUniformLocation(prog, n)
        GLES20.glUniform1i(u("uTex"), 0)
        GLES20.glUniform2f(u("uTexel"), 1f / imgW, 1f / imgH)
        GLES20.glUniform1f(u("uSat"), p.sat)
        GLES20.glUniform1f(u("uCon"), p.contrast)
        GLES20.glUniform1f(u("uBri"), p.brightness)
        GLES20.glUniform1f(u("uTemp"), p.temp)
        GLES20.glUniform1f(u("uSharp"), p.sharp)
        GLES20.glUniform1f(u("uVig"), p.vignette)
        GLES20.glUniform1f(u("uGrain"), p.grain)
        GLES20.glUniform1f(u("uGlow"), p.glow)
        GLES20.glUniform1f(u("uSplit"), split)
        GLES20.glUniform3f(u("uGain"), p.red, p.green, p.blue)

        val va = vw.toFloat() / vh
        val ia = imgW.toFloat() / imgH
        val sx = if (ia > va) 1f else ia / va
        val sy = if (ia > va) va / ia else 1f
        GLES20.glUniform2f(u("uScale"), sx, sy)

        val loc = GLES20.glGetAttribLocation(prog, "aPos")
        GLES20.glEnableVertexAttribArray(loc)
        GLES20.glVertexAttribPointer(loc, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(loc)
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val st = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, st, 0)
        if (st[0] == 0) {
            onError("Erro de shader: " + GLES20.glGetShaderInfoLog(s))
            GLES20.glDeleteShader(s)
            return 0
        }
        return s
    }

    private fun link(vs: Int, fs: Int): Int {
        if (vs == 0 || fs == 0) return 0
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vs)
        GLES20.glAttachShader(p, fs)
        GLES20.glLinkProgram(p)
        val st = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, st, 0)
        if (st[0] == 0) {
            onError("Erro ao ligar programa: " + GLES20.glGetProgramInfoLog(p))
            GLES20.glDeleteProgram(p)
            return 0
        }
        return p
    }

    companion object {
        private const val VS = """
attribute vec2 aPos;
uniform vec2 uScale;
varying vec2 vUv;
void main() {
  vUv = vec2(aPos.x * 0.5 + 0.5, 0.5 - aPos.y * 0.5);
  gl_Position = vec4(aPos * uScale, 0.0, 1.0);
}
"""

        /**
         * Mesma ordem de operações de ColorMath: saturação (luma 709) -> ganho RGB/temperatura ->
         * brilho digital -> contraste em torno de 0.5. Antes: nitidez (unsharp 3x3) e bloom (5x5 espaçado).
         */
        private const val FS = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform float uSat, uCon, uBri, uTemp, uSharp, uVig, uGrain, uGlow, uSplit;
uniform vec3 uGain;
float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }
void main() {
  vec3 src = texture2D(uTex, vUv).rgb;
  if (abs(vUv.x - uSplit) < 0.0025) { gl_FragColor = vec4(1.0); return; }
  if (vUv.x < uSplit) { gl_FragColor = vec4(src, 1.0); return; }
  vec3 c = src;
  if (uSharp > 0.001) {
    vec3 blur = vec3(0.0);
    for (int i = -1; i <= 1; i++) {
      for (int j = -1; j <= 1; j++) {
        blur += texture2D(uTex, vUv + vec2(float(i), float(j)) * uTexel).rgb;
      }
    }
    blur /= 9.0;
    c += (c - blur) * uSharp * 2.5;
  }
  if (uGlow > 0.001) {
    vec3 wide = vec3(0.0);
    for (int i = -2; i <= 2; i++) {
      for (int j = -2; j <= 2; j++) {
        wide += texture2D(uTex, vUv + vec2(float(i), float(j)) * uTexel * 5.0).rgb;
      }
    }
    wide /= 25.0;
    c += max(wide - 0.45, 0.0) * uGlow * 1.6;
  }
  float l = luma(c);
  c = mix(vec3(l), c, uSat);
  c *= uGain * vec3(1.0 + 0.2 * uTemp, 1.0, 1.0 - 0.2 * uTemp) * uBri;
  c = (c - 0.5) * uCon + 0.5;
  float d = distance(vUv, vec2(0.5));
  c *= 1.0 - uVig * smoothstep(0.3, 0.85, d);
  float n = fract(sin(dot(vUv * vec2(1731.0, 977.0), vec2(12.9898, 78.233))) * 43758.5453);
  c += (n - 0.5) * uGrain * 0.2;
  gl_FragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
"""
    }
}

/** Imagem de demonstração própria (gerada em código, sem direitos de terceiros), com cores moderadas. */
object DemoImage {
    fun make(): Bitmap {
        val w = 1280
        val h = 800
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h * 0.7f, intArrayOf(0xFF2B3A67.toInt(), 0xFF8A6FA0.toInt(), 0xFFE0A87A.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        p.color = 0xFFF6E3B0.toInt()
        c.drawCircle(w * 0.72f, h * 0.34f, 72f, p)
        fun mountain(color: Int, base: Float, peaks: List<Pair<Float, Float>>) {
            val path = Path()
            path.moveTo(0f, h.toFloat())
            path.lineTo(0f, base)
            peaks.forEach { (x, y) -> path.lineTo(w * x, h * y) }
            path.lineTo(w.toFloat(), base)
            path.lineTo(w.toFloat(), h.toFloat())
            path.close()
            p.color = color
            c.drawPath(path, p)
        }
        mountain(0xFF5B5F8A.toInt(), h * 0.62f, listOf(0.15f to 0.42f, 0.3f to 0.6f, 0.45f to 0.38f, 0.65f to 0.62f, 0.85f to 0.4f))
        mountain(0xFF343A63.toInt(), h * 0.7f, listOf(0.1f to 0.55f, 0.28f to 0.7f, 0.5f to 0.5f, 0.72f to 0.7f, 0.92f to 0.55f))
        val rnd = Random(7)
        var x = 0f
        while (x < w) {
            val bw = 40f + rnd.nextInt(60)
            val bh = 90f + rnd.nextInt(230)
            p.color = if (rnd.nextBoolean()) 0xFF2A2C4E.toInt() else 0xFF3A3358.toInt()
            c.drawRect(x, h * 0.78f - bh, x + bw - 4f, h * 0.78f, p)
            var wy = h * 0.78f - bh + 10f
            while (wy < h * 0.78f - 12f) {
                var wx = x + 6f
                while (wx < x + bw - 12f) {
                    if (rnd.nextInt(3) != 0) { p.color = if (rnd.nextBoolean()) 0xFF7FB8D8.toInt() else 0xFFD88AA8.toInt(); c.drawRect(wx, wy, wx + 5f, wy + 7f, p) }
                    wx += 11f
                }
                wy += 15f
            }
            x += bw
        }
        p.color = 0xFF22223A.toInt()
        c.drawRect(0f, h * 0.78f, w.toFloat(), h.toFloat(), p)
        p.color = 0xFF6C9AB8.toInt(); c.drawRect(0f, h * 0.86f, w.toFloat(), h * 0.865f, p)
        p.color = 0xFFC07A8E.toInt(); c.drawRect(0f, h * 0.93f, w.toFloat(), h * 0.935f, p)
        return b
    }
}
