package ovh.gabrielhuav.pow.features.streetfighter.ui

import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.platform.PowPlataforma
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.SfOnlineStatus
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.StreetFighterState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class SfOnlineAppearanceTest {
    @Test
    fun `iOS sustituye solo la apariencia de los dos paramedicos remotos`() {
        val combate = StreetFighterState(onlineStatus = SfOnlineStatus.FIGHTING)
        for (id in listOf(SfFighterId.PARAMEDICO, SfFighterId.PARAMEDICO_CRUZ_ROJA)) {
            val motor = combate.copy(cpu = combate.cpu.copy(id = id))
            val mostrado = motor.paraMostrarEn(PowPlataforma.IOS)
            assertEquals(motor.copy(cpu = motor.cpu.copy(id = SfFighterId.ESCOMBOY)), mostrado)
            assertEquals(id, motor.cpu.id)
            assertSame(motor, motor.paraMostrarEn(PowPlataforma.ANDROID))
        }
    }

    @Test
    fun `un rival permitido conserva su identidad en pantalla`() {
        val combate = StreetFighterState(onlineStatus = SfOnlineStatus.FIGHTING)
        assertSame(combate, combate.paraMostrarEn(PowPlataforma.IOS))
    }
}
