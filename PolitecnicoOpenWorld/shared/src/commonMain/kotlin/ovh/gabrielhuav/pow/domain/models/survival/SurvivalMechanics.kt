package ovh.gabrielhuav.pow.domain.models.survival

import kotlin.math.abs

// Batería del coche (t25, tanda 3): se gasta con el motor en marcha y el coche parado (luces y arranque) y se recarga rodando.
// Sin batería el motor no responde. Se cambia gastando una refacción. Reglas puras. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

object BatteryRules {
    const val MAX = 100.0
    /** Por paso del bucle de conducción (~30 pasos/s): parado se gasta ~0,18 por segundo (unos 9 min de batería llena). */
    const val IDLE_DRAIN_PER_TICK = 0.006
    /** Rodando a más de [CHARGE_FROM_FRACTION] de la velocidad máxima se recarga ~0,09 por segundo. */
    const val CHARGE_PER_TICK = 0.003
    const val CHARGE_FROM_FRACTION = 0.2
    /** Refacciones que cuesta cambiar la batería. */
    const val PARTS_TO_REPLACE = 1

    fun isDead(battery: Double): Boolean = battery <= 0.0

    /** Batería tras un paso a [speed] (con signo) sobre [maxSpeed]: parado se gasta, rodando se recarga. */
    fun step(battery: Double, speed: Double, maxSpeed: Double): Double {
        if (maxSpeed <= 0.0) return battery
        val fraction = (abs(speed) / maxSpeed).coerceIn(0.0, 1.0)
        val next = if (fraction >= CHARGE_FROM_FRACTION) battery + CHARGE_PER_TICK else battery - IDLE_DRAIN_PER_TICK
        return next.coerceIn(0.0, MAX)
    }

    fun canReplace(battery: Double, parts: Int): Boolean = battery < MAX && parts >= PARTS_TO_REPLACE

    fun replaced(): Double = MAX

    fun sanitized(battery: Double): Double = if (battery.isNaN()) MAX else battery.coerceIn(0.0, MAX)
}
