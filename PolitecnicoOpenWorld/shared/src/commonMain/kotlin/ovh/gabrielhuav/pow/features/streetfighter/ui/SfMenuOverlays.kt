package ovh.gabrielhuav.pow.features.streetfighter.ui


import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import ovh.gabrielhuav.pow.domain.platform.avisosDeDesarrolloVisibles
import ovh.gabrielhuav.pow.domain.platform.sfMultijugadorDisponible
import ovh.gabrielhuav.pow.domain.platform.todosLosPeleadoresDesbloqueados
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfArcadeLadder
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfCpuDifficulty
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.SfArcadeOutcome
import ovh.gabrielhuav.pow.features.streetfighter.records.RecordsLoadResult
import ovh.gabrielhuav.pow.platform.imagen.PowImagen
import ovh.gabrielhuav.pow.shared.recursos.*
import ovh.gabrielhuav.pow.ui.components.PowButton

// ────────────────────────────────────────────────────────────────────────────
// 🎛️ OVERLAYS de MENÚ: modo de juego, selección de peleador, dificultad y resultado
//
// Todo lo que el jugador ve ANTES y DESPUÉS de pelear: el menú de modos, la parrilla de selección
// de peleador, los dos selectores de dificultad (VS y arcade), el resultado de la pelea arcade y
// el informe del gauntlet.
// ⚠️ El peleador por defecto se DECODIFICA al abrir el modo: debe ser SIEMPRE un peleador POW,
// nunca Ryu/Ken (que solo existen en el build debug). Ver 09 §12, assets por variante.
//
// Extraído de StreetFighterScreen.kt (4029 líneas) en el refactor de tamaño de la Fase 5.
// Son composables/helpers TOP-LEVEL del mismo paquete: `internal` en vez de `private` para
// que la Screen los siga viendo. Sin cambios de comportamiento.
// ────────────────────────────────────────────────────────────────────────────

