package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.BoxScope
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfAttackStrength
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusKind
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusRules
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBox
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfAttackType
import ovh.gabrielhuav.pow.domain.models.streetfighter.SF_BONUS_POWER_STATES
import ovh.gabrielhuav.pow.domain.models.streetfighter.SF_NEW_MOVE_STATES
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfConstants
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfTeamBattle
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfCpuDifficulty
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfDirection
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighter
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterData
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterState
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFireballState
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFrameDef
import ovh.gabrielhuav.pow.ui.components.ActionButton
import ovh.gabrielhuav.pow.ui.components.JoystickController
import ovh.gabrielhuav.pow.ui.components.PowButton
import ovh.gabrielhuav.pow.features.streetfighter.data.SF_CLASSIC_THEME
import ovh.gabrielhuav.pow.features.streetfighter.data.SfBtDevice
import ovh.gabrielhuav.pow.features.streetfighter.data.SfLanGame
import ovh.gabrielhuav.pow.features.streetfighter.data.SfFrameCatalog
import ovh.gabrielhuav.pow.features.streetfighter.data.SfRoomSummary
import ovh.gabrielhuav.pow.features.streetfighter.data.SfSharedSheets
import ovh.gabrielhuav.pow.domain.streetfighter.SfVocesReglas
import ovh.gabrielhuav.pow.platform.audio.PowAudio
import ovh.gabrielhuav.pow.platform.audio.PowClip
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.imagen.PowImagen
import ovh.gabrielhuav.pow.platform.imagen.decodificarReducido
import ovh.gabrielhuav.pow.platform.imagen.minimumAtlasSampleSize
import ovh.gabrielhuav.pow.platform.imagen.subirAGpu
import ovh.gabrielhuav.pow.features.streetfighter.data.SfTheme
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.SfOnlineStatus
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.SF_STOP_SPECIALS_EVENT
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.StreetFighterState
import ovh.gabrielhuav.pow.shared.recursos.*
import ovh.gabrielhuav.pow.features.streetfighter.records.RecordsLoadResult
import ovh.gabrielhuav.pow.features.streetfighter.records.FighterRecordsStore
import ovh.gabrielhuav.pow.features.streetfighter.records.rememberFighterRecordsSettings
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.SfArcadeOutcome
import androidx.compose.runtime.saveable.rememberSaveable
import ovh.gabrielhuav.pow.platform.log.powLog

// View Compose PURA del modo de pelea 1v1: observa el estado con collectAsState() y solo
// emite intenciones al VM (contrato MVVM, README for IAS 01/09).
//
// SEPARACIÓN DE CAPAS: esta View NO conoce recortes ni rutas de assets — todo viene del
// SfTheme (data/SfTheme.kt). Hoy usa SF_CLASSIC_THEME (assets del clon SF, temporales);
// la migración a assets propios de POW = crear otro SfTheme + JSONs de personajes, sin
// tocar esta View ni el VM. Ver README for IAS/ASSETS_STREETFIGHTER_MIGRACION.md.
//
// CONTROLES = los de POW: joystick (←→ caminar, ↑ saltar, ↓ agacharse; ↓↘→ + puño =
// especial) + el MISMO diamante Xbox A/B/X/Y de ActionButtonsController:
//   X (izq, azul) = puño ligero · Y (arriba, amarillo) = puño medio ·
//   B (der, rojo) = puño fuerte · A (abajo, verde) = patada (fuerza según el joystick:
//   neutro = ligera, adelante = media, atrás = fuerte).
// (2026-07-15) El modo es PÚBLICO; el Modo Desarrollador solo desbloquea a RYU/KEN
// (roster gateado por el VM: selectableFighters).

/**
 * Reproduce una voz o pieza larga completa; los efectos cortos van por SoundPool, que trunca los
 * archivos extensos.
 *
 * 🍏 Fase 5: la MECÁNICA (qué se interrumpe y qué no) ya NO vive aquí — está en
 * `SfVocesReglas`, en `:shared`, con tests que fijan las cuatro reglas afinadas de oído. Aquí solo
 * queda ejecutar la decisión con `PowAudio`, que funciona igual en Android y en iOS.
 *
 * ⚠️ Si vas a tocar CUÁNDO se corta una voz, el sitio es `SfVocesReglas`, no este archivo.
 */
private suspend fun playSfSpecial(
    assetPath: String,
    activePlayers: MutableMap<String, PowClip>,
): Boolean {
    // SfVocesReglas conserva sus nombres lógicos históricos: cambiar el contenedor físico no debe
    // alterar unas reglas de interrupción afinadas de oído. El clip real sí se abre como AAC/M4A.
    val logicalPath = assetPath.removeSuffix(".m4a") + ".ogg"
    val decision = SfVocesReglas.decidir(logicalPath, activePlayers.keys.toSet())
    if (decision.saltar) return false
    decision.aDetener.forEach { clave ->
        activePlayers.remove(clave)?.let { clip ->
            // Se quita el aviso ANTES de parar: si no, `detener()` podría disparar el callback y
            // este intentaría borrar del mapa una entrada que ya no existe.
            runCatching { clip.alTerminar(null) }
            runCatching { clip.detener() }
            runCatching { clip.liberar() }
        }
    }

    // 🆕 (2026-12-01) MediaPlayer.prepare() lee y decodifica el archivo: en el hilo de la
    // pantalla congelaba el juego un instante en cada voz/especial (sobre todo al arrancar la
    // ronda, con las intros). Se prepara en segundo plano y se reproduce al terminar.
    val clip = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        PowAudio.cargarPista(assetPath)
    } ?: return false
    // El aviso de fin es lo que MANTIENE VIVO el mapa: sin él, las voces terminadas seguirían
    // contando como "sonando" y las reglas de interrupción se degradarían poco a poco (un peleador
    // dejaría de gritar porque su intro, acabada hace rato, sigue apuntada como en curso).
    clip.alTerminar {
        if (activePlayers[logicalPath] === clip) activePlayers.remove(logicalPath)
        runCatching { clip.liberar() }
    }
    activePlayers[logicalPath] = clip
    clip.reproducir()
    return true
}

private fun releaseSfSpecials(activePlayers: MutableMap<String, PowClip>) {
    val clips = activePlayers.values.toList()
    activePlayers.clear()
    clips.forEach { clip ->
        runCatching { clip.alTerminar(null) }
        runCatching { clip.detener() }
        runCatching { clip.liberar() }
    }
}

