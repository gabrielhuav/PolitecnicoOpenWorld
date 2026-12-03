package ovh.gabrielhuav.pow.domain.models.map

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

// Paso puro de velocidad y rumbo del coche del jugador (antes inline en WorldMapViewModel.startGameLoop, t37).
// No toca calles, NPC ni colisiones: eso sigue en el game loop. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

/** Entradas del conductor y restricciones de la escena para un tick. */
data class DriveInput(
    val gas: Boolean,
    val brake: Boolean,
    val steerLeft: Boolean,
    val steerRight: Boolean,
    /** Prankedy sube al coche: no avanza ni frena hasta que suba. */
    val holdForBoarding: Boolean = false,
    /** Cerca de la ESCOM en la escolta: solo reversa. */
    val reverseOnly: Boolean = false,
    /** Cuánto se mueve el volante (0..1): el joystick es analógico; los botones siempre mandan 1. */
    val steerAmount: Float = 1f,
    /** Multiplica el giro (>1 = pivotar casi parado para encarar rápido el rumbo que pide el joystick). */
    val steerBoost: Float = 1f,
)

data class DriveState(val speed: Double, val rotationDegrees: Float)

object VehicleDriving {
    private const val STEER_DEGREES_PER_TICK = 2f
    /** Con el coche casi parado el volante gira poco (más lento que en marcha), pero algo para poder zafarse. */
    private const val STEER_MIN_FRACTION = 0.35
    /** Velocidad (fracción de la máxima) a partir de la cual el volante responde al 100 % (antes de endurecerse). */
    private const val STEER_FULL_AT = 0.2
    /** A velocidad máxima el volante cierra hasta este tanto menos (para no volcar en recta). */
    private const val STEER_HIGH_SPEED_LOSS = 0.4
    private const val GAS_FALLOFF = 0.75
    private const val REVERSE_FRACTION = 2.0

    /** Cuánto gira el volante este tick: escala con la velocidad, como un coche de verdad. */
    fun steerDegrees(speed: Double, maxSpeed: Double): Float {
        if (maxSpeed <= 0.0) return STEER_DEGREES_PER_TICK
        val ratio = (abs(speed) / maxSpeed).coerceIn(0.0, 1.0)
        val response = STEER_MIN_FRACTION + (1.0 - STEER_MIN_FRACTION) * (ratio / STEER_FULL_AT).coerceAtMost(1.0)
        val highSpeed = 1.0 - STEER_HIGH_SPEED_LOSS * ratio
        return (STEER_DEGREES_PER_TICK * response * highSpeed).toFloat()
    }

    /**
     * Factor que convierte un avance en grados de latitud en grados de longitud a esa [latitudeDegrees]: un grado de
     * longitud mide menos que uno de latitud, así que el avance este/oeste se divide entre cos(lat).
     */
    fun longitudeScale(latitudeDegrees: Double): Double = 1.0 / cos(latitudeDegrees * PI / 180.0)

    fun step(
        state: DriveState,
        input: DriveInput,
        maxSpeed: Double,
        acceleration: Double,
        brakingFriction: Double,
    ): DriveState {
        var speed = if (input.holdForBoarding) 0.0 else state.speed
        var rotation = state.rotationDegrees
        if (input.steerLeft || input.steerRight) {
            val dir = if (speed >= 0) 1f else -1f
            val degrees = steerDegrees(speed, maxSpeed) * input.steerAmount.coerceIn(0f, 1f) * input.steerBoost.coerceAtLeast(1f)
            if (input.steerLeft) rotation -= degrees * dir
            if (input.steerRight) rotation += degrees * dir
        }
        if (input.gas && !input.holdForBoarding && !input.reverseOnly) {
            val ratio = (speed / maxSpeed).coerceIn(0.0, 1.0)
            // Cuesta más llegar al 100 %.
            speed = (speed + acceleration * (1.0 - ratio * GAS_FALLOFF)).coerceAtMost(maxSpeed)
        } else if (input.brake && !input.holdForBoarding) {
            speed -= brakingFriction
            if (speed < -maxSpeed / REVERSE_FRACTION) speed = -maxSpeed / REVERSE_FRACTION
        } else {
            if (speed > 0) speed = (speed - acceleration / 2).coerceAtLeast(0.0)
            if (speed < 0) speed = (speed + acceleration / 2).coerceAtMost(0.0)
        }
        if (input.reverseOnly && speed > 0.0) speed = 0.0
        return DriveState(speed, rotation)
    }
}
