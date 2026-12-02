package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusEffects
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusKind
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusRules
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusVisual
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfExamRainRules
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfExamSheet
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfSheetState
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
private val ROPE = Color(0xFFB59A6B)
private val CHAIN = Color(0xFF9AA0A6)
private val CANDY_COLORS = listOf(
    Color(0xFFE53935), Color(0xFF1E88E5), Color(0xFFFFC107), Color(0xFFFB8C00), Color(0xFFEC407A),
)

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
        SfBonusKind.PINATA -> drawPinata(ctx, visual, nowMs, art)
        SfBonusKind.COSTAL -> drawCostal(ctx, visual, nowMs, art)
        SfBonusKind.EXAMENES -> drawExamRain(ctx, visual, art)
    }
}

/**
 * Dibuja un cuadro de [art] con su ancla en ([anchorX], [anchorY]) de MUNDO, rotado [rotationDeg] grados
 * (positivo = horario en pantalla) alrededor de ([pivotX], [pivotY]) de MUNDO, con opacidad [alpha] y
 * escala extra [scaleMul].
 */
private fun DrawScope.drawAtlasFrame(
    ctx: SceneCtx,
    art: SfBonusArt,
    frame: SfBonusAtlasFrame,
    anchorX: Float,
    anchorY: Float,
    rotationDeg: Float = 0f,
    pivotX: Float = anchorX,
    pivotY: Float = anchorY,
    alpha: Float = 1f,
    scaleMul: Float = 1f,
) {
    val s = art.data.drawScale * scaleMul
    val left = ctx.ox + (anchorX - ctx.camX - frame.origin[0] * s) * ctx.scale
    val top = ctx.oy + (anchorY - ctx.camY - frame.origin[1] * s) * ctx.scale
    val pivot = Offset(ctx.ox + (pivotX - ctx.camX) * ctx.scale, ctx.oy + (pivotY - ctx.camY) * ctx.scale)
    rotate(degrees = rotationDeg, pivot = pivot) {
        drawImage(
            image = art.image,
            srcOffset = IntOffset(frame.src[0], frame.src[1]),
            srcSize = IntSize(frame.src[2], frame.src[3]),
            dstOffset = IntOffset(left.toInt(), top.toInt()),
            dstSize = IntSize((frame.src[2] * s * ctx.scale).toInt(), (frame.src[3] * s * ctx.scale).toInt()),
            alpha = alpha.coerceIn(0f, 1f),
            filterQuality = FilterQuality.None,
        )
    }
}

/**
 * La PIÑATA: cuelga de una cuerda desde arriba de la pantalla y se dibuja rotada alrededor de la punta de
 * la cuerda (el pivote). Al romperse, las dos mitades caen y salen dulces y confeti (efectos puros por
 * tiempo). Sin atlas, un placeholder por código.
 */
private fun DrawScope.drawPinata(ctx: SceneCtx, visual: SfBonusVisual, nowMs: Long, art: SfBonusArt?) {
    val target = visual.target
    val rest = SfBonusRules.targetBox(SfBonusKind.PINATA)
    val pivotX = rest.x + rest.width / 2f
    val bodyCenterY = rest.y + rest.height / 2f
    val pivotY = bodyCenterY - SfBonusRules.PINATA_ROPE_PX
    if (!target.destroyed) {
        worldLine(ctx, ROPE, pivotX, ctx.camY - 20f, pivotX, pivotY, 1.5f) // la cuerda sube hasta arriba
        val sinceHit = nowMs - target.lastHitMs
        val jitter = if (target.lastHitMs >= 0L && sinceHit in 0L..BONUS_SHAKE_MS) {
            if ((nowMs / 30L) % 2L == 0L) 4f else -4f
        } else {
            0f
        }
        // Compose rota en sentido horario con ángulo positivo; el vaivén positivo va hacia +x (antihorario).
        val rotation = -(visual.swingDeg + jitter)
        val frame = art?.data?.frames?.get(SfBonusRules.pinataFrameKey(target.damagePhase))
        if (art != null && frame != null) {
            drawAtlasFrame(ctx, art, frame, anchorX = pivotX, anchorY = pivotY, rotationDeg = rotation)
        } else {
            val cx = target.box.x + target.box.width / 2f
            val cy = target.box.y + target.box.height / 2f
            worldLine(ctx, ROPE, pivotX, pivotY, cx, cy, 1.5f)
            worldDot(ctx, Color(0xFFEC407A), cx, cy, 24f)
            worldDot(ctx, Color(0xFFFFC107), cx, cy, 12f)
        }
    } else {
        val since = nowMs - target.lastHitMs
        val cx = target.box.x + target.box.width / 2f
        val cy = target.box.y + target.box.height / 2f
        drawPinataBurst(ctx, art, cx, cy, since)
    }
}

