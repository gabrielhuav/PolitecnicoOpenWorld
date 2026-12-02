package ovh.gabrielhuav.pow.domain.models.streetfighter

import kotlin.math.PI
import kotlin.math.sin

// BONUS STAGES del arcade (rondas de bonificación). Modelos PUROS: sin Android ni UI.
// ⚠️ NO confundir con los poderes bonus (BONUS_POWER_*, `bonusPowerCount`): esos son
// movimientos extra de cada peleador. Aquí "bonus stage" = ronda aparte entre peleas.
// Ver ROADMAP_3RD_STRIKE.md §4 y los docs de diseño de los bonus stages.

/**
 * Tipos de bonus stage, de FÁCIL a DIFÍCIL. [implemented] = ya existe jugable; los que no,
 * quedan en el calendario pero NO se disparan (así se activan uno a uno sin tocar el arcade).
 */
enum class SfBonusKind(val implemented: Boolean) {
    IMPRESORA(true),
    PINATA(true),
    COSTAL(false),
    EXAMENES(false),
    ;

    companion object {
        /** Tipo a partir del `name` guardado en la sesión; null si está vacío o es desconocido. */
        fun fromName(name: String): SfBonusKind? = entries.firstOrNull { it.name == name }
    }
}

/** Nota del bonus. S/A conceden el medidor de súper lleno en la siguiente pelea. */
enum class SfBonusGrade { S, A, B, C }

/** CALENDARIO: qué bonus va tras ganar cada pelea del arcade (final de cada grupo de rivales). */
object SfBonusSchedule {
    val AFTER_FIGHT: Map<Int, SfBonusKind> = mapOf(
        4 to SfBonusKind.IMPRESORA,
        6 to SfBonusKind.PINATA,
        10 to SfBonusKind.COSTAL,
        13 to SfBonusKind.EXAMENES,
    )

    /** Bonus a jugar tras ganar la pelea [step], o null si no hay (o aún no está implementado). */
    fun bonusAfterFight(step: Int): SfBonusKind? = AFTER_FIGHT[step]?.takeIf { it.implemented }
}

/**
 * Reglas y números del bonus. Todo son CONSTANTES AJUSTABLES jugando: el balance se afina
 * en dispositivo. `base` es la dificultad elegida del arcade (Fácil=BASICA, Medio=NORMAL,
 * Difícil=AVANZADA).
 */
object SfBonusRules {
    /** Cámara FIJA del bonus (el escenario no scrollea). */
    const val CAMERA_X = 449f
    const val CAMERA_Y = 17f

    /** Dónde nace el jugador (a la izquierda del blanco, mirando a la derecha). */
    const val PLAYER_START_X = 510f

    private const val STAGE_CENTER_X = SfConstants.STAGE_PADDING + SfConstants.STAGE_WIDTH / 2f

    fun timeLimitMs(kind: SfBonusKind, base: SfCpuDifficulty): Long = when (kind) {
        SfBonusKind.IMPRESORA -> when (base) {
            SfCpuDifficulty.BASICA -> 40_000L
            SfCpuDifficulty.NORMAL -> 30_000L
            else -> 25_000L
        }
        SfBonusKind.PINATA -> when (base) {
            SfCpuDifficulty.BASICA -> 30_000L
            SfCpuDifficulty.NORMAL -> 25_000L
            else -> 20_000L
        }
        else -> 30_000L // placeholder de los bonus aún no implementados
    }

    fun targetHp(kind: SfBonusKind, base: SfCpuDifficulty): Int = when (kind) {
        SfBonusKind.IMPRESORA -> when (base) {
            SfCpuDifficulty.BASICA -> 400
            SfCpuDifficulty.NORMAL -> 550
            else -> 700
        }
        SfBonusKind.PINATA -> when (base) {
            SfCpuDifficulty.BASICA -> 300
            SfCpuDifficulty.NORMAL -> 400
            else -> 500
        }
        else -> 550 // placeholder de los bonus aún no implementados
    }

    /**
     * Caja del blanco EN REPOSO, en coordenadas de MUNDO y centrada en el escenario. La impresora se
     * apoya en el piso; la piñata cuelga a la altura del torso/cabeza del jugador.
     */
    fun targetBox(kind: SfBonusKind): SfBox = when (kind) {
        SfBonusKind.IMPRESORA -> centeredOnFloor(width = 130f, height = 105f)
        SfBonusKind.PINATA -> SfBox(STAGE_CENTER_X - 35f, SfConstants.STAGE_FLOOR - 120f, 70f, 70f)
        else -> centeredOnFloor(width = 70f, height = 70f) // placeholder
    }

    /** Largo del péndulo de la piñata (de la punta de la cuerda al centro del cuerpo), en px de juego. */
    const val PINATA_ROPE_PX = 62f

