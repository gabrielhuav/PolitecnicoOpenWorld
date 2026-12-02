package ovh.gabrielhuav.pow.domain.models.streetfighter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tests de la máquina de estados PURA de un bonus stage (reloj, daño, resultado y nota). */
class SfBonusRunTest {

    private val kind = SfBonusKind.IMPRESORA
    private val eps = 0.0001f

    private fun fresh() = SfBonusRun.start(kind, SfCpuDifficulty.NORMAL)

    /** Run ya terminado con la impresora destruida y [remainingMs] de los 30 000 sobrantes. */
    private fun destroyedWithRemaining(remainingMs: Long): SfBonusRun {
        val base = fresh()
        return base.copy(
            target = base.target.hit(base.target.hpMax, now = 1L),
            elapsedMs = base.timeLimitMs - remainingMs,
        )
    }

    /** Run con el tiempo agotado y [damagePercent] % de daño (sobre los 550 de vida). */
    private fun timeUpWithDamage(damagePercent: Int): SfBonusRun {
        val base = fresh()
        val damage = base.target.hpMax * damagePercent / 100
        return base.copy(target = base.target.hit(damage, now = 1L), elapsedMs = base.timeLimitMs)
    }

    @Test
    fun `start arma el blanco con la vida y el tiempo de la dificultad`() {
        val run = fresh()
        assertEquals(550, run.target.hp)
        assertEquals(550, run.target.hpMax)
        assertEquals(30_000L, run.timeLimitMs)
        assertEquals(0L, run.elapsedMs)
        assertFalse(run.finished)
        assertNull(run.result())
        assertEquals(SfBonusRules.targetBox(kind), run.target.box)
    }

    @Test
    fun `tick acumula tiempo y termina al llegar al limite`() {
        val run = fresh().tick(10_000L)
        assertEquals(20_000L, run.remainingMs)
        assertFalse(run.finished)
        val over = run.tick(25_000L)
        assertEquals(30_000L, over.elapsedMs)
        assertEquals(0L, over.remainingMs)
        assertTrue(over.finished)
    }

    @Test
    fun `tick y applyHit son no-op cuando ya termino`() {
        val over = fresh().tick(40_000L)
        assertTrue(over.finished)
        assertEquals(over, over.tick(1_000L))
        assertEquals(over, over.applyHit(50, now = 5L))
    }

    @Test
    fun `destruir el blanco termina el run y cuenta golpes`() {
        var run = fresh()
        repeat(11) { run = run.applyHit(50, now = it.toLong()) }
        assertTrue(run.finished)
        assertTrue(run.target.destroyed)
        assertEquals(11, run.hits)
    }

    @Test
    fun `puntaje y nota con la impresora destruida`() {
        val s = assertNotNull(destroyedWithRemaining(15_000L).result())
        assertEquals(0.75f, s.score, eps)
        assertEquals(SfBonusGrade.S, s.grade)
        assertTrue(s.destroyed)

        val a = assertNotNull(destroyedWithRemaining(9_000L).result())
        assertEquals(0.65f, a.score, eps)
        assertEquals(SfBonusGrade.A, a.grade)

        val b = assertNotNull(destroyedWithRemaining(0L).result())
        assertEquals(0.5f, b.score, eps)
        assertEquals(SfBonusGrade.B, b.grade)
    }

    @Test
    fun `puntaje con la impresora sin destruir`() {
        val b = assertNotNull(timeUpWithDamage(90).result())
        assertEquals(0.45f, b.score, eps)
        assertEquals(SfBonusGrade.B, b.grade)
        assertFalse(b.destroyed)

        val c = assertNotNull(timeUpWithDamage(50).result())
        assertEquals(0.25f, c.score, eps)
        assertEquals(SfBonusGrade.C, c.grade)

        val none = assertNotNull(timeUpWithDamage(0).result())
        assertEquals(0f, none.score, eps)
        assertEquals(SfBonusGrade.C, none.grade)
    }

    @Test
    fun `applyHit repetido resta el dano cada vez`() {
        // La unicidad "un golpe por ataque" la garantiza attackStruck en el ViewModel, no el Run.
        val run = fresh().applyHit(20, now = 10L).applyHit(20, now = 11L)
        assertEquals(550 - 40, run.target.hp)
        assertEquals(2, run.hits)
    }

    @Test
    fun `visual refleja tiempo restante y golpes`() {
        val v = fresh().tick(5_000L).applyHit(20, now = 3L).visual()
        assertEquals(kind, v.kind)
        assertEquals(25_000L, v.remainingMs)
        assertEquals(30_000L, v.timeLimitMs)
        assertEquals(1, v.hits)
        assertEquals(530, v.target.hp)
    }

    @Test
    fun `la pinata cambia de lugar al avanzar el reloj y la impresora no`() {
        val pinata = SfBonusRun.start(SfBonusKind.PINATA, SfCpuDifficulty.NORMAL)
        val rest = pinata.target.box
        val moved = pinata.tick(550L)
        assertEquals(SfBonusRules.targetBoxAt(SfBonusKind.PINATA, SfCpuDifficulty.NORMAL, 550L), moved.target.box)
        assertTrue(moved.target.box.x > rest.x + 20f)
        assertEquals(rest.y, moved.target.box.y)
        assertEquals(fresh().target.box, fresh().tick(5_000L).target.box)
    }

    @Test
    fun `visual lleva el angulo del vaiven`() {
        val v = SfBonusRun.start(SfBonusKind.PINATA, SfCpuDifficulty.NORMAL).tick(550L).visual()
        assertEquals(SfBonusRules.PINATA_SWING_DEG, v.swingDeg, 0.01f)
        assertEquals(0f, fresh().tick(550L).visual().swingDeg)
    }

    @Test
    fun `la pinata se califica con la misma formula de la impresora`() {
        val base = SfBonusRun.start(SfBonusKind.PINATA, SfCpuDifficulty.NORMAL)
        assertEquals(25_000L, base.timeLimitMs)
        val done = base.copy(
            target = base.target.hit(base.target.hpMax, now = 1L),
            elapsedMs = base.timeLimitMs - 12_500L,
        )
        val r = assertNotNull(done.result())
        assertEquals(0.75f, r.score, eps)
        assertEquals(SfBonusGrade.S, r.grade)
    }

    @Test
    fun `attackTouches usa solapamiento de cajas`() {
        val target = fresh().target
        val inside = SfBox(target.box.x - 10f, target.box.y + 10f, 30f, 20f)
        val adjacent = SfBox(target.box.x - 40f, target.box.y + 10f, 40f, 20f)
        assertTrue(SfBonusHit.attackTouches(inside, target))
        assertFalse(SfBonusHit.attackTouches(adjacent, target))
    }

    @Test
    fun `fireballTouches usa solapamiento de cajas`() {
        val target = fresh().target
        val onTarget = SfBox(target.box.x + 20f, target.box.y + 20f, 30f, 24f)
        val farAway = SfBox(target.box.x - 200f, target.box.y + 20f, 30f, 24f)
        assertTrue(SfBonusHit.fireballTouches(onTarget, target))
        assertFalse(SfBonusHit.fireballTouches(farAway, target))
    }
}
