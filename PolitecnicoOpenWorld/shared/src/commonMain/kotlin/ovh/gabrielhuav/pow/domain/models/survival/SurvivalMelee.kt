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

    /** Retroceso del golpe original (estilo CLÁSICO, antes del cambio): ~8 m. */
    const val CLASSIC_KNOCKBACK_DEG = 0.00007

    /** Radio de contacto del estilo Zomboid (t93): un NPC hostil solo hace daño pegado al jugador (~2 m; antes ~6,7 m). */
    const val CONTACT_RADIUS_DEG = 0.000018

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
    fun knockedTo(lat: Double, lon: Double, fromLat: Double, fromLon: Double, deg: Double = KNOCKBACK_DEG): Pair<Double, Double> {
        val dLat = lat - fromLat
        val dLon = lon - fromLon
        val d = sqrt(dLat * dLat + dLon * dLon)
        if (d < 1e-9) return lat to lon
        return (lat + dLat / d * deg) to (lon + dLon / d * deg)
    }

    /** Tiempo en el suelo tras un derribo; un pisotón lo mantiene tumbado mientras dure. */
    const val DOWN_MS = 2500L

    /** Un golpe contundente que quita al menos esta fracción de la vida máxima del zombi lo derriba. */
    const val DOWN_DAMAGE_FRACTION = 0.5f

    /** Solo el arma contundente tumba (como en Zomboid): palo, bate y palo con clavos; ni puños ni cuchillo. */
    fun isBlunt(weapon: WeaponKind): Boolean = when (weapon) {
        WeaponKind.PALO, WeaponKind.BATE, WeaponKind.PALO_CLAVOS, WeaponKind.MARTILLO, WeaponKind.PALANCA, WeaponKind.SARTEN -> true
        WeaponKind.PUNOS, WeaponKind.CUCHILLO, WeaponKind.PISTOLA, WeaponKind.ESCOPETA, WeaponKind.HACHA, WeaponKind.MACHETE -> false
    }

    /** El pisotón a un zombi caído multiplica el daño del golpe. */
    const val STOMP_FACTOR = 2f

    fun knocksDown(weapon: WeaponKind, damage: Float, maxHealth: Float): Boolean =
        isBlunt(weapon) && maxHealth > 0f && damage >= maxHealth * DOWN_DAMAGE_FRACTION

    fun stompDamage(damage: Float): Float = damage * STOMP_FACTOR

    /** Golpe por la espalda de un zombi en pie: daño x1,5 (el pisotón, x2, manda si está en el suelo). */
    const val BACK_FACTOR = 1.5f

    /** El jugador está detrás del zombi si queda del lado contrario al que mira (solo hay izquierda/derecha). */
    fun fromBehind(zombieFacingRight: Boolean, zombieLon: Double, playerLon: Double): Boolean =
        if (zombieFacingRight) playerLon < zombieLon else playerLon > zombieLon

    fun backDamage(damage: Float): Float = damage * BACK_FACTOR

    fun downedUntil(nowMs: Long): Long = nowMs + DOWN_MS

    fun isDown(nowMs: Long, untilMs: Long): Boolean = nowMs < untilMs

    fun staggerUntil(nowMs: Long): Long = nowMs + STAGGER_MS

    fun isStaggered(nowMs: Long, untilMs: Long): Boolean = nowMs < untilMs
}
