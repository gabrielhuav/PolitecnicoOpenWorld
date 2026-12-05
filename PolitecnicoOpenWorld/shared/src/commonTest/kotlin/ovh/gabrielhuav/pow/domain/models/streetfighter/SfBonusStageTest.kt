package ovh.gabrielhuav.pow.domain.models.streetfighter

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests de los tipos puros de los BONUS STAGES del arcade: calendario, reglas y blanco.
 * Ver README for IAS/SF/ROADMAP_3RD_STRIKE.md §4 y el diseño de los bonus stages.
 */
class SfBonusStageTest {

    private val anyBox = SfBox(0f, 0f, 10f, 10f)

    @Test
    fun calendarioPonePiezasTrasLasPeleas4_6_10_13() {
        assertEquals(setOf(4, 6, 10, 13), SfBonusSchedule.AFTER_FIGHT.keys)
        assertEquals(SfBonusKind.IMPRESORA, SfBonusSchedule.AFTER_FIGHT[4])
        assertEquals(SfBonusKind.PINATA, SfBonusSchedule.AFTER_FIGHT[6])
        assertEquals(SfBonusKind.COSTAL, SfBonusSchedule.AFTER_FIGHT[10])
        assertEquals(SfBonusKind.EXAMENES, SfBonusSchedule.AFTER_FIGHT[13])
    }

    @Test
    fun `bonusAfterFight devuelve la impresora tras la 4 y nada tras las demas`() {
        assertEquals(SfBonusKind.IMPRESORA, SfBonusSchedule.bonusAfterFight(4))
        assertEquals(SfBonusKind.PINATA, SfBonusSchedule.bonusAfterFight(6))
        assertEquals(SfBonusKind.COSTAL, SfBonusSchedule.bonusAfterFight(10))
        assertEquals(SfBonusKind.EXAMENES, SfBonusSchedule.bonusAfterFight(13))
        assertNull(SfBonusSchedule.bonusAfterFight(5))
        assertNull(SfBonusSchedule.bonusAfterFight(16))
        assertNull(SfBonusSchedule.bonusAfterFight(0))
    }

    @Test
    fun `fromName devuelve el tipo guardado o null si esta vacio o es desconocido`() {
        assertEquals(SfBonusKind.IMPRESORA, SfBonusKind.fromName("IMPRESORA"))
        assertEquals(SfBonusKind.PINATA, SfBonusKind.fromName("PINATA")) // parsea aunque aún no esté implementado
        assertNull(SfBonusKind.fromName(""))
        assertNull(SfBonusKind.fromName("XYZ"))
        assertNull(SfBonusKind.fromName("impresora")) // distingue mayúsculas: se guarda `name`
    }

    @Test
    fun `los cuatro bonus estan implementados`() {
        assertEquals(SfBonusKind.entries.toList(), SfBonusKind.entries.filter { it.implemented })
    }

