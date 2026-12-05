package ovh.gabrielhuav.pow.domain.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Regresión del recorte de población por poca memoria (avisos, histéresis y lectura de /proc/meminfo). */
class MemoryPressureRulesTest {

    @Test
    fun avisaSoloPorDebajoDelUmbral() {
        assertTrue(shouldWarnLowMemory(LOW_MEMORY_THRESHOLD_MB - 1, nowMs = 0L, lastWarnMs = null))
        assertFalse(shouldWarnLowMemory(LOW_MEMORY_THRESHOLD_MB, nowMs = 0L, lastWarnMs = null))
    }

    @Test
    fun respetaElTiempoMinimoEntreAvisos() {
        val ultimo = 1_000L
        assertFalse(shouldWarnLowMemory(100L, ultimo + LOW_MEMORY_WARN_COOLDOWN_MS - 1, ultimo))
        assertTrue(shouldWarnLowMemory(100L, ultimo + LOW_MEMORY_WARN_COOLDOWN_MS, ultimo))
    }

    @Test
    fun conMemoriaCriticaElFactorEsElMasBajo() {
        assertEquals(MemoryPressureRules.CRITICAL_FACTOR, MemoryPressureRules.factor(MemoryPressureRules.CRITICAL_MB - 1, 1.0f))
    }

    @Test
    fun conMemoriaBajaElFactorEsIntermedio() {
        assertEquals(MemoryPressureRules.LOW_FACTOR, MemoryPressureRules.factor(LOW_MEMORY_THRESHOLD_MB - 1, 1.0f))
        assertEquals(MemoryPressureRules.LOW_FACTOR, MemoryPressureRules.factor(MemoryPressureRules.CRITICAL_MB, 1.0f))
    }

    @Test
    fun conMemoriaRecuperadaElFactorVuelveAUno() {
        assertEquals(1.0f, MemoryPressureRules.factor(MemoryPressureRules.RECOVER_MB, MemoryPressureRules.LOW_FACTOR))
    }

    @Test
    fun entreElUmbralYLaRecuperacionSeConservaElFactorActual() {
        val enMedio = (LOW_MEMORY_THRESHOLD_MB + MemoryPressureRules.RECOVER_MB) / 2
        assertEquals(MemoryPressureRules.LOW_FACTOR, MemoryPressureRules.factor(enMedio, MemoryPressureRules.LOW_FACTOR))
        assertEquals(1.0f, MemoryPressureRules.factor(enMedio, 1.0f))
    }

    @Test
    fun unaMedidaImposibleNoCambiaElFactor() {
        assertEquals(0.8f, MemoryPressureRules.factor(-1L, 0.8f))
    }

    @Test
    fun elModoDeAhorroSeActivaPorFactorODensidad() {
        assertTrue(MemoryPressureRules.lowDetail(MemoryPressureRules.LOW_FACTOR))
        assertFalse(MemoryPressureRules.lowDetail(1.0f))
        assertTrue(MemoryPressureRules.lowDetail(1.0f, 0.4f))
        assertTrue(MemoryPressureRules.lowDetail(1.0f, MemoryPressureRules.SAVER_DENSITY_AT_MOST))
        assertFalse(MemoryPressureRules.lowDetail(1.0f, 0.51f))
    }

    @Test
    fun leeMemAvailableDeProcMeminfoEnMegabytes() {
        val meminfo = "MemTotal:        4096000 kB\nMemFree:          100000 kB\nMemAvailable:    2048000 kB\nBuffers: 1 kB\n"
        assertEquals(2000L, MemoryPressureRules.parseMemAvailableMb(meminfo))
    }

    @Test
    fun siNoHayMemAvailableODatosInvalidosDevuelveMenosUno() {
        assertEquals(-1L, MemoryPressureRules.parseMemAvailableMb(""))
        assertEquals(-1L, MemoryPressureRules.parseMemAvailableMb("MemTotal: 100 kB\n"))
        assertEquals(-1L, MemoryPressureRules.parseMemAvailableMb("MemAvailable: abc kB\n"))
        assertEquals(-1L, MemoryPressureRules.parseMemAvailableMb("MemAvailable: -5 kB\n"))
    }
}
