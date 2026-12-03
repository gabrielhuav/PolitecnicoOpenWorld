package ovh.gabrielhuav.pow.domain.models.survival

/**
 * Intoxicación (como en Project Zomboid): comer comida cruda o beber agua sucia sin hervir sacia un poco, pero con
 * riesgo de enfermar; mientras dura, el hambre y la sed caen más rápido (vómito). Cocinar y hervir siguen siendo lo seguro.
 * Reglas puras; el reloj de la enfermedad vive en el ViewModel y no se guarda.
 */
object PoisonRules {
    const val DURATION_MS = 90_000L

    /** Lo que sacia comer una pieza cruda o beber un poco de agua sucia (menos que cocinarlas). */
    const val RAW_RESTORE = 25.0
    const val DIRTY_RESTORE = 20.0

    /** Probabilidad base de enfermar; cada nivel de Cocina la baja [RISK_PER_COOK_LEVEL] hasta un mínimo. */
    const val RAW_RISK = 0.6
    const val DIRTY_RISK = 0.5
    const val RISK_PER_COOK_LEVEL = 0.05
    const val MIN_RISK = 0.15

    /** Con el estómago así de lleno ya no se come ni se bebe. */
    const val NOT_HUNGRY_AT = 90.0

    /** Pérdida extra por segundo mientras se está intoxicado. */
    const val HUNGER_DRAIN_PER_SECOND = 0.4
    const val THIRST_DRAIN_PER_SECOND = 0.5

    fun rawRisk(cookLevel: Int): Double = risk(RAW_RISK, cookLevel)

    fun dirtyRisk(cookLevel: Int): Double = risk(DIRTY_RISK, cookLevel)

    private fun risk(base: Double, cookLevel: Int): Double =
        (base - RISK_PER_COOK_LEVEL * cookLevel.coerceIn(0, SkillRules.MAX_LEVEL)).coerceAtLeast(MIN_RISK)

    /** `roll` es un número al azar en [0, 1): se enferma si cae por debajo del riesgo. */
    fun sickens(roll: Double, risk: Double): Boolean = roll < risk

    fun canEatRaw(pack: SurvivalPack, needs: SurvivalNeeds): Boolean = pack.cruda > 0 && needs.hunger < NOT_HUNGRY_AT

    fun canDrinkDirty(pack: SurvivalPack, needs: SurvivalNeeds): Boolean = pack.sucia > 0 && needs.thirst < NOT_HUNGRY_AT

    fun eatRaw(pack: SurvivalPack, needs: SurvivalNeeds): Pair<SurvivalPack, SurvivalNeeds> =
        pack.copy(cruda = (pack.cruda - 1).coerceAtLeast(0)) to needs.copy(hunger = (needs.hunger + RAW_RESTORE).coerceAtMost(100.0))

    fun drinkDirty(pack: SurvivalPack, needs: SurvivalNeeds): Pair<SurvivalPack, SurvivalNeeds> =
        pack.copy(sucia = (pack.sucia - 1).coerceAtLeast(0)) to needs.copy(thirst = (needs.thirst + DIRTY_RESTORE).coerceAtMost(100.0))

    fun isSick(leftMs: Long): Boolean = leftMs > 0L

    /** Tiempo de enfermedad que queda tras `deltaMs` (nunca baja de 0). */
    fun tick(leftMs: Long, deltaMs: Long): Long = (leftMs - deltaMs.coerceAtLeast(0L)).coerceAtLeast(0L)

    /** Necesidades tras `seconds` de intoxicación: el hambre y la sed caen sin bajar de 0. */
    fun drain(needs: SurvivalNeeds, seconds: Double): SurvivalNeeds = needs.copy(
        hunger = (needs.hunger - HUNGER_DRAIN_PER_SECOND * seconds).coerceAtLeast(0.0),
        thirst = (needs.thirst - THIRST_DRAIN_PER_SECOND * seconds).coerceAtLeast(0.0),
    )
}
