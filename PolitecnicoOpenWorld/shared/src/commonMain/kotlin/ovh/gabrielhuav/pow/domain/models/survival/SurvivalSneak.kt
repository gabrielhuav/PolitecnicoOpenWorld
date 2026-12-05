package ovh.gabrielhuav.pow.domain.models.survival

/**
 * Sigilo (como "agacharse" de Project Zomboid): caminando agachado los zombis te ven desde mucho menos lejos y tus pasos no
 * hacen ruido. Correr o ir en coche lo cancela. Reglas puras; el estado vive en el ViewModel y no se guarda.
 */
object SneakRules {
    /** Multiplicador de la distancia a la que un zombi ve al jugador agachado (se combina con clima y noche). */
    const val VISION_FACTOR = 0.45

    /** Agachado se camina más despacio (como en Zomboid). */
    const val STEP_FACTOR = 0.6

    fun stepFactor(sneaking: Boolean, running: Boolean, driving: Boolean): Double =
        if (active(sneaking, running, driving)) STEP_FACTOR else 1.0

    /** Agachado de verdad: lo pidió el jugador y no corre ni conduce. */
    fun active(sneaking: Boolean, running: Boolean, driving: Boolean): Boolean = sneaking && !running && !driving

    fun sightFactor(sneaking: Boolean, running: Boolean, driving: Boolean): Double =
        if (active(sneaking, running, driving)) VISION_FACTOR else 1.0

    /** Los pasos suenan salvo agachado. */
    fun stepsMakeNoise(sneaking: Boolean, running: Boolean, driving: Boolean): Boolean = !active(sneaking, running, driving)
}