    @Test
    fun `costal y examenes duran lo mismo que la impresora`() {
        listOf(SfBonusKind.COSTAL, SfBonusKind.EXAMENES).forEach { k ->
            assertEquals(40_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.BASICA))
            assertEquals(30_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.NORMAL))
            assertEquals(25_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.AVANZADA))
            assertEquals(25_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.PESADILLA))
            // Estos blancos no se rompen durante la partida: la vida es enorme a propósito.
            assertEquals(SfBonusRules.UNBREAKABLE_HP, SfBonusRules.targetHp(k, SfCpuDifficulty.NORMAL))
        }
    }

    @Test
    fun `la caja del costal mide 56x80 a la altura del torso y centrada`() {
        val box = SfBonusRules.targetBox(SfBonusKind.COSTAL)
        assertEquals(56f, box.width)
        assertEquals(80f, box.height)
        assertEquals(SfConstants.STAGE_FLOOR - 120f, box.y)
        assertEquals(SfConstants.STAGE_PADDING + SfConstants.STAGE_WIDTH / 2f, box.x + box.width / 2f)
    }

    @Test
    fun `la ventana del combo se acorta con la dificultad`() {
        assertEquals(1_000L, SfBonusRules.comboWindowMs(SfCpuDifficulty.BASICA))
        assertEquals(800L, SfBonusRules.comboWindowMs(SfCpuDifficulty.NORMAL))
        assertEquals(650L, SfBonusRules.comboWindowMs(SfCpuDifficulty.AVANZADA))
        assertEquals(650L, SfBonusRules.comboWindowMs(SfCpuDifficulty.PESADILLA))
    }

    @Test
    fun `cuadro del costal tras un golpe segun el dano y el tiempo`() {
        assertEquals("golpe-1", SfBonusRules.costalFrameKey(sinceHitMs = -1L, lastDamage = 0))
        assertEquals("golpe-2", SfBonusRules.costalFrameKey(sinceHitMs = 0L, lastDamage = 12))
        assertEquals("golpe-3", SfBonusRules.costalFrameKey(sinceHitMs = 50L, lastDamage = 16))
        assertEquals("golpe-3", SfBonusRules.costalFrameKey(sinceHitMs = 109L, lastDamage = 20))
        assertEquals("golpe-4", SfBonusRules.costalFrameKey(sinceHitMs = 50L, lastDamage = 28))
        assertEquals("golpe-5", SfBonusRules.costalFrameKey(sinceHitMs = 110L, lastDamage = 12))
        assertEquals("golpe-5", SfBonusRules.costalFrameKey(sinceHitMs = 219L, lastDamage = 28))
        assertEquals("golpe-1", SfBonusRules.costalFrameKey(sinceHitMs = 220L, lastDamage = 28))
    }

    @Test
    fun `cuadro de la ruptura del costal por tiempo`() {
        assertEquals("rompe-1", SfBonusRules.costalBreakFrameKey(0L))
        assertEquals("rompe-1", SfBonusRules.costalBreakFrameKey(349L))
        assertEquals("rompe-2", SfBonusRules.costalBreakFrameKey(350L))
        assertEquals("rompe-2", SfBonusRules.costalBreakFrameKey(799L))
        assertEquals("rompe-3", SfBonusRules.costalBreakFrameKey(800L))
        assertEquals("rompe-3", SfBonusRules.costalBreakFrameKey(10_000L))
    }

    @Test
    fun `el balanceo del costal nace en cero llega a su maximo y se apaga`() {
        assertEquals(0f, SfBonusRules.costalSwingDeg(-1L))
        assertEquals(0f, SfBonusRules.costalSwingDeg(0L), 0.01f)
        val peak = 10f * (1f - 125f / 900f)
        assertEquals(peak, SfBonusRules.costalSwingDeg(125L), 0.01f)
        assertEquals(0f, SfBonusRules.costalSwingDeg(900L), 0.01f)
        assertEquals(0f, SfBonusRules.costalSwingDeg(5_000L))
    }

    @Test
    fun `el rival oculto se estaciona segun el bonus`() {
        val center = SfConstants.STAGE_PADDING + SfConstants.STAGE_WIDTH / 2f
        // Blancos de un solo lugar: el centro de reposo, sin importar dónde esté el jugador.
        listOf(SfBonusKind.IMPRESORA, SfBonusKind.PINATA, SfBonusKind.COSTAL).forEach { k ->
            assertEquals(center, SfBonusRules.rivalParkX(k, playerX = 510f), 0.01f)
            assertEquals(center, SfBonusRules.rivalParkX(k, playerX = 900f), 0.01f)
        }
        // Exámenes: a 70 px del jugador, hacia el centro (para que siempre mire a la lluvia).
        assertEquals(570f, SfBonusRules.rivalParkX(SfBonusKind.EXAMENES, playerX = 500f), 0.01f)
        assertEquals(570f, SfBonusRules.rivalParkX(SfBonusKind.EXAMENES, playerX = center), 0.01f)
        assertEquals(630f, SfBonusRules.rivalParkX(SfBonusKind.EXAMENES, playerX = 700f), 0.01f)
    }

    @Test
    fun `hit recuerda el dano del ultimo golpe`() {
        val t = SfBonusTarget(anyBox, hp = 100, hpMax = 100)
        assertEquals(0, t.lastDamage)
        assertEquals(20, t.hit(20, now = 5L).lastDamage)
    }

    @Test
    fun `pinata tiempo y vida por dificultad`() {
        val k = SfBonusKind.PINATA
        assertEquals(30_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.BASICA))
        assertEquals(25_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.NORMAL))
        assertEquals(20_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.AVANZADA))
        assertEquals(20_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.PESADILLA))
        assertEquals(300, SfBonusRules.targetHp(k, SfCpuDifficulty.BASICA))
        assertEquals(400, SfBonusRules.targetHp(k, SfCpuDifficulty.NORMAL))
        assertEquals(500, SfBonusRules.targetHp(k, SfCpuDifficulty.AVANZADA))
        assertEquals(500, SfBonusRules.targetHp(k, SfCpuDifficulty.PESADILLA))
    }

    @Test
    fun `la caja en reposo de la pinata mide 70x70 a la altura del torso y centrada`() {
        val box = SfBonusRules.targetBox(SfBonusKind.PINATA)
        assertEquals(70f, box.width)
        assertEquals(70f, box.height)
        assertEquals(SfConstants.STAGE_FLOOR - 120f, box.y)
        assertEquals(SfConstants.STAGE_PADDING + SfConstants.STAGE_WIDTH / 2f, box.x + box.width / 2f)
    }

    @Test
    fun `el vaiven de la pinata va de cero al maximo y a la otra banda`() {
        val k = SfBonusKind.PINATA
        val d = SfCpuDifficulty.NORMAL // periodo 2200 ms
        val maxOffset = (SfBonusRules.PINATA_ROPE_PX * sin(SfBonusRules.PINATA_SWING_DEG * PI / 180.0)).toFloat()
        assertEquals(0f, SfBonusRules.swing(k, d, 0L).angleDeg, 0.01f)
        assertEquals(0f, SfBonusRules.swing(k, d, 0L).offsetX, 0.01f)
        assertEquals(SfBonusRules.PINATA_SWING_DEG, SfBonusRules.swing(k, d, 550L).angleDeg, 0.01f)
        assertEquals(maxOffset, SfBonusRules.swing(k, d, 550L).offsetX, 0.01f)
        assertEquals(0f, SfBonusRules.swing(k, d, 1100L).angleDeg, 0.01f)
        assertEquals(-SfBonusRules.PINATA_SWING_DEG, SfBonusRules.swing(k, d, 1650L).angleDeg, 0.01f)
    }

    @Test
    fun `la dificultad acorta el periodo del vaiven y la impresora no se balancea`() {
        val k = SfBonusKind.PINATA
        assertEquals(2600L, SfBonusRules.swingPeriodMs(k, SfCpuDifficulty.BASICA))
        assertEquals(2200L, SfBonusRules.swingPeriodMs(k, SfCpuDifficulty.NORMAL))
        assertEquals(1800L, SfBonusRules.swingPeriodMs(k, SfCpuDifficulty.AVANZADA))
        assertEquals(1800L, SfBonusRules.swingPeriodMs(k, SfCpuDifficulty.PESADILLA))
        val still = SfBonusRules.swing(SfBonusKind.IMPRESORA, SfCpuDifficulty.NORMAL, 777L)
        assertEquals(0f, still.angleDeg)
        assertEquals(0f, still.offsetX)
    }

    @Test
    fun `targetBoxAt mueve la caja solo en horizontal`() {
        val rest = SfBonusRules.targetBox(SfBonusKind.PINATA)
        val moved = SfBonusRules.targetBoxAt(SfBonusKind.PINATA, SfCpuDifficulty.NORMAL, 550L)
        assertEquals(rest.y, moved.y)
        assertEquals(rest.width, moved.width)
        assertEquals(rest.height, moved.height)
        val offset = SfBonusRules.swing(SfBonusKind.PINATA, SfCpuDifficulty.NORMAL, 550L).offsetX
        assertEquals(rest.x + offset, moved.x, 0.01f)
        assertEquals(
            SfBonusRules.targetBox(SfBonusKind.IMPRESORA),
            SfBonusRules.targetBoxAt(SfBonusKind.IMPRESORA, SfCpuDifficulty.NORMAL, 5_000L),
        )
    }

    @Test
    fun `cuadro de la pinata por fase de dano`() {
        assertEquals("estado-1", SfBonusRules.pinataFrameKey(0))
        assertEquals("estado-2", SfBonusRules.pinataFrameKey(1))
        assertEquals("estado-2", SfBonusRules.pinataFrameKey(2))
        assertEquals("estado-3", SfBonusRules.pinataFrameKey(3))
        assertEquals("estado-4", SfBonusRules.pinataFrameKey(4))
        assertEquals("estado-4", SfBonusRules.pinataFrameKey(9)) // fuera de rango: la última
    }

    @Test
    fun `impresora tiempo y vida por dificultad`() {
        val k = SfBonusKind.IMPRESORA
        assertEquals(40_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.BASICA))
        assertEquals(30_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.NORMAL))
        assertEquals(25_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.AVANZADA))
        assertEquals(25_000L, SfBonusRules.timeLimitMs(k, SfCpuDifficulty.PESADILLA))
        assertEquals(400, SfBonusRules.targetHp(k, SfCpuDifficulty.BASICA))
        assertEquals(550, SfBonusRules.targetHp(k, SfCpuDifficulty.NORMAL))
        assertEquals(700, SfBonusRules.targetHp(k, SfCpuDifficulty.AVANZADA))
        assertEquals(700, SfBonusRules.targetHp(k, SfCpuDifficulty.PESADILLA))
    }

    @Test
    fun `targetBox de la impresora mide 130x105 apoyada en el piso y centrada`() {
        val box = SfBonusRules.targetBox(SfBonusKind.IMPRESORA)
        assertEquals(130f, box.width)
        assertEquals(105f, box.height)
        assertEquals(SfConstants.STAGE_FLOOR, box.y + box.height)
        assertEquals(SfConstants.STAGE_PADDING + SfConstants.STAGE_WIDTH / 2f, box.x + box.width / 2f)
    }

    @Test
    fun `fases de dano del blanco`() {
        fun phase(hp: Int) = SfBonusTarget(anyBox, hp = hp, hpMax = 100).damagePhase
        assertEquals(0, phase(100))
        assertEquals(1, phase(80))
        assertEquals(1, phase(79))
        assertEquals(2, phase(60))
        assertEquals(3, phase(40))
        assertEquals(4, phase(20))
        assertEquals(4, phase(1))
        assertFalse(SfBonusTarget(anyBox, hp = 1, hpMax = 100).destroyed)
        assertTrue(SfBonusTarget(anyBox, hp = 0, hpMax = 100).destroyed)
    }

    @Test
    fun `hit resta dano y no baja de cero`() {
        val t = SfBonusTarget(anyBox, hp = 100, hpMax = 100)
        val h = t.hit(30, now = 500L)
        assertEquals(70, h.hp)
        assertEquals(500L, h.lastHitMs)
        val dead = h.hit(999, now = 600L)
        assertEquals(0, dead.hp)
        assertTrue(dead.destroyed)
    }

    @Test
    fun `cuadro de la impresora por fase de dano`() {
        assertEquals("estado-3", SfBonusRules.printerFrameKey(phase = 1, destroyed = false, nowMs = 0L))
        assertEquals("estado-4", SfBonusRules.printerFrameKey(phase = 2, destroyed = false, nowMs = 0L))
        assertEquals("estado-5", SfBonusRules.printerFrameKey(phase = 3, destroyed = false, nowMs = 0L))
        assertEquals("estado-6", SfBonusRules.printerFrameKey(phase = 4, destroyed = false, nowMs = 0L))
        assertEquals("destruida", SfBonusRules.printerFrameKey(phase = 4, destroyed = true, nowMs = 0L))
    }

    @Test
    fun `en reposo la impresora alterna dos cuadros cada 500 ms`() {
        assertEquals("estado-1", SfBonusRules.printerFrameKey(phase = 0, destroyed = false, nowMs = 0L))
        assertEquals("estado-1", SfBonusRules.printerFrameKey(phase = 0, destroyed = false, nowMs = 499L))
        assertEquals("estado-2", SfBonusRules.printerFrameKey(phase = 0, destroyed = false, nowMs = 500L))
        assertEquals("estado-1", SfBonusRules.printerFrameKey(phase = 0, destroyed = false, nowMs = 1000L))
    }

    @Test
    fun `notas por puntaje`() {
        assertEquals(SfBonusGrade.S, SfBonusRules.grade(0.75f))
        assertEquals(SfBonusGrade.A, SfBonusRules.grade(0.749f))
        assertEquals(SfBonusGrade.A, SfBonusRules.grade(0.6f))
        assertEquals(SfBonusGrade.B, SfBonusRules.grade(0.599f))
        assertEquals(SfBonusGrade.B, SfBonusRules.grade(0.4f))
        assertEquals(SfBonusGrade.C, SfBonusRules.grade(0.399f))
        assertEquals(SfBonusGrade.C, SfBonusRules.grade(0f))
        assertTrue(SfBonusRules.grantsFullSuper(SfBonusGrade.S))
        assertTrue(SfBonusRules.grantsFullSuper(SfBonusGrade.A))
        assertFalse(SfBonusRules.grantsFullSuper(SfBonusGrade.B))
        assertFalse(SfBonusRules.grantsFullSuper(SfBonusGrade.C))
    }
}
