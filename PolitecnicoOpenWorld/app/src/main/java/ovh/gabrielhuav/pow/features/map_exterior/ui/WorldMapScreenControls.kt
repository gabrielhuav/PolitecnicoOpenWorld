package ovh.gabrielhuav.pow.features.map_exterior.ui

import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.ActionButtonsController
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.DPadController
import ovh.gabrielhuav.pow.ui.components.ControllerBaseSize
import ovh.gabrielhuav.pow.ui.components.ControlesTenues
import ovh.gabrielhuav.pow.ui.components.EstiloTenue
import ovh.gabrielhuav.pow.ui.components.JoystickController
import ovh.gabrielhuav.pow.ui.components.LocalEstiloTenue
import ovh.gabrielhuav.pow.ui.components.ReglasTenue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import ovh.gabrielhuav.pow.ui.components.NeonTriggerPair
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.VehicleActionButtonsController
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.VehicleDPadController
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.VehicleJoystickController
import kotlin.math.PI
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.Direction
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.GameAction
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapViewModel
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.anguloDeMundo
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.exitGlobalZombieMode
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.handleInteraction
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.moveCharacter
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.moveCharacterByAngle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.onClaimCollectiblePressed
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.onInteractButtonPressed
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.palancaAPie3d
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.shoveNearbyZombies
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleWorldInventory
import ovh.gabrielhuav.pow.features.map_exterior.world3d.BotonSaltar3d
import ovh.gabrielhuav.pow.features.settings.models.ControlSlotLayout
import ovh.gabrielhuav.pow.features.settings.models.ControlType

// MANTENER Y (a pie) este tiempo = abrir el INVENTARIO del mapa (paridad con interiores,
// petición del dueño 2026-07-13). Un toque más corto = subir/bajar del auto (al SOLTAR).
private const val Y_HOLD_INVENTORY_MS = 450L
private const val X_HOLD_SHOVE_MS = 450L

/** Aplica el ajuste del editor de controles (desplazamiento y opacidad); la escala se aplica aparte. */
private fun Modifier.controlSlot(slot: ControlSlotLayout, en3d: Boolean = false): Modifier {
    val puesto = offset(x = slot.offsetXDp.dp, y = slot.offsetYDp.dp)
    // `alpha` recorta a la caja, y en 3D un control agrandado se sale de ella.
    return if (!en3d) puesto.alpha(slot.opacity)
    else puesto.graphicsLayer { alpha = slot.opacity; compositingStrategy = CompositingStrategy.ModulateAlpha }
}

/**
 * Pone un control con su tamaño. En los mapas de siempre se escala el de fábrica. En 3D ([estilo] no nulo) se hace del tamaño
 * de verdad, al centro de la misma caja de siempre: así lo que el jugador acomodó en el editor no se mueve de lugar.
 */
@Composable
private fun ControlConTamano(estilo: EstiloTenue?, escala: Float, modifier: Modifier = Modifier, control: @Composable (Modifier, Dp) -> Unit) {
    if (estilo == null) { control(modifier.scale(escala), ControllerBaseSize); return }
    val t = ReglasTenue.tamanoDp(escala).dp
    Box(modifier.size(ControllerBaseSize), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalEstiloTenue provides estilo) { control(Modifier.requiredSize(t), t) }
    }
}

