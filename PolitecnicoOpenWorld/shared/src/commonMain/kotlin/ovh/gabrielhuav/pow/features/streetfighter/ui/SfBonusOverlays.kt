package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusKind
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusResult
import ovh.gabrielhuav.pow.shared.recursos.Res
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_best_combo
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_continue
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_costal
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_destroyed
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_examenes
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_exam_hits
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_impresora
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_pinata
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_reward_super
import ovh.gabrielhuav.pow.shared.recursos.sf_back
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_skip
import ovh.gabrielhuav.pow.shared.recursos.sf_mode_bonus
import ovh.gabrielhuav.pow.shared.recursos.sf_bonus_time_up
import ovh.gabrielhuav.pow.ui.components.PowButton

// ────────────────────────────────────────────────────────────────────────────
// BONUS STAGES: overlays de la View (resultado y botón SALTAR). La lógica vive en el VM
// (`StreetFighterBonusStage.kt`); aquí solo se pinta y se avisa con callbacks.
// ────────────────────────────────────────────────────────────────────────────

/**
 * Pantalla de resultado del bonus: nombre, si se destruyó o se acabó el tiempo, la NOTA (S/A/B/C con
 * la misma insignia del combate) y, si aplica, el aviso de la recompensa. Bloquea los toques al
 * joystick de atrás.
 */
@Composable
fun SfBonusResultOverlay(
    result: SfBonusResult,
    rewardSuper: Boolean,
    onContinue: () -> Unit,
    delayMs: Long = 0L,
) {
    val bg = remember { Brush.verticalGradient(listOf(Color(0xFF3B0D1B), Color(0xFF0D0D11))) }
    // Con retraso (el costal que se rompe) la escena se ve primero y el resultado aparece después.
    var ready by remember(result) { mutableStateOf(delayMs <= 0L) }
    LaunchedEffect(result) {
        if (!ready) {
            delay(delayMs)
            ready = true
        }
    }
    if (!ready) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .clickable(enabled = true, onClick = {}), // bloquea toques al joystick de atrás
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                text = sfBonusKindLabel(result.kind),
                color = Color(0xFFD4AF37), fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (result.destroyed) Res.string.sf_bonus_destroyed else Res.string.sf_bonus_time_up,
                ),
                color = if (result.destroyed) Color(0xFF81C784) else Color(0xFFEF9A9A),
                fontSize = 24.sp, fontWeight = FontWeight.Black,
            )
            val stats = when (result.kind) {
                SfBonusKind.COSTAL -> stringResource(Res.string.sf_bonus_best_combo, result.bestCombo)
                SfBonusKind.EXAMENES -> stringResource(
                    Res.string.sf_bonus_exam_hits, result.sheetHits, result.sheetHits + result.sheetMisses,
                )
                else -> null
            }
            if (stats != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = stats, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            SfGradeBadge(result.grade.name)
            if (rewardSuper) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(Res.string.sf_bonus_reward_super),
                    color = Color(0xFFFFD24A), fontSize = 12.sp, textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            PowButton(text = stringResource(Res.string.sf_bonus_continue), onClick = onContinue)
        }
    }
}

/** Botón SALTAR del bonus (esquina superior derecha; el llamador lo alinea con [modifier]). */
@Composable
fun SfBonusSkipButton(onSkip: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.sf_bonus_skip),
        color = Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xAA000000))
            .clickable(onClick = onSkip)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** Nombre localizado del bonus. Los aún sin texto propio muestran el nombre del tipo. */
@Composable
fun sfBonusKindLabel(kind: SfBonusKind): String = when (kind) {
    SfBonusKind.IMPRESORA -> stringResource(Res.string.sf_bonus_impresora)
    SfBonusKind.PINATA -> stringResource(Res.string.sf_bonus_pinata)
    SfBonusKind.COSTAL -> stringResource(Res.string.sf_bonus_costal)
    SfBonusKind.EXAMENES -> stringResource(Res.string.sf_bonus_examenes)
}

/** Selector del bonus a practicar (menú de práctica): un botón por bonus disponible + volver. */
@Composable
fun SfBonusKindPicker(
    kinds: List<SfBonusKind>,
    onPick: (SfBonusKind) -> Unit,
    onBack: () -> Unit,
) {
    val bg = remember { Brush.verticalGradient(listOf(Color(0xFF3B0D1B), Color(0xFF0D0D11))) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                text = stringResource(Res.string.sf_mode_bonus),
                color = Color(0xFFD4AF37), fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp,
            )
            Spacer(modifier = Modifier.height(14.dp))
            kinds.forEach { kind ->
                PowButton(text = sfBonusKindLabel(kind), onClick = { onPick(kind) })
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(6.dp))
            PowButton(text = stringResource(Res.string.sf_back), onClick = onBack)
        }
    }
}
