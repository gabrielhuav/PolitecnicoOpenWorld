package ovh.gabrielhuav.pow.domain.models.interior

import ovh.gabrielhuav.pow.domain.models.survival.BlackoutRules
import ovh.gabrielhuav.pow.domain.models.survival.DayRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Regresión de las reglas de ventanas, generador, interacción y apagón de los interiores de supervivencia. */
class InteriorSurvivalRulesTest {

    // ── Ventanas ─────────────────────────────────────────────────────────────

    @Test
    fun cadaEstadoDeVentanaOfreceSuAccion() {
        assertEquals(WindowAction.ROMPER, WindowRules.actionFor(WindowState.CERRADA, boards = 5))
        assertEquals(WindowAction.TAPIAR, WindowRules.actionFor(WindowState.ROTA, boards = 1))
        assertEquals(WindowAction.TREPAR, WindowRules.actionFor(WindowState.ROTA, boards = 0))
        assertEquals(WindowAction.REFORZAR, WindowRules.actionFor(WindowState.TAPIADA, boards = 0, plates = 1))
        assertEquals(WindowAction.NINGUNA, WindowRules.actionFor(WindowState.TAPIADA, boards = 9, plates = 0))
        assertEquals(WindowAction.NINGUNA, WindowRules.actionFor(WindowState.REFORZADA, boards = 9, plates = 9))
    }

    @Test
    fun lasAccionesCambianElEstadoSoloDesdeElEstadoCorrecto() {
        assertEquals(WindowState.ROTA, WindowRules.after(WindowState.CERRADA, WindowAction.ROMPER))
        assertEquals(WindowState.TAPIADA, WindowRules.after(WindowState.ROTA, WindowAction.TAPIAR))
        assertEquals(WindowState.REFORZADA, WindowRules.after(WindowState.TAPIADA, WindowAction.REFORZAR))
        assertEquals(WindowState.TAPIADA, WindowRules.after(WindowState.TAPIADA, WindowAction.ROMPER))
        assertEquals(WindowState.ROTA, WindowRules.after(WindowState.ROTA, WindowAction.TREPAR))
        assertEquals(WindowState.CERRADA, WindowRules.after(WindowState.CERRADA, WindowAction.NINGUNA))
    }

    @Test
    fun losCortesDependenDeLaTirada() {
        assertTrue(WindowRules.cutsOnBreak(WindowRules.CUT_CHANCE - 0.01))
        assertFalse(WindowRules.cutsOnBreak(WindowRules.CUT_CHANCE))
        assertTrue(WindowRules.cutsOnClimb(WindowRules.CLIMB_CUT_CHANCE - 0.01))
        assertFalse(WindowRules.cutsOnClimb(WindowRules.CLIMB_CUT_CHANCE))
    }

    @Test
    fun soloEntranZombisPorVentanasRotasYConLugar() {
        assertTrue(WindowRules.letsZombieIn(WindowState.ROTA, zombiesInside = WindowRules.MAX_INSIDE - 1))
        assertFalse(WindowRules.letsZombieIn(WindowState.ROTA, zombiesInside = WindowRules.MAX_INSIDE))
        assertFalse(WindowRules.letsZombieIn(WindowState.TAPIADA, zombiesInside = 0))
        assertFalse(WindowRules.letsZombieIn(WindowState.CERRADA, zombiesInside = 0))
    }

    @Test
    fun laPresionDeZombisSoloTumbaLaVentanaTapiada() {
        assertEquals(WindowState.ROTA, WindowRules.afterPressure(WindowState.TAPIADA, WindowRules.BREACH_CHANCE - 0.01))
        assertEquals(WindowState.TAPIADA, WindowRules.afterPressure(WindowState.TAPIADA, WindowRules.BREACH_CHANCE))
        assertEquals(WindowState.REFORZADA, WindowRules.afterPressure(WindowState.REFORZADA, 0.0))
        assertEquals(WindowState.CERRADA, WindowRules.afterPressure(WindowState.CERRADA, 0.0))
    }

