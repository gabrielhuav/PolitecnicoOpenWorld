package ovh.gabrielhuav.pow.domain.models.streetfighter

/** Reglas puras de la segunda vida Presidenta ↔ Yoalli. */
object SfMetamorphosis {

    data class Plan(
        val powerState: SfFighterState,
        val targetId: SfFighterId,
    )

    /**
     * Ambos jefes se transforman una sola vez al llegar a 25% de vida y únicamente en ronda 2.
     * [SfFighter.metamorphosed] impide Presidenta→Yoalli→Presidenta en la misma pelea.
     */
    fun planFor(fighter: SfFighter, roundNumber: Int): Plan? {
        if (fighter.metamorphosed || fighter.metamorphosing) return null
        // 🆕 (2026-11-30, decisión del dueño) Titán del Bienestar → Alebrije Espiritual: en
        // CUALQUIER ronda, la primera vez que se le acaba la vida. Revive como Alebrije con la vida
        // llena y lo sigue siendo en las rondas siguientes; en una pelea nueva vuelve a ser Titán.
        if (fighter.id == SfFighterId.TITAN_BIENESTAR) {
            return if (fighter.hitPoints <= 0) {
                Plan(powerState = SfFighterState.BONUS_POWER_2, targetId = SfFighterId.ALEBRIJE_ESPIRITUAL)
            } else {
                null
            }
        }
        // 🆕 (2026-11-30) Militar Futurista → Infección Biomédica: mismas reglas que el Titán.
        if (fighter.id == SfFighterId.MILITAR_FUTURISTA) {
            return if (fighter.hitPoints <= 0) {
                Plan(powerState = SfFighterState.BONUS_POWER_2, targetId = SfFighterId.INFECCION_BIOMEDICA)
            } else {
                null
            }
        }
        // 🆕 (2026-12-01) Cuauhtli → Guerrero Mictlán: mismas reglas que el Titán.
        if (fighter.id == SfFighterId.CUAUHTLI) {
            return if (fighter.hitPoints <= 0) {
                Plan(powerState = SfFighterState.BONUS_POWER_2, targetId = SfFighterId.GUERRERO_MICTLAN)
            } else {
                null
            }
        }
        // 🆕 (2026-11-30) Espía Asiática → CEO: mismas reglas que el Titán.
        if (fighter.id == SfFighterId.ESPIA_ASIATICA) {
            return if (fighter.hitPoints <= 0) {
                Plan(powerState = SfFighterState.BONUS_POWER_2, targetId = SfFighterId.CEO)
            } else {
                null
            }
        }
        if (roundNumber != 2) return null
        if (fighter.hitPoints > SfConstants.HEALTH_MAX_HIT_POINTS / 4) return null
        return when (fighter.id) {
            SfFighterId.LA_PRESIDENTA -> Plan(
                powerState = SfFighterState.BONUS_POWER_11,
                targetId = SfFighterId.YOALLI_EHECATL,
            )
            SfFighterId.YOALLI_EHECATL -> Plan(
                powerState = SfFighterState.BONUS_POWER_10,
                targetId = SfFighterId.LA_PRESIDENTA,
            )
            else -> null
        }
    }

    fun isTransformationPower(id: SfFighterId, state: SfFighterState): Boolean =
        (id == SfFighterId.LA_PRESIDENTA && state == SfFighterState.BONUS_POWER_11) ||
            (id == SfFighterId.YOALLI_EHECATL && state == SfFighterState.BONUS_POWER_10) ||
            (id == SfFighterId.TITAN_BIENESTAR && state == SfFighterState.BONUS_POWER_2) ||
            (id == SfFighterId.ESPIA_ASIATICA && state == SfFighterState.BONUS_POWER_2) ||
            (id == SfFighterId.MILITAR_FUTURISTA && state == SfFighterState.BONUS_POWER_2) ||
            (id == SfFighterId.CUAUHTLI && state == SfFighterState.BONUS_POWER_2)
}
