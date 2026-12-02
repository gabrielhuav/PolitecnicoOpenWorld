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
    fun `el combo del costal cuenta golpes seguidos y se reinicia al pasar la ventana`() {
        var run = SfBonusRun.start(SfBonusKind.COSTAL, SfCpuDifficulty.NORMAL) // ventana 800 ms
        run = run.applyHit(20, now = 0L)
        assertEquals(1, run.combo)
        run = run.tick(500L).applyHit(20, now = 500L)
        assertEquals(2, run.combo)
        assertEquals(2, run.visual().combo)
        run = run.tick(900L)
        assertEquals(0, run.visual().combo) // expiró: no se muestra
        run = run.applyHit(20, now = 1_400L)
        assertEquals(1, run.combo)
        assertEquals(2, run.bestCombo)
        assertEquals(60, run.totalDamage)
    }

    @Test
    fun `la nota del costal mezcla combo maximo y dano total`() {
        val base = SfBonusRun.start(SfBonusKind.COSTAL, SfCpuDifficulty.NORMAL)
        val over = base.copy(elapsedMs = base.timeLimitMs)
        val b = assertNotNull(over.copy(bestCombo = 10, totalDamage = 350).result())
        assertEquals(0.5f, b.score, eps)
        assertEquals(SfBonusGrade.B, b.grade)
        assertEquals(10, b.bestCombo)
        assertEquals(350, b.totalDamage)
        val s = assertNotNull(over.copy(bestCombo = 20, totalDamage = 700).result())
        assertEquals(1f, s.score, eps)
        assertEquals(SfBonusGrade.S, s.grade)
        val c = assertNotNull(over.copy(bestCombo = 2, totalDamage = 60).result())
        assertEquals(SfBonusGrade.C, c.grade)
        assertFalse(c.destroyed)
    }

    @Test
    fun `el costal solo se rompe al terminar con nota S o A`() {
        val base = SfBonusRun.start(SfBonusKind.COSTAL, SfCpuDifficulty.NORMAL)
        val over = base.copy(elapsedMs = base.timeLimitMs)
        assertFalse(base.visual().breaks)
        assertTrue(over.copy(bestCombo = 20, totalDamage = 700).visual().breaks)
        assertFalse(over.copy(bestCombo = 2, totalDamage = 60).visual().breaks)
        val printerOver = fresh().let { it.copy(elapsedMs = it.timeLimitMs) }
        assertFalse(printerOver.visual().breaks)
    }

    @Test
    fun `el costal no termina por vida`() {
        var run = SfBonusRun.start(SfBonusKind.COSTAL, SfCpuDifficulty.NORMAL)
        repeat(200) { run = run.applyHit(28, now = it.toLong()) }
        assertFalse(run.finished)
    }

    @Test
    fun `hitByAttack golpea el blanco solo si las cajas se tocan`() {
        val run = fresh()
        val touching = SfBox(run.target.box.x - 10f, run.target.box.y + 10f, 30f, 20f)
        val far = SfBox(0f, 0f, 10f, 10f)
        val hit = assertNotNull(run.hitByAttack(touching, damage = 20, now = 5L))
        assertEquals(530, hit.target.hp)
        assertEquals(1, hit.hits)
        assertNull(run.hitByAttack(far, damage = 20, now = 5L))
        assertNull(run.tick(40_000L).hitByAttack(touching, damage = 20, now = 6L)) // ya terminó
    }

    @Test
    fun `hitByFireball golpea el blanco solo si la caja del proyectil lo toca`() {
        val run = fresh()
        val onTarget = SfBox(run.target.box.x + 20f, run.target.box.y + 20f, 30f, 24f)
        assertEquals(530, assertNotNull(run.hitByFireball(onTarget, damage = 20, now = 5L)).target.hp)
        assertNull(run.hitByFireball(SfBox(0f, 0f, 30f, 24f), damage = 20, now = 5L))
    }

    @Test
    fun `en la lluvia de examenes tick hace caer hojas y un golpe las rompe`() {
        var run = SfBonusRun.start(SfBonusKind.EXAMENES, SfCpuDifficulty.NORMAL)
        assertEquals(30_000L, run.timeLimitMs)
        repeat(60) { run = run.tick(10L) } // 600 ms: ya cayó la primera
        val sheet = run.rain.sheets.single()
        val hit = assertNotNull(run.hitByAttack(SfExamRainRules.sheetBox(sheet), damage = 12, now = 600L))
        assertEquals(1, hit.rain.hits)
        assertEquals(1, hit.hits)
        assertNull(hit.hitByAttack(SfExamRainRules.sheetBox(sheet), damage = 12, now = 610L)) // ya rota
        assertFalse(hit.finished)
    }

    @Test
    fun `el super rompe todas las hojas en el aire y la nota sale del puntaje de la lluvia`() {
        val run = SfBonusRun.start(SfBonusKind.EXAMENES, SfCpuDifficulty.NORMAL)
        assertEquals(SfBonusRules.targetBox(SfBonusKind.EXAMENES), run.superBox())
        assertEquals(fresh().target.box, fresh().superBox())
        val rain = SfExamRain(hitPoints = 3, missPoints = 1, hits = 3, misses = 1)
        val over = run.copy(elapsedMs = run.timeLimitMs, rain = rain)
        val r = assertNotNull(over.result())
        assertEquals(0.75f, r.score, eps)
        assertEquals(SfBonusGrade.S, r.grade)
        assertEquals(3, r.sheetHits)
        assertEquals(1, r.sheetMisses)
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
