package ovh.gabrielhuav.pow.features.map_exterior.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.Direction
import ovh.gabrielhuav.pow.ui.components.ActionButton
import ovh.gabrielhuav.pow.ui.components.ControllerBaseSize
import ovh.gabrielhuav.pow.ui.components.CruzTenue
import ovh.gabrielhuav.pow.ui.components.EstiloTenue
import ovh.gabrielhuav.pow.ui.components.JoystickController
import ovh.gabrielhuav.pow.ui.components.LocalEstiloTenue
import ovh.gabrielhuav.pow.ui.components.ReglasTenue
import ovh.gabrielhuav.pow.ui.components.aroTenue
import ovh.gabrielhuav.pow.ui.components.avisaToque
import ovh.gabrielhuav.pow.ui.components.botonTenue
import ovh.gabrielhuav.pow.ui.components.detectHoldEvent
import ovh.gabrielhuav.pow.ui.components.letraTenue
import ovh.gabrielhuav.pow.ui.components.perillaTenue
import ovh.gabrielhuav.pow.ui.components.rememberInputFeedback
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.GameAction
import kotlin.math.roundToInt
import kotlin.math.sqrt
import ovh.gabrielhuav.pow.ui.components.IconoPow



// ==========================================
// JOYSTICK DE CONDUCCIÓN (solo dirige IZQ/DER)
// ==========================================
// Variante del joystick para el MODO MANEJO: el eje X dirige (izquierda/derecha) llamando a
// steerLeft/steerRight (press/release). Arriba/abajo no se usan (gas/freno viven en el diamante
// A/B/X/Y). Así el modo conducción también respeta la preferencia de JOYSTICK (antes solo D-pad).
@Composable
fun VehicleJoystickController(
    modifier: Modifier = Modifier,
    backgroundAlpha: Float = 0.4f,
    onSteerLeft: (Boolean) -> Unit,
    onSteerRight: (Boolean) -> Unit,
    onSteerAmount: (Float) -> Unit = {},
    /** Diámetro; de él salen el pulgar y el recorrido. */
    tamano: Dp = ControllerBaseSize,
    /** Si se da, el joystick manda la DIRECCIÓN en pantalla (x, y de -1 a 1) y no gira el volante izq/der. */
    onDirection: ((Float, Float) -> Unit)? = null
) {
    var offset by remember { mutableStateOf(Offset.Zero) }
    // Estado de dirección actual, para emitir press/release solo en los cambios.
    var steering by remember { mutableStateOf(0) } // -1 izq, 0 centro, +1 der
    val feedback = rememberInputFeedback()
    val estilo = LocalEstiloTenue.current

    fun setSteer(dir: Int) {
        if (dir == steering) return
        // Suelta la dirección anterior y presiona la nueva.
        if (steering < 0) onSteerLeft(false)
        if (steering > 0) onSteerRight(false)
        if (dir < 0) onSteerLeft(true)
        if (dir > 0) onSteerRight(true)
        if (dir != 0) feedback.tap()
        steering = dir
    }

    Box(
        modifier = modifier
            .size(tamano)
            .clip(CircleShape)
            .then(
                if (estilo != null) Modifier.aroTenue(estilo).avisaToque(estilo.controles)
                else Modifier.background(Color.Black.copy(alpha = backgroundAlpha.coerceIn(0f, 1f)))
            )
            .pointerInput(Unit) {
                val deadzone = 10.dp.toPx()
                // Posición ABSOLUTA respecto al centro (antes se acumulaba el arrastre y se perdía el primer tramo del
                // toque, así que el volante respondía tarde) y volante analógico: más lejos del centro, más giro.
                fun steerFrom(position: Offset) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val raw = position - center
                    val maxRadius = (size.width / 2f) * (1f - PERILLA_VOLANTE)
                    val distance = sqrt(raw.x * raw.x + raw.y * raw.y)
                    offset = if (distance > maxRadius) raw * (maxRadius / distance) else raw
                    if (onDirection != null) {
                        onDirection(offset.x / maxRadius, offset.y / maxRadius)
                        return
                    }
                    val span = (maxRadius - deadzone).coerceAtLeast(1f)
                    val amount = ((kotlin.math.abs(offset.x) - deadzone) / span).coerceIn(0f, 1f)
                    onSteerAmount(0.35f + 0.65f * amount)
                    setSteer(if (offset.x < -deadzone) -1 else if (offset.x > deadzone) 1 else 0)
                }
                fun release() { offset = Offset.Zero; setSteer(0); onSteerAmount(1f); onDirection?.invoke(0f, 0f) }
                // Responde DESDE EL PRIMER TOQUE (antes detectDragGestures esperaba a que el dedo se moviera ~8 dp, así que
                // apoyar el pulgar en una dirección sin arrastrar no hacía nada) y sigue al dedo hasta soltarlo.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    // `finally`: si el control desaparece con el dedo puesto (bajarse del coche), no se queda apretado.
                    try {
                        steerFrom(down.position)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            steerFrom(change.position)
                        }
                    } finally {
                        release()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
                .size(tamano * PERILLA_VOLANTE)
                .then(
                    if (estilo != null) Modifier.perillaTenue(estilo, offset != Offset.Zero)
                    else Modifier.clip(CircleShape).background(Color.DarkGray.copy(alpha = 0.8f))
                )
        )
    }
}

