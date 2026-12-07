package x.nexus.vision

/**
 * Transformação de cor usada tanto no filtro global (matriz 4x4 do SurfaceFlinger)
 * quanto como referência matemática do shader do Lab (mesma ordem de operações):
 *   saturação (luma Rec.709) -> ganho RGB/temperatura -> brilho digital -> contraste em torno de 0.5
 */
object ColorMath {
    private const val LR = 0.2126f
    private const val LG = 0.7152f
    private const val LB = 0.0722f

    /** Matriz 3x3 linha-major: out = A * in + offset. */
    fun matrix3(p: Params, includeSat: Boolean = true): Array<FloatArray> {
        val s = if (includeSat) p.sat else 1f
        val gain = floatArrayOf(
            p.red * (1f + 0.2f * p.temp),
            p.green,
            p.blue * (1f - 0.2f * p.temp),
        )
        val k = p.brightness * p.contrast
        val sm = arrayOf(
            floatArrayOf(LR * (1 - s) + s, LG * (1 - s), LB * (1 - s)),
            floatArrayOf(LR * (1 - s), LG * (1 - s) + s, LB * (1 - s)),
            floatArrayOf(LR * (1 - s), LG * (1 - s), LB * (1 - s) + s),
        )
        return Array(3) { r -> FloatArray(3) { c -> k * gain[r] * sm[r][c] } }
    }

    fun offset(p: Params): Float = 0.5f * (1f - p.contrast)

    /** 16 floats em ordem coluna-major (translação nos índices 12..14), formato do SurfaceFlinger. */
    fun sfMatrix(p: Params, includeSat: Boolean = true): FloatArray {
        val a = matrix3(p, includeSat)
        val t = offset(p)
        val m = FloatArray(16)
        for (r in 0..2) for (c in 0..2) m[c * 4 + r] = a[r][c]
        m[12] = t; m[13] = t; m[14] = t; m[15] = 1f
        return m
    }

    /** Aplica a transformação a um pixel RGB (0..1) com clamp. Útil para testes e histogramas. */
    fun apply(p: Params, rgb: FloatArray, includeSat: Boolean = true): FloatArray {
        val a = matrix3(p, includeSat)
        val t = offset(p)
        return FloatArray(3) { r ->
            (a[r][0] * rgb[0] + a[r][1] * rgb[1] + a[r][2] * rgb[2] + t).coerceIn(0f, 1f)
        }
    }
}