/**
 * El COSTAL: cuelga de una cadena desde arriba de la pantalla. Tras un golpe muestra el cuadro de impacto
 * (según el daño), el de rebote y se balancea un poco alrededor de la punta de la cadena. Si la partida
 * terminó con nota S/A, se ROMPE (`rompe-1..3`) antes de que aparezca el resultado. Sin atlas, placeholder.
 */
private fun DrawScope.drawCostal(ctx: SceneCtx, visual: SfBonusVisual, nowMs: Long, art: SfBonusArt?) {
    val target = visual.target
    val rest = SfBonusRules.targetBox(SfBonusKind.COSTAL)
    val pivotX = rest.x + rest.width / 2f
    val pivotY = rest.y + rest.height / 2f - SfBonusRules.COSTAL_PIVOT_DROP_PX
    worldLine(ctx, CHAIN, pivotX, ctx.camY - 20f, pivotX, pivotY, 1.5f) // la cadena sube hasta arriba
    val breaking = visual.breaks && visual.finishedAtMs >= 0L
    val sinceHit = if (target.lastHitMs >= 0L) nowMs - target.lastHitMs else -1L
    val key = if (breaking) {
        SfBonusRules.costalBreakFrameKey(nowMs - visual.finishedAtMs)
    } else {
        SfBonusRules.costalFrameKey(sinceHit, target.lastDamage)
    }
    // Compose rota en sentido horario con ángulo positivo; el balanceo positivo va hacia +x (antihorario).
    val rotation = if (breaking) 0f else -SfBonusRules.costalSwingDeg(sinceHit)
    val frame = art?.data?.frames?.get(key)
    if (art != null && frame != null) {
        drawAtlasFrame(ctx, art, frame, anchorX = pivotX, anchorY = pivotY, rotationDeg = rotation)
    } else {
        worldRect(ctx, OUTLINE, rest.x + 9f, rest.y - 1f, rest.width - 18f, rest.height + 2f)
        worldRect(ctx, Color(0xFFC62828), rest.x + 10f, rest.y, rest.width - 20f, rest.height)
        worldRect(ctx, Color(0xFFFFC107), rest.x + 10f, rest.y + rest.height * 0.35f, rest.width - 20f, 20f)
    }
}

/**
 * La LLUVIA DE EXÁMENES: cada hoja cae girando (la dorada es distinta); al romperla se parte en dos mitades
 * que caen y se desvanecen; si toca el piso queda tirada (hoja caída o bola de papel) y se desvanece. Sin
 * atlas, rectángulos por código.
 */
private fun DrawScope.drawExamRain(ctx: SceneCtx, visual: SfBonusVisual, art: SfBonusArt?) {
    val elapsedMs = visual.timeLimitMs - visual.remainingMs // tiempo de partida, el mismo de resolvedAtMs
    for (sheet in visual.sheets) {
        when (sheet.state) {
            SfSheetState.FALLING -> drawFallingSheet(ctx, sheet, art)
            SfSheetState.HIT -> drawBrokenSheet(ctx, sheet, art, elapsedMs - sheet.resolvedAtMs)
            SfSheetState.MISSED -> drawLostSheet(ctx, sheet, art, elapsedMs - sheet.resolvedAtMs)
        }
    }
}

private fun sheetFrameKey(sheet: SfExamSheet) = if (sheet.golden) "hoja-4" else "hoja-${sheet.variant + 1}"

private fun DrawScope.drawFallingSheet(ctx: SceneCtx, sheet: SfExamSheet, art: SfBonusArt?) {
    val frame = art?.data?.frames?.get(sheetFrameKey(sheet))
    if (art != null && frame != null) {
        drawAtlasFrame(ctx, art, frame, anchorX = sheet.x, anchorY = sheet.y, rotationDeg = sheet.rotationDeg)
    } else {
        val box = SfExamRainRules.sheetBox(sheet)
        worldRect(ctx, if (sheet.golden) Color(0xFFFFC107) else PAPER, box.x, box.y, box.width, box.height)
    }
}

private fun DrawScope.drawBrokenSheet(ctx: SceneCtx, sheet: SfExamSheet, art: SfBonusArt?, sinceMs: Long) {
    val fade = 1f - sinceMs.toFloat() / SfExamRainRules.KEEP_RESOLVED_MS
    val (left, right) = SfBonusEffects.halves(sinceMs)
    val names = if (sheet.golden) "rota-3" to "rota-4" else "rota-1" to "rota-2"
    listOf(Triple(names.first, left, -8f), Triple(names.second, right, 8f)).forEach { (name, half, offsetX) ->
        val frame = art?.data?.frames?.get(name)
        if (art != null && frame != null) {
            drawAtlasFrame(
                ctx, art, frame, anchorX = sheet.x + offsetX + half.dx * 0.6f, anchorY = sheet.y + half.dy * 0.6f,
                rotationDeg = half.rotationDeg, alpha = fade,
            )
        }
    }
}

