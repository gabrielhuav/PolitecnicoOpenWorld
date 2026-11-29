package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

// Reacción visual a los golpes en la vista isométrica (t90): un destello rojo corto al bajar la vida y, al morir, una
// caída de lado seguida de un fundido. Reglas puras (sin estado): el tiempo lo lleva IsoTrack. No hay cuadros de
// caída en las hojas, así que el cuerpo tumbado es el cuadro de reposo girado 90° sobre los pies.

object IsoHitRules {
    /** Duración del destello rojo tras recibir daño. */
    const val HURT_FLASH_MS = 220L

    /** Tiempo que tarda el cuerpo en caer del todo (de pie → tumbado). */
    const val FALL_MS = 320L

    /** Cuándo empieza y cuánto dura el fundido, contados desde la muerte. */
    const val FADE_START_MS = 450L
    const val FADE_MS = 650L

    /** Opacidad mínima del cuerpo: un cadáver que persista no desaparece del todo. */
    const val MIN_ALPHA = 0.3f

    /** Avance de la caída 0..1 a [sinceDeathMs] de la muerte (-1 = no está muriendo → 0). */
    fun fallProgress(sinceDeathMs: Long): Float =
        if (sinceDeathMs < 0L) 0f else (sinceDeathMs.toFloat() / FALL_MS).coerceIn(0f, 1f)

    /** Opacidad 1..[MIN_ALPHA] a [sinceDeathMs] de la muerte (-1 = no está muriendo → 1). */
    fun fadeAlpha(sinceDeathMs: Long): Float {
        if (sinceDeathMs < FADE_START_MS) return 1f
        val t = ((sinceDeathMs - FADE_START_MS).toFloat() / FADE_MS).coerceIn(0f, 1f)
        return 1f - t * (1f - MIN_ALPHA)
    }

    /** True si el daño fue hace menos de [HURT_FLASH_MS]: [hurtUntilMs] es el fin del destello. */
    fun isHurt(nowMs: Long, hurtUntilMs: Long): Boolean = nowMs < hurtUntilMs

    /** Embiste del zombi vivo junto al jugador (sin hoja de ataque): a esta distancia empieza, en metros. */
    const val LUNGE_RANGE_M = 2.5f

    /** Cada [LUNGE_PERIOD_MS] hay un empujón de [LUNGE_ACTIVE_MS]; se desplaza [LUNGE_SHIFT_M] y se inclina [LUNGE_TILT_DEGREES]. */
    const val LUNGE_PERIOD_MS = 800L
    const val LUNGE_ACTIVE_MS = 300L
    const val LUNGE_SHIFT_M = 0.35f
    const val LUNGE_TILT_DEGREES = 8f

    /** Pulso 0..1 del embiste en [nowMs]; [seed] desfasa a cada zombi para que no vayan al compás. */
    fun lungePulse(nowMs: Long, seed: Int): Float {
        val phase = ((nowMs + (seed and 0x3FF)) % LUNGE_PERIOD_MS)
        if (phase >= LUNGE_ACTIVE_MS) return 0f
        val t = phase.toFloat() / LUNGE_ACTIVE_MS
        return if (t < 0.5f) t * 2f else (1f - t) * 2f
    }

    /** La vida bajó de forma apreciable entre dos cuadros. */
    fun tookDamage(previous: Float, current: Float): Boolean = previous >= 0f && current < previous - 0.01f
}