@Composable 
fun StreetFighterScreenCommon(
    onExitToMap: () -> Unit,
    controller: StreetFighterController,
    controlsScale: Float = 1f,
    onlineStatusContent: @Composable (
        StreetFighterState,
        SfTheme,
        Boolean,
        StreetFighterController,
    ) -> Unit = { _, _, _, _ -> },
    onlinePlatformOverlays: @Composable (
        StreetFighterState,
        Boolean,
        (Boolean) -> Unit,
        StreetFighterController,
    ) -> Unit = { _, _, _, _ -> },
) {
    // ⚡ RENDIMIENTO (2026-11-26): el estado cambia en CADA tick (60 veces por segundo). Antes se
    // leía aquí arriba con `by`, así que la pantalla ENTERA (joystick, botones, menús, overlays,
    // stringResource...) se recomponía 60 veces por segundo aunque solo se movieran los peleadores.
    // Ahora hay dos lecturas:
    //  - [liveState]: el estado crudo. Solo se lee DENTRO del Canvas (fase de dibujo → solo se
    //    redibuja, sin recomponer) y en piezas aisladas con derivedStateOf.
    //  - [state]: para el resto de la UI. Solo emite cuando cambia algo que NO sea de cada tick
    //    (ver [sfUiKey]); sus campos "calientes" (posiciones, vida, cámara...) pueden ir atrasados,
    //    así que NO los leas fuera del Canvas: usa liveState.
    val liveState = controller.state.collectAsState()
    val state by remember(controller) {
        controller.state.distinctUntilChanged { a, b -> a.sfUiKey() == b.sfUiKey() }
    }.collectAsState(controller.state.value)
    val superReadyLive by remember(liveState) { derivedStateOf { liveState.value.player.superReady } }
    val theme = remember { SF_CLASSIC_THEME }

    // ---- Bitmaps del tema + sheets de los peleadores ACTUALES (decodificados una vez) ----
    val playerId = state.player.id
    val cpuId = state.cpu.id
    // 🆕 (2026-07-21) GAMA BAJA: submuestreo de los atlas de peleador. Con las hojas 20-29
    // los atlas llegaron a 2560×7168 (≈73 MB en ARGB_8888 por peleador, ×2 en pantalla):
    // demasiado para gama baja y para GPUs con tope de textura de 2048. A 1/2 quedan en
    // ~18 MB y 1280×3584. Todas las coordenadas del JSON se dividen por este factor.
    val sheetSample = remember { maxOf(minimumAtlasSampleSize(), if (controller.isLowEndDevice()) 2 else 1) }
    val sheetSampleScale = remember(sheetSample) { 1f / sheetSample }
    // 🆕 Hojas pesadas SOLO en pelea (no en selector → menos RAM/lag al abrir el modo).
    // En selector solo se usan thumbs de region-decoder por card.
    // Tema (HUD/sombra/splash): livianos, se decodifican una vez en composición.
    val themeImages = remember(theme) {
        theme.imageFiles.associateWith { name ->
            runCatching { PowImagen.deAsset(theme.imagesDir + name) }.getOrNull()
        }.filterValues { it != null }.mapValues { it.value!! }
    }
    val playerData = remember(playerId) { SfFrameCatalog.load(playerId) }
    val cpuData = remember(cpuId) { SfFrameCatalog.load(cpuId) }
    val lowEnd = remember { controller.isLowEndDevice() }
    // 🆕 (2026-07-22, Bloque B) IDs de la pelea INCLUYENDO ambas identidades de una posible
    // metamorfosis. Es un SET (igualdad por contenido): cuando La Presidenta se transforma
    // a media pelea el set NO cambia → NO se re-decodifica nada (antes el remember se
    // recomputaba con el id nuevo y el juego "se trababa unos segundos" al transformarse).
    // 🆕 (2026-12-01) 3 golpes y a dormir: el siguiente de cada equipo (quien entra con el relevo
    // o tras un KO) se precarga en segundo plano durante la pelea, así el cambio es inmediato.
    val team = state.teamBattle
    val nextPlayer = team?.playerTeam?.getOrNull(team.playerIndex + 1)
    val nextCpu = team?.cpuTeam?.getOrNull(team.cpuIndex + 1)
    val fightIds = remember(playerId, cpuId, nextPlayer, nextCpu) {
        buildSet {
            listOf(playerId, cpuId).forEach { id ->
                add(id)
                // Las dos formas de cada metamorfosis: transformarse no recarga nada.
                sfMetamorphosisPartner(id)?.let(::add)
            }
            nextPlayer?.let(::add)
            nextCpu?.let(::add)
        }
    }
    // 🆕 (2026-07-22, Bloque B) TODO lo PESADO de la pelea (atlas de peleadores a
    // `sheetSample`, atlas ALPHA y el escaneo de alturas de contenido) se decodifica en
    // Dispatchers.IO bajo el overlay CARGANDO. Antes iba en remember{} EN EL HILO DE UI
    // (el "se traba unos segundos al cargar") y sheetFor podía lanzar error()/OOM SIN
    // atrapar (crash P0 de La Llorona: su pelea es la ÚNICA que suma un 3er atlas ALPHA).
    var fightAssets by remember { mutableStateOf<SfFightAssets?>(null) }
    // 🆕 (2026-12-01) Atlas ya decodificados de esta pelea, por peleador. Al cambiar los ids (relevo,
    // KO en 3 golpes, metamorfosis) solo se decodifican los que faltan y SIN la pantalla de
    // CARGANDO: la pelea sigue con lo que ya estaba cargado mientras llega lo nuevo.
    val loadedSheets = remember { mutableMapOf<SfFighterId, ImageBitmap>() }
    val loadedHeights = remember { mutableMapOf<SfFighterId, Map<String, Int>>() }
    LaunchedEffect(state.inCharacterSelect, sheetSample, lowEnd) {
        loadedSheets.clear()
        loadedHeights.clear()
    }
    LaunchedEffect(fightIds, state.inCharacterSelect, sheetSample, lowEnd) {
        if (state.inCharacterSelect) {
            fightAssets = null
            return@LaunchedEffect
        }
        // Solo la primera carga de la pelea muestra CARGANDO.
        val incremental = fightAssets != null && fightIds.any { it in loadedSheets }
        if (!incremental) fightAssets = null
        val previousAlpha = fightAssets?.alpha
        val perfT0 = kotlin.time.TimeSource.Monotonic.markNow()
        powLog("SfPerf", "fightAssets START incremental=$incremental ids=$fightIds sample=$sheetSample lowEnd=$lowEnd")
        // 🆕 (2026-12-02) Se conservan los atlas de TODO peleador que siga vivo en su equipo, no solo
        // los de esta pelea: con el relevo, el que sale pasa al final del equipo y deja de ser "el
        // siguiente", así que antes se liberaba y se volvía a decodificar (~0.7-0.9 s y ~68 MB) en
        // cuanto regresaba. Solo se libera al quedar eliminado (KO) o al salir del modo.
        val keepIds = buildSet {
            addAll(fightIds)
            team?.let { t ->
                (t.playerTeam.drop(t.playerIndex) + t.cpuTeam.drop(t.cpuIndex)).forEach { id ->
                    add(id)
                    sfMetamorphosisPartner(id)?.let(::add)
                }
            }
        }
        fightAssets = withContext(kotlinx.coroutines.Dispatchers.Default) {
            // Libera los que ya no se usan (el eliminado tras un KO) antes de decodificar nuevos.
            loadedSheets.keys.retainAll(keepIds)
            loadedHeights.keys.retainAll(keepIds)
            // BLINDAJE P0: un atlas que no decodifica (OOM/IO) NO tumba el juego — se
            // omite y drawFighter cae a la primera hoja disponible (feo pero jugable).
            fightIds.filterNot { it in loadedSheets }.forEach { id ->
                val t = kotlin.time.TimeSource.Monotonic.markNow()
                // 🆕 (2026-12-02) TODOS los atlas terminan en la GPU, subidos aquí (hilo de fondo).
                // Antes solo los de escala fija; el resto (~300 MB entre 4 peleadores) se subía en el
                // primer cuadro de la pelea → "Skipped 90 frames" / Davey de 1.7 s al empezar.
                // Los que necesitan medir alturas (readPixels, imposible en HARDWARE) se decodifican
                // en RAM, se miden y luego se copian a la GPU liberando la copia en RAM.
                val needsScan = !lowEnd && !id.preserveSpriteScale
                runCatching {
                    if (!needsScan) {
                        SfSharedSheets.sheetFor(id, sheetSample, gpu = true)
                    } else {
                        val ram = SfSharedSheets.sheetFor(id, sheetSample, gpu = false)
                        loadedHeights[id] = measureFrameContentHeights(ram, SfFrameCatalog.load(id).frames)
                        // Las hojas compartidas viven en la caché de SfSharedSheets: no se liberan.
                        subirAGpu(ram, liberarOriginal = id.sharedSet == null)
                    }
                }
                    .onFailure { powLog("SfPerf", "atlas $id FALLÓ: $it") }
                    .getOrNull()
                    ?.let {
                        loadedSheets[id] = it
                        powLog("SfPerf", "atlas $id ${it.width}x${it.height} scan=$needsScan ${t.elapsedNow().inWholeMilliseconds}ms")
                    }
            }
            val sheets = buildMap {
                fightIds.forEach { id ->
                    loadedSheets[id]?.let { put(id.spriteAsset.substringAfterLast('/'), it) }
                }
            }
            // PLACEHOLDER ALPHA (2026-07-22: La Llorona YA trae PATADA LARGA/OVERHEAD propios, así
            // que hoy NINGÚN peleador dispara este 3er atlas; la red se queda por si acaso). Se pinta
            // como SILUETA NEGRA → media resolución NO se nota y evitaba el pico de RAM del 3er atlas
            // (~63 → ~16 MB en gama alta, ~4 MB en baja), que era el sospechoso del crash por OOM.
            // Lleva SU escala en sheetScale.
            val needyId = fightIds.firstOrNull { id ->
                val d = SfFrameCatalog.load(id)
                !id.preserveSpriteScale && SF_NEW_MOVE_STATES.any { d.animations[it.jsKey].isNullOrEmpty() }
            }
            val alpha = if (incremental && previousAlpha != null) previousAlpha else needyId?.let { needy ->
                val fallbackId = controller.alphaFallbackId(needy)
                val alphaSample = if (sheetSample > 1) sheetSample * 2 else 2
                runCatching {
                    AlphaFallback(
                        data = SfFrameCatalog.load(fallbackId),
                        sheetKey = fallbackId.spriteAsset.substringAfterLast('/'),
                        bitmap = decodificarReducido(
                            PowAssets.bytes(fallbackId.spriteAsset),
                            alphaSample,
                        ),
                        sheetScale = 1f / alphaSample,
                    )
                }.getOrNull()?.takeIf { it.bitmap != null }
            }
            // Alturas de CONTENIDO opaco POR IDENTIDAD: en GAMA BAJA se OMITEN (scan caro); en
            // media/alta ya se midieron arriba, al decodificar en RAM y ANTES de pasar a la GPU.
            // ⚠️ No medir aquí: los atlas de `sheets` ya son HARDWARE y no admiten readPixels.
            val contentH = if (lowEnd) {
                emptyMap()
            } else {
                fightIds.filterNot { it.preserveSpriteScale }.associateWith { id ->
                    loadedHeights[id] ?: emptyMap()
                }
            }
            powLog("SfPerf", "alpha=${alpha != null}")
            SfFightAssets(sheets, alpha, contentH)
        }
        powLog("SfPerf", "fightAssets END total=${perfT0.elapsedNow().inWholeMilliseconds}ms")
    }
    val images = remember(themeImages, fightAssets) {
        themeImages + (fightAssets?.sheets ?: emptyMap())
    }
    val alphaFallback = fightAssets?.alpha
    // 🆕 BONUS STAGES: arte real del blanco; mientras carga (o si falla) se dibuja el placeholder.
    var bonusArt by remember { mutableStateOf<SfBonusArt?>(null) }
    val bonusKindActive = state.bonusVisual?.kind
    LaunchedEffect(bonusKindActive) {
        bonusArt = bonusKindActive?.let { kind ->
            withContext(kotlinx.coroutines.Dispatchers.Default) { loadBonusArt(kind) }
        }
    }
    val playerContentH = fightAssets?.contentH?.get(playerId) ?: emptyMap()
    val cpuContentH = fightAssets?.contentH?.get(cpuId) ?: emptyMap()

    // ---- Selección offline en 4 pasos: PELEADOR → RIVAL → DIFICULTAD → MAPA ----
    var pendingFighter by remember { mutableStateOf<SfFighterId?>(null) }
    var pendingRival by remember { mutableStateOf<SfFighterId?>(null) } // 🆕 rival elegible offline
    var pendingDifficulty by remember { mutableStateOf<SfCpuDifficulty?>(null) } // 🆕 dificultad CPU
    var chosenBgFile by remember { mutableStateOf(theme.fullBackgrounds.firstOrNull()?.file) }
    LaunchedEffect(state.inCharacterSelect) {
        if (state.inCharacterSelect) { pendingFighter = null; pendingRival = null; pendingDifficulty = null }
    }
    // Fondo del combate: AUTOJUEGO/SHOWCASE manda el hogar del peleadór en turno; ARCADE su
    // mapa (ligado al rival); ONLINE el del ANFITRIÓN; si no, el elegido offline en el selector.
    val effectiveBgFile = when {
        state.gauntletRunning && state.gauntletMapFile != null -> state.gauntletMapFile
        // 🆕 BONUS STAGE desde el arcade: se queda en el mapa de la pelea que acaba de ganar el jugador.
        (state.arcadeActive || state.aiVsAi || state.bonusStageActive || state.teamBattle != null) && state.arcadeMapFile != null -> state.arcadeMapFile
        state.onlineStatus != SfOnlineStatus.OFF && state.onlineMapFile != null -> state.onlineMapFile
        else -> chosenBgFile
    }
    // Fondo del combate: ANIMADO (atlas) o estático. RGB_565; en gama baja inSampleSize=2.
    // Carga en IO + overlay CARGANDO (evita freeze de UI al decodificar ~6 MB de atlas).
    var assetsLoading by remember { mutableStateOf(false) }
    var stageBg by remember { mutableStateOf<SfStageBackground?>(null) }
    LaunchedEffect(effectiveBgFile, state.inCharacterSelect, lowEnd) {
        if (state.inCharacterSelect) {
            stageBg = null
            assetsLoading = false
            return@LaunchedEffect
        }
        assetsLoading = true
        val perfBg = kotlin.time.TimeSource.Monotonic.markNow()
        stageBg = withContext(kotlinx.coroutines.Dispatchers.Default) {
            effectiveBgFile?.let {
                loadStageBackground(theme.imagesDir, it, lowEnd = lowEnd)
            }
        }
        powLog("SfPerf", "stageBg $effectiveBgFile ${perfBg.elapsedNow().inWholeMilliseconds}ms")
        assetsLoading = false
    }

    // ---- Sonidos del tema (🍏 Fase 5: efectos y música por `PowAudio`, igual en Android e iOS) ----
    // En Android `cargarEfecto` sigue siendo SoundPool por debajo (baja latencia para los golpes) y
    // `cargarPista` sigue siendo MediaPlayer. La distinción se mantiene A PROPÓSITO: fusionarlas
    // obligaría a elegir un solo motor para todo y la app de Android sonaría peor.
    //
    // Base theme SFX + special_<fighter> por los peleadores del match (y Yoalli si hay metamorfosis).
    // Faltantes se omiten; el collect cae a "hadouken" si no hay special del id.
    val soundClips = remember(theme) {
        theme.soundKeys.distinct().mapNotNull { key ->
            PowAudio.cargarEfecto("${theme.soundsDir}$key.m4a")?.let { key to it }
        }.toMap()
    }
    val activeSpecialPlayers = remember { mutableMapOf<String, PowClip>() }
    LaunchedEffect(soundClips) {
        controller.soundEvents.collect { key ->
            if (key == SF_STOP_SPECIALS_EVENT) {
                releaseSfSpecials(activeSpecialPlayers)
            } else if (key.startsWith("special_")) {
                // En su propia corrutina: mientras se prepara la voz, los golpes siguen sonando.
                launch {
                    val played = playSfSpecial(
                        assetPath = "${theme.soundsDir}$key.m4a",
                        activePlayers = activeSpecialPlayers,
                    )
                    // Si el especial no sonó (no existe el clip, o las reglas de voz lo saltaron), cae
                    // al "hadouken" genérico para que el ataque no quede mudo.
                    if (!played) soundClips["hadouken"]?.reproducir()
                }
            } else {
                // El mapa `activeStreams` de antes YA NO HACE FALTA: `reproducir()` corta por dentro
                // el flujo previo del mismo clip (ver `EfectoSoundPool`), que es exactamente lo que
                // hacía aquí el `soundPool.stop(lastStream)` a mano.
                (soundClips[key] ?: soundClips["hadouken"])?.reproducir()
            }
        }
    }
    // 🆕 (2026-07-18) MÚSICA POR PROGRESIÓN: lobby en el selector; en pelea, la pista escala con
    // el NIVEL (arcade = avance de la escalera; práctica = dificultad de la CPU; IA vs IA = la más
    // dura). Al cambiar de pista (entrar a pelea, subir de escalón…) el MediaPlayer se recarga.
    val musicFileForState = remember(
        state.inCharacterSelect, state.aiVsAi, state.arcadeActive,
        state.arcadeStep, state.arcadeTotal, state.cpuDifficulty,
    ) {
        val battle = theme.battleMusic
        when {
            theme.lobbyMusic.isBlank() && battle.isEmpty() -> theme.musicFile // legado: pista única
            state.inCharacterSelect -> theme.lobbyMusic.ifBlank { theme.musicFile }
            battle.isEmpty() -> theme.lobbyMusic.ifBlank { theme.musicFile }
            else -> {
                val n = battle.size
                val frac = when {
                    state.aiVsAi -> 1f
                    state.arcadeActive && state.arcadeTotal > 1 ->
                        (state.arcadeStep - 1).toFloat() / (state.arcadeTotal - 1)
                    else -> when (state.cpuDifficulty) {
                        SfCpuDifficulty.BASICA -> 0f
                        SfCpuDifficulty.NORMAL -> 0.34f
                        SfCpuDifficulty.AVANZADA -> 0.67f
                        SfCpuDifficulty.PESADILLA -> 1f
                    }
                }
                // índice = round(frac*(n-1)) sin roundToInt (aritmética entera)
                battle[((frac * (n - 1)) + 0.5f).toInt().coerceIn(0, n - 1)]
            }
        }
    }
    // (Re)carga y arranca la pista cuando cambia la selección (lobby ⇄ batalla / nivel).
    //
    // ⚠️ Antes era UN solo `MediaPlayer` reutilizado con `reset()`; ahora se crea un clip por pista
    // y **el anterior se libera en el `onDispose`**. Si no se liberase, cada cambio de escalón en
    // el arcade dejaría vivo el reproductor viejo y las pistas se encimarían.
    val musicPlayer = remember { mutableStateOf<PowClip?>(null) }
    DisposableEffect(musicFileForState) {
        val clip = PowAudio.cargarPista(theme.soundsDir + musicFileForState)
        musicPlayer.value = clip
        clip?.reproducir(volumen = theme.musicVolume, bucle = true)
        onDispose {
            musicPlayer.value = null
            runCatching { clip?.detener() }
            runCatching { clip?.liberar() }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            releaseSfSpecials(activeSpecialPlayers)
            // La música la libera su propio efecto (arriba). Aquí van los efectos cortos.
            soundClips.values.forEach { runCatching { it.liberar() } }
        }
    }

    // PAUSA AUTOMÁTICA al bloquear el celular / minimizar: pausa + guarda sesión arcade
    // (forcePause → putString async, sin lag). Al volver, música reanuda; pelea sigue en PAUSA.
    SfLifecycleEffect(
        onPause = {
            controller.forcePause()
            runCatching { musicPlayer.value?.detener() }
            releaseSfSpecials(activeSpecialPlayers)
        },
        onResume = {
            // `detener()` rebobina, así que al volver la pista arranca desde el principio.
            runCatching { musicPlayer.value?.reproducir(theme.musicVolume, bucle = true) }
        },
    )

    // 🆕 Retomar pelea arcade a medias (si saliste / minimizaste)
    var showResumeDialog by remember { mutableStateOf(controller.hasArcadeSession()) }

    // Textos del banner de RONDA (i18n; la fuente arcade solo tiene A-Z/0-9)
    val roundBannerText = if (state.teamBattle != null) stringResource(Res.string.sf_team_leg, state.roundNumber)
        else stringResource(Res.string.sf_round_banner, state.roundNumber)
    val fightBannerText = stringResource(Res.string.sf_fight_banner)
    // 🆕 (2026-07-20) Etiqueta del contador de COMBO ("GOLPES"/"HITS")
    val comboHitsLabel = stringResource(Res.string.sf_combo_hits)
    // 🆕 (2026-07-21) ¿El peleador elegido tiene el moveset nuevo? (botones extra)
    val hasNewMoves = remember(state.player.id) { controller.playerHasNewMoves() }
    // 🆕 (2026-08-29) CONTRAATAQUE/DERRIBO CON PODER: gates POR MOVIMIENTO (no todo el moveset
    // 3rd Strike en bloque), para no mostrar un botón muerto mientras falte SU hoja en concreto.
    val hasCounterMove = remember(state.player.id) { controller.playerHasCounterMove() }
    val hasPowerThrowMove = remember(state.player.id) { controller.playerHasPowerThrowMove() }
    // 🆕 Ajustes → "Mostrar hitboxes" (se lee al entrar al modo)
    val showHitboxes = remember { controller.showHitboxes() }
    // 🆕 (2026-07-25) Ajustes → "Mostrar FPS (pelea)" (contador de cuadros por segundo)
    val showSfFps = remember { controller.showSfFps() }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // ---- Escena completa (mundo + HUD) en un Canvas ----
        // En selector no hace falta el Canvas de pelea (ahorra GPU en gama baja).
        // 🆕 (2026-07-22) Y tampoco se dibuja hasta tener los atlas de peleador (fightAssets):
        // sin ellos drawFighter caería a la hoja del HUD (basura visual bajo el overlay).
        if (!state.inCharacterSelect && fightAssets != null) {
            val playerSilhouette = remember(state.teamBattle == null, state.player.id) {
                state.teamBattle == null && !controller.isFighterActuallyUnlocked(state.player.id)
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawScene(
                    // liveState.value se lee en la fase de DIBUJO: cada tick solo redibuja el Canvas.
                    theme, liveState.value, images, playerData, cpuData, stageBg,
                    roundBannerText, fightBannerText, comboHitsLabel, showHitboxes,
                    playerContentH, cpuContentH, effectiveBgFile,
                    playerSilhouette = playerSilhouette,
                    alphaFallback = alphaFallback,
                    sheetScale = sheetSampleScale,
                    bonusArt = bonusArt,
                )
            }
        }
        // 🆕 (2026-12-01) PRECALENTAR TEXTURAS. Android sube cada atlas a la GPU la PRIMERA vez
        // que se dibuja: eso hacía que los primeros segundos de la pelea se sintieran trabados.
        // Aquí se dibuja un píxel casi invisible de cada atlas (peleadores, transformaciones, el
        // siguiente del equipo y el fondo) DEBAJO de la pantalla CARGANDO, y CARGANDO se quita
        // hasta que pasaron unos cuadros: la subida ocurre mientras aún no corre el reloj.
        val warmImages = remember(images, stageBg) {
            buildList {
                addAll(images.values)
                when (val bg = stageBg) {
                    is SfStageBackground.Animated -> add(bg.atlas)
                    is SfStageBackground.Static -> add(bg.image)
                    null -> Unit
                }
            }.distinct()
        }
        if (!state.inCharacterSelect && warmImages.isNotEmpty()) {
            Canvas(Modifier.size(2.dp)) {
                warmImages.forEach { img ->
                    drawImage(img, srcOffset = IntOffset.Zero, srcSize = IntSize(1, 1),
                        dstOffset = IntOffset.Zero, dstSize = IntSize(1, 1), alpha = 0.01f)
                }
            }
        }
        var warmedFor by remember { mutableStateOf<Any?>(null) }
        val warmKey = fightAssets?.let { it to stageBg }
        LaunchedEffect(warmKey) {
            if (warmKey == null || warmedFor != null) return@LaunchedEffect
            repeat(4) { withFrameNanos { } } // la subida ocurre en estos cuadros, bajo CARGANDO
            warmedFor = warmKey
        }
        // Pelea nueva, escalón nuevo del arcade o fondo nuevo: se vuelve a precalentar.
        val needsWarm = state.inCharacterSelect || fightAssets == null || assetsLoading
        LaunchedEffect(needsWarm) { if (needsWarm) warmedFor = null }
        // 🆕 Pantalla CARGANDO (fuente POW del HUD) mientras se decodifican atlas/hojas
        // (fondo Y ahora también los atlas de peleador, ver fightAssets arriba).
        val fightLoading = !state.inCharacterSelect &&
            (assetsLoading || fightAssets == null || stageBg == null && effectiveBgFile != null ||
                warmedFor == null)
        // 🆕 (2026-07-22) Avisa al VM para CONGELAR el reloj de juego mientras carga: así el
        // 3-2-1 y el arranque se ven al terminar (antes se gastaban ocultos tras el CARGANDO,
        // sobre todo en gama baja e IA vs IA que decodifica dos atlas).
        LaunchedEffect(fightLoading) { controller.setAssetsLoadingUi(fightLoading) }
        // 🆕 (2026-07-25) Contador de FPS del modo pelea (Ajustes → Interfaz). Mide los cuadros
        // REALES de pantalla (withFrameNanos), no el tick del VM. Solo durante la pelea.
        if (showSfFps && !state.inCharacterSelect && !fightLoading) {
            SfFpsOverlay(modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 6.dp))
        }
        if (fightLoading) {
            SfLoadingOverlay(theme = theme)
        } else if (state.waitingForOpponentReady) {
            // 🆕 (2026-07-25) BARRERA "AMBOS LISTOS": ya cargué mis atlas; espero a que el rival
            // termine de cargar (PLAYER_READY) para arrancar la ronda sincronizada (punto 2).
            SfLoadingOverlay(
                theme = theme,
                arcadeText = "ESPERANDO",
                fallbackText = stringResource(Res.string.sf_waiting_opponent),
                subtitle = stringResource(Res.string.sf_waiting_opponent_sub),
            )
        }

        // ---- Controles de POW: joystick + diamante Xbox (ocultos en selección y en IA vs IA) ----
        // IA vs IA: ambos los controla la CPU → solo botón "Salir" al menú (sin joystick/botones).
        if (!state.inCharacterSelect && !state.aiVsAi) {
            // La muesca tapa L1 en iPhone horizontal; solo los controles reservan ese espacio.
            Box(
                modifier = Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                ),
            ) {
                // 🆕 (2026-07-22) TUTORIAL: botón físico que pide el PASO ACTUAL (para el glow) y,
                // si el paso lleva JOYSTICK, la dirección/gesto a marcar (para explicar el combo).
                val tutorialStepLabel = if (state.tutorialActive && !state.tutorialCompleted) {
                    state.tutorialSteps.getOrNull(state.tutorialStepIndex)
                } else {
                    null
                }
                // 🆕 EXAMEN EXTRAORDINARIO: con el panel de PASOS abierto, el siguiente paso se
                // resalta igual que en el tutorial (flecha sobre el joystick o botón que brilla).
                var extraShowSteps by remember { mutableStateOf(false) }
                val extraHud = state.extraordinarioHud
                val extraNext = if (extraShowSteps && extraHud != null && extraHud.flash.isEmpty()) {
                    extraHud.steps.getOrNull(extraHud.stepIndex)
                } else {
                    null
                }
                val extraIsButton = extraNext != null && extraNext.length == 1 && extraNext[0].isLetter()
                val tutorialButton = tutorialStepLabel?.let(::sfButtonForLabel) ?: extraNext?.takeIf { extraIsButton }
                val tutorialJoystick = tutorialStepLabel?.let(::sfJoystickHintForLabel)
                    ?: extraNext?.takeIf { !extraIsButton }
                JoystickController(
                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                    tamano = 180.dp * controlsScale.coerceIn(0.6f, 1.4f),
                    onRelease = controller::onJoystickRelease,
                    // 🆕 (2026-07-25) Respuesta INMEDIATA al toque: en la pelea los controles deben
                    // responder al instante (agacharse/caminar). Con el arrastre de siempre un tap se
                    // perdía y tocar-y-mantener no registraba hasta cruzar el touch-slop.
                    respondToTouchDown = true,
                    onMove = controller::onJoystickMove,
                )
                // 🆕 (2026-07-22) Guía de JOYSTICK del tutorial: gesto/dirección a marcar (↓, →, dash,
                // hadouken…), pulsando ENCIMA del joystick para que se sepa qué mover (p.ej. la Barrida
                // = ↓ + patada: antes solo brillaba el botón y el ↓ no se explicaba).
                if (tutorialJoystick != null) {
                    SfJoystickHint(
                        text = tutorialJoystick,
                        modifier = Modifier.align(Alignment.BottomStart).padding(
                            start = 30.dp,
                            bottom = 12.dp + 138.dp * controlsScale.coerceIn(0.6f, 1.4f),
                        )
                    )
                }
                // OJO: padding-end grande a propósito — en landscape la barra de navegación/gestos
                // del sistema vive en el borde DERECHO y se comía los toques del botón B (los combos
                // "no salían" porque esos taps nunca llegaban a la app). Separado del borde, todos
                // los toques caen dentro del juego.
                FighterXboxButtons(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 64.dp, bottom = 16.dp),
                    controlsScale = controlsScale,
                    onPunch = { strength -> controller.onAttackPressed(strength, SfAttackType.PUNCH) },
                    onKick = controller::onKickPressed,
                    bonusPowerCount = state.player.id.bonusPowerCount,
                    onBonusPower = controller::onBonusPowerPressed,
                    highlight = tutorialButton,
                )
                // 🆕 (2026-07-21) Botones del moveset 3rd Strike. Solo se muestran si el
                // peleador TIENE ese arte (los compartidos/ALPHA no los tienen).
                if (hasNewMoves) {
                    // 🆕 (2026-07-22) Rediseño "Neón Arcade": gatillos L (izquierda, encima del
                    // joystick) = L1 Parry · L2 Burla.
                    FighterShoulderButtons(
                        controlsScale = controlsScale,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(
                                start = 16.dp,
                                bottom = 12.dp + 173.dp * controlsScale.coerceIn(0.6f, 1.4f),
                            ),
                        isLeft = true,
                    superReady = superReadyLive,
                        onParry = controller::onParryPressed,
                        onGrab = controller::onGrabPressed,
                        onTaunt = controller::onTauntPressed,
                        onSuper = controller::onSuperArtPressed,
                        showCounter = hasCounterMove,
                        onCounter = controller::onCounterPressed,
                        highlight = tutorialButton,
                    )
                    // Gatillos R (derecha, encima del diamante) = R1 Agarre · R2 Súper.
                    FighterShoulderButtons(
                        controlsScale = controlsScale,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(
                                end = 16.dp,
                                bottom = 16.dp + 174.dp * controlsScale.coerceIn(0.6f, 1.4f),
                            ),
                        isLeft = false,
                    superReady = superReadyLive,
                        onParry = controller::onParryPressed,
                        onGrab = controller::onGrabPressed,
                        onTaunt = controller::onTauntPressed,
                        onSuper = controller::onSuperArtPressed,
                        showPowerThrow = hasPowerThrowMove,
                        onPowerThrow = controller::onPowerThrowPressed,
                        highlight = tutorialButton,
                    )
                }
                // 🆕 (2026-07-21) TUTORIAL: HUD guía encima de la pelea (el jugador usa los
                // controles normales; el rival es un muñeco inerte).
                if (state.tutorialActive) {
                    SfTutorialOverlay(
                        lesson = state.tutorialLesson,
                        total = state.tutorialTotal,
                        title = state.tutorialTitle,
                        hint = state.tutorialHint,
                        steps = state.tutorialSteps,
                        stepIndex = state.tutorialStepIndex,
                        flash = state.tutorialFlash,
                        error = state.tutorialError,
                        completed = state.tutorialCompleted,
                        onSkip = controller::tutorialSkipLesson,
                        onRestart = controller::tutorialRestartLesson,
                        // `exitTutorial` devuelve el estado a selección de personaje; el
                        // LaunchedEffect(inCharacterSelect) reabre el flujo normal del modo.
                        onExit = controller::exitTutorial,
                    )
                }
                // 🆕 EXAMEN EXTRAORDINARIO: botones PASOS/SALIR, panel del comando y ¡APROBADO!
                if (state.extraordinarioActive && extraHud != null) {
                    SfExtraordinarioOverlay(
                        hud = extraHud,
                        showSteps = extraShowSteps,
                        onToggleSteps = { extraShowSteps = !extraShowSteps },
                        onExit = controller::backToCharacterSelect,
                    )
                }
                // 🆕 (2026-07-22) El hint de controles al fondo se QUITÓ (pedido del dueño): estorbaba
                // y además citaba los botones viejos (P/G/S). Los controles se aprenden en la hoja de
                // combos + el tutorial; los botones ya se rotularon L1/L2/R1/R2.
            }
        }
        // IA vs IA: botón "Salir" al menú de modos (sin controles táctiles de pelea).
        // Durante el AUTOJUEGO se oculta: ahí manda el botón DETENER de abajo.
        if (!state.inCharacterSelect && state.aiVsAi && !state.showEndMenu && !state.gauntletRunning) {
            PowButton(
                text = stringResource(Res.string.sf_exit),
                onClick = controller::backToCharacterSelect,
                color = Color(0xFF8B1538),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
                    .fillMaxWidth(0.36f),
            )
        }

        // 🆕 AUTOJUEGO (gauntlet): progreso + DETENER mientras corre; reporte de assets al terminar.
        if (state.gauntletRunning && !state.gauntletFinished) {
            Column(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "AUTOJUEGO ${state.gauntletProgress}",
                    color = Color(0xFFFFD54A),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                PowButton(
                    text = stringResource(Res.string.sf_gauntlet_stop),
                    onClick = controller::stopGauntlet,
                    color = Color(0xFF8B1538),
                    modifier = Modifier.fillMaxWidth(0.32f),
                )
                // SALTAR (solo showcase): termina el peleador actual y avanza sin esperar el timer.
                if (state.showcaseRunning) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PowButton(
                            text = stringResource(Res.string.sf_showcase_prev_animation),
                            onClick = controller::goToPreviousShowcaseAnimation,
                            color = Color(0xFF1B5E20),
                            modifier = Modifier.width(156.dp),
                        )
                        PowButton(
                            text = stringResource(Res.string.sf_showcase_next_animation),
                            onClick = controller::skipToNextShowcaseAnimation,
                            color = Color(0xFF1B5E20),
                            modifier = Modifier.width(156.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PowButton(
                            text = stringResource(Res.string.sf_showcase_next_fighter),
                            onClick = controller::skipShowcaseFighter,
                            color = Color(0xFF7B3F00),
                            modifier = Modifier.width(156.dp),
                        )
                        PowButton(
                            text = stringResource(
                                Res.string.sf_showcase_speed,
                                "${state.showcaseSpeed.toInt()}x",
                            ),
                            onClick = controller::cycleShowcaseSpeed,
                            color = Color(0xFF1565C0),
                            modifier = Modifier.width(156.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PowButton(
                            text = stringResource(Res.string.sf_showcase_replay_audio),
                            onClick = controller::replayCurrentShowcaseAudio,
                            color = Color(0xFF6A1B9A),
                            modifier = Modifier.width(156.dp),
                        )
                    }
                } else {
                    // 🆕 Para el Autojuego todos contra todos y Auditoría de campañas, mostramos el control de velocidad
                    Spacer(modifier = Modifier.height(6.dp))
                    PowButton(
                        text = stringResource(
                            Res.string.sf_showcase_speed,
                            "${state.showcaseSpeed.toInt()}x",
                        ),
                        onClick = controller::cycleShowcaseSpeed,
                        color = Color(0xFF1565C0),
                        modifier = Modifier.width(156.dp),
                    )
                }
            }
        }
        if (state.gauntletFinished) {
            GauntletReportOverlay(
                progress = state.gauntletProgress,
                report = state.gauntletReport,
                path = state.gauntletReportPath,
                onClose = controller::dismissGauntletReport,
            )
        }

        // ---- Selección pre-pelea: paso 1 PELEADOR, paso 2 MAPA (offline y online) ----
        var showOnlineMenu by remember { mutableStateOf(false) }
        // 🆕 ARCADE es el modo POR DEFECTO al entrar (se ven los personajes, más llamativo).
        var arcadeSetup by remember { mutableStateOf(true) }
        // Menú de MODOS (PRÁCTICA / IA VS IA / MULTIJUGADOR) = SECUNDARIO, se abre con "Otros modos".
        var sfMenu by remember { mutableStateOf(false) }
        // 🆕 Flujo IA vs IA: elige peleador A → peleaador B → startAiVsAi (PESADILLA, sin mapa).
        var aiVsAiSetup by remember { mutableStateOf(false) }
        var teamSetup by remember { mutableStateOf(false) }
        var previousTeamMatch by remember { mutableStateOf<QuickTeamMatch?>(null) }
        // 🆕 (2026-07-21) HOJA DE COMBOS: lista de controles y combos + "PROBAR" (tutorial).
        var showComboSheet by remember { mutableStateOf(false) }
        // 🆕 (issue #150) Pantalla de récords por peleador
        var showRecords by remember { mutableStateOf(false) }
        val recordsSettings = rememberFighterRecordsSettings()
        var recordsResult by remember { mutableStateOf(FighterRecordsStore.load(recordsSettings)) }
        var comboFighter by remember { mutableStateOf<SfFighterId?>(null) }
        // 🆕 EXAMEN EXTRAORDINARIO: selector propio (solo peleadores con Extraordinario).
        var extraSetup by remember { mutableStateOf(false) }
        // 🆕 BONUS STAGES (práctica): primero se elige el bonus, luego el peleador.
        var bonusSetup by remember { mutableStateOf(false) }
        var bonusKind by remember { mutableStateOf<SfBonusKind?>(null) }
        // 🆕 (2026-07-22) MEMORIA DEL MODO: al salir de una pelea se vuelve al selector DEL
        // MISMO modo (antes SIEMPRE forzaba el selector de Arcade). Se registra al LANZAR
        // cada modo; "menu" = gauntlet/showcase (no tienen selector propio) → menú de modos.
        var lastLaunchedMode by remember { mutableStateOf("arcade") }
        LaunchedEffect(state.inCharacterSelect) {
            if (state.inCharacterSelect) {
                arcadeSetup = false
                sfMenu = false
                aiVsAiSetup = false
                extraSetup = false
                bonusSetup = false
                bonusKind = null
                teamSetup = false
                when (lastLaunchedMode) {
                    "arcade" -> arcadeSetup = true
                    "aivsai" -> aiVsAiSetup = true
                    "team" -> teamSetup = true
                    "extra" -> extraSetup = true // 🆕 volver = selector del examen
                    "bonus" -> bonusSetup = true // 🆕 volver = selector de bonus
                    "practice" -> Unit // el selector de práctica es la rama default
                    "combos" -> showComboSheet = true // vuelve a la hoja del peleador probado
                    else -> sfMenu = true
                }
            }
        }
        if (state.inCharacterSelect) {
            if (state.onlineStatus != SfOnlineStatus.OFF) {
                onlineStatusContent(state, theme, lowEnd, controller)
            } else when (state.onlineStatus) {
                /* Android: vive en SfOnlineOverlays.kt y entra por onlineStatusContent.
                SfOnlineStatus.CONNECTING -> OnlineInfoOverlay(
                    title = stringResource(Res.string.sf_mp_connecting_title),
                    // BT/LAN en 2 etapas para que se ENTIENDA qué pasa: conectando → verificando
                    subtitle = stringResource(
                        when {
                            (state.btMode || state.lanMode) && state.btHandshaking -> Res.string.sf_bt_handshake_sub
                            state.lanMode -> Res.string.sf_lan_connecting_sub
                            state.btMode -> Res.string.sf_bt_connecting_sub
                            // 🆕 (2026-07-26) El aviso de "hasta un minuto" SOLO si el servidor
                            // estaba dormido de verdad. Antes salía siempre y asustaba de gratis:
                            // con el servicio despierto la conexión es inmediata.
                            state.onlineWaking -> Res.string.sf_mp_connecting_sub
                            else -> Res.string.sf_mp_connecting_fast
                        },
                    ),
                    onCancel = { controller.cancelOnline() },
                )
                SfOnlineStatus.WAITING_OPPONENT -> if (state.lanMode) {
                    // SERVIDOR LOCAL: mostrar TODAS las IPs a compartir (misma red Wi-Fi/hotspot);
                    // el rival prueba la alcanzable si el host tiene varias interfaces.
                    val ips = state.lanLocalIps.ifEmpty { listOfNotNull(state.lanLocalIp) }
                    OnlineInfoOverlay(
                        title = stringResource(Res.string.sf_lan_host_title),
                        subtitle = if (ips.isNotEmpty()) {
                            stringResource(Res.string.sf_lan_host_sub, ips.joinToString("  •  "))
                        } else {
                            stringResource(Res.string.sf_lan_no_ip)
                        },
                        onCancel = { controller.cancelOnline() },
                    )
                } else if (state.btMode) {
                    // ANFITRIÓN Bluetooth: visible + esperando que el rival conecte
                    OnlineInfoOverlay(
                        title = stringResource(Res.string.sf_bt_host_title),
                        subtitle = stringResource(Res.string.sf_bt_host_sub),
                        onCancel = { controller.cancelOnline() },
                    )
                } else if (state.roomCode != null) {
                    OnlineInfoOverlay(
                        title = stringResource(Res.string.sf_mp_room, state.roomCode!!),
                        subtitle = stringResource(Res.string.sf_mp_waiting_sub),
                        onCancel = { controller.cancelOnline() },
                    )
                } else {
                    // SALA PÚBLICA (lista de espera): resumen + salas activas como tarjetas;
                    // tocar una en 'waiting' SOLICITA unirse (el anfitrión decide, estilo AoE2)
                    PublicQueueOverlay(
                        rooms = state.activeRooms,
                        queueCount = state.queueCount,
                        awaitingHost = state.awaitingJoinOk,
                        notice = state.queueNotice,
                        onJoinRoom = controller::requestJoinRoom,
                        onCancel = { controller.cancelOnline() },
                    )
                }
                SfOnlineStatus.SELECTING -> CharacterSelectOverlay(
                    fighters = controller.selectableFighters(),
                    lockedFighters = controller.lockedFighters(),
                    subtitle = stringResource(Res.string.sf_mp_pick_sub, state.roomCode ?: ""),
                    onSelect = controller::selectCharacter,
                    lowEnd = lowEnd,
                    isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                )
                SfOnlineStatus.WAITING_MAP -> if (state.isHost) {
                    StageSelectOverlay(
                        theme = theme,
                        unlockedMaps = if (controller.devUnlockAll()) null else controller.unlockedMaps(),
                        onSelect = controller::chooseMapOnline,
                        onBack = null,
                        lowEnd = lowEnd,
                    )
                } else {
                    OnlineInfoOverlay(
                        title = stringResource(Res.string.sf_mp_room, state.roomCode ?: ""),
                        subtitle = stringResource(Res.string.sf_mp_host_choosing_map),
                        onCancel = { controller.cancelOnline() },
                    )
                }
                SfOnlineStatus.COUNTDOWN -> Unit // el número gigante se dibuja abajo
                */
                else -> {
                    val fighter = pendingFighter
                    val rival = pendingRival
                    val difficulty = pendingDifficulty
                    when {
                        // 🆕 (2026-07-21) HOJA DE COMBOS + TUTORIAL. Si aún no hay peleador
                        // elegido, primero se elige de entre los DESBLOQUEADOS.
                        showComboSheet && comboFighter == null -> CharacterSelectOverlay(
                            fighters = controller.selectableFighters(),
                            subtitle = stringResource(Res.string.sf_combos_pick_fighter),
                            lockedFighters = controller.lockedFighters(),
                            isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                            lowEnd = lowEnd,
                            onSelect = { comboFighter = it },
                            onBack = { showComboSheet = false; sfMenu = true },
                        )
                        showComboSheet -> SfComboSheetOverlay(
                            fighterId = comboFighter!!,
                            combos = remember(comboFighter) { controller.comboSheet(comboFighter!!) },
                            onTry = {
                                showComboSheet = false
                                lastLaunchedMode = "combos" // 🆕 al salir del tutorial: la hoja
                                controller.startTutorial(comboFighter!!)
                            },
                            onChangeFighter = { comboFighter = null },
                            onBack = {
                                showComboSheet = false
                                comboFighter = null
                                sfMenu = true
                            },
                        )
                        // 🆕 (issue #150) RÉCORDS por peleador
                        showRecords -> FighterRecordsOverlay(
                            result = recordsResult,
                            onReset = {
                                FighterRecordsStore.reset(recordsSettings)
                                recordsResult = RecordsLoadResult.Empty
                            },
                            onBack = {
                                showRecords = false
                                sfMenu = true
                            },
                        )
                        // 🆕 MENÚ DE MODOS (estilo POW): ARCADE principal, PRÁCTICA, IA VS IA, MULTIJUGADOR
                        sfMenu -> SfModeMenuOverlay(
                            onRecords = {
                                sfMenu = false
                                showRecords = true
                            },
                            devMode = controller.devUnlockAll(),
                            audioShowcaseRunning = state.audioShowcaseRunning,
                            audioShowcaseIndex = state.audioShowcaseIndex,
                            audioShowcaseTotal = state.audioShowcaseTotal,
                            audioShowcaseFighter = state.audioShowcaseFighter,
                            audioShowcasePhrase = state.audioShowcasePhrase,
                            onArcade = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                arcadeSetup = true
                                aiVsAiSetup = false
                                pendingFighter = null
                                pendingRival = null
                                pendingDifficulty = null
                            },
                            onTeamBattle = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                arcadeSetup = false
                                aiVsAiSetup = false
                                teamSetup = true
                            },
                            onPractice = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                arcadeSetup = false
                                aiVsAiSetup = false
                                pendingFighter = null
                                pendingRival = null
                                pendingDifficulty = null
                            },
                            onAiVsAi = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                arcadeSetup = false
                                aiVsAiSetup = true
                                pendingFighter = null
                                pendingRival = null
                                pendingDifficulty = null
                            },
                            onCombos = {
                                controller.stopAudioShowcase()
                                showComboSheet = true
                            },
                            onExtraordinario = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                arcadeSetup = false
                                aiVsAiSetup = false
                                extraSetup = true
                                pendingFighter = null
                                pendingRival = null
                                pendingDifficulty = null
                            },
                            onBonus = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                arcadeSetup = false
                                aiVsAiSetup = false
                                extraSetup = false
                                bonusKind = null
                                bonusSetup = true
                                pendingFighter = null
                                pendingRival = null
                                pendingDifficulty = null
                            },
                            onMultiplayer = {
                                controller.stopAudioShowcase()
                                showOnlineMenu = true
                            },
                            onGauntletAll = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                lastLaunchedMode = "menu" // 🆕 sin selector propio → menú
                                controller.startGauntletRoundRobin()
                            },
                            onGauntletArcade = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                lastLaunchedMode = "menu"
                                controller.startGauntletArcade()
                            },
                            onGauntletShowcase = {
                                controller.stopAudioShowcase()
                                sfMenu = false
                                lastLaunchedMode = "menu"
                                controller.startShowcase()
                            },
                            onAudioShowcaseStop = controller::stopAudioShowcase,
                            onBack = onExitToMap,
                        )
                        teamSetup -> SfTeamSelectOverlay(
                            fighters = controller.selectableFighters(),
                            previousMatch = previousTeamMatch?.team,
                            previousDifficulty = previousTeamMatch?.difficulty ?: SfCpuDifficulty.NORMAL,
                            onStart = { playerTeam, cpuTeam, teamDifficulty ->
                                lastLaunchedMode = "team"
                                previousTeamMatch = QuickTeamMatch(SfTeamBattle(playerTeam, cpuTeam), teamDifficulty)
                                controller.startTeamBattle(playerTeam, cpuTeam, teamDifficulty)
                                teamSetup = false
                            },
                            onBack = { teamSetup = false; sfMenu = true },
                        )
                        // ARCADE: peleadór → Fácil/Medio/Difícil (día / noche / apocalipsis)
                        arcadeSetup && fighter == null -> SfArcadeFighterSelect(
                            fighters = controller.selectableFighters(),
                            onSelect = { pendingFighter = it },
                            onBack = { arcadeSetup = false; sfMenu = true },
                            lowEnd = lowEnd,
                            isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                        )
                        arcadeSetup && difficulty == null -> ArcadeDifficultyOverlay(
                            onSelect = { d ->
                                val p = fighter ?: return@ArcadeDifficultyOverlay
                                lastLaunchedMode = "arcade" // 🆕 volver = selector de Arcade
                                controller.startArcade(p, d)
                                pendingFighter = null
                                pendingDifficulty = null
                                arcadeSetup = false
                            },
                            onBack = { pendingFighter = null },
                        )
                        // 🆕 IA VS IA: dos peleadores (CPU vs CPU a PESADILLA) → startAiVsAi
                        // Roster = selectableFighters() (completo si Modo Desarrollador activo).
                        aiVsAiSetup && fighter == null -> CharacterSelectOverlay(
                            fighters = controller.selectableFighters(),
                            lockedFighters = controller.lockedFighters(),
                            subtitle = stringResource(Res.string.sf_ai_vs_ai_pick_a),
                            onSelect = { pendingFighter = it },
                            onBack = { aiVsAiSetup = false; sfMenu = true },
                            lowEnd = lowEnd,
                            isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                        )
                        aiVsAiSetup && rival == null -> CharacterSelectOverlay(
                            fighters = controller.selectableFighters(),
                            lockedFighters = controller.lockedFighters(),
                            subtitle = stringResource(Res.string.sf_ai_vs_ai_pick_b),
                            allyId = fighter,        // 🆕 flecha AZUL sobre el P1 elegido
                            showPickArrow = true,    // 🆕 flecha ROJA sobre el P2 resaltado
                            onSelect = { b ->
                                val a = fighter!!
                                // Fondo al azar entre mapas DESBLOQUEADOS (o todos en Modo Dev)
                                if (chosenBgFile == null) {
                                    // 🆕 (2026-12-03) Al azar entre TODOS los mapas (no solo desbloqueados).
                                    val pool = theme.fullBackgrounds.map { it.file }
                                    chosenBgFile = pool.randomOrNull()
                                        ?: theme.fullBackgrounds.firstOrNull()?.file
                                }
                                lastLaunchedMode = "aivsai" // 🆕 volver = selector de IA vs IA
                                controller.startAiVsAi(a, b)
                                pendingFighter = null
                                pendingRival = null
                                aiVsAiSetup = false
                            },
                            onBack = { pendingFighter = null },
                            lowEnd = lowEnd,
                            isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                        )
                        // 🆕 BONUS STAGES (práctica): elegir el bonus y luego el peleador. El escenario
                        // sale AL AZAR entre los desbloqueados, igual que en el Examen Extraordinario.
                        bonusSetup -> {
                            val kind = bonusKind
                            if (kind == null) {
                                SfBonusKindPicker(
                                    kinds = SfBonusKind.entries.filter { it.implemented },
                                    onPick = { bonusKind = it },
                                    onBack = { bonusSetup = false; sfMenu = true },
                                )
                            } else {
                                CharacterSelectOverlay(
                                    fighters = controller.selectableFighters(),
                                    lockedFighters = controller.lockedFighters(),
                                    subtitle = stringResource(Res.string.sf_bonus_pick_fighter),
                                    onSelect = { f ->
                                        val unlocked = controller.unlockedMaps()
                                        val pool = if (controller.devUnlockAll()) {
                                            theme.fullBackgrounds.map { it.file }
                                        } else {
                                            theme.fullBackgrounds.map { it.file }.filter { it in unlocked }
                                        }
                                        chosenBgFile = pool.randomOrNull() ?: theme.fullBackgrounds.firstOrNull()?.file
                                        lastLaunchedMode = "bonus"
                                        bonusSetup = false
                                        controller.startBonusStage(kind, f)
                                    },
                                    onBack = { bonusKind = null },
                                    lowEnd = lowEnd,
                                    isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                                )
                            }
                        }
                        // 🆕 EXAMEN EXTRAORDINARIO: solo peleadores con Extraordinario; rival y
                        // escenario AL AZAR (entre desbloqueados, o todos en Modo Dev).
                        extraSetup -> {
                            val conExtra = remember { controller.extraordinarioFighters().toSet() }
                            CharacterSelectOverlay(
                                fighters = controller.selectableFighters().filter { it in conExtra },
                                lockedFighters = controller.lockedFighters().filter { it in conExtra },
                                subtitle = stringResource(Res.string.sf_extra_pick_fighter),
                                onSelect = { f ->
                                    val rival = controller.selectableFighters().filter { it != f }.randomOrNull() ?: f
                                    // 🆕 (2026-12-03) Al azar entre TODOS los mapas (no solo desbloqueados).
                                    val pool = theme.fullBackgrounds.map { it.file }
                                    chosenBgFile = pool.randomOrNull() ?: theme.fullBackgrounds.firstOrNull()?.file
                                    lastLaunchedMode = "extra"
                                    extraSetup = false
                                    controller.startExtraordinario(f, rival)
                                },
                                onBack = { extraSetup = false; sfMenu = true },
                                lowEnd = lowEnd,
                                isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                            )
                        }
                        // PRÁCTICA (versus): peleador → RIVAL → DIFICULTAD → mapa
                        fighter == null -> CharacterSelectOverlay(
                            fighters = controller.selectableFighters(),
                            lockedFighters = controller.lockedFighters(),
                            subtitle = state.onlineError,
                            onSelect = { pendingFighter = it },
                            onBack = { sfMenu = true },
                            lowEnd = lowEnd,
                            isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                        )
                        rival == null -> CharacterSelectOverlay(
                            fighters = controller.selectableFighters(),
                            lockedFighters = controller.lockedFighters(),
                            subtitle = stringResource(Res.string.sf_choose_rival),
                            allyId = fighter,        // 🆕 flecha AZUL sobre el P1 elegido
                            showPickArrow = true,    // 🆕 flecha ROJA sobre el P2 resaltado
                            onSelect = { pendingRival = it },
                            onBack = { pendingFighter = null },
                            lowEnd = lowEnd,
                            isActuallyUnlocked = { controller.isFighterActuallyUnlocked(it) },
                        )
                        difficulty == null -> DifficultySelectOverlay(
                            onSelect = { pendingDifficulty = it },
                            onBack = { pendingFighter = null; pendingRival = null },
                        )
                        else -> StageSelectOverlay(
                            theme = theme,
                            unlockedMaps = if (controller.devUnlockAll()) null else controller.unlockedMaps(),
                            onSelect = { file ->
                                // 🆕 (2026-12-03) "Al azar" elige entre TODOS los mapas.
                                val pool = theme.fullBackgrounds.map { it.file }
                                chosenBgFile = file
                                    ?: pool.randomOrNull()
                                    ?: theme.fullBackgrounds.firstOrNull()?.file
                                lastLaunchedMode = "practice" // 🆕 volver = selector de práctica
                                controller.selectCharacter(fighter, rival, difficulty)
                            },
                            onBack = { pendingFighter = null; pendingRival = null; pendingDifficulty = null },
                            lowEnd = lowEnd,
                        )
                    }
                }
            }
        }

        onlinePlatformOverlays(state, showOnlineMenu, { showOnlineMenu = it }, controller)

        /* Android: permisos/menús BT-LAN viven en SfOnlineOverlays.kt.
        // ---- Permisos BT runtime (solo Android 12+; en ≤11 son permisos normales y el
        // discovery usa la ubicación que la app YA tiene por los mapas — no se pide nada) ----
        // CADENA COMPLETA de "listo para BT": permisos → BT ENCENDIDO → acción. Si el BT está
        // apagado SIEMPRE se pide encenderlo (diálogo del sistema); si el jugador lo niega, el
        // SIGUIENTE intento (tocar de nuevo / REINTENTAR) lo vuelve a pedir — igual los permisos.
        var pendingBtAction by remember { mutableStateOf<(() -> Unit)?>(null) }
        val btEnableLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            val act = pendingBtAction
            pendingBtAction = null
            if (result.resultCode == Activity.RESULT_OK) act?.invoke() // BT encendido → sigue
            // denegado: no hacemos nada; el próximo toque vuelve a pedirlo
        }
        val whenBtEnabled: (() -> Unit) -> Unit = { action ->
            val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            when {
                adapter == null -> Unit // hardware sin Bluetooth: no hay nada que encender
                adapter.isEnabled -> action()
                else -> {
                    pendingBtAction = action
                    runCatching { btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                }
            }
        }
        val btPermLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { grants ->
            // OJO: capturar y limpiar ANTES de invocar — la acción puede re-encolar
            // pendingBtAction (paso "encender BT") y un null posterior lo rompería
            val act = pendingBtAction
            pendingBtAction = null
            if (grants.values.all { it }) act?.invoke()
        }
        val withBtPerms: (Array<String>, () -> Unit) -> Unit = { perms, action ->
            val granted = Build.VERSION.SDK_INT < 31 || perms.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
            if (granted) {
                whenBtEnabled(action)
            } else {
                pendingBtAction = { whenBtEnabled(action) }
                btPermLauncher.launch(perms)
            }
        }

        // Menú de multijugador (crear sala / unirse con código / Bluetooth local)
        if (showOnlineMenu && state.onlineStatus == SfOnlineStatus.OFF) {
            OnlineMenuOverlay(
                onCreate = {
                    showOnlineMenu = false
                    controller.startOnline(create = true)
                },
                onJoin = { code ->
                    showOnlineMenu = false
                    controller.startOnline(create = false, code = code)
                },
                onQuickMatch = {
                    showOnlineMenu = false
                    controller.startOnlineQuick()
                },
                onBtHost = {
                    showOnlineMenu = false
                    withBtPerms(btHostPerms()) {
                        // Hacerse VISIBLE por Bluetooth (diálogo del sistema) + aceptar rivales.
                        // 300 s: margen de sobra para que el rival escanee/empareje (con 120 s
                        // el host dejaba de ser visible a media búsqueda; emparejados conectan igual).
                        runCatching {
                            context.startActivity(
                                Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                                    .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300),
                            )
                        }
                        controller.startBtHost()
                    }
                },
                onBtScan = {
                    showOnlineMenu = false
                    withBtPerms(btScanPerms()) { controller.startBtScan() }
                },
                // SERVIDOR LOCAL (LAN): sin permisos nuevos — directo al VM
                onLanHost = {
                    showOnlineMenu = false
                    controller.startLanHost()
                },
                onLanJoin = { ip ->
                    showOnlineMenu = false
                    controller.connectLanHost(ip)
                },
                lanDiscovered = state.lanDiscovered,
                onLanScanStart = controller::startLanDiscovery,
                onLanScanStop = controller::stopLanDiscovery,
                onDismiss = { showOnlineMenu = false },
            )
        }

        // Selector de anfitrión Bluetooth (emparejados + discovery)
        if (state.btPicking) {
            BtDevicePickerOverlay(
                devices = state.btDevices,
                onPick = controller::connectBtDevice,
                onCancel = controller::cancelBtScan,
            )
        }

        // (HOST) Solicitud de unión pendiente: ACEPTAR / RECHAZAR (lobby estilo AoE2)
        if (state.joinRequestPending) {
            JoinRequestOverlay(
                onAccept = { controller.respondJoin(true) },
                onReject = { controller.respondJoin(false) },
            )
        }

        // Falla de conexión BT → overlay BLOQUEANTE con REINTENTAR: elegiste jugar por BT,
        // así que NUNCA se cae en silencio al selector (nada de pelear contra la IA sin
        // conexión); reintentar VUELVE A PEDIR los permisos si hicieran falta.
        if (state.btError != null && state.onlineStatus == SfOnlineStatus.OFF) {
            BtRetryOverlay(
                titleRes = if (state.lanMode) Res.string.sf_lan_error_title else Res.string.sf_bt_error_title,
                error = state.btError!!,
                hintRes = if (state.lanMode) Res.string.sf_lan_error_hint else Res.string.sf_bt_error_hint,
                onRetry = {
                    val lanAddr = state.lanHostAddress
                    val addr = state.btRetryAddress
                    when {
                        // LAN: repite exactamente lo que hacías (unirte a esa IP u hostear)
                        state.lanMode && lanAddr != null -> controller.connectLanHost(lanAddr)
                        state.lanMode -> controller.startLanHost()
                        addr != null -> withBtPerms(btScanPerms()) { controller.connectBtDevice(addr) }
                        else -> withBtPerms(btHostPerms()) {
                            runCatching {
                                context.startActivity(
                                    Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                                        .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300),
                                )
                            }
                            controller.startBtHost()
                        }
                    }
                },
                onCancel = controller::dismissBtError,
            )
        }
        */

        // Countdown 3-2-1 sincronizado por el servidor
        if (state.onlineStatus == SfOnlineStatus.COUNTDOWN) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = state.onlineCountdown.toString(),
                    color = Color(0xFFFFD54F),
                    fontSize = 110.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        // Botones superiores: Pausa (asset Button Pause) y Salida (✕).
        //
        // ⚠️ `systemBarsPadding()` va SOLO en esta fila, no en la pantalla: el combate se dibuja a
        // sangre hasta los bordes a propósito, y meter el padding arriba lo encogería. Sin esto, en
        // iOS los botones se cuelan DEBAJO de la barra de estado (medido en el simulador).
        if (!state.inCharacterSelect) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .systemBarsPadding()
                    .padding(end = 4.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(Res.drawable.ic_button_pause),
                    contentDescription = stringResource(Res.string.sf_paused),
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = controller::togglePause),
                )
                TextButton(
                    onClick = controller::requestExit,
                    modifier = Modifier.padding(start = 2.dp),
                ) {
                    Text("✕", color = Color.White, fontSize = 18.sp)
                }
            }
        }
        // 🆕 (issue #150) Anota el resultado en los récords UNA sola vez por pelea de Arcade.
