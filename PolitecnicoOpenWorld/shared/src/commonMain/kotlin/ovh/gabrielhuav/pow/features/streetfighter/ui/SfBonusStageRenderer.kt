package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusKind
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusRules
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusVisual
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfConstants
import ovh.gabrielhuav.pow.features.streetfighter.data.SfTheme
import kotlin.math.sin

// ────────────────────────────────────────────────────────────────────────────
// BONUS STAGES: dibujo del blanco y del HUD del bonus.
//
// Hoy el blanco se dibuja con PLACEHOLDERS por código (rectángulos, humo y chispas) para que el
// bonus se pueda jugar sin esperar el arte. Cuando exista el atlas real, `drawBonusTarget` lo usa
// en su lugar y esto queda como respaldo. Todo es determinista por el tiempo de juego (sin azar).
// ────────────────────────────────────────────────────────────────────────────

/** Duración de la sacudida del blanco tras recibir un golpe. */
private const val BONUS_SHAKE_MS = 150L

private val OUTLINE = Color(0xFF1B2128)
private val BODY = Color(0xFF8D96A0)
private val LID = Color(0xFFB4BCC6)
private val TRAY = Color(0xFF5E6772)
private val PAPER = Color(0xFFF5F5F5)
private val SMOKE = Color(0xFF9E9E9E)
private val SPARK = Color(0xFFFFE082)

// Helpers en coordenadas de MUNDO (se mueven con la cámara).
private fun DrawScope.worldRect(ctx: SceneCtx, color: Color, wx: Float, wy: Float, ww: Float, wh: Float) =
    drawRect(
        color = color,
        topLeft = Offset(ctx.ox + (wx - ctx.camX) * ctx.scale, ctx.oy + (wy - ctx.camY) * ctx.scale),
        size = Size(ww * ctx.scale, wh * ctx.scale),
    )

private fun DrawScope.worldDot(ctx: SceneCtx, color: Color, wx: Float, wy: Float, radius: Float) =
    drawCircle(
        color = color,
        radius = radius * ctx.scale,
        center = Offset(ctx.ox + (wx - ctx.camX) * ctx.scale, ctx.oy + (wy - ctx.camY) * ctx.scale),
    )

private fun DrawScope.worldLine(ctx: SceneCtx, color: Color, x1: Float, y1: Float, x2: Float, y2: Float, width: Float) =
    drawLine(
        color = color,
        start = Offset(ctx.ox + (x1 - ctx.camX) * ctx.scale, ctx.oy + (y1 - ctx.camY) * ctx.scale),
        end = Offset(ctx.ox + (x2 - ctx.camX) * ctx.scale, ctx.oy + (y2 - ctx.camY) * ctx.scale),
        strokeWidth = width * ctx.scale,
    )

// Helpers en coordenadas de ESCENA (HUD fijo en pantalla).
private fun DrawScope.sceneRect(ctx: SceneCtx, color: Color, x: Float, y: Float, w: Float, h: Float) =
    drawRect(
        color = color,
        topLeft = Offset(ctx.ox + x * ctx.scale, ctx.oy + y * ctx.scale),
        size = Size(w * ctx.scale, h * ctx.scale),
    )

/**
 * Dibuja el blanco del bonus con su fase de daño visible: con el arte real ([art]) si está cargado
 * y trae el cuadro; si no, con el placeholder por código.
 */
internal fun DrawScope.drawBonusTarget(ctx: SceneCtx, visual: SfBonusVisual, nowMs: Long, art: SfBonusArt? = null) {
    val target = visual.target
    val box = target.box
    val sinceHit = nowMs - target.lastHitMs
    val shaking = target.lastHitMs >= 0L && sinceHit in 0L..BONUS_SHAKE_MS
    val x = box.x + if (shaking) (if ((nowMs / 30L) % 2L == 0L) 2f else -2f) else 0f
    when (visual.kind) {
        SfBonusKind.IMPRESORA -> {
            val key = SfBonusRules.printerFrameKey(target.damagePhase, target.destroyed, nowMs)
            val frame = art?.data?.frames?.get(key)
            if (art != null && frame != null) {
                drawBonusSprite(ctx, art, frame, anchorX = x + box.width / 2f, anchorY = box.y + box.height)
            } else if (target.destroyed) {
                drawPrinterWreck(ctx, x, box.y, box.width, box.height, nowMs)
            } else {
                drawPrinter(ctx, x, box.y, box.width, box.height, target.damagePhase, nowMs)
            }
        }
        // Los demás bonus aún no tienen dibujo propio: una caja neutra evita un blanco invisible.
        else -> worldRect(ctx, BODY, x, box.y, box.width, box.height)
    }
}

/** Dibuja un cuadro del atlas con su ancla (centro-abajo del objeto) en (anchorX, anchorY) de MUNDO. */
private fun DrawScope.drawBonusSprite(
    ctx: SceneCtx,
    art: SfBonusArt,
    frame: SfBonusAtlasFrame,
    anchorX: Float,
    anchorY: Float,
) {
    val s = art.data.drawScale
    drawSpriteScaled(
        ctx, art.image, frame.src,
        anchorX - ctx.camX - frame.origin[0] * s,
        anchorY - ctx.camY - frame.origin[1] * s,
        frame.src[2] * s, frame.src[3] * s,
    )
}

