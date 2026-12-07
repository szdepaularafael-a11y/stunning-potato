package x.nexus.vision

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

/** OBSIDIAN PRISM — tokens do design system. */
object Px {
    val Black = Color(0xFF08070D)
    val DeepViolet = Color(0xFF190D2D)
    val Purple = Color(0xFF8B35FF)
    val Magenta = Color(0xFFF32AFF)
    val Red = Color(0xFFFF294D)
    val Blue = Color(0xFF168BFF)
    val Ice = Color(0xFFF3F2FF)
    val Gray = Color(0xFF9995A8)
    val Panel = Color(0xFF120D1E)
    val Line = Color(0x33BE82FF)
    val Ok = Color(0xFF5CFFAA)
    val Warn = Color(0xFFFFB46B)
    val Bad = Color(0xFFFF8296)
    val Radius = 20.dp
}

@Composable
fun NexusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Px.Purple, secondary = Px.Blue, tertiary = Px.Red,
            background = Px.Black, surface = Px.Panel, onBackground = Px.Ice, onSurface = Px.Ice,
        ),
        content = content,
    )
}

// ------------------------------------------------------------------ componentes
@Composable
fun PrismCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(Px.Radius)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF1F132F), Color(0xFF0D0A17))))
            .border(1.dp, Px.Line, shape)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(text, color = Color(0xFFBFA3DD), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
}

@Composable
fun Pill(text: String, color: Color) {
    Text(
        text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
fun SpectrumSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    fmt: (Float) -> String = { String.format("%.2f", it) }, onChange: (Float) -> Unit,
) {
    Column(Modifier.padding(vertical = 2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, color = Px.Ice)
            Text(fmt(value), fontSize = 12.sp, color = Px.Magenta, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Px.Ice, activeTrackColor = Px.Purple, inactiveTrackColor = Color(0xFF2A2038),
            ),
        )
    }
}

@Composable
fun NeonButton(text: String, on: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val brush = if (on) Brush.horizontalGradient(listOf(Px.Red, Px.Magenta)) else Brush.horizontalGradient(listOf(Px.Purple, Px.Blue))
    Box(
        modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(18.dp)).background(brush).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontWeight = FontWeight.Black, fontSize = 15.sp, color = Color.White, letterSpacing = 2.sp)
    }
}

@Composable
fun ToggleRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Px.Ice)
            Text(desc, fontSize = 11.sp, color = Px.Gray, lineHeight = 15.sp)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Px.Purple, checkedThumbColor = Px.Ice),
        )
    }
}

@Composable
fun StatusRow(title: String, desc: String, status: String, color: Color, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Px.Ice)
            Text(desc, fontSize = 11.sp, color = Px.Gray, lineHeight = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(status, fontSize = 11.sp, color = color, fontWeight = FontWeight.Bold)
        }
        if (action != null) {
            Text(
                action, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Px.Ice,
                modifier = Modifier
                    .padding(start = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF3B1C66))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
    }
}

// ------------------------------------------------------------------ raiz
@Composable
fun Root(act: MainActivity) {
    var tab by remember { mutableIntStateOf(0) }
    val tick by produceState(0) { while (true) { delay(1000); value += 1 } }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B0E31), Px.Black, Px.Black)))
            .statusBarsPadding(),
    ) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> HomeScreen(act, tick)
                1 -> LabScreen()
                else -> SystemScreen(act, tick)
            }
        }
        Row(Modifier.fillMaxWidth().background(Color(0xEE0D0915)).navigationBarsPadding().padding(vertical = 10.dp)) {
            listOf("PAINEL" to "◈", "LAB GPU" to "✧", "SISTEMA" to "⌬").forEachIndexed { i, (name, icon) ->
                Column(
                    Modifier.weight(1f).clickable { tab = i }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(icon, fontSize = 20.sp, color = if (tab == i) Px.Magenta else Px.Gray)
                    Text(name, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (tab == i) Px.Ice else Px.Gray)
                }
            }
        }
    }
}

@Composable
private fun Header() {
    Column {
        Text("NEXUS VISION X", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Px.Ice, letterSpacing = 1.sp)
        Text(
            "HYPERDISPLAY ENGINE",
            style = TextStyle(
                brush = Brush.linearGradient(listOf(Px.Purple, Px.Red, Px.Blue)),
                fontSize = 12.sp, letterSpacing = 4.sp, fontWeight = FontWeight.Bold,
            ),
        )
    }
}