/** El pulgar mide esta fracción del control: los 48 de 180 de siempre. */
private const val PERILLA_VOLANTE = 48f / 180f

// ==========================================
// CONTROL DIRECCIONAL (D-PAD)
// ==========================================
@Composable
fun DPadController(
    modifier: Modifier = Modifier,
    // Agregamos opacidad como parámetro para conectarlo al menú
    backgroundAlpha: Float = 0.6f,
    /** Diámetro de la cruz en el mundo 3D; en los demás mapas siempre es el de fábrica. */
    tamano: Dp = ControllerBaseSize,
    onDirectionPressed: (Direction) -> Unit
) {
    if (LocalEstiloTenue.current != null) {
        val t = tamano * ReglasTenue.BOTON
        CruzTenue(
            tamano, modifier,
            arriba = { DPadButton(Icons.Default.KeyboardArrowUp, t) { onDirectionPressed(Direction.UP) } },
            izquierda = { DPadButton(Icons.Default.KeyboardArrowLeft, t) { onDirectionPressed(Direction.LEFT) } },
            derecha = { DPadButton(Icons.Default.KeyboardArrowRight, t) { onDirectionPressed(Direction.RIGHT) } },
            abajo = { DPadButton(Icons.Default.KeyboardArrowDown, t) { onDirectionPressed(Direction.DOWN) } },
        )
        return
    }
    Box(
        modifier = modifier
            .size(ControllerBaseSize) // uso de constante
            .clip(CircleShape)
            // se usa COERCEIN para seguridad
            .background(Color.Black.copy(alpha = backgroundAlpha.coerceIn(0f, 1f))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DPadButton(icon = Icons.Default.KeyboardArrowUp, onClick = { onDirectionPressed(Direction.UP) })
            Row {
                DPadButton(icon = Icons.Default.KeyboardArrowLeft, onClick = { onDirectionPressed(Direction.LEFT) })
                Spacer(modifier = Modifier.size(48.dp))
                DPadButton(icon = Icons.Default.KeyboardArrowRight, onClick = { onDirectionPressed(Direction.RIGHT) })
            }
            DPadButton(icon = Icons.Default.KeyboardArrowDown, onClick = { onDirectionPressed(Direction.DOWN) })
        }
    }
}

