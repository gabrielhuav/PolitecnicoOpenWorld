package ovh.gabrielhuav.pow.domain.models.campaign

import ovh.gabrielhuav.pow.domain.models.campaign.mission3.Mission3

/** Reglas puras de la campaña: sin estado y sin Android, para poder probarlas solas. */
object CampaignRules {

    /**
     * ¿Con este objetivo activo toca encender la escolta de la Misión 1 al estar junto a la ENCB?
     *
     * Solo con los dos objetivos de la M1 que llevan a ella. Sin esta condición (D-08), al cargar
     * cualquier partida cerca de la ENCB la escolta sustituía el objetivo que hubiera.
     *
     * Se decide por el objetivo y no por «M1 completada»: el objetivo va en el guardado y vale también
     * al rejugar la M1, cuando ya está completada.
     */
    fun armsMission1Escort(objectiveId: String?): Boolean =
        objectiveId == MissionCatalog.IR_ENCB.id || objectiveId == MissionCatalog.ESCOLTAR_PRANKEDY.id

    /**
     * ¿Una sesión de interiores que arranca en la ENCB es el asalto de la Misión 3 (infectados y evidencia)?
     *
     * No importa en cuál de sus salas arranque: al cargar una partida guardada en un laboratorio se entra por
     * él y no por el lobby (D-09). La excepción es `ir_encb`: ahí se está rejugando la exploración de la M1.
     */
    fun isMission3Assault(mission3Phase: Int, startsInEncb: Boolean, objectiveId: String?): Boolean =
        startsInEncb && mission3Phase == Mission3.PHASE_ASSAULT && objectiveId != MissionCatalog.IR_ENCB.id

    /**
     * Estado de la puerta del fondo del laboratorio 2, la que saca al cómic de la M1. En el asalto está cerrada
     * aunque la llave ya se probara en la M1: cruzarla reiniciaba la M3 y volvía a la escolta (D-07).
     */
    fun encbExitDoor(mission3Assault: Boolean, labKeyFound: Boolean): EncbExitDoor = when {
        mission3Assault -> EncbExitDoor.CLOSED_BY_ASSAULT
        !labKeyFound -> EncbExitDoor.NEEDS_KEY
        else -> EncbExitDoor.OPEN
    }
}

enum class EncbExitDoor { OPEN, NEEDS_KEY, CLOSED_BY_ASSAULT }
