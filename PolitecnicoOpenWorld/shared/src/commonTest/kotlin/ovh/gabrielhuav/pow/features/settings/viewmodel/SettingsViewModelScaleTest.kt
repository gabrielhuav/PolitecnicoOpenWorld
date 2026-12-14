package ovh.gabrielhuav.pow.features.settings.viewmodel

import ovh.gabrielhuav.pow.data.repository.FakeSettings
import ovh.gabrielhuav.pow.data.repository.SettingsRepository
import kotlin.test.Test
import kotlin.test.assertEquals

/** La escala de los controles debe quedar siempre entre 0.6 y 1.4, también en la vista previa sin guardar. */
class SettingsViewModelScaleTest {

    private fun nuevoVm() = SettingsViewModel(SettingsRepository(FakeSettings()))

    @Test
    fun unaEscalaDentroDelRangoSeRespeta() {
        val vm = nuevoVm()
        vm.changeControlsScale(1.2f)
        assertEquals(1.2f, vm.state.value.tempControlsScale)
    }

    @Test
    fun unaEscalaEnormeSeAcotaAlMaximo() {
        val vm = nuevoVm()
        vm.changeControlsScale(5f)
        assertEquals(SettingsRepository.SCALE_MAX, vm.state.value.tempControlsScale)
    }

    @Test
    fun unaEscalaMinimaSeAcotaAlMinimo() {
        val vm = nuevoVm()
        vm.changeControlsScale(-3f)
        assertEquals(SettingsRepository.SCALE_MIN, vm.state.value.tempControlsScale)
    }

    @Test
    fun guardarConservaLaEscalaAcotada() {
        val almacen = FakeSettings()
        val vm = SettingsViewModel(SettingsRepository(almacen))
        vm.changeControlsScale(9f)
        vm.saveControlsSettings()

        assertEquals(SettingsRepository.SCALE_MAX, vm.state.value.controlsScale)
        assertEquals(SettingsRepository.SCALE_MAX, SettingsRepository(almacen).getControlsScale())
    }

    @Test
    fun descartarRegresaALaEscalaGuardada() {
        val vm = nuevoVm()
        vm.changeControlsScale(1.3f)
        vm.discardControlsChanges()
        assertEquals(1.0f, vm.state.value.tempControlsScale)
    }
}