@Composable
private fun DPadButton(icon: ImageVector, tamano: Dp = 48.dp, onClick: () -> Unit) {
    val feedback = rememberInputFeedback()
    var pressed by remember { mutableStateOf(false) }
    val estilo = LocalEstiloTenue.current
    if (estilo != null) {
        FlechaTenue(estilo, icon, tamano, pressed, Modifier.repeatingClickable(onPress = { p -> pressed = p; if (p) feedback.tap() }, onClick = onClick))
        return
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .scale(if (pressed) 0.88f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.DarkGray.copy(alpha = if (pressed) 1f else 0.8f))
            .repeatingClickable(
                onPress = { p -> pressed = p; if (p) feedback.tap() },
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
    }
}

// ==========================================
// BOTONES DE ACCIÓN (XBOX STYLE) — MODO A PIE
// ==========================================


// ==========================================
// CONTROLES DE VEHÍCULO (MODO CONDUCCIÓN — MISMO DIAMANTE XBOX QUE A PIE)
// ==========================================
//
// UN SOLO CONTROL para todo el juego: el diamante de conducción usa las MISMAS letras,
// colores, tamaños y posiciones Xbox (Y arriba · X izquierda · B derecha · A abajo) que el
// modo a pie (ActionButtonsController), reutilizando el MISMO composable ActionButton.
// (Antes era un diamante estilo PS4 con símbolos △ ○ ✕ □; se unificó a Xbox — 2026-07-03.)
//
// Mapeo:
//   D-pad → ARRIBA: gas · ABAJO: freno · IZQUIERDA/DERECHA: girar.
//   Diamante → Y (arriba): SALIR (mantener → teletransporte) · A (abajo): gas ·
//              B (derecha): freno · X (izquierda): freno de mano.
//
// Nota: gas/freno están disponibles tanto en el D-pad como en el diamante
// (redundancia intencional para poder conducir con cualquier mano).

@Composable
fun VehicleDPadController(
    modifier: Modifier = Modifier,
    backgroundAlpha: Float = 0.6f,
    /** Diámetro de la cruz en el mundo 3D; en los demás mapas siempre es el de fábrica. */
    tamano: Dp = ControllerBaseSize,
    onUp: (Boolean) -> Unit,      // gas
    onDown: (Boolean) -> Unit,    // freno
    onLeft: (Boolean) -> Unit,    // girar izquierda
    onRight: (Boolean) -> Unit    // girar derecha
) {
    if (LocalEstiloTenue.current != null) {
        val t = tamano * ReglasTenue.BOTON
        CruzTenue(
            tamano, modifier,
            arriba = { VehicleDpadButton(Icons.Default.KeyboardArrowUp, t, onUp) },
            izquierda = { VehicleDpadButton(Icons.Default.KeyboardArrowLeft, t, onLeft) },
            derecha = { VehicleDpadButton(Icons.Default.KeyboardArrowRight, t, onRight) },
            abajo = { VehicleDpadButton(Icons.Default.KeyboardArrowDown, t, onDown) },
        )
        return
    }
    Box(
        modifier = modifier
            .size(ControllerBaseSize)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = backgroundAlpha.coerceIn(0f, 1f))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            VehicleDpadButton(icon = Icons.Default.KeyboardArrowUp, onHold = onUp)
            Row {
                VehicleDpadButton(icon = Icons.Default.KeyboardArrowLeft, onHold = onLeft)
                Spacer(modifier = Modifier.size(48.dp))
                VehicleDpadButton(icon = Icons.Default.KeyboardArrowRight, onHold = onRight)
            }
            VehicleDpadButton(icon = Icons.Default.KeyboardArrowDown, onHold = onDown)
        }
    }
}

@Composable
private fun VehicleDpadButton(icon: ImageVector, tamano: Dp = 48.dp, onHold: (Boolean) -> Unit) {
    val feedback = rememberInputFeedback()
    var pressed by remember { mutableStateOf(false) }
    val estilo = LocalEstiloTenue.current
    if (estilo != null) {
        FlechaTenue(estilo, icon, tamano, pressed, Modifier.detectHoldEvent { p ->
            pressed = p
            if (p) feedback.tap()
            onHold(p)
        })
        return
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .scale(if (pressed) 0.88f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.DarkGray.copy(alpha = if (pressed) 1f else 0.8f))
            .detectHoldEvent { isPressed -> // press/release (no repetición discreta)
                pressed = isPressed
                if (isPressed) feedback.tap()
                onHold(isPressed)
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
    }
}

/** Una flecha de la cruz en el mundo 3D: disco tenue con la punta en blanco; se toca en al menos 48 dp. */
@Composable
private fun FlechaTenue(estilo: EstiloTenue, icono: ImageVector, tamano: Dp, apretada: Boolean, toque: Modifier) {
    Box(
        Modifier.requiredSize(ReglasTenue.toqueDp(tamano.value).dp).avisaToque(estilo.controles).then(toque)
            .botonTenue(estilo, Color(0xFF4A4454), tamano, apretada),
        contentAlignment = Alignment.Center,
    ) { Icon(icono, null, Modifier.requiredSize(tamano * 0.8f).letraTenue(estilo), Color.White) }
}

@Composable
fun VehicleActionButtonsController(
    modifier: Modifier = Modifier,
    backgroundAlpha: Float = 0.6f,
    /** Diámetro del diamante en el mundo 3D; en los demás mapas siempre es el de fábrica. */
    tamano: Dp = ControllerBaseSize,
    onAccelerate: (Boolean) -> Unit,  // A (abajo) — gas
    onBrake: (Boolean) -> Unit,       // B (derecha) — freno
    onHandbrake: (Boolean) -> Unit,   // X (izquierda) — freno de mano
    onExit: (Boolean) -> Unit,        // Y (arriba) — salir (mantener → menú teletransporte)
    onHorn: () -> Unit = {}           // Centro — claxon / bocina
) {
    if (LocalEstiloTenue.current != null) {
        val t = tamano * ReglasTenue.BOTON
        CruzTenue(
            tamano, modifier,
            arriba = { ActionButton("Y", Color(0xFFF1C40F), t, onHoldEvent = onExit) },
            izquierda = { ActionButton("X", Color(0xFF3498DB), t, onHoldEvent = onHandbrake) },
            derecha = { ActionButton("B", Color(0xFFE74C3C), t, onHoldEvent = onBrake) },
            abajo = { ActionButton("A", Color(0xFF2ECC71), t, onHoldEvent = onAccelerate) },
            centro = { ActionButton("📢", Color(0xFFE67E22), t * 0.85f, IconoPow.MEGAFONO) { if (it) onHorn() } },
        )
        return
    }
    Box(
        modifier = modifier
            .size(ControllerBaseSize)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = backgroundAlpha.coerceIn(0f, 1f))),
        contentAlignment = Alignment.Center
    ) {
        // MISMO diamante Xbox que a pie (mismas letras/colores/posiciones, mismo ActionButton):
        // solo cambia QUÉ HACE cada botón al conducir.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Y arriba — SALIR (amarillo, igual que a pie)
            ActionButton(text = "Y", color = Color(0xFFF1C40F), onHoldEvent = onExit)

            Row(verticalAlignment = Alignment.CenterVertically) {
                // X izquierda — FRENO DE MANO (azul, igual que a pie)
                ActionButton(text = "X", color = Color(0xFF3498DB), onHoldEvent = onHandbrake)

                // Centro — CLAXON (naranja, con icono 📢)
                ActionButton(
                    text = "📢",
                    icono = IconoPow.MEGAFONO,
                    color = Color(0xFFE67E22),
                    onHoldEvent = { isPressed ->
                        if (isPressed) onHorn()
                    }
                )

                // B derecha — FRENO (rojo, igual que a pie)
                ActionButton(text = "B", color = Color(0xFFE74C3C), onHoldEvent = onBrake)
            }

            // A abajo — GAS (verde, igual que a pie)
            ActionButton(text = "A", color = Color(0xFF2ECC71), onHoldEvent = onAccelerate)
        }
    }
}