/**
 * Controles en pantalla del mundo abierto (extraído de WorldMapScreen.kt para reducir su
 * tamaño): vals de layout (escala/padding según orientación), botón "Salir del apocalipsis"
 * y la fila inferior de controles (D-pad/joystick de movimiento o conducción + el MISMO
 * diamante Xbox A/B/X/Y a pie y conduciendo). Es una extensión de [BoxScope] porque usa `align`.
 * MVVM: solo observa `uiState` y emite intenciones al VM.
 * TOMBSTONE (2026-07-12): el "mantener Y 3 s → menú de TELETRANSPORTE" (`yButtonHoldJob`) se
 * RETIRÓ a petición del dueño — el teletransporte tiene su propio botón en el menú Mapa. NO
 * recrear ESE menú en Y. 🆕 2026-07-13 (también petición del dueño): mantener Y (~450 ms, a
 * pie) ahora abre el INVENTARIO del mapa (paridad con interiores) — es un uso distinto, no el
 * teletransporte; el toque corto de Y (al soltar) sigue siendo subir/bajar del auto.
 *
 * @param optionsExpanded si el menú de Opciones está abierto (desplaza el control de la
 *   derecha a la izquierda — en horizontal Y en vertical — para no taparlo).
 * @param tenues solo en el mundo 3D: los controles se dibujan casi transparentes y se apagan sin tocarlos.
 * @param adentroDelCoche cámara en primera persona manejando: la palanca se encima con el tablero y va todavía más tenue.
 */
