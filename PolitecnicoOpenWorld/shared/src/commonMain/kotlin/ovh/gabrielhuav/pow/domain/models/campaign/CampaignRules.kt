package ovh.gabrielhuav.pow.domain.models.campaign

/** Reglas puras de la campaña: sin estado y sin Android, para poder probarlas solas. */
object CampaignRules {

    /**
     * ¿Con este objetivo activo toca encender la escolta de la Misión 1 al estar junto a la ENCB?
     *
     * Solo con los dos objetivos de la M1 que llevan a ella. Sin esta condición (D-08), al cargar
     * cualquier partida cerca de la ENCB la escolta sustituía el objetivo que hubiera.
     *
     * Se decide por el objetivo y no por «M1 completada»: el objetivo va en el guardado, vale también
     * al rejugar la M1, y las misiones completadas se heredan entre partidas nuevas (D-29).
     */
    fun armsMission1Escort(objectiveId: String?): Boolean =
        objectiveId == MissionCatalog.IR_ENCB.id || objectiveId == MissionCatalog.ESCOLTAR_PRANKEDY.id
}
