package x.nexus.vision

/**
 * Parâmetros visuais. Sem dependência de Android para poder ser testado em JVM puro.
 * Valores "matemáticos" (não percentuais de UI).
 */
data class Params(
    val sat: Float = 1f,          // 0..3   saturação (1 = original)
    val contrast: Float = 1f,     // 0.5..1.8
    val brightness: Float = 1f,   // 0.6..1.5 brilho DIGITAL da imagem (não é brilho físico)
    val temp: Float = 0f,         // -1 (frio) .. +1 (quente)
    val red: Float = 1f,          // 0.5..1.5 ganho por canal
    val green: Float = 1f,
    val blue: Float = 1f,
    val sharp: Float = 0f,        // 0..1 nitidez (somente no Lab, imagens do app)
    val vignette: Float = 0f,     // 0..1 efeito de overlay / lab
    val scan: Float = 0f,         // 0..1 scanlines (overlay)
    val grain: Float = 0f,        // 0..1 grão (overlay / lab)
    val glow: Float = 0f,         // 0..1 glow de bordas (overlay) / bloom (lab)
    val tint: Float = 0f,         // 0..0.35 opacidade do tom de overlay
    val tintColor: Int = 0xFF8B35FF.toInt(),
) {
    fun clamped() = copy(
        sat = sat.coerceIn(0f, 3f),
        contrast = contrast.coerceIn(0.5f, 1.8f),
        brightness = brightness.coerceIn(0.6f, 1.5f),
        temp = temp.coerceIn(-1f, 1f),
        red = red.coerceIn(0.5f, 1.5f),
        green = green.coerceIn(0.5f, 1.5f),
        blue = blue.coerceIn(0.5f, 1.5f),
        sharp = sharp.coerceIn(0f, 1f),
        vignette = vignette.coerceIn(0f, 1f),
        scan = scan.coerceIn(0f, 1f),
        grain = grain.coerceIn(0f, 1f),
        glow = glow.coerceIn(0f, 1f),
        tint = tint.coerceIn(0f, 0.35f),
    )

    /** true se a matriz de cor resultante é a identidade (nada a aplicar globalmente). */
    fun colorIsIdentity(includeSat: Boolean = true): Boolean =
        (!includeSat || sat == 1f) && contrast == 1f && brightness == 1f && temp == 0f &&
            red == 1f && green == 1f && blue == 1f
}

data class Preset(val name: String, val p: Params)

object Presets {
    private const val PURPLE = 0xFF8B35FF
    private const val RED = 0xFFFF294D
    private const val BLUE = 0xFF168BFF

    val all: List<Preset> = listOf(
        Preset("NATURAL", Params()),
        Preset("VIVO", Params(sat = 1.4f, contrast = 1.08f)),
        Preset("SUPER SATURAÇÃO", Params(sat = 2.2f, contrast = 1.15f, brightness = 1.04f)),
        Preset("ULTRA COLOR", Params(sat = 2.6f, contrast = 1.22f, brightness = 1.06f, temp = 0.05f, vignette = 0.15f, glow = 0.2f)),
        Preset("NEON PURPLE", Params(sat = 2.3f, contrast = 1.2f, brightness = 1.05f, red = 1.08f, blue = 1.14f, glow = 0.35f, tint = 0.07f, tintColor = PURPLE.toInt())),
        Preset("CYBER RED", Params(sat = 2.2f, contrast = 1.2f, red = 1.18f, blue = 0.95f, glow = 0.25f, tint = 0.06f, tintColor = RED.toInt())),
        Preset("ELECTRIC BLUE", Params(sat = 2.2f, contrast = 1.18f, temp = -0.35f, blue = 1.15f, glow = 0.25f, tint = 0.05f, tintColor = BLUE.toInt())),
        Preset("ANIME", Params(sat = 2.4f, contrast = 1.12f, brightness = 1.08f)),
        Preset("CINEMA", Params(sat = 1.35f, contrast = 1.18f, brightness = 0.98f, temp = 0.12f, vignette = 0.35f, grain = 0.15f)),
        Preset("NIGHT CINEMA", Params(sat = 1.2f, contrast = 1.05f, brightness = 0.85f, temp = 0.35f, vignette = 0.3f)),
        Preset("RETRO CRT", Params(sat = 1.5f, contrast = 1.1f, scan = 0.6f, vignette = 0.5f, grain = 0.3f, glow = 0.25f)),
    )
}