@Composable
fun GauntletReportOverlay(
    progress: String,
    report: List<String>,
    path: String?,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xF0101018)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(Res.string.sf_gauntlet_report_title),
                color = Color(0xFFD4AF37),
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$progress · ${report.size}",
                color = Color.White,
                fontSize = 12.sp,
            )
            if (path != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = path,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (report.isEmpty()) {
                Text(
                    text = stringResource(Res.string.sf_gauntlet_no_issues),
                    color = Color(0xFF8BC34A),
                    fontSize = 13.sp,
                )
            } else {
                report.forEach { line ->
                    Text(
                        text = "• $line",
                        color = Color(0xFFFF8A80),
                        fontSize = 11.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp, horizontal = 12.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            PowButton(
                text = stringResource(Res.string.sf_close),
                onClick = onClose,
                color = Color(0xFF1C4A6B),
                modifier = Modifier.fillMaxWidth(0.5f),
            )
        }
    }
}

@Composable
fun SfModeMenuOverlay(
    // 🆕 (2026-07-18) Autojuego/Showcase son EXCLUSIVOS del Modo Desarrollador (QA interno).
    devMode: Boolean,
    audioShowcaseRunning: Boolean,
    audioShowcaseIndex: Int,
    audioShowcaseTotal: Int,
    audioShowcaseFighter: SfFighterId?,
    audioShowcasePhrase: String,
    onArcade: () -> Unit,
    onPractice: () -> Unit,
    onTeamBattle: () -> Unit,
    onAiVsAi: () -> Unit,
    onCombos: () -> Unit, // 🆕 (2026-07-21) hoja de combos + tutorial interactivo
    onExtraordinario: () -> Unit, // 🆕 EXAMEN EXTRAORDINARIO: práctica de Extraordinarios
    onBonus: () -> Unit, // 🆕 BONUS STAGES: práctica de las rondas de bonificación
    onMultiplayer: () -> Unit,
    onGauntletAll: () -> Unit,
    onGauntletArcade: () -> Unit,
    onGauntletShowcase: () -> Unit,
    onAudioShowcaseStop: () -> Unit,
    onRecords: (() -> Unit)? = null, // 🆕 (issue #150) récords por peleador
    onBack: () -> Unit,
) {
    val powMenuBg = remember { Brush.verticalGradient(listOf(Color(0xFF3B0D1B), Color(0xFF0D0D11))) }
    Box(
        modifier = Modifier.fillMaxSize().background(powMenuBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 🆕 (2026-09-05) Con el nombre nuevo ("TITULACIÓN POR COMBATE", 22 caracteres) este
            // título ya no cabe en una línea a 24.sp con 3.sp de espaciado: se iba de borde a
            // borde. Padding lateral + centrado para que parta limpio en dos líneas en vez de
            // pegarse a los bordes. Aquí SÍ puede ocupar dos líneas: la columna hace scroll y no
            // tiene alto fijo (a diferencia del botón del menú principal).
            Text(
                text = stringResource(Res.string.menu_street_fighter),
                color = Color(0xFFD4AF37),
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(modifier = Modifier.height(20.dp))
            // ARCADE — modalidad PRINCIPAL (grande y destacada, ahora ANIMADO como en el menú principal)
            FeaturedArcadeButton(
                text = stringResource(Res.string.sf_mode_arcade),
                // 🍏 En iOS los peleadores ya están todos: el Arcade desbloquea escenarios.
                tag = stringResource(
                    if (todosLosPeleadoresDesbloqueados()) Res.string.sf_mode_arcade_desc_ios
                    else Res.string.sf_mode_arcade_desc,
                ),
                onClick = onArcade,
                enabled = true
            )
            Spacer(modifier = Modifier.height(18.dp))
            PowButton(
                text = stringResource(Res.string.sf_team_title), onClick = onTeamBattle,
                color = Color(0xFF8B1538), modifier = Modifier.fillMaxWidth(0.78f),
            )
            Text(stringResource(Res.string.sf_team_description), color = Color(0xFFD4AF37), fontSize = 12.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            Spacer(modifier = Modifier.height(8.dp))
            // Otras modalidades (ahora respetando el color guinda del menú principal)
            PowButton(
                text = stringResource(Res.string.sf_mode_practice),
                onClick = onPractice,
                color = Color(0xFF8B1538),
                modifier = Modifier.fillMaxWidth(0.68f),
            )
            Spacer(modifier = Modifier.height(8.dp))
            // 🆕 IA VS IA (CPU vs CPU a PESADILLA; para grabar en video)
            PowButton(
                text = stringResource(Res.string.sf_mode_ai_vs_ai),
                onClick = onAiVsAi,
                color = Color(0xFF8B1538),
                modifier = Modifier.fillMaxWidth(0.68f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(Res.string.sf_mode_ai_vs_ai_desc),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
            // 🆕 (2026-07-21) HOJA DE COMBOS + TUTORIAL interactivo. Visible SIEMPRE (no es
            // una herramienta de QA: es como se aprende a jugar el modo).
            Spacer(modifier = Modifier.height(10.dp))
            PowButton(
                text = stringResource(Res.string.sf_mode_combos),
                onClick = onCombos,
                color = Color(0xFF1C6B4A),
                modifier = Modifier.fillMaxWidth(0.68f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(Res.string.sf_mode_combos_desc),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
            // 🆕 (issue #150) RÉCORDS por peleador. Solo aparece si la pantalla pasa onRecords.
            onRecords?.let { openRecords ->
                Spacer(modifier = Modifier.height(10.dp))
                PowButton(
                    text = stringResource(Res.string.sf_mode_records),
                    onClick = openRecords,
                    color = Color(0xFF1C4A6B),
                    modifier = Modifier.fillMaxWidth(0.68f),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.sf_mode_records_desc),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
            // 🆕 EXAMEN EXTRAORDINARIO: practicar los Extraordinarios (remates de fin de combate)
            // sin tener que ganar dos rondas. Visible SIEMPRE, como Combos.
            Spacer(modifier = Modifier.height(10.dp))
            PowButton(
                text = stringResource(Res.string.sf_mode_extraordinario),
                onClick = onExtraordinario,
                color = Color(0xFF6B4E16),
                modifier = Modifier.fillMaxWidth(0.68f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(Res.string.sf_mode_extraordinario_desc),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
            // 🆕 BONUS STAGES: practicar cada ronda de bonificación sin pasar por el arcade.
            Spacer(modifier = Modifier.height(10.dp))
            PowButton(
                text = stringResource(Res.string.sf_mode_bonus),
                onClick = onBonus,
                color = Color(0xFF2E5D6B),
                modifier = Modifier.fillMaxWidth(0.68f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(Res.string.sf_mode_bonus_desc),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
            // 🆕 AUTOJUEGO / SHOWCASE: QA interno, SOLO con Modo Desarrollador (Ajustes).
            if (devMode) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.sf_dev_tools_header),
                    color = Color(0xFFFFD54A),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                PowButton(
                    text = stringResource(Res.string.sf_gauntlet_all),
                    onClick = onGauntletAll,
                    color = Color(0xFF8B1538),
                    modifier = Modifier.fillMaxWidth(0.68f),
                )
                Spacer(modifier = Modifier.height(6.dp))
                PowButton(
                    text = stringResource(Res.string.sf_gauntlet_arcade),
                    onClick = onGauntletArcade,
                    color = Color(0xFF8B1538),
                    modifier = Modifier.fillMaxWidth(0.68f),
                )
                Spacer(modifier = Modifier.height(6.dp))
                PowButton(
                    text = stringResource(Res.string.sf_gauntlet_showcase),
                    onClick = onGauntletShowcase,
                    color = Color(0xFF8B1538),
                    modifier = Modifier.fillMaxWidth(0.68f),
                )
                if (audioShowcaseRunning) {
                    Spacer(modifier = Modifier.height(6.dp))
                    PowButton(
                        text = stringResource(Res.string.sf_audio_showcase_stop),
                        onClick = onAudioShowcaseStop,
                        color = Color(0xFF8B1538),
                        modifier = Modifier.fillMaxWidth(0.68f),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            Res.string.sf_audio_showcase_progress,
                            audioShowcaseIndex,
                            audioShowcaseTotal,
                            audioShowcaseFighter?.shortName ?: "",
                        ),
                        color = Color(0xFFFFD54A),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = audioShowcasePhrase,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(0.82f),
                    )
                }
            }
            if (sfMultijugadorDisponible()) {
                Spacer(modifier = Modifier.height(8.dp))
                PowButton(
                    text = stringResource(Res.string.sf_mode_multiplayer),
                    onClick = onMultiplayer,
                    color = Color(0xFF8B1538),
                    modifier = Modifier.fillMaxWidth(0.68f),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onBack) {
                Text(stringResource(Res.string.sf_back), color = Color(0xFFD4AF37))
            }
        }
    }
}

/**
 * Botón principal animado estilo POW para el modo Arcade.
 * Presenta pulso de escala, barrido de brillo dorado, borde y sombra doradas latentes.
 */
@Composable
internal fun FeaturedArcadeButton(text: String, tag: String, onClick: () -> Unit, enabled: Boolean) {
    val shape = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp)
    val gold = Color(0xFFFFD54A)
    val tr = rememberInfiniteTransition(label = "sfArcadeFeatured")
    val scale by tr.animateFloat(
        1f, 1.05f,
        infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "scale",
    )
    val glow by tr.animateFloat(
        0.45f, 1f,
        infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow",
    )
    val shimmer by tr.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "shimmer",
    )
    Box(
        modifier = Modifier
            .fillMaxWidth(0.85f)
            .height(76.dp)
            .graphicsLayer { scaleX = if (enabled) scale else 1f; scaleY = if (enabled) scale else 1f }
            .shadow(elevation = 18.dp, shape = shape, ambientColor = gold, spotColor = gold)
            .clip(shape)
            .background(
                Brush.linearGradient(listOf(Color(0xFF8A0F32), Color(0xFFC4143C), Color(0xFF8A0F32))),
            )
            .border(BorderStroke(3.dp, gold.copy(alpha = if (enabled) glow else 0.5f)), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // Barrido de brillo dorado (detrás del texto)
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val w = size.width
                    val hl = w * 0.30f
                    val x = -hl + (w + hl) * shimmer
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            0.5f to gold.copy(alpha = 0.40f),
                            1f to Color.Transparent,
                            startX = x,
                            endX = x + hl,
                        ),
                    )
                },
        )
        // 🆕 (2026-09-05) Rótulo y descripción se AUTOAJUSTAN. Este botón tiene alto FIJO (76.dp) y
        // la descripción es larga ("Campaña: derrota a todos y desbloquea peleadores"): en una
        // pantalla chica, o con la fuente del sistema en grande, se partía en más líneas de las que
        // caben y el contenido se salía. Encogiendo la letra entra siempre, sin recortar palabras.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        ) {
            BasicText(
                text = "★ $text ★",
                style = TextStyle(
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
                // ⚠️ (2026-09-05b) "★ ARCADE ★" lleva espacios: sin `softWrap = false` el
                // autoajuste no encoge y el rótulo se recorta en silencio. Ver el porqué
                // completo en `MainMenuScreen.FeaturedStreetFighterButton`.
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 18.sp, stepSize = 0.5.sp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
            BasicText(
                text = tag,
                style = TextStyle(
                    color = gold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 2,
                autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 9.sp, stepSize = 0.5.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ------------------------------------------------------------------
// Selector de personaje (pre-pelea): tarjetas con preview del sprite
// (BitmapRegionDecoder: decodifica SOLO el recorte idle-1 de cada sheet,
// no los 7 sheets completos — cuidado con la RAM en gama baja, ver 09 §6)
// y aviso ALPHA para los peleadores POW con poses aproximadas.
// ------------------------------------------------------------------

/**
 * 🆕 (2026-07-18) Cabecera de flechas sobre un card del selector:
 *  - AZUL "P1 ▼": el peleador YA elegido (jugador 1), visible al elegir al rival.
 *  - ROJA "P2 ▼": el card que estás resaltando al elegir al jugador 2.
 * Alto FIJO (reserva el espacio aunque no haya flecha) para que los cards no salten.
 */
@Composable
fun CharacterSelectOverlay(
    fighters: List<SfFighterId>, // DESBLOQUEADOS (RYU/KEN solo con Modo Desarrollador)
    onSelect: (SfFighterId) -> Unit,
    subtitle: String? = null,
    lockedFighters: List<SfFighterId> = emptyList(), // 🆕 se pintan con candado 🔒 (no seleccionables)
    onOnline: (() -> Unit)? = null,
    onArcade: (() -> Unit)? = null,                  // 🆕 abre el flujo de ARCADE
    onBack: (() -> Unit)? = null,                    // 🆕 volver (p. ej. salir del setup de arcade)
    backText: String? = null,                        // 🆕 etiqueta del botón volver (default "← Volver")
    /** Gama baja: previews siempre estáticos (sin animar ningún card). */
    lowEnd: Boolean = false,
    // 🆕 (2026-07-18) Al elegir al PELEADOR 2/rival: FLECHA AZUL sobre el P1 ya elegido y
    // FLECHA ROJA sobre el que estás resaltando (además de la animación del card).
    allyId: SfFighterId? = null,      // P1 ya elegido → flecha AZUL ("P1")
    showPickArrow: Boolean = false,   // true en el paso de elegir P2 → flecha ROJA en el focused
    isActuallyUnlocked: (SfFighterId) -> Boolean = { true },
) {
    var focusedId by remember(fighters, allyId, showPickArrow) {
        mutableStateOf(fighters.firstOrNull())
    }
    val selected = focusedId
    val roster = remember(fighters, lockedFighters) {
        val available = (fighters + lockedFighters).toSet()
        (SfArcadeLadder.SELECTOR_ROSTER + available).distinct().filter { it in available }
    }
    var arena by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        arena = withContext(Dispatchers.Default) {
            runCatching {
                PowImagen.deAsset("STREETFIGHTER/IMAGES/fondo_piramidesol_noche_1_anim_thumb.webp")
            }.getOrNull()
        }
    }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF102B58), Color(0xFF080C1A))),
        ),
        contentAlignment = Alignment.Center,
    ) {
        arena?.let {
            Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(
                Brush.verticalGradient(listOf(Color(0x70214E99), Color(0xF2080C1A))),
            ))
        }
        val wide = maxWidth >= maxHeight && maxWidth >= 560.dp
        val showcaseHeight = if (wide) (maxHeight * 0.45f).coerceIn(112.dp, 320.dp) else 172.dp
        val columns = if (wide) {
            ((roster.size + 1) / 2).coerceIn(1, 12)
        } else {
            (maxWidth.value.toInt() / 64).coerceIn(1, 8)
        }
        // 🆕 (2026-12-01) Confirmar y Volver juntos, con marco: junto al retrato si hay espacio, o
        // en una fila justo debajo de él.
        val confirmText = stringResource(Res.string.sf_confirm)
        val backLabel = backText ?: stringResource(Res.string.sf_back)
        val selectActions: @Composable (Modifier) -> Unit = { itemModifier ->
            selected?.let { id ->
                SfSelectButton(
                    confirmText, "✔", { onSelect(id) }, itemModifier,
                    accent = Color(0xFFFFD0D8), textColor = Color.White, fontSize = 18,
                    fill = Brush.verticalGradient(listOf(Color(0xFFD81E45), Color(0xFF8E0C28))),
                )
            }
            onBack?.let { SfBackButton(backLabel, it, itemModifier) }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            // En horizontal la muesca puede tapar la primera tarjeta; el fondo sigue a sangre.
            modifier = Modifier.fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // 🆕 (2026-12-01) Sin el título grande de arriba: solo "Elige a tu peleador", para que
            // Confirmar y Volver queden más arriba.
            Text(
                text = stringResource(Res.string.sf_choose_fighter),
                color = Color(0xFFFFDA75),
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            subtitle?.let {
                Text(it, color = Color(0xFFB4DBFF), fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(showcaseHeight),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                allyId?.let {
                    FighterSelectShowcase(it, "J1", FighterSelectPlayer, lowEnd, !isActuallyUnlocked(it), Modifier.weight(1f))
                }
                selected?.let {
                    FighterSelectShowcase(
                        it, if (showPickArrow) "J2" else "J1",
                        if (showPickArrow) FighterSelectRival else FighterSelectPlayer,
                        lowEnd, !isActuallyUnlocked(it), Modifier.weight(1f), faceLeft = showPickArrow,
                    )
                }
                if (wide && allyId == null && !showPickArrow) {
                    // Lado libre junto al retrato: ahí van Confirmar y Volver.
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        selectActions(Modifier.fillMaxWidth(0.8f))
                    }
                }
            }
            if (!(wide && allyId == null && !showPickArrow)) {
                Row(
                    Modifier.fillMaxWidth(0.8f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    selectActions(Modifier.weight(1f))
                }
            }
            val atlas = rememberIllustratedRoster()
            roster.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { id ->
                        val locked = id !in fighters
                        FighterSelectTile(
                            id = id,
                            atlas = atlas,
                            locked = locked,
                            obscure = locked || !isActuallyUnlocked(id),
                            focused = id == selected,
                            ally = id == allyId,
                            rival = showPickArrow,
                            lowEnd = lowEnd,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (id == selected) onSelect(id) else focusedId = id
                            },
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                onArcade?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    PowButton(text = stringResource(Res.string.sf_arcade_button), onClick = it)
                }
                onOnline?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    PowButton(text = stringResource(Res.string.sf_mp_button), onClick = it)
                }
            }
        }
    }
}

// ------------------------------------------------------------------
// 🆕 Overlay de fin del MODO ARCADE: ganar (CONTINUAR) / perder (REINTENTAR) / campeón.
// ------------------------------------------------------------------

@Composable
fun ArcadeResultOverlay(
    outcome: SfArcadeOutcome,
    step: Int,
    total: Int,
    grade: String,
    onContinue: () -> Unit,
    onRetry: () -> Unit,
    onExit: () -> Unit,
) {
    val powMenuBg = remember { Brush.verticalGradient(listOf(Color(0xFF3B0D1B), Color(0xFF0D0D11))) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(powMenuBg)
            .clickable(enabled = true, onClick = {}), // bloquea toques al joystick de atrás
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 🆕 (2026-07-25) NOTA del combate estilo SF III (solo cuando el jugador ganó el escalón)
            if (grade.isNotEmpty()) {
                SfGradeBadge(grade)
                Spacer(modifier = Modifier.height(12.dp))
            }
            when (outcome) {
                SfArcadeOutcome.COMPLETED -> {
                    Text(
                        text = stringResource(Res.string.sf_arcade_champion),
                        color = Color(0xFFD4AF37), fontSize = 26.sp, fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.sf_arcade_champion_sub),
                        color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    PowButton(text = stringResource(Res.string.sf_arcade_finish), onClick = onExit)
                }
                SfArcadeOutcome.LOST -> {
                    Text(
                        text = stringResource(Res.string.sf_arcade_lost),
                        color = Color(0xFFEF5350), fontSize = 24.sp, fontWeight = FontWeight.Black,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(Res.string.sf_arcade_lost_sub),
                        color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(modifier = Modifier.width(420.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PowButton(text = stringResource(Res.string.sf_arcade_retry), onClick = onRetry, modifier = Modifier.weight(1f))
                        PowButton(text = stringResource(Res.string.sf_arcade_quit), onClick = onExit, modifier = Modifier.weight(1f))
                    }
                }
                else -> { // WON
                    Text(
                        text = stringResource(Res.string.sf_arcade_won),
                        color = Color(0xFF81C784), fontSize = 24.sp, fontWeight = FontWeight.Black,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(Res.string.sf_arcade_progress, step, total),
                        color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(modifier = Modifier.width(420.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PowButton(text = stringResource(Res.string.sf_arcade_continue), onClick = onContinue, modifier = Modifier.weight(1f))
                        PowButton(text = stringResource(Res.string.sf_arcade_quit), onClick = onExit, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------
// 🆕 Selector de DIFICULTAD de la CPU (paso 3 del flujo offline, 2026-07-16):
// BÁSICA (aprender) / NORMAL (la clásica) / AVANZADA (casi imposible).
// Solo offline: online el rival es humano y este paso no existe.
// ------------------------------------------------------------------

@Composable
fun DifficultySelectOverlay(
    onSelect: (SfCpuDifficulty) -> Unit,
    onBack: () -> Unit,
) {
    val powMenuBg = remember { Brush.verticalGradient(listOf(Color(0xFF3B0D1B), Color(0xFF0D0D11))) }
    Box(
        modifier = Modifier.fillMaxSize().background(powMenuBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(Res.string.sf_choose_difficulty),
                color = Color(0xFFD4AF37),
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
            )
            Spacer(modifier = Modifier.height(14.dp))
            DifficultyOption(
                title = stringResource(Res.string.sf_diff_basic),
                desc = stringResource(Res.string.sf_diff_basic_desc),
                onClick = { onSelect(SfCpuDifficulty.BASICA) },
            )
            DifficultyOption(
                title = stringResource(Res.string.sf_diff_normal),
                desc = stringResource(Res.string.sf_diff_normal_desc),
                onClick = { onSelect(SfCpuDifficulty.NORMAL) },
            )
            DifficultyOption(
                title = stringResource(Res.string.sf_diff_advanced),
                desc = stringResource(Res.string.sf_diff_advanced_desc),
                onClick = { onSelect(SfCpuDifficulty.AVANZADA) },
            )
            DifficultyOption(
                title = stringResource(Res.string.sf_diff_nightmare),
                desc = stringResource(Res.string.sf_diff_nightmare_desc),
                onClick = { onSelect(SfCpuDifficulty.PESADILLA) },
            )
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(onClick = onBack) {
                Text(
                    text = stringResource(Res.string.sf_change_fighter),
                    color = Color(0xFFD4AF37),
                    fontSize = 13.sp,
                )
            }
        }
    }
}

/**
 * Dificultad del ARCADE: solo 3 niveles.
 * Fácil → mapas de día · Medio → noche · Difícil → noche apocalíptica (noche_2).
 */
@Composable
fun ArcadeDifficultyOverlay(
    onSelect: (SfCpuDifficulty) -> Unit,
    onBack: () -> Unit,
) {
    val powMenuBg = remember { Brush.verticalGradient(listOf(Color(0xFF3B0D1B), Color(0xFF0D0D11))) }
    Box(
        modifier = Modifier.fillMaxSize().background(powMenuBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(Res.string.sf_choose_difficulty),
                color = Color(0xFFD4AF37),
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (todosLosPeleadoresDesbloqueados()) Res.string.sf_arcade_diff_maps_hint_ios
                    else Res.string.sf_arcade_diff_maps_hint,
                ),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            DifficultyOption(
                title = stringResource(Res.string.sf_arcade_diff_easy),
                desc = stringResource(Res.string.sf_arcade_diff_easy_desc),
                onClick = { onSelect(SfCpuDifficulty.BASICA) },
            )
            DifficultyOption(
                title = stringResource(Res.string.sf_arcade_diff_medium),
                desc = stringResource(
                    if (todosLosPeleadoresDesbloqueados()) Res.string.sf_arcade_diff_medium_desc_ios
                    else Res.string.sf_arcade_diff_medium_desc,
                ),
                onClick = { onSelect(SfCpuDifficulty.NORMAL) },
            )
            DifficultyOption(
                title = stringResource(Res.string.sf_arcade_diff_hard),
                // 🍏 En iOS sin "recompensas próximamente" (Guideline 2.1; ver PowModos.kt).
                desc = stringResource(
                    if (avisosDeDesarrolloVisibles()) Res.string.sf_arcade_diff_hard_desc
                    else Res.string.sf_arcade_diff_hard_desc_ios,
                ),
                onClick = { onSelect(SfCpuDifficulty.AVANZADA) },
            )
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(onClick = onBack) {
                Text(
                    text = stringResource(Res.string.sf_change_fighter),
                    color = Color(0xFFD4AF37),
                    fontSize = 13.sp,
                )
            }
        }
    }
}

/** Botón de dificultad + su descripción corta debajo (mismo tema vino/dorado). */
@Composable
internal fun DifficultyOption(title: String, desc: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PowButton(text = title, onClick = onClick)
        Text(
            text = desc,
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )
    }
}

// ------------------------------------------------------------------
// Overlays del MULTIJUGADOR: menú crear/unir/pública + pantallas de espera.
// (PowButton, el botón estilo POW, vive COMPARTIDO en ui/components/PowButton.kt —
// 🆕 2026-07-26: se movió ahí desde map_exterior, que no era su sitio.)
// ------------------------------------------------------------------

/** Permisos runtime del ANFITRIÓN BT (Android 12+): aceptar conexiones + ser visible. */



// ------------------------------------------------------------------
// 🆕 (issue #150) Pantalla de RÉCORDS por peleador.
// Tres estados: vacío (sin peleas), dañado (dato inválido → reiniciar) y con datos.
// La pantalla solo MUESTRA; guardar y leer los récords lo hace el ViewModel.
// ------------------------------------------------------------------

@Composable
fun FighterRecordsOverlay(
    result: RecordsLoadResult,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val powMenuBg = remember { Brush.verticalGradient(listOf(Color(0xFF3B0D1B), Color(0xFF0D0D11))) }
    Box(
        modifier = Modifier.fillMaxSize().background(powMenuBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(Res.string.sf_records_title),
                color = Color(0xFFD4AF37),
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            when (result) {
                RecordsLoadResult.Empty -> RecordsMessage(stringResource(Res.string.sf_records_empty))
                RecordsLoadResult.Corrupt -> {
                    RecordsMessage(stringResource(Res.string.sf_records_corrupt), Color(0xFFFF8A80))
                    Spacer(modifier = Modifier.height(12.dp))
                    PowButton(
                        text = stringResource(Res.string.sf_records_reset),
                        onClick = onReset,
                        color = Color(0xFF8B1538),
                        modifier = Modifier.fillMaxWidth(0.6f),
                    )
                }
                is RecordsLoadResult.Loaded -> {
                    if (result.records.isEmpty()) {
                        RecordsMessage(stringResource(Res.string.sf_records_empty))
                    } else {
                        RecordsRow(
                            fighter = stringResource(Res.string.sf_records_col_fighter),
                            wins = stringResource(Res.string.sf_records_col_wins),
                            losses = stringResource(Res.string.sf_records_col_losses),
                            rate = stringResource(Res.string.sf_records_col_rate),
                            isHeader = true,
                        )
                        result.records.entries
                            .sortedByDescending { it.value.wins }
                            .forEach { (id, record) ->
                                RecordsRow(
                                    fighter = fighterDisplayName(id),
                                    wins = record.wins.toString(),
                                    losses = record.losses.toString(),
                                    rate = "${record.winRatePercent}%",
                                    isHeader = false,
                                )
                            }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onBack) {
                Text(stringResource(Res.string.sf_back), color = Color(0xFFD4AF37))
            }
        }
    }
}

@Composable
private fun RecordsMessage(text: String, color: Color = Color.White) {
    Text(
        text = text,
        color = color,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun RecordsRow(fighter: String, wins: String, losses: String, rate: String, isHeader: Boolean) {
    val color = if (isHeader) Color(0xFFD4AF37) else Color.White
    val weight = if (isHeader) FontWeight.Bold else FontWeight.Normal
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(fighter, color = color, fontWeight = weight, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(wins, color = color, fontWeight = weight, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
        Text(losses, color = color, fontWeight = weight, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
        Text(rate, color = color, fontWeight = weight, fontSize = 14.sp, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
    }
}

/** Convierte el id guardado (nombre del enum) al nombre corto visible del peleador. */
private fun fighterDisplayName(id: String): String =
    SfFighterId.entries.firstOrNull { it.name == id }?.shortName ?: id
