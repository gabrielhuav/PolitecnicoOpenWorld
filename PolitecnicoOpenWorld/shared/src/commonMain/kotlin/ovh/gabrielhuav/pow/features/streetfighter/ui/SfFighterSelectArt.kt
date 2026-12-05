package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.platform.imagen.PowImagen
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfArcadeLadder
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId

private const val SelectArtPath = "STREETFIGHTER/IMAGES/SELECTOR"

internal val FighterSelectGold = Color(0xFFFFD670)
internal val FighterSelectPlayer = Color(0xFF65FF82)
internal val FighterSelectRival = Color(0xFFFF626B)

@Composable
internal fun FighterSelectShowcase(
    id: SfFighterId,
    badge: String,
    accent: Color,
    lowEnd: Boolean,
    obscure: Boolean,
    modifier: Modifier,
    faceLeft: Boolean = false,
) {
    val portrait = rememberFighterIllustration(id)
    // ⚠️ RENDIMIENTO: los peleadores del roster ya tienen retrato propio (252 px). Mientras ese
    // retrato carga (un instante) NO se cae a rememberFighterPreview, porque eso decodifica el
    // atlas COMPLETO del peleador (~65 MB) en segundo plano cada vez que cambia el enfoque.
    val frame = portrait ?: if (id in SfArcadeLadder.SELECTOR_ROSTER) null
        else rememberFighterPreview(id, animate = false, gamaBaja = lowEnd)
    val shape = CutCornerShape(12.dp)
    Box(
        modifier.fillMaxHeight().clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0x332B79E7), Color(0xEE090E21))))
            .border(1.dp, accent.copy(alpha = 0.75f), shape),
    ) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (frame != null) {
                    Image(
                        bitmap = frame,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                            .graphicsLayer { scaleX = if (faceLeft) -1f else 1f },
                        contentScale = ContentScale.Fit,
                        filterQuality = if (portrait != null) FilterQuality.Medium else FilterQuality.None,
                        colorFilter = if (obscure) ColorFilter.tint(Color(0xFF111827)) else null,
                    )
                }
            }
            BasicText(
                text = id.displayName,
                style = TextStyle(
                    color = accent,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 23.sp),
            )
        }
        FighterSelectBadge(badge, accent, Modifier.align(Alignment.TopStart).padding(6.dp))
    }
}

@Composable
internal fun rememberFighterIllustration(id: SfFighterId): ImageBitmap? = key(id) {
    produceState<ImageBitmap?>(null) {
        if (id in SfArcadeLadder.SELECTOR_ROSTER) {
            value = withContext(Dispatchers.Default) {
                runCatching {
                    PowImagen.deAsset("$SelectArtPath/${id.name}.webp")
                }.getOrNull()
            }
        }
    }.value
}

@Composable
internal fun rememberIllustratedRoster(): ImageBitmap? = produceState<ImageBitmap?>(null) {
    value = withContext(Dispatchers.Default) {
        runCatching { PowImagen.deAsset("$SelectArtPath/grid.webp") }.getOrNull()
    }
}.value