@Composable
fun BoxScope.WorldMapControls(
    uiState: WorldMapState,
    viewModel: WorldMapViewModel,
    optionsExpanded: Boolean,
    tenues: ControlesTenues? = null,
    adentroDelCoche: Boolean = false,
) {

    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    // Misma altura/escala que los controles de INTERIORES (ZombieHud): se igualaron
    // estos valores + systemBarsPadding para que los controles queden a la misma altura
    // en el mundo global y en los interiores.
    val maxScale = if (isPortrait) 0.95f else 1.3f
    val effectiveScale = uiState.controlsScale.coerceAtMost(maxScale)
    val sidePadding = if (isPortrait) 8.dp else 32.dp
    val bottomPadding = if (isPortrait) 32.dp else 20.dp

    // Al abrir el menú de Opciones/Mapa (arriba a la derecha), sus entradas se extienden
    // hacia abajo y chocan con el control de la derecha (D-pad/diamante). Desplazamos ese
    // control hacia la izquierda mientras el menú está abierto para que el usuario pueda
    // usar el menú (con su scroll) sin que tape los botones. 🆕 2026-07-12: aplica TAMBIÉN
    // en VERTICAL (antes solo horizontal; en vertical el menú se encimaba con A/B/X/Y).
    val rightCtrlShift by animateDpAsState(
        targetValue = when {
            optionsExpanded && !isPortrait -> (-150).dp
            optionsExpanded && isPortrait -> (-120).dp
            else -> 0.dp
        },
        label = "rightCtrlShift"
    )
    val rightShiftMod = Modifier.offset(x = rightCtrlShift)
    val layout = uiState.controlsLayout
    val moveScale = effectiveScale * layout.movement.scale
    val actionScale = effectiveScale * layout.actions.scale
    val en3d = tenues != null
    val fuerzaPalanca = if (adentroDelCoche) 0.5f else 1f
    val estiloMover = tenues?.let { remember(it, fuerzaPalanca, layout.movement.opacity) { EstiloTenue(it, fuerzaPalanca, !ReglasTenue.seAtenua(layout.movement.opacity)) } }
    val estiloBotones = tenues?.let { remember(it, layout.actions.opacity) { EstiloTenue(it, 1f, !ReglasTenue.seAtenua(layout.actions.opacity)) } }

    if (uiState.globalZombieMode) {
        androidx.compose.material3.Button(
            onClick = { viewModel.exitGlobalZombieMode() },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.Red),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 110.dp)
        ) {
            androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_exit_apocalypse), color = androidx.compose.ui.graphics.Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
    }

    if (!uiState.isDesignerMode && !uiState.showInteriorDebugOverlay) { // Oculta joystick y botones en modo diseñador y al editar el Debug Interiores
        Row(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = bottomPadding, start = sidePadding, end = sidePadding).systemBarsPadding(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (uiState.isDriving) {
            // D-pad de conducción: SOLO gira (IZQ/DER). Arriba/abajo quedan inertes
            // a propósito — gas y freno viven únicamente en el diamante PS4.
            val drivingDpad = @Composable { m: Modifier ->
                // Respeta la preferencia de control: JOYSTICK = joystick de dirección (izq/der);
                // D-pad = flechitas. Gas/freno siempre en el diamante A/B/X/Y (drivingActions).
                ControlConTamano(estiloMover, moveScale, m.controlSlot(layout.movement, en3d)) { mod, t ->
                  if (uiState.controlType == ControlType.JOYSTICK)
                    VehicleJoystickController(
                        modifier = mod, tamano = t,
                        onSteerLeft = { viewModel.steerLeft(it) },
                        onSteerRight = { viewModel.steerRight(it) },
                        onSteerAmount = { viewModel.steerAmount(it) },
                        onDirection = { x, y -> viewModel.driveStick(x, y) }
                    )
                  else
                    VehicleDPadController(
                        modifier = mod, tamano = t,
                        onUp = { /* sin uso en conducción */ },
                        onDown = { /* sin uso en conducción */ },
                        onLeft = { viewModel.steerLeft(it) },
                        onRight = { viewModel.steerRight(it) }
                    )
                }
            }
            // MISMO diamante Xbox que a pie (control unificado, 2026-07-03):
            // Y SALIR del coche · A gas · B freno · X freno de mano.
            // 🆕 2026-07-12: se RETIRÓ el "mantener Y 3 s → menú de teletransporte" (petición del
            // dueño): el teletransporte ya tiene su propio botón en el menú Mapa. NO recrearlo.
            val drivingActions = @Composable { m: Modifier ->
                ControlConTamano(estiloBotones, actionScale, m.controlSlot(layout.actions, en3d)) { mod, t ->
                    VehicleActionButtonsController(
                        modifier = mod, tamano = t,
                        onAccelerate = { viewModel.accelerate(it) },
                        onBrake = { viewModel.brake(it) },
                        onHandbrake = { viewModel.brake(it) },
                        onExit = { isPressed ->
                            if (isPressed) viewModel.onInteractButtonPressed()
                        },
                        onHorn = { viewModel.honkHorn() }
                    )
                }
            }
            // El control de la DERECHA (segundo) recibe el desplazamiento.
            if (uiState.swapControls) { drivingActions(Modifier); drivingDpad(rightShiftMod) } else { drivingDpad(Modifier); drivingActions(rightShiftMod) }
        } else {
                // 🆕 (2026-07-26) GATILLOS L1/L2/R1/R2 (estilo "Neón Arcade" del modo pelea).
                // OPTATIVOS y APAGADOS de fábrica: en el mundo abierto TODAVÍA no tienen acción,
                // así que quien no los prenda en Ajustes → Interfaz no ve ningún botón nuevo y el
                // HUD queda EXACTAMENTE como estaba. Cuando se les dé función, se conecta onPress.
                val shoulders = @Composable { isLeft: Boolean ->
                    if (uiState.showShoulderButtons) {
                        NeonTriggerPair(
                            isLeft = isLeft,
                            modifier = Modifier.scale(effectiveScale),
                            // Sin acción a propósito (ver NeonButton.kt): no es un bug.
                            onPress = { },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                val movementComponent = @Composable { m: Modifier ->
                    // `m` (el desplazamiento por el menú de Opciones) va en la COLUMNA, no en el
                    // control: así los gatillos se mueven CON él. Con los gatillos apagados la
                    // columna envuelve un único hijo → el layout queda igual que antes.
                    Column(modifier = m.controlSlot(layout.movement, en3d), horizontalAlignment = Alignment.CenterHorizontally) {
                        shoulders(!uiState.swapControls)
                        if (uiState.controlType == ControlType.DPAD) {
                            ControlConTamano(estiloMover, moveScale) { mod, t -> DPadController(modifier = mod, tamano = t, onDirectionPressed = { direction ->
                                if (uiState.mapProvider.isLocalWorld) {
                                    val angle = when (direction) {
                                        Direction.UP -> PI / 2.0
                                        Direction.DOWN -> -PI / 2.0
                                        Direction.LEFT -> PI
                                        Direction.RIGHT -> 0.0
                                    }
                                    viewModel.moveCharacterByAngle(viewModel.anguloDeMundo(angle))
                                } else viewModel.moveCharacter(direction)
                            }) }
                        } else {
                            ControlConTamano(estiloMover, moveScale) { mod, t -> JoystickController(modifier = mod, tamano = t, onRelease = { viewModel.palancaAPie3d(1f) }, onFuerza = { viewModel.palancaAPie3d(it) }, onMove = { angle ->
                                viewModel.moveCharacterByAngle(viewModel.anguloDeMundo(angle))
                            }) }
                        }
                    }
                }
                // 🆕 2026-07-13: Y a pie tiene DOS usos — toque corto (al SOLTAR) = subir al
                // auto; MANTENER ~450 ms = abrir el INVENTARIO del mapa (paridad con interiores).
                val yScope = rememberCoroutineScope()
                var yHoldJob by remember { mutableStateOf<Job?>(null) }
                var yPressedAtMs by remember { mutableStateOf(0L) }
                var xHoldJob by remember { mutableStateOf<Job?>(null) }
                val actionComponent = @Composable { m: Modifier ->
                  Column(modifier = m.controlSlot(layout.actions, en3d), horizontalAlignment = Alignment.CenterHorizontally) {
                    shoulders(uiState.swapControls)
                    // t20: pista de la acción de Y cuando hay un coche al alcance.
                    val pistaDeCoche = @Composable { lugar: Modifier ->
                        if (uiState.nearCar && !uiState.isDriving) androidx.compose.material3.Text(
                            stringResource(ovh.gabrielhuav.pow.R.string.ctx_board_car),
                            color = androidx.compose.ui.graphics.Color.White,
                            fontSize = 12.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            modifier = lugar
                                .background(androidx.compose.ui.graphics.Color(0xCC1A1A22), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    // En 3D la pista va pegada a la Y y no ocupa alto: al aparecer no empuja los botones ni la palanca.
                    val arribaDeY = ControllerBaseSize / 2 - ReglasTenue.tamanoDp(actionScale).dp * (ReglasTenue.PASO + ReglasTenue.BOTON / 2f) - 4.dp
                    pistaDeCoche(if (en3d) Modifier.requiredHeight(0.dp).wrapContentHeight(Alignment.Bottom, unbounded = true).offset(y = arribaDeY) else Modifier)
                    ControlConTamano(estiloBotones, actionScale) { mod, t ->
                      if (estiloBotones != null && !uiState.showWastedScreen) BotonSaltar3d(viewModel.motor3d, estiloBotones, t, aLaDerecha = uiState.swapControls)
                      ActionButtonsController(
                        modifier = mod, tamano = t,
                        onActionChanged = { action, isPressed ->
                            if (action == GameAction.X) {
                                xHoldJob?.cancel()
                                if (isPressed) {
                                    viewModel.handleInteraction()
                                    // t02: mantener X empuja a los zombis pegados (como el empujón de Project Zomboid).
                                    xHoldJob = yScope.launch {
                                        delay(X_HOLD_SHOVE_MS)
                                        viewModel.shoveNearbyZombies()
                                    }
                                }
                            }
                            if (action == GameAction.Y) {
                                if (isPressed) {
                                    yPressedAtMs = System.currentTimeMillis()
                                    yHoldJob?.cancel()
                                    yHoldJob = yScope.launch {
                                        delay(Y_HOLD_INVENTORY_MS)
                                        viewModel.toggleWorldInventory(true)
                                    }
                                } else {
                                    yHoldJob?.cancel()
                                    if (System.currentTimeMillis() - yPressedAtMs < Y_HOLD_INVENTORY_MS) {
                                        viewModel.onInteractButtonPressed()
                                    }
                                }
                            }
                            viewModel.updateActionState(action, isPressed)
                        },
                      )
                    }
                  }
                }
                // El control de la DERECHA (segundo) recibe el desplazamiento.
                if (uiState.swapControls) { actionComponent(Modifier); movementComponent(rightShiftMod) } else { movementComponent(Modifier); actionComponent(rightShiftMod) }
            }
        }
    }
}
