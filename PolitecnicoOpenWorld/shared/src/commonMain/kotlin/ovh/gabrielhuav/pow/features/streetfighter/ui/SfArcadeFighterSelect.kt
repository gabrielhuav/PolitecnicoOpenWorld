package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfArcadeLadder
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.platform.todosLosPeleadoresDesbloqueados
import ovh.gabrielhuav.pow.platform.imagen.PowImagen
import ovh.gabrielhuav.pow.shared.recursos.*

@Composable
internal fun SfArcadeFighterSelect(
    fighters: List<SfFighterId>,
    onSelect: (SfFighterId) -> Unit,
    onBack: () -> Unit,
    lowEnd: Boolean,
    isActuallyUnlocked: (SfFighterId) -> Boolean,
) {
    val roster = remember { SfArcadeLadder.participantes() }
    val selectable = remember(fighters) { fighters.toSet() }
    var focused by remember(selectable) { mutableStateOf(roster.firstOrNull { it in selectable }) }
    val fighter = focused
    val portrait = fighter?.let { rememberFighterIllustration(it) }
    val atlas = rememberIllustratedRoster()
    val arena = rememberSelectorArena()

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF080F23))) {
        arena?.let { Image(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
        val wide = maxWidth >= 520.dp && maxWidth > maxHeight
        val heroHeight = if (wide) (maxHeight * 0.54f).coerceIn(162.dp, 450.dp) else 170.dp
        val tileHeight = if (wide) (maxHeight * 0.17f).coerceIn(46.dp, 136.dp) else 66.dp

        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().height(heroHeight), verticalAlignment = Alignment.CenterVertically) {
                BoxWithConstraints(
                    Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    val portraitSize = minOf(maxWidth, maxHeight) * 0.92f
                    val portraitModifier = Modifier.size(portraitSize).clip(CutCornerShape(6.dp))
                    if (fighter != null) {
                        val revealed = isActuallyUnlocked(fighter)
                        if (portrait == null) {
                            FighterSelectThumbnail(fighter, atlas, portraitModifier.alpha(if (revealed) 1f else 0.18f))
                        } else Image(
                            bitmap = portrait,
                            contentDescription = null,
                            modifier = portraitModifier,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.Medium,
                            alpha = if (revealed) 1f else 0.18f,
                        )
                    }
                }
                Column(
                    Modifier.weight(1.05f).fillMaxHeight().padding(horizontal = 6.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ArcadeSelectText("TITULACIÓN POR COMBATE", FighterSelectGold, 19)
                    ArcadeSelectText("ARCADE", Color(0xFFFFC739), (heroHeight.value * 0.22f).toInt().coerceIn(26, 50))
                    val pickPrompt = if (todosLosPeleadoresDesbloqueados()) {
                        Res.string.sf_arcade_pick_you_ios
                    } else {
                        Res.string.sf_arcade_pick_you
                    }
                    ArcadeSelectText(stringResource(pickPrompt), Color(0xFFFFF0BD), 16)
                    fighter?.let {
                        val plate = CutCornerShape(8.dp)
                        ArcadeSelectText(
                            it.displayName, Color(0xFFF6FFD9), (heroHeight.value * 0.12f).toInt().coerceIn(16, 29),
                            Modifier.clip(plate).background(Color(0xEA0A1B16))
                                .border(1.dp, FighterSelectPlayer, plate).padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                        val button = CutCornerShape(9.dp)
                        ArcadeSelectText(
                            stringResource(Res.string.sf_confirm), Color(0xFF261300), if (wide) 23 else 15,
                            Modifier.clip(button)
                                .background(Brush.verticalGradient(listOf(Color(0xFFFFF3A0), Color(0xFFFFBF32))))
                                .border(1.dp, Color(0xFFFFE5A0), button)
                                .clickable(role = Role.Button) { onSelect(it) }
                                .heightIn(min = 48.dp).wrapContentHeight().padding(horizontal = 8.dp),
                        )
                    }
                }
            }

            Column(
                Modifier.fillMaxWidth().background(Color(0xE9080C1D))
                    .border(1.dp, FighterSelectGold).padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val columns = if (wide) 12 else 6
                roster.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        row.forEach { id ->
                            val locked = id !in selectable
                            FighterSelectTile(
                                id = id, atlas = atlas, locked = locked,
                                obscure = locked || !isActuallyUnlocked(id),
                                focused = id == focused, ally = false, rival = false,
                                lowEnd = lowEnd, modifier = Modifier.weight(1f),
                                tileHeight = tileHeight,
                                onClick = { focused = id },
                            )
                        }
                    }
                }
            }
            // 🆕 (2026-12-01) Con marco e ícono para que se note que es un botón.
            SfSelectButton(
                stringResource(Res.string.sf_other_modes).removePrefix("↕").trim(), "↕", onBack,
                Modifier.padding(top = 6.dp).fillMaxWidth(0.4f), fontSize = 16,
            )
        }
    }
}

@Composable
private fun ArcadeSelectText(text: String, color: Color, size: Int, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        style = TextStyle(
            color = color, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
        ),
        modifier = modifier.fillMaxWidth(),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = size.sp),
    )
}

@Composable
internal fun rememberSelectorArena(): ImageBitmap? = produceState<ImageBitmap?>(null) {
    value = withContext(Dispatchers.Default) {
        runCatching { PowImagen.deAsset("STREETFIGHTER/IMAGES/SELECTOR/arcade_arena.webp") }.getOrNull()
    }
}.value
