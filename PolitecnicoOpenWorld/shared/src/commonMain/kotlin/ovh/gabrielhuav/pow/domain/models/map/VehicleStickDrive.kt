package ovh.gabrielhuav.pow.domain.models.map

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

// Conducción por dirección: el joystick indica HACIA DÓNDE quiere ir el coche en la pantalla (arriba = sube, derecha =
// va a la derecha) y el coche gira solo hacia ese rumbo y acelera. Antes el joystick solo daba izquierda/derecha al
// volante y en la vista isométrica "arriba" no subía el coche. Reglas puras; el bucle del juego las aplica.

/** Pedales y volante que resultan de la dirección del joystick en este tick. */
data class StickDriveInput(
    val gas: Boolean,
    val brake: Boolean,
    val steerLeft: Boolean,
    val steerRight: Boolean,
    val steerAmount: Float,
    val steerBoost: Float = 1f,
)

object VehicleStickDrive {
    /** Por debajo de esta fuerza (0..1) el joystick se considera suelto. */
    const val DEADZONE = 0.3f

    /** Diferencia de rumbo bajo la cual no se corrige el volante (evita zigzag). */
    const val HOLD_DEGREES = 3f

    /** Con el objetivo más atrás que esto, el coche frena (o da la vuelta si ya está parado) en vez de acelerar. */
    const val BRAKE_BEHIND_DEGREES = 100f

    /** Diferencia a la que el volante gira a fondo. */
    private const val FULL_LOCK_DEGREES = 40f
    private const val MIN_STEER = 0.35f

    /** Velocidad (unidad del juego) por encima de la cual frenar tiene sentido antes de dar la vuelta. */
    private const val MOVING_SPEED = 2e-6

    /** Si el objetivo queda a más de esto y el coche va despacio, pivota en su sitio (sin gas) hasta encararlo. */
    const val PIVOT_DEGREES = 60f
    private const val PIVOT_SPEED = 3e-6
    private const val PIVOT_BOOST = 6f

    private val SQRT_TWO = sqrt(2.0)

    /**
     * Rumbo del mundo (0 = norte, horario) que corresponde a empujar el joystick hacia (x derecha, y abajo) en pantalla.
     * En la vista isométrica la pantalla está girada 45° y el eje vertical comprimido a la mitad (2:1); en la vista
     * norte-arriba (OpenStreetMap) arriba es el norte.
     */
    fun targetHeading(x: Float, y: Float, isometric: Boolean): Float? {
        if (sqrt(x * x + y * y) < DEADZONE) return null
        val east: Double
        val north: Double
        if (isometric) {
            val horizontal = x.toDouble()
            val vertical = -2.0 * y
            east = (horizontal + vertical) / SQRT_TWO
            north = (vertical - horizontal) / SQRT_TWO
        } else {
            east = x.toDouble()
            north = -y.toDouble()
        }
        val degrees = atan2(east, north) * 180.0 / PI
        return (((degrees % 360.0) + 360.0) % 360.0).toFloat()
    }

    /** Diferencia con signo (-180..180] entre el rumbo objetivo y el actual. */
    fun headingDifference(target: Float, current: Float): Float {
        var diff = (target - current) % 360f
        if (diff > 180f) diff -= 360f
        if (diff <= -180f) diff += 360f
        return diff
    }

    /** `null` si el joystick está suelto (entonces mandan los botones como siempre). */
    fun input(x: Float, y: Float, isometric: Boolean, currentRotation: Float, speed: Double): StickDriveInput? {
        val target = targetHeading(x, y, isometric) ?: return null
        val diff = headingDifference(target, currentRotation)
        val behind = abs(diff) > BRAKE_BEHIND_DEGREES
        val braking = behind && speed > MOVING_SPEED
        // En reversa el volante gira al revés (VehicleDriving), así que se compensa para que el coche siga yendo al objetivo.
        val wantsRight = if (speed < 0.0) diff < 0f else diff > 0f
        val steering = abs(diff) > HOLD_DEGREES
        // Casi parado y con el objetivo atravesado o detrás: primero se encara (sin gas) y después se acelera. Antes el coche
        // avanzaba mientras giraba despacio y se iba en la dirección contraria a la que empujabas el joystick.
        val pivoting = !braking && abs(diff) > PIVOT_DEGREES && abs(speed) < PIVOT_SPEED
        return StickDriveInput(
            gas = !braking && !pivoting,
            brake = braking,
            steerLeft = steering && !wantsRight,
            steerRight = steering && wantsRight,
            steerAmount = if (pivoting) 1f else (abs(diff) / FULL_LOCK_DEGREES).coerceIn(MIN_STEER, 1f),
            steerBoost = if (pivoting) PIVOT_BOOST else 1f,
        )
    }
}