private fun DrawScope.drawPrinter(ctx: SceneCtx, x: Float, y: Float, w: Float, h: Float, phase: Int, nowMs: Long) {
    worldRect(ctx, OUTLINE, x - 1f, y - 1f, w + 2f, h + 2f)
    worldRect(ctx, BODY, x, y, w, h)
    // Tapa del escáner (en la fase 4 queda torcida hacia arriba).
    val lidLift = if (phase >= 4) 6f else 0f
    worldRect(ctx, OUTLINE, x - 1f, y - lidLift - 1f, w + 2f, h * 0.30f + 2f)
    worldRect(ctx, LID, x, y - lidLift, w, h * 0.30f)
    // Bandeja de papel.
    worldRect(ctx, TRAY, x + 10f, y + h * 0.72f, w - 20f, h * 0.22f)
    // Hojas: asoman de la bandeja desde la fase 2.
    worldRect(ctx, PAPER, x + 22f, y + h * 0.66f, w - 44f, if (phase >= 2) 12f else 6f)
    if (phase >= 2) worldRect(ctx, PAPER, x + w - 28f, y + h * 0.50f, 22f, 14f)
    // Pantallita: azul normal, ámbar de aviso desde la fase 3.
    worldRect(ctx, if (phase >= 3) Color(0xFFFFC107) else Color(0xFF2D6A8F), x + 12f, y + h * 0.38f, 30f, 16f)
    // LED: verde (parpadea en reposo), rojo cuando ya está dañada.
    val ledColor = when {
        phase >= 2 -> Color(0xFFE53935)
        (nowMs / 500L) % 2L == 0L -> Color(0xFF4CAF50)
        else -> Color(0xFF2E5D31)
    }
    worldDot(ctx, ledColor, x + w - 14f, y + h * 0.40f, 3f)
    // Abolladuras y grietas.
    if (phase >= 1) worldLine(ctx, OUTLINE, x + w - 42f, y + h * 0.50f, x + w - 30f, y + h * 0.64f, 1.5f)
    if (phase >= 2) {
        worldLine(ctx, OUTLINE, x + 6f, y + h * 0.35f, x + 22f, y + h * 0.52f, 1.5f)
        worldLine(ctx, OUTLINE, x + 22f, y + h * 0.52f, x + 14f, y + h * 0.66f, 1.5f)
        worldLine(ctx, OUTLINE, x + w * 0.55f, y + h * 0.30f, x + w * 0.62f, y + h * 0.48f, 1.5f)
    }
    // Humo (fases 3 y 4) y chispas (fase 4).
    if (phase >= 3) drawSmoke(ctx, x + w * 0.5f, y - lidLift - 2f, if (phase >= 4) 5 else 3, nowMs)
    if (phase >= 4) {
        for (i in 0 until 6) {
            if ((nowMs / 70L + i) % 3L == 0L) {
                worldDot(ctx, SPARK, x + w * (0.15f + 0.14f * i), y + h * 0.28f - (i % 2) * 6f, 1.6f)
            }
        }
    }
}

private fun DrawScope.drawPrinterWreck(ctx: SceneCtx, x: Float, y: Float, w: Float, h: Float, nowMs: Long) {
    val top = y + h * 0.45f
    worldRect(ctx, OUTLINE, x - 1f, top - 1f, w + 2f, h * 0.55f + 2f)
    worldRect(ctx, Color(0xFF4A5159), x, top, w, h * 0.55f)
    worldRect(ctx, Color(0xFF7C858F), x + 8f, y + h * 0.38f, w - 30f, h * 0.14f) // tapa caída
    worldLine(ctx, Color(0xFFE53935), x + 20f, top + 6f, x + 8f, y + h, 1.5f) // cables
    worldLine(ctx, Color(0xFF1E88E5), x + w - 24f, top + 8f, x + w - 6f, y + h - 2f, 1.5f)
    worldRect(ctx, PAPER, x + 30f, y + h - 6f, 24f, 5f) // hojas regadas
    worldRect(ctx, PAPER, x + w - 46f, y + h - 8f, 18f, 5f)
    drawSmoke(ctx, x + w * 0.45f, top - 2f, 3, nowMs)
}

/** Columna de humo: círculos grises que suben y se desvanecen, deterministas por el tiempo. */
private fun DrawScope.drawSmoke(ctx: SceneCtx, cx: Float, baseY: Float, count: Int, nowMs: Long) {
    for (i in 0 until count) {
        val progress = (((nowMs / 18L) + i * 37L) % 100L) / 100f
        val px = cx + sin(i * 2.1f + progress * 4f) * 12f
        val py = baseY - progress * 40f
        worldDot(ctx, SMOKE.copy(alpha = 0.7f * (1f - progress)), px, py, 5f + progress * 7f)
    }
}

/**
 * HUD del bonus (reemplaza a las barras de pelea): barra de vida del blanco al centro-arriba y el
 * tiempo restante en la fuente arcade del HUD. Parpadea en los últimos 5 s.
 */
internal fun DrawScope.drawBonusHud(ctx: SceneCtx, theme: SfTheme, hud: ImageBitmap, visual: SfBonusVisual) {
    val frac = (visual.target.hp.toFloat() / visual.target.hpMax.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val w = 160f
    val x = (SfConstants.SCENE_WIDTH - w) / 2f
    val y = 16f
    sceneRect(ctx, Color(0xFF202020), x - 1f, y - 1f, w + 2f, 10f)
    sceneRect(
        ctx,
        when {
            frac > 0.5f -> Color(0xFF66BB6A)
            frac > 0.25f -> Color(0xFFFFCA28)
            else -> Color(0xFFEF5350)
        },
        x, y, w * frac, 8f,
    )
    val secs = ((visual.remainingMs + 999L) / 1000L).toInt()
    val blinkOff = secs <= 5 && (visual.remainingMs / 250L) % 2L == 0L
    if (!blinkOff) {
        val text = secs.toString()
        val sizeMul = 1.5f
        drawFontText(ctx, theme, hud, text, (SfConstants.SCENE_WIDTH - text.length * 12f * sizeMul) / 2f, 30f, sizeMul)
    }
}