// rememberSaveable evita contarla doble si la pantalla se recrea (rotación, etc.).
// Práctica, IA vs IA, tutorial y online no pasan por aquí (arcadeActive = false).
        var recordedThisEnd by rememberSaveable { mutableStateOf(false) }
        val arcadeEndShown = state.showEndMenu && state.arcadeActive
        LaunchedEffect(arcadeEndShown) {
            if (!arcadeEndShown) {
                recordedThisEnd = false
                return@LaunchedEffect
            }
            if (recordedThisEnd) return@LaunchedEffect
            val playerWon = when (state.arcadeOutcome) {
                SfArcadeOutcome.WON, SfArcadeOutcome.COMPLETED -> true
                SfArcadeOutcome.LOST -> false
                else -> null
            } ?: return@LaunchedEffect
            recordsResult = FighterRecordsStore.register(recordsSettings, state.player.id.name, playerWon)
            recordedThisEnd = true
        }

        state.teamBattle?.let { team ->
            // Depende de campos de cada tick (vida, estado, reloj): derivedStateOf solo recompone
            // cuando el resultado (sí/no) cambia, no 60 veces por segundo.
            val canTag by remember(fightLoading, liveState) {
                derivedStateOf {
                    val live = liveState.value
                    val t = live.teamBattle ?: team
                    !fightLoading && !live.isPaused && !live.showRoundIntro &&
                        !live.showEndMenu && !live.player.metamorphosing &&
                        live.player.hitPoints > 0 && live.cpu.hitPoints > 0 &&
                        live.player.state == ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterState.IDLE &&
                        live.gameTimeMs >= t.nextTagAtMs && t.playerRemaining > 1 && !t.finished
                }
            }
            TeamBattleStatus(
                team = team,
                showResult = state.showEndMenu,
                canTag = canTag,
                onTag = controller::tagTeamFighter,
            )
        }

        // 🆕 Fin de pelea en ARCADE: ganar (CONTINUAR) / perder (REINTENTAR) / campeón. Reemplaza
        // el menú normal mientras haya una escalera en curso.
        if (state.showEndMenu && state.arcadeActive) {
            ArcadeResultOverlay(
                outcome = state.arcadeOutcome,
                step = state.arcadeStep,
                total = state.arcadeTotal,
                grade = state.matchGrade,
                onContinue = controller::arcadeContinue,
                onRetry = controller::arcadeRetry,
                onExit = controller::arcadeExit,
            )
        }

        // 🆕 BONUS STAGE: botón SALTAR (debajo de pausa/salir) mientras se juega y pantalla de
        // resultado al terminar. La recompensa (súper lleno) solo aplica si viene del arcade.
        if (state.bonusStageActive) {
            val bonusResult = state.bonusResult
            if (bonusResult == null) {
                SfBonusSkipButton(
                    onSkip = controller::bonusSkip,
                    modifier = Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(end = 4.dp, top = 44.dp),
                )
            } else {
                SfBonusResultOverlay(
                    result = bonusResult,
                    rewardSuper = state.bonusFromArcade && SfBonusRules.grantsFullSuper(bonusResult.grade),
                    onContinue = controller::bonusContinue,
                    delayMs = if (state.bonusVisual?.breaks == true) SfBonusRules.COSTAL_BREAK_DELAY_MS else 0L,
                )
            }
        }

        // Menú de fin de pelea (VERSUS / online; en arcade lo sustituye ArcadeResultOverlay)
        if (state.showEndMenu && !state.arcadeActive) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(top = 120.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // 🆕 (2026-07-25) NOTA del combate estilo SF III (solo si el jugador ganó)
                if (state.matchGrade.isNotEmpty()) {
                    SfGradeBadge(state.matchGrade)
                    Spacer(modifier = Modifier.height(10.dp))
                }
                // Aviso online: el rival ya pidió revancha
                if (state.opponentWantsRematch && state.onlineStatus == SfOnlineStatus.FIGHTING) {
                    Text(
                        text = stringResource(Res.string.sf_mp_opp_wants_rematch),
                        color = Color(0xFFFFB74D), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Online: la revancha se PIDE (arranca cuando la pidan los dos); el rival
                    // que abandonó (OPPONENT_LEFT) ya no puede aceptar → sin botón de revancha.
                    if (state.onlineStatus != SfOnlineStatus.OPPONENT_LEFT) {
                        PowButton(text = stringResource(Res.string.sf_rematch), onClick = controller::restartBattle)
                    }
                    if (state.onlineStatus == SfOnlineStatus.OFF) {
                        PowButton(text = stringResource(if (state.teamBattle != null) Res.string.sf_team_change else Res.string.sf_change_character), onClick = controller::backToCharacterSelect)
                    } else {
                        PowButton(text = stringResource(Res.string.sf_mp_leave_room), onClick = { controller.cancelOnline() })
                    }
                    PowButton(text = stringResource(Res.string.sf_back_to_menu), onClick = onExitToMap)
                }
            }
        }

        // Overlay de PAUSA (auto al bloquear/minimizar; "Continuar" reanuda)
        if (state.isPaused && !state.inCharacterSelect) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xB3000000)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = if (state.teamBattle != null) {
                        Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)
                    } else Modifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(Res.string.sf_paused),
                        color = Color.White,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp,
                    )
                    // 🆕 (2026-07-22) En vez de los controles (desactualizados): logo + título.
                    Spacer(modifier = Modifier.height(16.dp))
                    Image(
                        painter = painterResource(Res.drawable.logo_pow),
                        contentDescription = null,
                        modifier = Modifier.size(128.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Titulación por Combate",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Politécnico Open World",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                        letterSpacing = 2.sp,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    PowButton(
                        text = stringResource(Res.string.sf_continue),
                        onClick = controller::togglePause,
                        color = Color(0xFF1C6B4A),
                        modifier = Modifier.fillMaxWidth(0.55f),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PowButton(
                        text = stringResource(Res.string.sf_pause_moves),
                        onClick = {
                            comboFighter = state.player.id
                            showComboSheet = true
                        },
                        color = Color(0xFF1565C0),
                        modifier = Modifier.fillMaxWidth(0.55f),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    PowButton(
                        text = stringResource(Res.string.sf_pause_restart),
                        onClick = {
                            controller.togglePause()
                            controller.restartBattle()
                        },
                        color = Color(0xFF7B3F00),
                        modifier = Modifier.fillMaxWidth(0.55f),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (state.teamBattle != null) {
                        PowButton(
                            text = stringResource(Res.string.sf_team_change),
                            onClick = controller::backToCharacterSelect,
                            modifier = Modifier.fillMaxWidth(0.55f),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    PowButton(
                        text = stringResource(Res.string.sf_pause_exit),
                        onClick = controller::requestExit,
                        color = Color(0xFF8B1538),
                        modifier = Modifier.fillMaxWidth(0.55f),
                    )
                }
            }
        }

        // Hoja de combos invocada desde la pausa en plena pelea
        if (showComboSheet && !state.inCharacterSelect && comboFighter != null) {
            SfComboSheetOverlay(
                fighterId = comboFighter!!,
                combos = remember(comboFighter) { controller.comboSheet(comboFighter!!) },
                onTry = {
                    showComboSheet = false
                    if (state.isPaused) controller.togglePause()
                    lastLaunchedMode = "combos"
                    controller.startTutorial(comboFighter!!)
                },
                onChangeFighter = { showComboSheet = false },
                onBack = { showComboSheet = false },
            )
        }

        // 🆕 Retomar pelea arcade guardada (tras minimizar / salir a medias)
        if (showResumeDialog && state.inCharacterSelect) {
            AlertDialog(
                onDismissRequest = {
                    controller.discardArcadeSession()
                    showResumeDialog = false
                },
                containerColor = Color(0xFF1A1016),
                titleContentColor = Color.White,
                textContentColor = Color.White.copy(alpha = 0.8f),
                title = { Text(stringResource(Res.string.sf_resume_title)) },
                text = { Text(stringResource(Res.string.sf_resume_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        if (controller.resumeArcadeSession()) showResumeDialog = false
                        else showResumeDialog = false
                    }) { Text(stringResource(Res.string.sf_resume_yes), color = Color(0xFFD4AF37)) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        controller.discardArcadeSession()
                        showResumeDialog = false
                    }) { Text(stringResource(Res.string.sf_resume_no), color = Color.White.copy(alpha = 0.7f)) }
                },
            )
        }

        // Diálogo de salida
        if (state.showExitDialog) {
            // Diálogo alineado al tema vino/dorado del modo (no el M3 default)
            AlertDialog(
                onDismissRequest = controller::dismissExitDialog,
                containerColor = Color(0xFF1A1016),
                titleContentColor = Color.White,
                textContentColor = Color.White.copy(alpha = 0.8f),
                title = { Text(stringResource(Res.string.sf_exit_title)) },
                text = { Text(stringResource(Res.string.sf_exit_message)) },
                // Implementación del dialogo de salida cuando el botón de "Back" nativo de Android es pulsado
                confirmButton = {
                    Row {
                        // Tercera opción: volver al selector de personaje sin salir del modo (solo offline)
                        if (sfCanChangeCharacterFromExit(state.onlineStatus)) {
                            TextButton(onClick = {
                                controller.forcePause() // guarda la sesión arcade igual que "Salir"
                                controller.dismissExitDialog()
                                controller.backToCharacterSelect()
                            }) { Text(stringResource(Res.string.sf_change_character), color = Color.White) }
                        }
                        // Al salir a menú con arcade activo, se re-guarda por si acaso despues de forcePause
                        TextButton(onClick = {
                            controller.forcePause()
                            onExitToMap()
                        }) { Text(stringResource(Res.string.sf_exit_confirm), color = Color(0xFFD4AF37)) }
                    }
                },
                dismissButton = { TextButton(onClick = controller::dismissExitDialog) { Text(stringResource(Res.string.sf_keep_fighting), color = Color.White.copy(alpha = 0.7f)) } },
            )
        }
    }
}

// ------------------------------------------------------------------
// 🆕 Menú de MODOS del modo pelea (estilo POW): al entrar, en vez del selector directo,
// se muestra ARCADE (principal), PRÁCTICA y MULTIJUGADOR. Arcade = solo eliges peleador.
// ------------------------------------------------------------------

/* Portado a SfCharacterCard.kt en commonMain.
private fun pixelateBitmapAndroidLegacy(src: ImageBitmap, targetW: Int): ImageBitmap {
    val bmp = src.asAndroidBitmap()
    val w = targetW.coerceAtLeast(1)
    val h = (w.toFloat() * bmp.height / bmp.width).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bmp, w, h, false).asImageBitmap()
}

@Composable
private fun CharacterCardAndroidLegacy(
    id: SfFighterId,
    onSelect: (SfFighterId) -> Unit,
    locked: Boolean = false,
    /** true = animar idle+walk; false = un solo frame estático (default en gama baja). */
    animate: Boolean = false,
    selected: Boolean = false,
    // 🆕 (2026-07-18) Recuadro translúcido + borde del color de la flecha (azul P1 / rojo P2)
    // para que se note quién es tu peleador y quién el rival. null = card normal.
    highlightColor: Color? = null,
    silhouette: Boolean = false, // 🆕 (2026-07-19)
    // 🆕 (2026-07-19) REVELAR a color: solo con sesión Google en Firebase + Modo Desarrollador.
    reveal: Boolean = false,
) {
    val preview = rememberFighterPreviewAndroidLegacy(id, animate = animate && (reveal || (!locked && !silhouette)))
    // 🆕 BLOQUEADO / SILUETA: silueta pixelada negra (siempre estática). Con `reveal` se ve normal.
    val obscure = (locked || silhouette) && !reveal
    val shown = if (obscure && preview != null) {
        remember(preview) { pixelateBitmapAndroidLegacy(preview, 12) }
    } else {
        preview
    }
    val shape = RoundedCornerShape(10.dp)
    // El recuadro del color de la flecha manda sobre el fondo/borde normales.
    val cardBg = highlightColor?.copy(alpha = 0.28f) ?: Color(0xFF23233A)
    val cardBorder = when {
        highlightColor != null -> highlightColor
        selected && !locked -> Color(0xFFD4AF37)
        else -> null
    }
    Column(
        modifier = Modifier
            .clip(shape)
            .background(cardBg)
            .then(if (cardBorder != null) Modifier.border(3.dp, cardBorder, shape) else Modifier)
            .clickable(enabled = !locked) { onSelect(id) }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(86.dp), contentAlignment = Alignment.BottomCenter) {
            if (shown != null) {
                Image(
                    bitmap = shown,
                    contentDescription = if (locked) "???" else id.displayName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    colorFilter = if (obscure) ColorFilter.tint(Color(0xFF15151F)) else null,
                )
            } else {
                Text("?", color = Color.White, fontSize = 40.sp)
            }
            // 🆕 Candado del ARCADE en la esquina superior (motiva a desbloquear jugando)
            if (locked) {
                Text(
                    text = "🔒",
                    fontSize = 22.sp,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
            if (id.isAlpha && !locked) {
                Text(
                    text = "ALPHA",
                    color = Color.Black,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFFFB300))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (locked && !reveal) "???" else id.displayName, // oculta la identidad hasta desbloquear
            color = if (locked && !reveal) Color(0xFFFFD54A) else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.width(90.dp),
        )
    }
}

// Selector de MAPA: vive en SfStageSelectOverlay.kt (miniatura estática + preview animado
// SOLO del focused, un frame a la vez; confirmación explícita). No mezclar con el draw loop.

/**
 * Preview animado del selector de PERSONAJE. Para sheets dedicados recorta solo las regiones
 * de Idle (nunca decodifica la hoja completa); los compartidos usan el Idle del mundo.
 */
private data class FighterPreviewAnimation(
    val frames: List<ImageBitmap>,
    val delaysMs: List<Long>,
)

// 🆕 Ritmo del PREVIEW del selector (más lento que la pelea, para que no "vibre").
private const val PREVIEW_SLOWDOWN = 1.8f  // factor sobre los delays del JSON (dedicados)
private const val PREVIEW_MIN_MS = 95L     // mínimo por frame
private const val PREVIEW_SHARED_MS = 170L // frame fijo para peleadores compartidos (runtime)

/**
 * Preview del selector de personaje.
 * - animate=false (default / no focused / gama baja): 1 frame IDLE estático (barato).
 * - animate=true (solo el focused en media/alta): idle+walk en loop.
 * Nunca decodifica la hoja completa: BitmapRegionDecoder o previewFramesFor.
 */
@Composable
private fun rememberFighterPreviewAndroidLegacy(id: SfFighterId, animate: Boolean): ImageBitmap? {
    val context = LocalContext.current
    val animation = remember(id, animate) {
        runCatching {
            val shared = id.sharedSet
            if (shared != null) {
                // 🍏 Fase 5: `previewFramesFor` ya devuelve ImageBitmap (vive en `:shared`), así
                // que el recorte usa `PowImagen` en vez del `trimTransparent` de Bitmap.
                val raw = SfSharedSheets.previewFramesFor(shared)
                val frames = if (animate) {
                    raw.map { PowImagen.recortarAOpaco(it) }
                } else {
                    listOfNotNull(raw.firstOrNull()?.let { PowImagen.recortarAOpaco(it) })
                }
                FighterPreviewAnimation(frames, List(frames.size) { PREVIEW_SHARED_MS })
            } else {
                val data = SfFrameCatalog.load(id)
                val decoder = context.assets.open(id.spriteAsset).use { ins ->
                    @Suppress("DEPRECATION")
                    BitmapRegionDecoder.newInstance(ins, false)
                } ?: return@runCatching null
                try {
                    fun decodeState(stateKey: String, maxFrames: Int = Int.MAX_VALUE): Pair<List<ImageBitmap>, List<Long>> {
                        val steps = data.animations[stateKey].orEmpty().filter { it.delay > 0 }.take(maxFrames)
                        val fr = steps.mapNotNull { step ->
                            val src = data.frames[step.frameKey]?.src ?: return@mapNotNull null
                            decoder.decodeRegion(
                                Rect(src[0], src[1], src[0] + src[2], src[1] + src[3]),
                                null,
                            )?.let { trimTransparent(it).asImageBitmap() }
                        }
                        val dl = steps.take(fr.size).map {
                            (it.delay * SfConstants.FRAME_TIME_MS * PREVIEW_SLOWDOWN).toLong()
                                .coerceAtLeast(PREVIEW_MIN_MS)
                        }
                        return fr to dl
                    }
                    if (!animate) {
                        // Solo 1 frame idle (estático)
                        val (idleF, idleD) = decodeState(SfFighterState.IDLE.jsKey, maxFrames = 1)
                        FighterPreviewAnimation(idleF, idleD.ifEmpty { listOf(PREVIEW_MIN_MS) })
                    } else {
                        val (idleF, idleD) = decodeState(SfFighterState.IDLE.jsKey)
                        val (walkF, walkD) = decodeState(SfFighterState.WALK_FORWARD.jsKey)
                        FighterPreviewAnimation(idleF + walkF, idleD + walkD)
                    }
                } finally {
                    decoder.recycle()
                }
            }
        }.getOrNull()?.takeIf { it.frames.isNotEmpty() }
    }
    var frameIndex by remember(id, animation, animate) { mutableStateOf(0) }
    LaunchedEffect(id, animation, animate) {
        frameIndex = 0
        val anim = animation ?: return@LaunchedEffect
        if (!animate || anim.frames.size <= 1) return@LaunchedEffect
        while (true) {
            delay(anim.delaysMs.getOrElse(frameIndex) { 100L })
            frameIndex = (frameIndex + 1) % anim.frames.size
        }
    }
    return animation?.frames?.getOrNull(frameIndex)
}

/** Recorta el bitmap a su contenido opaco (los peleadores POW vienen en celdas 256² con aire). */
private fun trimTransparent(bmp: Bitmap): Bitmap {
    val w = bmp.width
    val h = bmp.height
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    var minX = w; var minY = h; var maxX = -1; var maxY = -1
    for (y in 0 until h) {
        for (x in 0 until w) {
            if ((px[y * w + x] ushr 24) != 0) {
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
        }
    }
    if (maxX < 0) return bmp
    return Bitmap.createBitmap(bmp, minX, minY, maxX - minX + 1, maxY - minY + 1)
}
*/

// ------------------------------------------------------------------
// Diamante Xbox de POW (mismas letras/colores/posiciones que
// ActionButtonsController: Y arriba · X izquierda · B derecha · A abajo).
// Solo cambia QUÉ HACE cada botón en este modo (como en conducción).
// ------------------------------------------------------------------

@Composable
private fun FighterXboxButtons(
    modifier: Modifier = Modifier,
    controlsScale: Float = 1f,
    onPunch: (SfAttackStrength) -> Unit,
    onKick: () -> Unit,
    bonusPowerCount: Int,
    onBonusPower: () -> Unit,
    // 🆕 (2026-07-22) TUTORIAL: letra del botón que TOCA presionar (brilla/pulsa) o null.
    highlight: String? = null,
) {
    val scale = controlsScale.coerceIn(0.6f, 1.4f)
    Box(
        modifier = modifier
            .size(180.dp * scale)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.4f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Y arriba — PUÑO MEDIO (amarillo)
            SfTutorialButtonGlow(active = highlight == "Y") {
                ActionButton(text = "Y", color = Color(0xFFF1C40F),tamano = 48.dp * scale, onHoldEvent = { pressed ->
                    if (pressed) onPunch(SfAttackStrength.MEDIUM)
                })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // X izquierda — PUÑO LIGERO (azul)
                SfTutorialButtonGlow(active = highlight == "X") {
                    ActionButton(text = "X", color = Color(0xFF3498DB),tamano = 48.dp * scale, onHoldEvent = { pressed ->
                        if (pressed) onPunch(SfAttackStrength.LIGHT)
                    })
                }
                Spacer(modifier = Modifier.size(48.dp * scale))
                // B derecha — PUÑO FUERTE (rojo)
                SfTutorialButtonGlow(active = highlight == "B") {
                    ActionButton(text = "B", color = Color(0xFFE74C3C),tamano = 48.dp * scale, onHoldEvent = { pressed ->
                        if (pressed) onPunch(SfAttackStrength.HEAVY)
                    })
                }
            }
            // A abajo — PATADA (verde; fuerza según joystick: neutro/adelante/atrás)
            SfTutorialButtonGlow(active = highlight == "A") {
                ActionButton(text = "A", color = Color(0xFF2ECC71),tamano = 48.dp * scale, onHoldEvent = { pressed ->
                    if (pressed) onKick()
                })
            }
        }
        if (bonusPowerCount > 0) {
            // Centro del diamante: recorre P1..PN. El siguiente toque avanza al poder
            // siguiente; Yoalli tiene 9 y La Tzitzimime 5.
            ActionButton(text = "P", color = Color(0xFF8E44AD),tamano = 48.dp * scale, onHoldEvent = { pressed ->
                if (pressed) onBonusPower()
            })
        }
    }
}

/**
 * 🆕 (2026-07-22) RESALTADO del botón que pide el paso ACTUAL del tutorial: pulsa de tamaño
 * y lleva un aro amarillo. Con active=false es transparente (no cambia el layout del botón).
 */
@Composable
private fun SfTutorialButtonGlow(active: Boolean, content: @Composable () -> Unit) {
    if (!active) {
        content()
        return
    }
    val pulse by rememberInfiniteTransition(label = "sfTutorialPulse").animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(340), RepeatMode.Reverse),
        label = "sfTutorialPulseF",
    )
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = pulse; scaleY = pulse }
            .border(3.dp, Color(0xFFFFF176), CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * 🆕 (2026-07-22) Botón físico que corresponde a la etiqueta de un paso del tutorial
 * (mismo truco de substring que chipColor en SfTutorialOverlay). null = va con el joystick.
 */
private fun sfButtonForLabel(label: String): String? = when {
    label.contains("FATALITY") || label.contains("SÚPER") -> "R2"
    label.contains("PARRY") -> "L1"
    label.contains("AGARRE") -> "R1"
    label.contains("BURLA") -> "L2"
    label.contains("CONTRAATAQUE") -> "L3"
    label.contains("DERRIBO") -> "R3"
    label.contains("PUÑO LIGERO") -> "X"
    label.contains("PUÑO MEDIO") -> "Y"
    label.contains("PUÑO FUERTE") -> "B"
    label.contains("PUÑO") -> "X" // ↓ + puño / puño en el aire / especial (remate con puño)
    label.contains("PATADA") -> "A"
    else -> null
}

/**
 * 🆕 (2026-07-22) Gesto de JOYSTICK del paso del tutorial (para EXPLICAR el combo, no solo el
 * botón). null = el paso no lleva joystick. Se deduce de la etiqueta (que ya trae las flechas).
 */
private fun sfJoystickHintForLabel(label: String): String? {
    // Gestos completos primero.
    when {
        label.contains("↓ ↘ →") -> return "↓ ↘ →"                            // especial (hadouken)
        label.contains("DOBLE TOQUE →") -> return "→ →"                        // dash
        label.contains("DOBLE TOQUE ←") -> return "← ←"                        // backdash
        label.contains("SOSTÉN →") || label.contains("CORRE") -> return "→ →"  // correr / fatality
        label.contains("SALTA") || label.contains("SALTAR") -> return "↑"
    }
    val down = label.contains("↓")
    // Dirección horizontal: la EXPLÍCITA de la etiqueta manda. Si no hay flecha, la fuerza de la
    // PATADA la da el joystick (fuerte = ATRÁS ←, media = ADELANTE →), porque el botón es uno solo
    // → así la BARRIDA (↓ + patada fuerte) se muestra como ↓ ← y no como un simple ↓.
    val horiz = when {
        label.contains("→") -> "→"
        label.contains("←") || label.contains("ATRÁS") -> "←"
        label.contains("PATADA FUERTE") -> "←"
        label.contains("PATADA MEDIA") -> "→"
        else -> null
    }
    return when {
        down && horiz != null -> "↓ $horiz"
        down -> "↓"
        label.contains("↑") -> "↑"
        else -> horiz
    }
}

/**
 * 🆕 (2026-07-22) Indicador de JOYSTICK del tutorial: la dirección/gesto a marcar, en una burbuja
 * que pulsa, encima del joystick, para que se sepa QUÉ mover (p.ej. la Barrida = ↓ + patada).
 */
@Composable
private fun SfJoystickHint(text: String, modifier: Modifier = Modifier) {
    val pulse by rememberInfiniteTransition(label = "sfJoyHint").animateFloat(
        initialValue = 0.86f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "sfJoyHintF",
    )
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = pulse; scaleY = pulse }
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE6152A4A))
            .border(2.dp, Color(0xFF5B6ACD), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "🕹 ", fontSize = 14.sp)
        Text(
            text = text,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
        )
    }
}