// ------------------------------------------------------------------ sliders compartilhados
@Composable
private fun ColorSliders(p: Params, onChange: (Params) -> Unit) {
    SpectrumSlider("Saturação", p.sat, 0f..3f, { "${(it * 100).toInt()}%" }) { onChange(p.copy(sat = it)) }
    SpectrumSlider("Contraste", p.contrast, 0.5f..1.8f, { "${(it * 100).toInt()}%" }) { onChange(p.copy(contrast = it)) }
    SpectrumSlider("Brilho digital da imagem", p.brightness, 0.6f..1.5f, { "${(it * 100).toInt()}%" }) { onChange(p.copy(brightness = it)) }
    SpectrumSlider("Temperatura (frio ↔ quente)", p.temp, -1f..1f) { onChange(p.copy(temp = it)) }
    SpectrumSlider("Canal vermelho", p.red, 0.5f..1.5f) { onChange(p.copy(red = it)) }
    SpectrumSlider("Canal verde", p.green, 0.5f..1.5f) { onChange(p.copy(green = it)) }
    SpectrumSlider("Canal azul", p.blue, 0.5f..1.5f) { onChange(p.copy(blue = it)) }
}

// ------------------------------------------------------------------ PAINEL
@Composable
fun HomeScreen(act: MainActivity, tick: Int) {
    val ctx = LocalContext.current
    val p = Live.params
    val shizuku = ShizukuBridge.granted()
    fun set(n: Params) = Live.update(ctx, n)

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header()
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(if (Live.running) "OVERLAY ON" else "OVERLAY OFF", if (Live.running) Px.Ok else Px.Gray)
            Pill(if (shizuku) "COR GLOBAL: REAL" else "COR GLOBAL: SEM SHIZUKU", if (shizuku) Px.Ok else Px.Warn)
            Pill(Live.presetName, Px.Purple)
        }
        NeonButton(if (Live.running) "DESLIGAR NEXUS" else "LIGAR NEXUS", on = Live.running) {
            if (Live.running) act.stopEngine() else act.startEngine()
        }
        if (Live.running) {
            Text(Live.globalMsg, fontSize = 11.sp, color = if (Live.globalOk == true) Px.Ok else Px.Warn, lineHeight = 15.sp)
        } else if (!shizuku) {
            Text(
                "Para saturação/contraste em TODA a tela é preciso autorizar o Shizuku (aba SISTEMA). " +
                    "Sem ele, o Nexus aplica apenas os efeitos de camada (vinheta, scanlines, grão, glow).",
                fontSize = 11.sp, color = Px.Warn, lineHeight = 15.sp,
            )
        }

        SectionTitle("PERFIS")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Presets.all) { pr ->
                val sel = Live.presetName == pr.name
                Text(
                    pr.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else Color(0xFFD6C2EB),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) Color(0xFF6323A0) else Color(0xFF170D24))
                        .border(1.dp, if (sel) Color(0xFFD28AFF) else Color(0xFF4A2A65), RoundedCornerShape(12.dp))
                        .clickable { Live.update(ctx, pr.p, pr.name) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                )
            }
        }

        PrismCard {
            SectionTitle("CHROMA ENGINE (cor de tela inteira)")
            Spacer(Modifier.height(6.dp))
            ColorSliders(p) { set(it) }
        }
        PrismCard {
            SectionTitle("CAMADA DE EFEITOS (por cima da tela)")
            Spacer(Modifier.height(6.dp))
            SpectrumSlider("Vinheta", p.vignette, 0f..1f) { set(p.copy(vignette = it)) }
            SpectrumSlider("Scanlines CRT", p.scan, 0f..1f) { set(p.copy(scan = it)) }
            SpectrumSlider("Grão de filme", p.grain, 0f..1f) { set(p.copy(grain = it)) }
            SpectrumSlider("Glow de borda", p.glow, 0f..1f) { set(p.copy(glow = it)) }
            SpectrumSlider("Tom de cor sobreposto", p.tint, 0f..0.35f, { "${(it / 0.35f * 100).toInt()}%" }) { set(p.copy(tint = it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                listOf(Px.Purple, Px.Red, Px.Blue, Px.Magenta).forEach { col ->
                    Box(
                        Modifier.height(34.dp).weight(1f).clip(RoundedCornerShape(10.dp)).background(col)
                            .clickable { set(p.copy(tintColor = col.toArgb(), tint = if (p.tint == 0f) 0.08f else p.tint)) },
                    )
                }
            }
        }

        PrismCard {
            SectionTitle("LUMEN — BRILHO DO SISTEMA")
            Spacer(Modifier.height(6.dp))
            if (Brightness.canWrite(ctx)) {
                var br by remember { mutableFloatStateOf(Brightness.get(ctx).toFloat()) }
                SpectrumSlider("Brilho do Android", br, 1f..255f, { "${(it / 255f * 100).toInt()}%" }) {
                    br = it; Brightness.set(ctx, it.toInt())
                }
                Text(
                    "Mexer no controle desliga o brilho automático. O máximo é o limite do seu painel — nenhum app passa disso.",
                    fontSize = 11.sp, color = Px.Gray, lineHeight = 15.sp,
                )
            } else {
                StatusRow("Permissão de brilho", "Necessária para ajustar o brilho do sistema.", "NÃO CONCEDIDA", Px.Warn, "CONCEDER") { act.openWriteSettings() }
            }
        }

        NeonButton("RESTAURAR PADRÕES") { Live.update(ctx, Params(), "NATURAL") }
        Spacer(Modifier.height(8.dp))
    }
}

