package ovh.gabrielhuav.pow.features.interiores.zombies.ui

import android.content.res.Configuration
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.R
import ovh.gabrielhuav.pow.domain.models.zombie.CombatMode
import ovh.gabrielhuav.pow.domain.models.zombie.DoorKind
import ovh.gabrielhuav.pow.domain.models.zombie.KeyDrop
import ovh.gabrielhuav.pow.domain.models.zombie.SkillEffect
import ovh.gabrielhuav.pow.domain.models.zombie.ZombieType
import ovh.gabrielhuav.pow.features.interiores.core.ui.PlayerHealthBarFixed
import ovh.gabrielhuav.pow.features.interiores.zombies.viewmodel.ZombieGameState
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.ActionButtonsController
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.CoordsWidget
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.DPadController
import ovh.gabrielhuav.pow.ui.components.JoystickController
import ovh.gabrielhuav.pow.ui.components.ControllerBaseSize
import ovh.gabrielhuav.pow.ui.components.WithShoulderTriggers
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.Direction
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.GameAction
import ovh.gabrielhuav.pow.features.settings.models.ControlType
import ovh.gabrielhuav.pow.ui.components.IconoPow
import ovh.gabrielhuav.pow.ui.components.TextoConIcono

@Composable
fun ZombieHud(
    state: ZombieGameState,
    roomName: String,
    isBuilding: Boolean,
    onMoveDir: (Direction) -> Unit,
    onMoveAngle: (Double) -> Unit,
    // A: MANTENER + moverse = correr (momentáneo). Queda libre al estar quieto.
    onRun: (Boolean) -> Unit,
    onInteract: () -> Unit,
    onSpecial: (Boolean) -> Unit,
    // Y: MANTENER abre el MENÚ COMBINADO (modo de golpe + inventario).
    onSecondaryPressed: () -> Unit,
    onSecondaryReleased: () -> Unit,
    onSelectMode: (CombatMode) -> Unit,
    onDismissInventory: () -> Unit,
    // PUZZLE Misión 1: probar / desechar la llave del inventario (assetPath).
    onTestKey: (String) -> Unit = {},
    onDiscardKey: (String) -> Unit = {},
    onSelectSlot: (Int) -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    Box(Modifier.fillMaxSize()) {

        LowHealthAura(health = state.playerHealth)

        // ─── BARRA SUPERIOR ────────────────────────────────
        Column(
            modifier = Modifier.align(Alignment.TopStart).systemBarsPadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.zhud_zone, roomName.uppercase()), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(Color(0xFF6B1C3A).copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp))
                if (isBuilding && state.zombieModeActivated) {
                    Text(stringResource(R.string.zhud_zombies, state.zombiesRemaining, state.totalZombies), color = Color.White, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.background(Color(0xFFD32F2F).copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp))
                }
                if (state.remotePlayers.isNotEmpty()) {
                    Text(stringResource(R.string.zhud_players, state.remotePlayers.size + 1), color = Color.White, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.background(Color(0xFF2196F3).copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            PlayerHealthBarFixed(health = state.playerHealth)
            if (!state.showInventory) {
                val melee = state.combatMode == CombatMode.MELEE
                Text(
                    text = stringResource(
                        R.string.zhud_mode,
                        stringResource(if (melee) R.string.zhud_mode_melee else R.string.zhud_mode_ranged),
                        stringResource(if (melee) R.string.zhud_attack_melee_hint else R.string.zhud_attack_ranged_hint)
                    ),
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Color(0xFF2A1C21).copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            if (state.activeEffects.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.activeEffects.forEach { ae ->
                        Text(
                            ae.effect.displayName,
                            color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(
                                    if (ae.effect.isTrap) Color(0xFFE57373) else Color(0xFF81C784),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            // Widget de coordenadas (Ajustes → Interfaz): X/Y = posición en la sala,
            // Z = "dónde" estás (nombre de la sala / interior actual).
            if (state.showCoordsWidget) {
                CoordsWidget(
                    x = state.playerX.toInt().toString(),
                    y = state.playerY.toInt().toString(),
                    z = roomName.uppercase()
                )
            }
        }

        // ─── CONTROLES ─────────────────────────────────────
        val sidePadding = if (isPortrait) 8.dp else 32.dp
        val bottomPadding = if (isPortrait) 32.dp else 20.dp
        val maxScale = if (isPortrait) 0.95f else 1.3f
        val scale = state.controlsScale.coerceIn(0.6f, maxScale)
        // scale dibuja fuera del tamaño medido: deja libre el borde superior para la ayuda.
        val actionHintGap = 4.dp + ControllerBaseSize * ((scale - 1f).coerceAtLeast(0f) / 2f)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomPadding, start = sidePadding, end = sidePadding)
                .systemBarsPadding(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            val movement = @Composable {
                // 🆕 (2026-07-26) Gatillos L1/L2/R1/R2 opcionales (Ajustes → Interfaz, OFF por defecto).
            // Con la opción apagada esto no dibuja NADA extra y el HUD queda igual que siempre.
                WithShoulderTriggers(isLeft = !state.swapControls, scale = scale) {
                    if (state.controlType == ControlType.DPAD)
                        DPadController(modifier = Modifier.scale(scale), onDirectionPressed = onMoveDir)
                    else
                        JoystickController(modifier = Modifier.scale(scale), onMove = onMoveAngle)
                }
            }
            val actions = @Composable {
                // 🆕 (2026-07-26) Gatillos L1/L2/R1/R2 opcionales (Ajustes → Interfaz, OFF por defecto).
            // Con la opción apagada esto no dibuja NADA extra y el HUD queda igual que siempre.
                WithShoulderTriggers(isLeft = state.swapControls, scale = scale) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!state.showInventory) {
                            Text(
                                text = stringResource(R.string.zhud_inventory_open_hint),
                                color = Color.White, fontSize = 10.sp, textAlign = TextAlign.Center,
                                modifier = Modifier.width(ControllerBaseSize).padding(bottom = actionHintGap)
                            )
                        }
                        ActionButtonsController(
                            modifier = Modifier.scale(scale),
                            onActionChanged = { action, pressed ->
                                when (action) {
                                    GameAction.A -> onRun(pressed)
                                    GameAction.X -> if (pressed) onInteract()
                                    GameAction.B -> onSpecial(pressed)
                                    GameAction.Y -> if (pressed) onSecondaryPressed() else onSecondaryReleased()
                                }
                            },
                        )
                    }
                }
            }
            if (state.swapControls) { actions(); movement() } else { movement(); actions() }
        }

        // ─── MENÚ COMBINADO: MODO DE GOLPE + INVENTARIO (mantener Y) ─────
        // Un solo menú: arriba el MODO DE GOLPE (cuerpo a cuerpo / disparar) y abajo el INVENTARIO.
        // Varios slots; por ahora solo el 1º DESBLOQUEADO (1 llave); el resto en ROJO bloqueados.
        if (state.showInventory) {
            val closeInventoryLabel = stringResource(R.string.zhud_close)
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0x88000000)),
                contentAlignment = Alignment.Center
            ) {
              // Wrapper que envuelve el panel para anclar el ✕ de cerrar a SU esquina.
              Box {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .background(Color(0xFF1E1E24), RoundedCornerShape(16.dp))
                        .border(1.dp, Color(0xFFD4AF37), RoundedCornerShape(16.dp))
                        .padding(24.dp)
                ) {
                    // — Modo de golpe —
                    Text(stringResource(R.string.zhud_combat_mode), color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    WeaponMenuButton(stringResource(R.string.zhud_mode_melee), state.combatMode == CombatMode.MELEE) { onSelectMode(CombatMode.MELEE) }
                    // MISIÓN 3 (recompensa): sin arma de fuego, A DISTANCIA sale con candado (el
                    // VM rechaza la selección con un aviso; aquí solo se marca visualmente).
                    WeaponMenuButton(
                        (if (state.firearmUnlocked) "" else "🔒 ") + stringResource(R.string.zhud_mode_ranged),
                        state.combatMode == CombatMode.RANGED
                    ) { onSelectMode(CombatMode.RANGED) }
                    // — Inventario —
                    Text(stringResource(R.string.zhud_inventory), color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val totalSlots = 4
                        // Slots USABLES dinámicos: 1 al inicio; TODOS al recuperar la mochila de
                        // Prankedy (Misión 2). Lo decide el VM (state.inventoryUnlockedSlots).
                        val unlockedSlots = state.inventoryUnlockedSlots
                        for (i in 0 until totalSlots) {
                            val unlocked = i < unlockedSlots
                            val heldKey = state.inventoryKeys.getOrNull(i)
                            val isSelected = state.selectedInventorySlot == i
                            val slotDescription = stringResource(R.string.zhud_inv_slot, i + 1)
                            val slotBackground by animateColorAsState(
                                targetValue = when {
                                    !unlocked -> Color(0x55B71C1C)
                                    isSelected -> Color(0xFF2E7D32)
                                    else -> Color(0xFF2A2A33)
                                },
                                label = "inventorySlotBackground"
                            )

                            val slotBorder by animateColorAsState(
                                targetValue = when {
                                    !unlocked -> Color(0xFFB71C1C)
                                    isSelected -> Color(0xFF69F0AE)
                                    else -> Color(0xFFD4AF37)
                                },
                                label = "inventorySlotBorder"
                            )

                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(
                                        slotBackground,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .border(
                                        if (isSelected) 3.dp else 2.dp,
                                        slotBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .combinedClickable(
                                        enabled = unlocked,
                                        role = Role.Button,
                                        onClick = { onSelectSlot(i) },
                                        onLongClickLabel = stringResource(R.string.zhud_inv_discard),
                                        // El VM conserva las restricciones de descarte de los objetos de misión.
                                        onLongClick = if (heldKey != null) {
                                            {
                                                onSelectSlot(i)
                                                onDiscardKey(heldKey)
                                            }
                                        } else null
                                    )
                                    .semantics {
                                        contentDescription = slotDescription
                                        selected = isSelected
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    !unlocked -> TextoConIcono("🔒", IconoPow.CANDADO, "🔒", fontSize = 24.sp)
                                    heldKey != null -> InventoryKeyIcon(
                                        KeyDrop.entryAsset(heldKey),
                                        modifier = Modifier.size(46.dp)
                                    )
                                    else -> {}
                                }
                            }
                        }
                    }
                    Text(
                        if (state.inventoryKeys.isEmpty()) stringResource(R.string.zhud_inv_empty)
                        else stringResource(R.string.zhud_inv_has_key),
                        color = Color(0xFFB0BEC5), fontSize = 12.sp
                    )
                    // PUZZLE Misión 1: con una llave guardada SIN confirmar aún, el botón PROBAR la
                    // prueba (solo abre en Lab 2). DESECHAR ya NO es un botón: se MANTIENE PULSADA la
                    // llave en su slot (arriba). Al CONFIRMAR la correcta (lab1KeyFound) PROBAR desaparece.
                    // Solo aplica a LLAVES de la M1 (la lata de la M2 no se "prueba").
                    state.inventoryKeys.firstOrNull { KeyDrop.entryMission(it) == KeyDrop.MISSION_1 }?.let { heldKey ->
                        if (!state.lab1KeyFound) {
                            Button(
                                onClick = { onTestKey(heldKey) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                                shape = RoundedCornerShape(8.dp)
                            ) { Text(stringResource(R.string.zhud_inv_test), color = Color.White, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                // ✕ CERRAR — esquina superior derecha del panel (sustituye al botón "Cerrar" de abajo).
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .background(Color(0x66000000), CircleShape)
                        .clickable(role = Role.Button) { onDismissInventory() }
                        .semantics { contentDescription = closeInventoryLabel },
                    contentAlignment = Alignment.Center
                ) { Text("✕", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
              }
            }
        }
    }
}

@Composable
fun LowHealthAura(health: Float) {
    if (health > 35f) return
    val infiniteTransition = rememberInfiniteTransition(label = "lowHealthAura")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.05f, targetValue = 0.6f,
        animationSpec = infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "alpha"
    )
    val intensity = (1f - (health / 35f)).coerceIn(0f, 1f)
    val currentAlpha = alpha * intensity
    Box(modifier = Modifier.fillMaxSize().background(
        Brush.radialGradient(0.0f to Color.Transparent, 0.6f to Color.Transparent, 1.0f to Color.Red.copy(alpha = currentAlpha))
    ))
}

@Composable
private fun WeaponMenuButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = if (selected) Color(0xFF6B1C3A) else Color(0xFF2A1C21)),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.width(180.dp).height(48.dp)
    ) {
        // El candado solo aparece si la etiqueta lo trae (arma de fuego aún sin ganar).
        TextoConIcono(label, IconoPow.CANDADO, "🔒", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

// Icono del INVENTARIO: carga la IMAGEN REAL de la llave (asset PNG, submuestreada) y la muestra
// en el slot. Si falla la carga, cae a un 🔑.
@Composable
private fun InventoryKeyIcon(assetPath: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bmp by remember(assetPath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(assetPath) {
        bmp = withContext(Dispatchers.IO) {
            try {
                context.assets.open(assetPath).use {
                    val o = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(it, null, o)?.asImageBitmap()
                }
            } catch (e: Exception) { null }
        }
    }
    val img = bmp
    if (img != null) {
        Image(img, contentDescription = stringResource(R.string.cd_key), modifier = modifier)
    } else {
        Text("🔑", fontSize = 24.sp)
    }
}

// PlayerHealthBarFixed se movió a features/interiores/core/ui/InteriorPlayerViews.kt (compartido).

@Composable
fun DoorIndicator(label: String, kind: DoorKind, modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "door")
    val pulse by infinite.animateFloat(0.7f, 1.25f,
        infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val color = when (kind) {
        DoorKind.TO_WORLD -> Color(0xFF2196F3)
        DoorKind.EXIT_NEXT, DoorKind.EXIT_PREV -> Color(0xFFFF9800)
        else -> Color(0xFFD4AF37)
    }
    Column(modifier = modifier.wrapContentSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.scale(pulse).size(64.dp).clip(CircleShape).background(color.copy(alpha = 0.25f)))
            Box(Modifier.size(30.dp).clip(CircleShape).background(color.copy(alpha = 0.85f)).border(2.dp, Color.White, CircleShape))
        }
        if (label.isNotEmpty()) {
            Text(text = label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Visible, textAlign = TextAlign.Center,
                modifier = Modifier.offset(y = (-8).dp).wrapContentWidth(unbounded = true)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp))
        }
    }
}

@Composable
fun SkillGroundItem(effect: SkillEffect, highlighted: Boolean, modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "skill")
    val glow by infinite.animateFloat(0.85f, 1.2f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "glow")
    Box(modifier = modifier.size(36.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.scale(if (highlighted) glow else 1f).size(34.dp).clip(CircleShape)
            .background((if (effect.isTrap) Color(0xFFFF5252) else Color(0xFF69F0AE)).copy(alpha = 0.30f)))
        Canvas(modifier = Modifier.size(26.dp)) {
            val w = size.width; val h = size.height
            when {
                effect == SkillEffect.RELOJ_ARENA -> {
                    val sand = Color(0xFF5C6BC0)
                    val topTri = Path().apply { moveTo(w*.18f,h*.12f); lineTo(w*.82f,h*.12f); lineTo(w*.5f,h*.5f); close() }
                    val bottomTri = Path().apply { moveTo(w*.5f,h*.5f); lineTo(w*.18f,h*.88f); lineTo(w*.82f,h*.88f); close() }
                    drawPath(topTri, sand); drawPath(bottomTri, sand)
                    drawLine(Color.White, Offset(w*.15f,h*.12f), Offset(w*.85f,h*.12f), strokeWidth = w*.08f)
                    drawLine(Color.White, Offset(w*.15f,h*.88f), Offset(w*.85f,h*.88f), strokeWidth = w*.08f)
                }
                effect.isTrap -> {
                    val path = Path().apply { moveTo(w*.05f,h*.15f); lineTo(w*.95f,h*.15f); lineTo(w*.5f,h*.95f); close() }
                    drawPath(path, Color(0xFFD32F2F))
                    drawLine(Color.White, Offset(w*.5f,h*.30f), Offset(w*.5f,h*.58f), strokeWidth = w*.10f)
                    drawCircle(Color.White, radius = w*.05f, center = Offset(w*.5f,h*.70f))
                }
                else -> {
                    drawCircle(Color(0xFF2E7D32), radius = w*.48f, center = Offset(w*.5f,h*.5f))
                    val armT = w*.14f
                    drawLine(Color.White, Offset(w*.5f,h*.25f), Offset(w*.5f,h*.75f), strokeWidth = armT)
                    drawLine(Color.White, Offset(w*.25f,h*.5f), Offset(w*.75f,h*.5f), strokeWidth = armT)
                }
            }
        }
    }
}

@Composable
fun ZombieView(
    type: ZombieType, frameIndex: Int, facingRight: Boolean, isAttacking: Boolean,
    isDying: Boolean, health: Float, maxHealth: Float, sizePx: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val frame = remember(type, frameIndex, isAttacking) { ZombieSpriteManager.getFrame(context, type, isAttacking, frameIndex) }
    val sizeDp = with(density) { sizePx.toDp() }
    Box(modifier = modifier.size(sizeDp), contentAlignment = Alignment.TopCenter) {
        if (health < maxHealth && !isDying) {
            Box(modifier = Modifier.offset(y = (-6).dp).fillMaxWidth(0.7f).height(4.dp)
                .clip(RoundedCornerShape(2.dp)).background(Color.Black.copy(alpha = 0.5f))) {
                LinearProgressIndicator(
                    progress = (health / maxHealth).coerceIn(0f, 1f), modifier = Modifier.fillMaxSize(),
                    color = if (health > maxHealth * 0.5f) Color(0xFF8BC34A) else Color(0xFFF44336),
                    trackColor = Color.Transparent
                )
            }
        }
        if (frame != null) {
            Image(frame, stringResource(R.string.cd_zombie), modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = if (facingRight) 1f else -1f
                alpha = if (isDying) 0.35f else 1f
            })
        } else {
            Box(modifier = Modifier.fillMaxSize().padding(top = 6.dp).clip(CircleShape)
                .background(Color(0xFF4CAF50).copy(alpha = if (isDying) 0.35f else 0.9f))
                .border(2.dp, Color(0xFF1B5E20), CircleShape))
        }
    }
}
// PlayerView, RemotePlayerView y la extensión privada PlayerSkin.playerViewPath se
// movieron a features/interiores/core/ui/InteriorPlayerViews.kt (vistas compartidas).
