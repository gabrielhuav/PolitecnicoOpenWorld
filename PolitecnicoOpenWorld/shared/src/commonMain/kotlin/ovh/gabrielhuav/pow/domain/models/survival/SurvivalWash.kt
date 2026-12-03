package ovh.gabrielhuav.pow.domain.models.survival

// Mugre del cuerpo y la ropa (t25, tanda 3): sube al matar zombis y al estar cerca de cadáveres, la lluvia la lava poco a poco y
// el agua del barril la quita de golpe. Mucha mugre ensucia más rápido las heridas. Reglas puras.
// Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

object GrimeRules {
    const val MAX = 100.0
    /** Mugre que deja matar a un zombi (sangre y vísceras). */
    const val PER_KILL = 8.0
    /** Mugre por segundo con un cadáver a la vista. */
    const val PER_CORPSE_SECOND = 0.2
    /** Lo que lava la lluvia por segundo a la intemperie. */
    const val RAIN_CLEAN_PER_SECOND = 0.15
    /** Lo que quita lavarse con agua del barril y los tragos que cuesta. */
    const val WASH_AMOUNT = 50.0
    const val WASH_SIPS = 1
    /** Desde aquí se dice que andas sucio. */
    const val DIRTY_AT = 50.0
    /** Alcance al barril (~7 m) y distancia a la que un cadáver ensucia (~4 m), en grados de latitud. */
    const val BARREL_NEAR_DEG = 0.00007
    const val CORPSE_NEAR_DEG = 0.000036
    /** Con la mugre al máximo, la suciedad de las heridas sube esta vez más rápido. */
    const val WOUND_FACTOR_MAX = 1.5

    /** Mugre tras [seconds]: sube junto a cadáveres y baja bajo la lluvia (el cadáver pesa más). */
    fun step(grime: Double, rainExposed: Boolean, corpseNear: Boolean, seconds: Double): Double {
        val delta = (if (corpseNear) PER_CORPSE_SECOND else 0.0) - (if (rainExposed) RAIN_CLEAN_PER_SECOND else 0.0)
        return (grime + delta * seconds).coerceIn(0.0, MAX)
    }

    fun afterKill(grime: Double): Double = (grime + PER_KILL).coerceAtMost(MAX)

    /** Multiplicador del tiempo con que sube la suciedad de una herida (1,0 limpio, hasta [WOUND_FACTOR_MAX]). */
    fun woundFactor(grime: Double): Double = 1.0 + (sanitized(grime) / MAX) * (WOUND_FACTOR_MAX - 1.0)

    fun isDirty(grime: Double): Boolean = grime >= DIRTY_AT

    fun canWash(grime: Double, sips: Int): Boolean = grime > 0.0 && sips >= WASH_SIPS

    fun wash(grime: Double): Double = (grime - WASH_AMOUNT).coerceAtLeast(0.0)

    fun sanitized(grime: Double): Double = if (grime.isNaN()) 0.0 else grime.coerceIn(0.0, MAX)
}
