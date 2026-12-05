package ovh.gabrielhuav.pow.domain.models.streetfighter

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Lluvia de exámenes: modelo PURO de las hojas que caen (aparecen, caen, se rompen o se pierden). */
class SfExamRainTest {

    private val base = SfCpuDifficulty.NORMAL // intervalo 900 ms, gravedad 140

    /** Avanza la lluvia en pasos de 10 ms hasta [untilMs]. */
    private fun simulate(untilMs: Long, from: SfExamRain = SfExamRain()): SfExamRain {
        var rain = from
        var t = 0L
        while (t < untilMs) {
            t += 10L
            rain = rain.advance(elapsedMs = t, dtMs = 10L, base = base)
        }
        return rain
    }

    private fun boxOf(sheet: SfExamSheet) = SfExamRainRules.sheetBox(sheet)

    @Test
    fun `no cae nada antes del primer plazo`() {
        val rain = SfExamRain().advance(elapsedMs = 499L, dtMs = 16L, base = base)
        assertTrue(rain.sheets.isEmpty())
        assertEquals(0, rain.spawned)
    }

    @Test
    fun `la primera hoja aparece a los 500 ms arriba y empieza a caer`() {
        val rain = SfExamRain().advance(elapsedMs = 500L, dtMs = 16L, base = base)
        val sheet = rain.sheets.single()
        assertEquals(SfExamRainRules.spawnX(0), sheet.x)
        assertEquals(SfSheetState.FALLING, sheet.state)
        assertTrue(sheet.y > SfExamRainRules.SPAWN_Y)
        assertTrue(sheet.y < SfExamRainRules.SPAWN_Y + 3f)
        assertEquals(1, rain.spawned)
    }

    @Test
    fun `aparece una hoja por intervalo`() {
        assertEquals(3, simulate(untilMs = 3_000L).spawned) // 500, 1400 y 2300 ms
    }

    @Test
    fun `los intervalos y la gravedad suben con la dificultad`() {
        assertEquals(1_100L, SfExamRainRules.spawnIntervalMs(SfCpuDifficulty.BASICA))
        assertEquals(900L, SfExamRainRules.spawnIntervalMs(SfCpuDifficulty.NORMAL))
        assertEquals(750L, SfExamRainRules.spawnIntervalMs(SfCpuDifficulty.AVANZADA))
        assertEquals(750L, SfExamRainRules.spawnIntervalMs(SfCpuDifficulty.PESADILLA))
        assertEquals(120f, SfExamRainRules.gravity(SfCpuDifficulty.BASICA))
        assertEquals(140f, SfExamRainRules.gravity(SfCpuDifficulty.NORMAL))
        assertEquals(170f, SfExamRainRules.gravity(SfCpuDifficulty.AVANZADA))
        assertEquals(170f, SfExamRainRules.gravity(SfCpuDifficulty.PESADILLA))
    }

    @Test
    fun `cada sexta hoja es dorada y vale doble`() {
        assertFalse(SfExamRainRules.isGolden(0))
        assertFalse(SfExamRainRules.isGolden(4))
        assertTrue(SfExamRainRules.isGolden(5))
        assertTrue(SfExamRainRules.isGolden(11))
        assertEquals(1, SfExamRainRules.points(golden = false))
        assertEquals(2, SfExamRainRules.points(golden = true))
    }

    @Test
    fun `las hojas aparecen dentro de la franja de la lluvia`() {
        val center = SfConstants.STAGE_PADDING + SfConstants.STAGE_WIDTH / 2f
        (0 until 60).forEach { i ->
            val x = SfExamRainRules.spawnX(i)
            assertTrue(x >= center - 110f && x <= center + 110f, "hoja $i en $x")
        }
        assertEquals(SfExamRainRules.spawnX(7), SfExamRainRules.spawnX(7)) // determinista
    }

    @Test
    fun `una hoja que llega al piso se pierde y cuenta como fallo`() {
        val rain = simulate(untilMs = 3_000L)
        assertTrue(rain.misses >= 1)
        assertTrue(rain.missPoints >= 1)
        assertEquals(0, rain.hits)
    }

    @Test
    fun `un golpe sobre una hoja en el aire la rompe y suma un acierto`() {
        val rain = simulate(untilMs = 1_000L)
        val sheet = rain.sheets.first { it.state == SfSheetState.FALLING }
        assertTrue(rain.touches(boxOf(sheet)))
        val hit = rain.hit(boxOf(sheet), elapsedMs = 1_000L)
        assertEquals(1, hit.hits)
        assertEquals(1, hit.hitPoints)
        assertEquals(SfSheetState.HIT, hit.sheets.first { it.id == sheet.id }.state)
        assertFalse(hit.touches(boxOf(sheet)))
        assertEquals(hit, hit.hit(boxOf(sheet), elapsedMs = 1_010L)) // no cuenta dos veces
    }

    @Test
    fun `una hoja dorada vale doble`() {
        val golden = SfExamSheet(
            id = 0, x = 640f, y = 100f, vy = 0f, rotationDeg = 0f, spin = 0f,
            golden = true, variant = 0, state = SfSheetState.FALLING,
        )
        val rain = SfExamRain(sheets = listOf(golden), spawned = 1)
        val hit = rain.hit(boxOf(golden), elapsedMs = 100L)
        assertEquals(1, hit.hits)
        assertEquals(2, hit.hitPoints)
    }

    @Test
    fun `un golpe lejos de las hojas no cambia nada`() {
        val rain = simulate(untilMs = 1_000L)
        assertEquals(rain, rain.hit(SfBox(0f, 0f, 10f, 10f), elapsedMs = 1_000L))
    }

    @Test
    fun `el puntaje es la fraccion de puntos acertados`() {
        assertEquals(0f, SfExamRain().score)
        assertEquals(1f, SfExamRain(hitPoints = 3).score)
        assertEquals(0.75f, SfExamRain(hitPoints = 3, missPoints = 1).score, 0.0001f)
        assertEquals(0f, SfExamRain(missPoints = 4).score)
    }

    @Test
    fun `la hoja resuelta se retira despues de un rato`() {
        val rain = simulate(untilMs = 1_000L)
        val sheet = rain.sheets.first { it.state == SfSheetState.FALLING }
        val hit = rain.hit(boxOf(sheet), elapsedMs = 1_000L)
        val later = hit.advance(elapsedMs = 1_000L + SfExamRainRules.KEEP_RESOLVED_MS + 1L, dtMs = 1L, base = base)
        assertTrue(later.sheets.none { it.id == sheet.id })
    }

    @Test
    fun `la lluvia es determinista`() {
        assertEquals(simulate(untilMs = 2_500L), simulate(untilMs = 2_500L))
    }
}