// ------------------------------------------------------------------
// 🆕 (2026-07-22) MOVESET 3rd Strike como GATILLOS neón (rediseño "Alt 1 · Neón Arcade" del
// dueño): IZQUIERDA L1 Parry · L2 Burla; DERECHA R1 Agarre · R2 Súper. El diamante Y/X/B/A no
// cambia. La SÚPER solo se ve encendida con el medidor lleno.
//
// 🎨 RESERVA DE PALETA (NO borrar — para expansión futura, "Alt 3 · Gema/Elementos"):
//   Esmeralda #2D6A4F (borde #1B4332) · Rubí #9B2226 (borde #641220)
//   Zafiro    #003566 (borde #001D3D) · Amatista #5A189A (borde #3C096C)
// ------------------------------------------------------------------

@Composable
private fun FighterShoulderButtons(
    modifier: Modifier = Modifier,
    controlsScale: Float = 1f,
    isLeft: Boolean,
    superReady: Boolean,
    onParry: () -> Unit,
    onGrab: () -> Unit,
    onTaunt: () -> Unit,
    onSuper: () -> Unit,
    // 🆕 (2026-08-29) CONTRAATAQUE (L3) + DERRIBO CON PODER (R3): usan la paleta que ya estaba
    // RESERVADA para esto (ver comentario "Alt 3 · Gema/Elementos" arriba). Cada uno se muestra
    // solo si el peleador YA tiene esa hoja en concreto (showCounter/showPowerThrow), no todo el
    // moveset 3rd Strike en bloque — así no aparece un botón muerto mientras falte SU arte.
    showCounter: Boolean = false,
    onCounter: () -> Unit = {},
    showPowerThrow: Boolean = false,
    onPowerThrow: () -> Unit = {},
    // 🆕 (2026-07-22) TUTORIAL: letra del botón que TOCA presionar (brilla/pulsa) o null.
    highlight: String? = null,
) {
    val scale = controlsScale.coerceIn(0.6f, 1.4f)
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        if (isLeft) {
            // L1 · Parry (cian neón): desvía el golpe si se aprieta a tiempo
            SfNeonButton("L1", Color(0xFF00F2FE), Color(0xFF00ADB5), highlight == "L1", onParry, controlsScale = scale,)
            Spacer(modifier = Modifier.size(6.dp * scale))
            // L2 · Burla (rosa neón, sin efecto en combate)
            SfNeonButton("L2", Color(0xFFFF007F), Color(0xFFC5005E), highlight == "L2", onTaunt, controlsScale = scale,)
            if (showCounter) {
                Spacer(modifier = Modifier.size(6.dp * scale))
                // 🆕 L3 · Contraataque (esmeralda, de la reserva de paleta): ventana más corta
                // que el parry; si conecta, agarre gratis con daño de bonus.
                SfNeonButton("L3", Color(0xFF2D6A4F), Color(0xFF1B4332), highlight == "L3", onCounter, controlsScale = scale,)
            }
        } else {
            // R1 · Agarre (violeta neón): lanza al rival pegado, atraviesa la guardia
            SfNeonButton("R1", Color(0xFF7928CA), Color(0xFF56149F), highlight == "R1", onGrab, controlsScale = scale,)
            Spacer(modifier = Modifier.size(6.dp * scale))
            // R2 · Súper (naranja neón; apagado si el medidor no está lleno)
            SfNeonButton(
                label = "R2",
                fill = if (superReady) Color(0xFFFF7B00) else Color(0xFF555555),
                border = if (superReady) Color(0xFFC85A00) else Color(0xFF3A3A3A),
                highlighted = highlight == "R2",
                onPress = onSuper,
                controlsScale = scale,
            )
            if (showPowerThrow) {
                Spacer(modifier = Modifier.size(6.dp * scale))
                // 🆕 R3 · Derribo con poder (rubí, de la reserva de paleta): cuesta medidor,
                // pega más fuerte y empuja más que el agarre normal.
                SfNeonButton("R3", Color(0xFF9B2226), Color(0xFF641220), highlight == "R3", onPowerThrow, controlsScale = scale,)
            }
        }
    }
}

