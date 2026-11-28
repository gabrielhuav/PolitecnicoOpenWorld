package ovh.gabrielhuav.pow.domain.models.survival

import kotlin.math.sqrt

/**
 * Reglas puras del golpe cuerpo a cuerpo al estilo Project Zomboid: solo se golpea lo que está al frente,
 * el golpe empuja un poco al zombi (no lo teletransporta) y lo hace tambalear un instante.
 */
object MeleeRules {
    /** Se admite hasta ~110° del eje de mirada (coseno mínimo); lo claramente a la espalda no se golpea. */
    const val FRONT_MIN_COS = -0.35

    /** Retroceso de un zombi golpeado que sigue en pie (~3 m, antes ~8 m). */
    const val KNOCKBACK_DEG = 0.00003

    /** Mientras tambalea el zombi no avanza ni muerde. */
    const val STAGGER_MS = 600L

    /** ¿El objetivo está delante? El estado solo guarda izquierda/derecha, así que el frente es ese semiplano ampliado. */
    fun inFront(facingRight: Boolean, dLat: Double, dLon: Double): Boolean {
        val dist = sqrt(dLat * dLat + dLon * dLon)
        if (dist < 1e-9) return true
        val axis = if (facingRight) dLon else -dLon
        return axis / dist >= FRONT_MIN_COS
    }

    /** Posición de un zombi empujado `KNOCKBACK_DEG` lejos del jugador; sin dirección conocida se queda donde está. */
    fun knockedTo(lat: Double, lon: Double, fromLat: Double, fromLon: Double): Pair<Double, Double> {
        val dLat = lat - fromLat
        val dLon = lon - fromLon
        val d = sqrt(dLat * dLat + dLon * dLon)
        if (d < 1e-9) return lat to lon
        return (lat + dLat / d * KNOCKBACK_DEG) to (lon + dLon / d * KNOCKBACK_DEG)
    }

    fun staggerUntil(nowMs: Long): Long = nowMs + STAGGER_MS

    fun isStaggered(nowMs: Long, untilMs: Long): Boolean = nowMs < untilMs
}
