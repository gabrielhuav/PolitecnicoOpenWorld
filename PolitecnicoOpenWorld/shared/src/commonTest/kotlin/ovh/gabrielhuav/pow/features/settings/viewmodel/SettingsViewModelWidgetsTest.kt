package ovh.gabrielhuav.pow.features.settings.viewmodel

import ovh.gabrielhuav.pow.data.repository.FakeSettings
import ovh.gabrielhuav.pow.data.repository.SettingsRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Los widgets de caché y FPS deben recordarse entre sesiones, igual que zoom, velocímetro y coordenadas. */
class SettingsViewModelWidgetsTest {

    @Test
    fun valoresDeFabricaSonCacheVisibleYFpsOculto() {
        val repo = SettingsRepository(FakeSettings())
        assertTrue(repo.getShowCacheWidget())
        assertFalse(repo.getShowFpsWidget())
    }

    @Test
    fun apagarElWidgetDeCacheSeConservaAlReabrir() {
        val almacen = FakeSettings()
        SettingsViewModel(SettingsRepository(almacen)).toggleCacheWidget(false)

        val reabierto = SettingsViewModel(SettingsRepository(almacen))

        assertFalse(reabierto.state.value.showCacheWidget)
    }

    @Test
    fun encenderElWidgetDeFpsSeConservaAlReabrir() {
        val almacen = FakeSettings()
        SettingsViewModel(SettingsRepository(almacen)).toggleFpsWidget(true)

        val reabierto = SettingsViewModel(SettingsRepository(almacen))

        assertTrue(reabierto.state.value.showFpsWidget)
    }

    @Test
    fun cambiarUnWidgetNoAlteraElOtro() {
        val almacen = FakeSettings()
        val vm = SettingsViewModel(SettingsRepository(almacen))

        vm.toggleFpsWidget(true)

        assertTrue(vm.state.value.showCacheWidget)
        assertEquals(true, SettingsRepository(almacen).getShowCacheWidget())
    }
}
