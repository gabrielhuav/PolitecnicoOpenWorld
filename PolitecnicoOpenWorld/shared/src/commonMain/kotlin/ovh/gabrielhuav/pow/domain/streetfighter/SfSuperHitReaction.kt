package ovh.gabrielhuav.pow.domain.streetfighter

import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterState

/** Voz de Alexis Syntaxis al recibir un golpe especial limpio. */
object SfSuperHitReaction {

    const val COOLDOWN_MS = 3000L

    fun deberiaSonar(
        defensor: SfFighterId,
        esGolpeEspecial: Boolean,
        bloqueado: Boolean,
        ahora: Long,
        ultimaVezMs: Long,
    ): Boolean {
        if (defensor != SfFighterId.ALEXIS_SYNTAXIS || !esGolpeEspecial || bloqueado) return false
        // El reloj de juego vuelve a 0 en cada pelea, así que una marca mayor que
        // "ahora" es de una pelea anterior: ya no hay cooldown pendiente.
        if (ahora < ultimaVezMs) return true
        return ahora - ultimaVezMs >= COOLDOWN_MS
    }

    fun esEstadoEspecial(state: SfFighterState): Boolean = state in ESTADOS_ESPECIALES

    private val ESTADOS_ESPECIALES: Set<SfFighterState> = setOf(
        SfFighterState.SUPER_ART,
        SfFighterState.FATALITY,
        SfFighterState.SPECIAL_1_LIGHT,
        SfFighterState.SPECIAL_1_MEDIUM,
        SfFighterState.SPECIAL_1_HEAVY,
        SfFighterState.BONUS_POWER_1,
        SfFighterState.BONUS_POWER_2,
        SfFighterState.BONUS_POWER_3,
        SfFighterState.BONUS_POWER_4,
        SfFighterState.BONUS_POWER_5,
        SfFighterState.BONUS_POWER_6,
        SfFighterState.BONUS_POWER_7,
        SfFighterState.BONUS_POWER_8,
        SfFighterState.BONUS_POWER_9,
        SfFighterState.BONUS_POWER_10,
        SfFighterState.BONUS_POWER_11,
    )
}