private fun DrawScope.drawLostSheet(ctx: SceneCtx, sheet: SfExamSheet, art: SfBonusArt?, sinceMs: Long) {
    val fade = (1f - (sinceMs - 600f) / 300f).coerceIn(0f, 1f)
    val frame = art?.data?.frames?.get(if (sheet.variant % 2 == 0) "piso-1" else "piso-2")
    if (art != null && frame != null) {
        val halfHeight = frame.src[3] * art.data.drawScale / 2f
        val anchorY = SfConstants.STAGE_FLOOR - 4f - halfHeight
        drawAtlasFrame(ctx, art, frame, anchorX = sheet.x, anchorY = anchorY, alpha = fade)
    } else {
        worldRect(ctx, PAPER.copy(alpha = fade), sheet.x - 16f, SfConstants.STAGE_FLOOR - 6f, 32f, 4f)
    }
}

/** Mitades que caen + ráfaga de dulces y confeti, a partir de ([cx], [cy]) de MUNDO. */
private fun DrawScope.drawPinataBurst(ctx: SceneCtx, art: SfBonusArt?, cx: Float, cy: Float, sinceMs: Long) {
    val (left, right) = SfBonusEffects.halves(sinceMs)
    val halfFrames = listOf(left to art?.data?.frames?.get("rota-1"), right to art?.data?.frames?.get("rota-2"))
    for ((half, frame) in halfFrames) {
        if (art != null && frame != null) {
            drawAtlasFrame(
                ctx, art, frame, anchorX = cx + half.dx, anchorY = cy + half.dy,
                rotationDeg = half.rotationDeg, alpha = half.alpha,
            )
        }
    }
    val candy = art?.effects
    val candyCount = candy?.data?.frames?.keys?.count { it.startsWith("dulce-") } ?: 0
    val pieces = if (candy != null) candyCount else CANDY_COLORS.size
    val particles = SfBonusEffects.burst(count = 24, spriteCount = pieces, sinceMs = sinceMs)
    for (p in particles) {
        val frame = candy?.data?.frames?.get("dulce-${p.spriteIndex + 1}")
        if (candy != null && frame != null) {
            drawAtlasFrame(
                ctx, candy, frame, anchorX = cx + p.dx, anchorY = cy + p.dy,
                rotationDeg = p.rotationDeg, alpha = p.alpha,
            )
        } else {
            val color = CANDY_COLORS[p.spriteIndex % CANDY_COLORS.size].copy(alpha = p.alpha)
            worldDot(ctx, color, cx + p.dx, cy + p.dy, 2.5f)
        }
    }
    // Soplido de confeti: crece y se desvanece en los primeros ~700 ms.
    val puff = (sinceMs / 700f).coerceIn(0f, 1f)
    if (candy != null && puff < 1f) {
        listOf("confeti-1" to -16f, "confeti-3" to 16f).forEach { (name, offsetX) ->
            candy.data.frames[name]?.let {
                drawAtlasFrame(
                    ctx, candy, it, anchorX = cx + offsetX, anchorY = cy - 10f,
                    alpha = 1f - puff, scaleMul = 1f + puff * 1.4f,
                )
            }
        }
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
    // Barra de vida solo en los bonus que se ROMPEN (impresora y piñata); el costal y la lluvia no la usan.
    if (visual.kind == SfBonusKind.IMPRESORA || visual.kind == SfBonusKind.PINATA) {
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
    }
    val secs = ((visual.remainingMs + 999L) / 1000L).toInt()
    val blinkOff = secs <= 5 && (visual.remainingMs / 250L) % 2L == 0L
    if (!blinkOff) {
        val text = secs.toString()
        val sizeMul = 1.5f
        drawFontText(ctx, theme, hud, text, (SfConstants.SCENE_WIDTH - text.length * 12f * sizeMul) / 2f, 30f, sizeMul)
    }
    // Marcador propio del bonus, bajo el tiempo: combo en curso (costal) o aciertos/total (lluvia).
    val extra = when (visual.kind) {
        SfBonusKind.COSTAL -> if (visual.combo >= 2) "X${visual.combo}" else null
        SfBonusKind.EXAMENES -> "${visual.sheetHits}/${visual.sheetHits + visual.sheetMisses}"
        else -> null
    }
    if (extra != null) {
        val sizeMul = 1.2f
        val extraX = (SfConstants.SCENE_WIDTH - extra.length * 12f * sizeMul) / 2f
        drawFontText(ctx, theme, hud, extra, extraX, 52f, sizeMul)
    }
}
