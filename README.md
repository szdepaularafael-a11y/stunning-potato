# NEXUS VISION X — HyperDisplay Engine 2.0

Mesmo `applicationId` do APK anterior (`x.nexus.vision`): instala por cima.

## Como a cor da tela inteira funciona (e por que o projeto anterior não funcionava)
Uma janela por cima do celular **não consegue** aumentar a saturação do que está embaixo; só mistura cor com transparência.
O que altera de verdade os pixels de toda a tela é a **matriz de cor do compositor (SurfaceFlinger)**, que exige
permissão de `shell`. O app usa o **Shizuku** (sem root, via Depuração sem fio) para enviar:

- `service call SurfaceFlinger 1015` → matriz 4x4 (saturação, contraste, brilho digital, temperatura, ganho RGB)
- `service call SurfaceFlinger 1022` → saturação nativa (modo compatível)

Por cima disso, uma camada de overlay não-tocável adiciona vinheta, scanlines, grão, glow e tom.
Ao desligar o serviço, a matriz é restaurada.

## Módulos
| Arquivo | Função |
|---|---|
| `ColorMath.kt` | Matemática da matriz (testada em `ColorMathTest`) |
| `Core.kt` | Persistência, estado, ponte Shizuku, filtro global, brilho |
| `OverlayService.kt` | Serviço em primeiro plano, bolha arrastável, painel de controle |
| `Views.kt` | Camada de efeitos (FxView) e bolha (OrbView) |
| `LabGl.kt` | Pipeline OpenGL ES 2.0 real: saturação, contraste, temperatura, unsharp, bloom, vinheta, grão |
| `Ui.kt` | Design system Obsidian Prism + telas PAINEL / LAB GPU / SISTEMA |

## Compilar
**Android Studio:** abra a pasta, deixe sincronizar, `Build > Build APK(s)`. Saída: `app/build/outputs/apk/debug/app-debug.apk`.
**GitHub Actions:** suba a pasta para um repositório e rode o workflow "Build APK" (baixa o APK como artefato).
**Linha de comando:** `gradle :app:testDebugUnitTest :app:assembleDebug` (Gradle 8.10+, JDK 17, Android SDK 35).
Release assinado: defina `NEXUS_KEYSTORE`, `NEXUS_KEYSTORE_PASSWORD`, `NEXUS_KEY_ALIAS`, `NEXUS_KEY_PASSWORD` e rode `assembleRelease`.

## Limites reais
- Nitidez e bloom em shader só funcionam nas imagens do Lab (não há API para aplicar em outros apps).
- Resolução 4K/8K, HDR físico, mais FPS e brilho acima do painel não são possíveis por aplicativo.
- O comando do SurfaceFlinger varia por fabricante/versão do Android; se o aparelho recusar, o app mostra a mensagem.
- Shizuku precisa ser reiniciado após reiniciar o celular.