/** Botón SF con relleno neón + aro de borde, reutilizando ActionButton (hold + feedback). */
@Composable
private fun SfNeonButton(
    label: String,
    fill: Color,
    border: Color,
    highlighted: Boolean,
    onPress: () -> Unit,
    controlsScale: Float = 1f,
) {
    SfTutorialButtonGlow(active = highlighted) {
        Box(
            modifier = Modifier.border(2.dp, border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ActionButton(text = label, color = fill, tamano = 48.dp * controlsScale, onHoldEvent = { pressed -> if (pressed) onPress() })
        }
    }
}


private data class QuickTeamMatch(val team: SfTeamBattle, val difficulty: SfCpuDifficulty)

/**
 * Copia del estado SIN los campos que cambian cada tick. Dos estados con la misma clave se ven
 * IGUAL fuera del Canvas, así que la UI no necesita recomponerse. Si agregas a la UI (fuera del
 * Canvas) un campo de esta lista, léelo de `liveState` con derivedStateOf, no de `state`.
 */
internal fun StreetFighterState.sfUiKey(): StreetFighterState = copy(
    player = SfFighter(id = player.id, playerIndex = 0, x = 0f, direction = SfDirection.RIGHT),
    cpu = SfFighter(id = cpu.id, playerIndex = 1, x = 0f, direction = SfDirection.LEFT),
    fireballs = emptyList(),
    splashes = emptyList(),
    cameraX = 0f,
    cameraY = 0f,
    displayTime = 0,
    timeFlashing = false,
    playerScore = 0,
    cpuScore = 0,
    koFlash = false,
    displayHp0 = 0f,
    displayHp1 = 0f,
    comboCount = 0,
    comboPlayerId = -1,
    roundIntroCountdown = 0,
    gameTimeMs = 0L,
    specialSubtitleHud = null,
    specialSubtitleUntilMs = 0L,
    specialSubtitleStartMs = 0L,
    finisherVisual = null,
)

/** La otra forma de un peleador con metamorfosis (se precarga junto con él). */
internal fun sfMetamorphosisPartner(id: SfFighterId): SfFighterId? = when (id) {
    SfFighterId.LA_PRESIDENTA -> SfFighterId.YOALLI_EHECATL
    SfFighterId.YOALLI_EHECATL -> SfFighterId.LA_PRESIDENTA
    SfFighterId.TITAN_BIENESTAR -> SfFighterId.ALEBRIJE_ESPIRITUAL
    SfFighterId.ALEBRIJE_ESPIRITUAL -> SfFighterId.TITAN_BIENESTAR
    SfFighterId.ESPIA_ASIATICA -> SfFighterId.CEO
    SfFighterId.CEO -> SfFighterId.ESPIA_ASIATICA
    SfFighterId.MILITAR_FUTURISTA -> SfFighterId.INFECCION_BIOMEDICA
    SfFighterId.INFECCION_BIOMEDICA -> SfFighterId.MILITAR_FUTURISTA
    SfFighterId.CUAUHTLI -> SfFighterId.GUERRERO_MICTLAN
    SfFighterId.GUERRERO_MICTLAN -> SfFighterId.CUAUHTLI
    else -> null
}