// ------------------------------------------------------------------ LAB
private fun decode(ctx: Context, uri: Uri, max: Int = 2048): Bitmap? = try {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
    var s = 1
    while (o.outWidth / s > max || o.outHeight / s > max) s *= 2
    val o2 = BitmapFactory.Options().apply { inSampleSize = s }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
} catch (e: Exception) { null }

@Composable
fun LabScreen() {
    val ctx = LocalContext.current
    val p = Live.params
    var split by remember { mutableFloatStateOf(0.5f) }
    var err by remember { mutableStateOf<String?>(null) }
    val view = remember { LabView(ctx).also { it.onError = { m -> err = m } } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val b = decode(ctx, uri)
            if (b != null) view.setBitmap(b) else err = "Não consegui abrir essa imagem"
        }
    }
    DisposableEffect(view) { view.onResume(); onDispose { view.onPause() } }
    LaunchedEffect(p, split) { view.setParams(p, split) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header()
        Text(
            "Aqui o processamento é 100% real em GPU (OpenGL ES 2.0): saturação, contraste, temperatura, " +
                "nitidez (unsharp), bloom, vinheta e grão sobre imagens do próprio app. Esquerda = original, direita = processado.",
            fontSize = 11.sp, color = Px.Gray, lineHeight = 15.sp,
        )
        Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(Px.Radius)).border(1.dp, Px.Line, RoundedCornerShape(Px.Radius))) {
            AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        }
        err?.let { Text(it, color = Px.Bad, fontSize = 11.sp) }
        PrismCard {
            SpectrumSlider("Divisão original ◂ ▸ processado", split, 0f..1f, { "${(it * 100).toInt()}%" }) { split = it }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeonButton("ESCOLHER IMAGEM", modifier = Modifier.weight(1f)) { picker.launch("image/*") }
                NeonButton("DEMO", on = true, modifier = Modifier.weight(1f)) { view.setBitmap(DemoImage.make()) }
            }
        }
        PrismCard {
            SectionTitle("PARÂMETROS (os mesmos do painel)")
            Spacer(Modifier.height(6.dp))
            ColorSliders(p) { Live.update(ctx, it) }
            SpectrumSlider("Nitidez (unsharp 3×3)", p.sharp, 0f..1f) { Live.update(ctx, p.copy(sharp = it)) }
            SpectrumSlider("Bloom / glow", p.glow, 0f..1f) { Live.update(ctx, p.copy(glow = it)) }
            SpectrumSlider("Vinheta", p.vignette, 0f..1f) { Live.update(ctx, p.copy(vignette = it)) }
            SpectrumSlider("Grão", p.grain, 0f..1f) { Live.update(ctx, p.copy(grain = it)) }
        }
        Text(
            "Nitidez aqui é nitidez percebida: não cria detalhes que a imagem não tem nem muda a resolução do painel.",
            fontSize = 11.sp, color = Px.Gray, lineHeight = 15.sp, textAlign = TextAlign.Start,
        )
        Spacer(Modifier.height(8.dp))
    }
}