@Composable
internal fun FighterSelectTile(
    id: SfFighterId,
    atlas: ImageBitmap?,
    locked: Boolean,
    obscure: Boolean,
    focused: Boolean,
    ally: Boolean,
    rival: Boolean,
    lowEnd: Boolean,
    modifier: Modifier,
    tileHeight: Dp = 58.dp,
    onClick: () -> Unit,
) {
    val edge = when {
        focused && rival -> FighterSelectRival
        focused || ally -> FighterSelectPlayer
        else -> FighterSelectGold
    }
    val shape = CutCornerShape(4.dp)
    val name = if (locked) "???" else id.displayName
    Box(
        modifier.height(tileHeight).clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF244A85), Color(0xFF10182F))))
            .border(if (focused || ally) 2.dp else 1.dp, edge, shape)
            .semantics {
                contentDescription = name
                selected = focused || ally
            }
            .clickable(enabled = !locked, role = Role.Button, onClick = onClick)
            .padding(2.dp),
    ) {
        if (atlas != null && id in SfArcadeLadder.SELECTOR_ROSTER) {
            FighterSelectThumbnail(
                id, atlas, Modifier.fillMaxSize(),
                colorFilter = if (obscure) ColorFilter.tint(Color(0xFF0B1224)) else null,
            )
        } else if (!obscure && id !in SfArcadeLadder.SELECTOR_ROSTER) {
            // ⚠️ RENDIMIENTO: mientras grid.webp carga, `atlas` llega null en la primera pintada.
            // Antes eso lanzaba rememberFighterPreview en LAS 24 casillas a la vez = 24 atlas de
            // ~65 MB decodificándose en segundo plano al abrir el selector (el tirón al entrar).
            // Los del roster esperan a la cuadrícula (pesa 216 KB y llega casi de inmediato).
            val frame = rememberFighterPreview(id, animate = false, gamaBaja = lowEnd)
            if (frame != null) {
                Image(frame, null, Modifier.fillMaxSize(), filterQuality = FilterQuality.None)
            }
        }
        if (obscure) {
            Text("?", Modifier.align(Alignment.Center), color = FighterSelectGold, fontSize = 20.sp)
        }
        if (ally || (focused && !rival)) {
            FighterSelectBadge("J1", FighterSelectPlayer, Modifier.align(Alignment.BottomStart))
        }
        if (focused && rival) {
            FighterSelectBadge("J2", FighterSelectRival, Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun FighterSelectBadge(text: String, accent: Color, modifier: Modifier) {
    Text(
        text,
        modifier.clip(CutCornerShape(3.dp)).background(accent).padding(horizontal = 4.dp),
        color = Color(0xFF090D19),
        fontSize = 9.sp,
        fontWeight = FontWeight.Black,
        maxLines = 1,
    )
}

@Composable
internal fun FighterSelectThumbnail(
    id: SfFighterId,
    atlas: ImageBitmap?,
    modifier: Modifier,
    colorFilter: ColorFilter? = null,
) {
    val index = SfArcadeLadder.SELECTOR_ROSTER.indexOf(id)
    Canvas(modifier) {
        if (atlas != null && index >= 0) {
            val width = size.width.toInt().coerceAtLeast(1)
            val height = size.height.toInt().coerceAtLeast(1)
            val sourceWidth = (128f * width / maxOf(width, height)).toInt().coerceAtLeast(1)
            val sourceHeight = (128f * height / maxOf(width, height)).toInt().coerceAtLeast(1)
            drawImage(
                atlas,
                srcOffset = IntOffset(index % 10 * 128 + (128 - sourceWidth) / 2, index / 10 * 128),
                srcSize = IntSize(sourceWidth, sourceHeight),
                dstSize = IntSize(width, height),
                colorFilter = colorFilter,
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

/**
 * 🆕 (2026-12-01) Botón con marco de los selectores: recuadro con esquinas cortadas, borde y un
 * ícono a la izquierda, para que se note que se puede tocar (antes eran solo letras).
 */
@Composable
internal fun SfSelectButton(
    text: String,
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = FighterSelectGold,
    fill: Brush = Brush.verticalGradient(listOf(Color(0xF01B2A4A), Color(0xF00A1226))),
    textColor: Color = accent,
    enabled: Boolean = true,
    fontSize: Int = 15,
    minHeight: Dp = 44.dp,
) {
    val shape = CutCornerShape(8.dp)
    Row(
        modifier.heightIn(min = minHeight).clip(shape).background(fill)
            .border(2.dp, if (enabled) accent else Color(0xFF55606F), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, color = if (enabled) textColor else Color.Gray, fontSize = (fontSize + 2).sp,
            fontWeight = FontWeight.Black, modifier = Modifier.padding(end = 6.dp))
        BasicText(
            text = text,
            style = TextStyle(
                color = if (enabled) textColor else Color.Gray, fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
            ),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = fontSize.sp),
        )
    }
}

/** Botón "Volver" de los selectores: ícono de flecha dentro de un recuadro. */
@Composable
internal fun SfBackButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val icon = if (text.startsWith("↕")) "↕" else "◀"
    SfSelectButton(text.removePrefix("←").removePrefix("↕").trim(), icon, onClick, modifier)
}