// ==========================================
// MODIFICADORES
// ==========================================
// Este código permite que al mantener apretado, la acción se repita cada X milisegundos
fun Modifier.repeatingClickable(
    initialDelay: Long = 10,
    delayBetweenClicks: Long = 40, // 40ms = ~25 fps de actualización de movimiento
    onPress: (Boolean) -> Unit = {},
    onClick: () -> Unit
): Modifier = composed {
    val currentClickListener by rememberUpdatedState(onClick)
    val currentPressListener by rememberUpdatedState(onPress)
    val coroutineScope = rememberCoroutineScope()
    var job: Job? by remember { mutableStateOf(null) }

    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            currentPressListener(true)
            job = coroutineScope.launch {
                currentClickListener() // Disparo inicial
                delay(initialDelay)
                while (true) {
                    currentClickListener() // Disparo continuo
                    delay(delayBetweenClicks)
                }
            }
            try {
                waitForUpOrCancellation()
            } finally {
                job?.cancel() // Se detiene cuando sueltas el dedo (o se cancela el gesto)
                currentPressListener(false)
            }
        }
    }
}

// ==========================================
// WIDGET DE COORDENADAS (X / Y / Z)
// ==========================================
// Muestra la posición actual del jugador. Reusable por el mundo global y los interiores.
//   X / Y = coordenadas (lon/lat en global, píxeles/normalizado en interiores).
//   Z     = "dónde está": GLOBAL en el mundo abierto, o el nombre de la sala en interiores.
// Se activa/desactiva en Ajustes → Interfaz.
// IMPORTANTE: se dibuja como un CHIP DE UNA SOLA LÍNEA con el MISMO estilo/tamaño que los demás
// widgets de Interfaz (CacheChip): mismo fondo, forma, padding, punto y tipografía, para que todos
// los widgets queden uniformes (antes era un bloque de 3 líneas, más alto que el resto).
@Composable
fun CoordsWidget(
    x: String,
    y: String,
    z: String,
    modifier: Modifier = Modifier
) {
    // Compacto para acercar su ANCHO al de los demás chips de Interfaz (tiene 3 valores → siempre algo
    // más ancho, pero con fuente 10sp + padding/espaciado reducidos queda mucho más angosto).
    Row(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF7FD1FF)))
        // UNA SOLA LÍNEA (sin wrap): así no se parte en 2 líneas desiguales como antes; igual que
        // los demás chips de Interfaz, que tampoco se envuelven.
        Text(
            text = "X $x Y $y Z $z",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}