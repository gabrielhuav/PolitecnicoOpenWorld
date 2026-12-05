package ovh.gabrielhuav.pow.domain.models.streetfighter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Efectos PUROS del bonus (ráfaga de dulces y mitades de la piñata): deterministas por el tiempo. */
class SfBonusEffectsTest {

    @Test
    fun `la rafaga esta vacia antes de empezar despues de su vida o sin piezas`() {
        assertTrue(SfBonusEffects.burst(count = 20, spriteCount = 14, sinceMs = -1L).isEmpty())
        assertTrue(SfBonusEffects.burst(count = 20, spriteCount = 14, sinceMs = SfBonusEffects.BURST_LIFE_MS).isEmpty())
        assertTrue(SfBonusEffects.burst(count = 0, spriteCount = 14, sinceMs = 100L).isEmpty())
        assertTrue(SfBonusEffects.burst(count = 20, spriteCount = 0, sinceMs = 100L).isEmpty())
    }

    @Test
    fun `al instante cero todas las piezas estan en el origen y opacas`() {
        val parts = SfBonusEffects.burst(count = 20, spriteCount = 14, sinceMs = 0L)
        assertEquals(20, parts.size)
        parts.forEach {
            assertEquals(0f, it.dx)
            assertEquals(0f, it.dy)
            assertEquals(1f, it.alpha)
        }
    }

    @Test
    fun `la rafaga es determinista`() {
        assertEquals(
            SfBonusEffects.burst(count = 20, spriteCount = 14, sinceMs = 777L),
            SfBonusEffects.burst(count = 20, spriteCount = 14, sinceMs = 777L),
        )
    }

    @Test
    fun `tras medio segundo todas las piezas ya van cayendo por la gravedad`() {
        val early = SfBonusEffects.burst(count = 30, spriteCount = 14, sinceMs = 500L)
        val late = SfBonusEffects.burst(count = 30, spriteCount = 14, sinceMs = 1_500L)
        early.indices.forEach { i -> assertTrue(late[i].dy > early[i].dy, "pieza $i") }
    }

    @Test
    fun `cada pieza usa un sprite valido y se desvanece solo al final`() {
        val mid = SfBonusEffects.burst(count = 40, spriteCount = 14, sinceMs = SfBonusEffects.BURST_LIFE_MS / 2)
        mid.forEach {
            assertTrue(it.spriteIndex in 0 until 14)
            assertEquals(1f, it.alpha)
        }
        val end = SfBonusEffects.burst(count = 5, spriteCount = 14, sinceMs = SfBonusEffects.BURST_LIFE_MS - 1L)
        end.forEach { assertTrue(it.alpha < 0.01f) }
    }

    @Test
    fun `las mitades empiezan juntas y se separan en espejo`() {
        val (l0, r0) = SfBonusEffects.halves(0L)
        assertEquals(0f, l0.dx)
        assertEquals(0f, l0.dy)
        assertEquals(0f, r0.rotationDeg)
        assertEquals(1f, l0.alpha)

        val (l, r) = SfBonusEffects.halves(1_000L)
        assertTrue(l.dx < 0f && r.dx > 0f)
        assertEquals(-l.dx, r.dx)
        assertEquals(-l.rotationDeg, r.rotationDeg)
        assertEquals(l.dy, r.dy)
        assertTrue(l.dy > 0f) // caen
    }

    @Test
    fun `las mitades se desvanecen entre 1200 y 1800 ms`() {
        assertEquals(1f, SfBonusEffects.halves(1_200L).first.alpha, 0.001f)
        assertEquals(0.5f, SfBonusEffects.halves(1_500L).first.alpha, 0.001f)
        assertEquals(0f, SfBonusEffects.halves(1_800L).first.alpha, 0.001f)
        assertEquals(0f, SfBonusEffects.halves(5_000L).first.alpha, 0.001f)
    }
}
