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
    /** Dificultad base del arcade: fija la velocidad del vaivén, la ventana del combo y la lluvia. */
    val base: SfCpuDifficulty = SfCpuDifficulty.NORMAL,
    /** Golpes seguidos en curso (el combo del costal), el mejor de la partida y el daño total hecho. */
    val combo: Int = 0,
    val bestCombo: Int = 0,
    val totalDamage: Int = 0,
    /** Tiempo de partida del último golpe (-1 = ninguno): con él se sabe si el combo sigue vivo. */
    val lastHitElapsedMs: Long = -1L,
    /** Hojas que caen (solo la LLUVIA DE EXÁMENES). */
    val rain: SfExamRain = SfExamRain(),
) {
    val remainingMs: Long get() = (timeLimitMs - elapsedMs).coerceAtLeast(0L)

    /** Termina al destruir el blanco o al agotarse el tiempo. */
    val finished: Boolean get() = target.destroyed || elapsedMs >= timeLimitMs

    /** El combo sigue vivo si el último golpe fue hace menos que la ventana de la dificultad. */
    val comboAlive: Boolean
        get() = lastHitElapsedMs >= 0L && elapsedMs - lastHitElapsedMs <= SfBonusRules.comboWindowMs(base)

    /**
     * Avanza el reloj [dtMs] (no pasa del límite), corre la caja del blanco según su vaivén y, en la
     * lluvia de exámenes, hace caer las hojas. No hace nada si ya terminó.
     */
    fun tick(dtMs: Long): SfBonusRun {
        if (finished) return this
        val e = (elapsedMs + dtMs).coerceAtMost(timeLimitMs)
        val moved = copy(elapsedMs = e, target = target.copy(box = SfBonusRules.targetBoxAt(kind, base, e)))
        return if (kind == SfBonusKind.EXAMENES) moved.copy(rain = rain.advance(e, e - elapsedMs, base)) else moved
    }

    /** Aplica un golpe de [damage] al blanco y actualiza el combo. No hace nada si ya terminó. */
    fun applyHit(damage: Int, now: Long): SfBonusRun {
        if (finished) return this
        val nextCombo = if (comboAlive) combo + 1 else 1
        return copy(
            target = target.hit(damage, now),
            hits = hits + 1,
            combo = nextCombo,
            bestCombo = maxOf(bestCombo, nextCombo),
            totalDamage = totalDamage + damage,
            lastHitElapsedMs = elapsedMs,
        )
    }

    /**
     * Un golpe del jugador con caja [attackBox] (en mundo). Devuelve la partida con el golpe aplicado, o
     * null si no tocó nada (o ya terminó). En la lluvia rompe las hojas que toca; en los demás bonus daña
     * el blanco.
     */
    fun hitByAttack(attackBox: SfBox, damage: Int, now: Long): SfBonusRun? {
        if (finished) return null
        return if (kind == SfBonusKind.EXAMENES) hitSheets(attackBox, damage) else {
            if (SfBonusHit.attackTouches(attackBox, target)) applyHit(damage, now) else null
        }
    }

    /** Igual que [hitByAttack] pero para la caja [fireballBox] de un proyectil (en mundo). */
    fun hitByFireball(fireballBox: SfBox, damage: Int, now: Long): SfBonusRun? {
        if (finished) return null
        return if (kind == SfBonusKind.EXAMENES) hitSheets(fireballBox, damage) else {
            if (SfBonusHit.fireballTouches(fireballBox, target)) applyHit(damage, now) else null
        }
    }

    private fun hitSheets(box: SfBox, damage: Int): SfBonusRun? {
        val next = rain.hit(box, elapsedMs)
        if (next.hits == rain.hits) return null
        return copy(rain = next, hits = hits + 1, totalDamage = totalDamage + damage)
    }

    /**
     * Caja que cubre el Súper Art (que no trae caja de golpe): en la lluvia toda la franja, para
     * romper todas las hojas en el aire; en los demás bonus, el blanco.
     */
    fun superBox(): SfBox = if (kind == SfBonusKind.EXAMENES) SfBonusRules.targetBox(kind) else target.box

    /**
     * Resultado final, o null mientras siga en juego. Puntaje 0..1 según el bonus:
     * - Impresora y piñata: destruida = 0.5 + 0.5 × fracción de tiempo restante; sin destruir = 0.5 × daño.
     * - Costal: 0.5 × min(1, combo máximo / 20) + 0.5 × min(1, daño total / 700).
     * - Lluvia de exámenes: puntos acertados / (acertados + perdidos), la dorada vale doble.
     * La nota sale de [SfBonusRules.grade].
     */
    fun result(): SfBonusResult? {
        if (!finished) return null
        val destroyed = target.destroyed
        val score = when (kind) {
            SfBonusKind.COSTAL ->
                0.5f * (bestCombo.toFloat() / SfBonusRules.COSTAL_COMBO_TARGET).coerceAtMost(1f) +
                    0.5f * (totalDamage.toFloat() / SfBonusRules.COSTAL_DAMAGE_TARGET).coerceAtMost(1f)
            SfBonusKind.EXAMENES -> rain.score
            SfBonusKind.IMPRESORA, SfBonusKind.PINATA ->
                if (destroyed) {
                    0.5f + 0.5f * (remainingMs.toFloat() / timeLimitMs.toFloat())
                } else {
                    0.5f * target.damagedFraction
                }
        }
        return SfBonusResult(
            kind = kind,
            grade = SfBonusRules.grade(score),
            score = score,
            destroyed = destroyed,
            remainingMs = remainingMs,
            damagedFraction = target.damagedFraction,
            bestCombo = bestCombo,
            totalDamage = totalDamage,
            sheetHits = rain.hits,
            sheetMisses = rain.misses,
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
    /** Combo máximo y daño total (costal) y hojas rotas/perdidas (lluvia de exámenes). */
    val bestCombo: Int = 0,
    val totalDamage: Int = 0,
    val sheetHits: Int = 0,
    val sheetMisses: Int = 0,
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
    /** Combo en curso (0 si ya expiró) y el mejor de la partida. */
    val combo: Int = 0,
    val bestCombo: Int = 0,
    /** Hojas de la lluvia de exámenes y sus contadores. */
    val sheets: List<SfExamSheet> = emptyList(),
    val sheetHits: Int = 0,
    val sheetMisses: Int = 0,
    /** El costal se rompe al terminar (nota S/A): el renderer muestra la ruptura antes del resultado. */
    val breaks: Boolean = false,
    /** Tiempo de juego en que terminó la partida (lo fija el ViewModel; -1 = sigue en curso). */
    val finishedAtMs: Long = -1L,
)

fun SfBonusRun.visual(): SfBonusVisual = SfBonusVisual(
    kind = kind,
    target = target,
    remainingMs = remainingMs,
    timeLimitMs = timeLimitMs,
    hits = hits,
    swingDeg = SfBonusRules.swing(kind, base, elapsedMs).angleDeg,
    combo = if (comboAlive) combo else 0,
    bestCombo = bestCombo,
    sheets = rain.sheets,
    sheetHits = rain.hits,
    sheetMisses = rain.misses,
    breaks = kind == SfBonusKind.COSTAL && result()?.grade?.let(SfBonusRules::grantsFullSuper) == true,
)

/** Detección de golpes contra un [SfBonusTarget]: cruce de cajas en coordenadas de mundo. */
object SfBonusHit {
    /** ¿La caja de golpe del jugador (ya en mundo) toca el blanco? */
    fun attackTouches(attackBox: SfBox, target: SfBonusTarget): Boolean = attackBox.overlaps(target.box)

    /** ¿La caja de un proyectil (ya en mundo) toca el blanco? */
    fun fireballTouches(fireballBoxWorld: SfBox, target: SfBonusTarget): Boolean =
        fireballBoxWorld.overlaps(target.box)
}
