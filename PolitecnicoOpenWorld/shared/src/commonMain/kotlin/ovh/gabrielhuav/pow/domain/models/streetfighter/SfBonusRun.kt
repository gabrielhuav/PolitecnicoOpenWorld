package ovh.gabrielhuav.pow.domain.models.streetfighter

/**
 * Una partida de bonus stage en curso, como MÁQUINA DE ESTADOS PURA e inmutable (sin Android,
 * sin reloj de pared). El ViewModel solo le pasa el `dt` de cada tick y los golpes que conectan.
 *
 * ⚠️ El tiempo se acumula con `dt` de los ticks (no se compara contra un reloj absoluto), así que
 * pausar o minimizar el juego —que detiene los ticks— no consume tiempo del bonus.
 */
data class SfBonusRun(
    val kind: SfBonusKind,
    val target: SfBonusTarget,
    val timeLimitMs: Long,
    val elapsedMs: Long = 0L,
    val hits: Int = 0,
    /** Dificultad base del arcade: fija la velocidad del vaivén de los blancos colgados. */
    val base: SfCpuDifficulty = SfCpuDifficulty.NORMAL,
) {
    val remainingMs: Long get() = (timeLimitMs - elapsedMs).coerceAtLeast(0L)

    /** Termina al destruir el blanco o al agotarse el tiempo. */
    val finished: Boolean get() = target.destroyed || elapsedMs >= timeLimitMs

    /**
     * Avanza el reloj [dtMs] (no pasa del límite) y corre la caja del blanco según su vaivén (la
     * impresora no se mueve). No hace nada si ya terminó.
     */
    fun tick(dtMs: Long): SfBonusRun {
        if (finished) return this
        val e = (elapsedMs + dtMs).coerceAtMost(timeLimitMs)
        return copy(elapsedMs = e, target = target.copy(box = SfBonusRules.targetBoxAt(kind, base, e)))
    }

    /** Aplica un golpe de [damage] al blanco. No hace nada si ya terminó. */
    fun applyHit(damage: Int, now: Long): SfBonusRun =
        if (finished) this else copy(target = target.hit(damage, now), hits = hits + 1)

    /**
     * Resultado final, o null mientras siga en juego. Puntaje 0..1 (por ahora el de la IMPRESORA,
     * que es el único bonus implementado): destruida = 0.5 + 0.5 × fracción de tiempo restante;
     * sin destruir = 0.5 × fracción de daño. La nota sale de [SfBonusRules.grade].
     */
    fun result(): SfBonusResult? {
        if (!finished) return null
        val destroyed = target.destroyed
        val score = if (destroyed) {
            0.5f + 0.5f * (remainingMs.toFloat() / timeLimitMs.toFloat())
        } else {
            0.5f * target.damagedFraction
        }
        return SfBonusResult(
            kind = kind,
            grade = SfBonusRules.grade(score),
            score = score,
            destroyed = destroyed,
            remainingMs = remainingMs,
            damagedFraction = target.damagedFraction,
        )
    }

    companion object {
        /** Arma una partida nueva con la vida y el tiempo que marca la dificultad [base] del arcade. */
        fun start(kind: SfBonusKind, base: SfCpuDifficulty): SfBonusRun = SfBonusRun(
            kind = kind,
            target = SfBonusTarget(
                box = SfBonusRules.targetBox(kind),
                hp = SfBonusRules.targetHp(kind, base),
                hpMax = SfBonusRules.targetHp(kind, base),
            ),
            timeLimitMs = SfBonusRules.timeLimitMs(kind, base),
            base = base,
        )
    }
}

/** Resultado de un bonus terminado. */
data class SfBonusResult(
    val kind: SfBonusKind,
    val grade: SfBonusGrade,
    val score: Float,
    val destroyed: Boolean,
    val remainingMs: Long,
    val damagedFraction: Float,
)

/** Foto de solo lectura que el renderer dibuja (campo `bonusVisual` de `SfSceneState`). */
data class SfBonusVisual(
    val kind: SfBonusKind,
    val target: SfBonusTarget,
    val remainingMs: Long,
    val timeLimitMs: Long,
    val hits: Int,
    /** Ángulo actual del vaivén (grados); 0 si el blanco no cuelga. */
    val swingDeg: Float = 0f,
)

fun SfBonusRun.visual(): SfBonusVisual = SfBonusVisual(
    kind = kind,
    target = target,
    remainingMs = remainingMs,
    timeLimitMs = timeLimitMs,
    hits = hits,
    swingDeg = SfBonusRules.swing(kind, base, elapsedMs).angleDeg,
)

/** Detección de golpes contra un [SfBonusTarget]: cruce de cajas en coordenadas de mundo. */
object SfBonusHit {
    /** ¿La caja de golpe del jugador (ya en mundo) toca el blanco? */
    fun attackTouches(attackBox: SfBox, target: SfBonusTarget): Boolean = attackBox.overlaps(target.box)

    /** ¿La caja de un proyectil (ya en mundo) toca el blanco? */
    fun fireballTouches(fireballBoxWorld: SfBox, target: SfBonusTarget): Boolean =
        fireballBoxWorld.overlaps(target.box)
}