    /** Ángulo máximo del vaivén de la piñata, en grados. */
    const val PINATA_SWING_DEG = 28f

    /** Periodo del vaivén en ms (0 = el blanco no se mueve). Más corto = más difícil. */
    fun swingPeriodMs(kind: SfBonusKind, base: SfCpuDifficulty): Long = when (kind) {
        SfBonusKind.PINATA -> when (base) {
            SfCpuDifficulty.BASICA -> 2_600L
            SfCpuDifficulty.NORMAL -> 2_200L
            else -> 1_800L
        }
        else -> 0L
    }

    /** Vaivén del blanco al tiempo [elapsedMs]: ángulo (para dibujar rotado) y desplazamiento horizontal. */
    fun swing(kind: SfBonusKind, base: SfCpuDifficulty, elapsedMs: Long): SfBonusSwing {
        val period = swingPeriodMs(kind, base)
        if (period <= 0L) return SfBonusSwing(0f, 0f)
        val angleDeg = PINATA_SWING_DEG * sin(2.0 * PI * elapsedMs / period).toFloat()
        val offsetX = PINATA_ROPE_PX * sin(angleDeg * PI / 180.0).toFloat()
        return SfBonusSwing(angleDeg, offsetX)
    }

    /** Caja del blanco en el instante [elapsedMs]: la de reposo, corrida por el vaivén. */
    fun targetBoxAt(kind: SfBonusKind, base: SfCpuDifficulty, elapsedMs: Long): SfBox {
        val rest = targetBox(kind)
        val offset = swing(kind, base, elapsedMs).offsetX
        return if (offset == 0f) rest else rest.copy(x = rest.x + offset)
    }

    /** Cuadro del atlas de la PIÑATA viva según la fase de daño: entera, con grieta, con hueco, casi rota. */
    fun pinataFrameKey(phase: Int): String = when {
        phase <= 0 -> "estado-1"
        phase <= 2 -> "estado-2"
        phase == 3 -> "estado-3"
        else -> "estado-4"
    }

    private fun centeredOnFloor(width: Float, height: Float) =
        SfBox(STAGE_CENTER_X - width / 2f, SfConstants.STAGE_FLOOR - height, width, height)

    /** Nota a partir de un puntaje 0..1. */
    fun grade(score: Float): SfBonusGrade = when {
        score >= 0.75f -> SfBonusGrade.S
        score >= 0.6f -> SfBonusGrade.A
        score >= 0.4f -> SfBonusGrade.B
        else -> SfBonusGrade.C
    }

    /**
     * Clave del cuadro del atlas de la IMPRESORA (`bonus_impresora.json`): en reposo alterna
     * `estado-1`/`estado-2` cada 500 ms; las fases de daño 1..4 son `estado-3..estado-6`; y
     * `destruida` cuando ya no tiene vida.
     */
    fun printerFrameKey(phase: Int, destroyed: Boolean, nowMs: Long): String = when {
        destroyed -> "destruida"
        phase <= 0 -> if ((nowMs / 500L) % 2L == 0L) "estado-1" else "estado-2"
        else -> "estado-${phase.coerceAtMost(4) + 2}"
    }

    /** Solo S y A conceden el súper lleno en la siguiente pelea. */
    fun grantsFullSuper(grade: SfBonusGrade): Boolean =
        grade == SfBonusGrade.S || grade == SfBonusGrade.A
}

/** Vaivén de un blanco colgado: [angleDeg] para dibujarlo rotado y [offsetX] para su caja de golpe. */
data class SfBonusSwing(val angleDeg: Float, val offsetX: Float)

/**
 * Blanco golpeable que NO es un peleador (impresora, piñata…). [box] está en coordenadas de mundo.
 * Inmutable: se actualiza con [hit].
 */
data class SfBonusTarget(
    val box: SfBox,
    val hp: Int,
    val hpMax: Int,
    /** Instante (ms de juego) del último golpe; sirve para sacudirlo. -1 = nunca. */
    val lastHitMs: Long = -1L,
) {
    val destroyed: Boolean get() = hp <= 0

    /** Fracción de daño recibido 0..1. */
    val damagedFraction: Float
        get() = if (hpMax <= 0) 1f else ((hpMax - hp).toFloat() / hpMax.toFloat()).coerceIn(0f, 1f)

    /** Fase visual de daño 0..4 (cada 20 % de daño sube una fase; la destruida se pinta aparte). */
    val damagePhase: Int get() = (damagedFraction * 5f).toInt().coerceAtMost(4)

    fun hit(damage: Int, now: Long): SfBonusTarget =
        copy(hp = (hp - damage).coerceAtLeast(0), lastHitMs = now)
}