// ------------------------------------------------------------------ SISTEMA
@Composable
fun SystemScreen(act: MainActivity, tick: Int) {
    val ctx = LocalContext.current
    val overlay = android.provider.Settings.canDrawOverlays(ctx)
    val write = Brightness.canWrite(ctx)
    val sInstalled = ShizukuBridge.installed(ctx)
    val sRunning = ShizukuBridge.running()
    val sGranted = ShizukuBridge.granted()

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header()
        PrismCard {
            SectionTitle("PERMISSÕES E MOTORES")
            StatusRow(
                "Sobreposição de tela", "Mostra a bolha, o painel e a camada de efeitos por cima dos apps.",
                if (overlay) "CONCEDIDA" else "NECESSÁRIA", if (overlay) Px.Ok else Px.Warn,
                if (overlay) null else "CONCEDER",
            ) { act.openOverlaySettings() }
            StatusRow(
                "Shizuku (cor global real)", "Autoriza o Nexus a mudar a matriz de cor do compositor do Android (saturação, contraste, temperatura em toda a tela).",
                when {
                    sGranted -> "AUTORIZADO — FILTRO GLOBAL DISPONÍVEL"
                    sRunning -> "RODANDO, FALTA AUTORIZAR"
                    sInstalled -> "INSTALADO, MAS PARADO"
                    else -> "NÃO INSTALADO"
                },
                if (sGranted) Px.Ok else Px.Warn,
                when { sGranted -> null; sRunning -> "AUTORIZAR"; sInstalled -> "ABRIR"; else -> "BAIXAR" },
            ) {
                when { sRunning -> ShizukuBridge.requestPermission(); sInstalled -> act.openShizuku(); else -> act.openShizukuDownload() }
            }
            StatusRow(
                "Brilho do sistema", "Permite ajustar o brilho do Android pelo app (nunca acima do limite do painel).",
                if (write) "CONCEDIDA" else "OPCIONAL", if (write) Px.Ok else Px.Gray, if (write) null else "CONCEDER",
            ) { act.openWriteSettings() }
        }

        PrismCard {
            SectionTitle("OPÇÕES DO MOTOR")
            ToggleRow("Filtro de cor global", "Usa o Shizuku para aplicar a matriz de cor em toda a tela.", Live.globalOn) { Live.setFlag(ctx, "useGlobal", it) }
            ToggleRow("Camada de efeitos", "Vinheta, scanlines, grão, glow e tom por cima da tela (toques passam direto).", Live.fxOn) { Live.setFlag(ctx, "useFx", it) }
            ToggleRow("Saturação nativa (modo compatível)", "Usa o comando de saturação do compositor em vez da matriz. Ligue se a saturação não mudar no seu aparelho.", Live.nativeSat) { Live.setFlag(ctx, "nativeSat", it) }
            Text("Estado: ${Live.globalMsg}", fontSize = 11.sp, color = if (Live.globalOk == true) Px.Ok else Px.Warn, lineHeight = 15.sp)
        }

        PrismCard {
            SectionTitle("COMO ATIVAR O SHIZUKU (SEM ROOT)")
            Text(
                "1. Instale o app Shizuku.\n" +
                    "2. Ative as Opções do desenvolvedor e a Depuração por Wi-Fi (Depuração sem fio).\n" +
                    "3. No Shizuku, toque em \"Iniciar pelo ADB sem fio\" e faça o pareamento.\n" +
                    "4. Volte aqui e toque em AUTORIZAR.\n" +
                    "O Shizuku precisa ser reiniciado depois de reiniciar o celular.",
                fontSize = 12.sp, color = Px.Gray, lineHeight = 18.sp,
            )
        }

        PrismCard {
            SectionTitle("MATRIZ DE COMPATIBILIDADE")
            val gOk = if (sGranted) "REAL" else "PRECISA DO SHIZUKU"
            val gc = if (sGranted) Px.Ok else Px.Warn
            StatusRow("Saturação, contraste, temperatura, ganho RGB (tela inteira)", "Matriz de cor do SurfaceFlinger. Pode variar por fabricante/Android; o app mostra se o aparelho recusar.", gOk, gc)
            StatusRow("Vinheta, scanlines, grão, glow, tom (tela inteira)", "Camada translúcida por cima. Não altera os pixels de baixo, só mistura.", "REAL, SEM SHIZUKU", Px.Ok)
            StatusRow("Nitidez, bloom em shader", "Exige acesso ao pixel. Funciona nas imagens do Lab; não existe API para aplicar em outros apps.", "SÓ NO LAB", Px.Blue)
            StatusRow("Brilho do sistema", "Via permissão de configurações; limitado pelo painel.", if (write) "DISPONÍVEL" else "PRECISA DE PERMISSÃO", if (write) Px.Ok else Px.Warn)
            StatusRow("Resolução 4K/8K, HDR físico, mais FPS, brilho acima do painel", "Dependem do hardware. Nenhum app consegue.", "IMPOSSÍVEL", Px.Bad)
        }

        PrismCard {
            SectionTitle("DIAGNÓSTICO")
            Text(
                "Aparelho: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                    "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})\n" +
                    "Tela: ${ctx.resources.displayMetrics.widthPixels}×${ctx.resources.displayMetrics.heightPixels} px, ${ctx.resources.displayMetrics.densityDpi} dpi\n" +
                    "Serviço: ${if (Live.running) "rodando" else "parado"}",
                fontSize = 12.sp, color = Px.Gray, lineHeight = 18.sp,
            )
            Spacer(Modifier.height(8.dp))
            NeonButton("COPIAR COMANDO DE RESET (ADB)") {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("reset", "adb shell \"service call SurfaceFlinger 1015 i32 0; service call SurfaceFlinger 1022 f 1.0\""))
                android.widget.Toast.makeText(ctx, "Comando copiado", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