    @Test
    fun elZombiAparecePegadoAlMuroDeLaVentana() {
        assertEquals(4 to 1, WindowRules.entryCell(InteriorWindow(WallSide.NORTE, 4), cols = 10))
        assertEquals(8 to 3, WindowRules.entryCell(InteriorWindow(WallSide.ESTE, 3), cols = 10))
        assertEquals(1 to 2, WindowRules.entryCell(InteriorWindow(WallSide.OESTE, 2), cols = 10))
    }

    @Test
    fun laClaveDeVentanaEsEstable() {
        assertEquals("ventana_7_2", WindowRules.key(7L, 2))
    }

    // ── Generador y apagón ───────────────────────────────────────────────────

    @Test
    fun elApagonEmpiezaElDiaTres() {
        assertFalse(BlackoutRules.active(BlackoutRules.FROM_DAY - 1))
        assertTrue(BlackoutRules.active(BlackoutRules.FROM_DAY))
    }

    @Test
    fun elVeloNocturnoSeOscureceConApagonSinPasarDelMaximo() {
        assertEquals(0.5f, BlackoutRules.veilAlpha(0.5f, day = 1))
        assertEquals(BlackoutRules.MAX_VEIL, BlackoutRules.veilAlpha(0.5f, day = BlackoutRules.FROM_DAY))
        assertEquals(0.3f, BlackoutRules.veilAlpha(0.2f, day = BlackoutRules.FROM_DAY), 0.0001f)
        assertEquals(0f, BlackoutRules.veilAlpha(0f, day = BlackoutRules.FROM_DAY))
    }

    @Test
    fun elInteriorEstaAOscurasSoloConApagonYSinGenerador() {
        val dia = BlackoutRules.FROM_DAY
        assertFalse(PowerRules.isDark(day = 1, nowMs = 100L, poweredUntilMs = 0L))
        assertTrue(PowerRules.isDark(day = dia, nowMs = 100L, poweredUntilMs = 0L))
        assertFalse(PowerRules.isDark(day = dia, nowMs = 100L, poweredUntilMs = 200L))
        assertTrue(PowerRules.isDark(day = dia, nowMs = 200L, poweredUntilMs = 200L))
    }

    @Test
    fun usarElGeneradorDependeDelDiaElEstadoYLosBidones() {
        val dia = BlackoutRules.FROM_DAY
        assertEquals(GeneratorResult.NOT_NEEDED, PowerRules.check(day = 1, nowMs = 0L, poweredUntilMs = 0L, cans = 3))
        assertEquals(GeneratorResult.ALREADY_ON, PowerRules.check(day = dia, nowMs = 100L, poweredUntilMs = 200L, cans = 3))
        assertEquals(GeneratorResult.NEEDS_FUEL, PowerRules.check(day = dia, nowMs = 100L, poweredUntilMs = 0L, cans = 0))
        assertEquals(GeneratorResult.STARTED, PowerRules.check(day = dia, nowMs = 100L, poweredUntilMs = 0L, cans = PowerRules.CANS_PER_START))
    }

    @Test
    fun elGeneradorDuraDiezMinutos() {
        assertEquals(1_000L + 10L * 60L * 1000L, PowerRules.poweredUntil(1_000L))
    }

    // ── Interacción con X ────────────────────────────────────────────────────

    @Test
    fun xActuaSobreLoMasCercano() {
        assertFalse(InteriorInteractRules.preferWindow(null, null))
        assertFalse(InteriorInteractRules.preferWindow(null, 2f))
        assertTrue(InteriorInteractRules.preferWindow(1f, null))
        assertTrue(InteriorInteractRules.preferWindow(1f, 2f))
        assertFalse(InteriorInteractRules.preferWindow(2f, 1f))
        assertFalse(InteriorInteractRules.preferWindow(2f, 2f))
    }

    // ── Días de supervivencia ────────────────────────────────────────────────

    @Test
    fun losDiasSeCuentanDesdeUnoYNuncaBajan() {
        assertEquals(1, DayRules.daysSurvived(0L))
        assertEquals(1, DayRules.daysSurvived(-5L))
        assertEquals(1, DayRules.daysSurvived(DayRules.DAY_MS - 1))
        assertEquals(2, DayRules.daysSurvived(DayRules.DAY_MS))
    }
}
