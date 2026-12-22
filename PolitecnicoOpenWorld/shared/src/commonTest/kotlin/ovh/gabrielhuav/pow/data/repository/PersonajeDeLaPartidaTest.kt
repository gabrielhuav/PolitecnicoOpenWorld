package ovh.gabrielhuav.pow.data.repository

import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerSkin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Al cargar una partida vuelve SU personaje. El mapa, los interiores y el cómic lo leen de los ajustes, así que
 * restaurarlo solo en el estado del mapa no basta: el siguiente `ON_RESUME` lo cambiaba por el último elegido.
 */
class PersonajeDeLaPartidaTest {

    private val almacen = FakeSettings()
    private val ajustes = SettingsRepository(almacen)

    /** Otra instancia sobre el mismo almacén: así lo leen los interiores y el cómic. */
    private fun elQueVenLosDemas() = SettingsRepository(almacen).getPlayerSkin()

    @Test
    fun cargarDejaElegidoElPersonajeDeLaPartida() {
        ajustes.savePlayerSkin(PlayerSkin.robot)

        assertEquals(PlayerSkin.escomgirl, ajustes.restorePlayerSkin("escomgirl"))
        assertEquals(PlayerSkin.escomgirl, elQueVenLosDemas())
    }

    @Test
    fun cadaPersonajeSobreviveAGuardarYCargar() {
        PlayerSkin.entries.forEach { guardado ->
            val otro = PlayerSkin.entries.first { it != guardado }
            ajustes.savePlayerSkin(otro)

            assertEquals(guardado, ajustes.restorePlayerSkin(guardado.name))
            assertEquals(guardado, elQueVenLosDemas())
        }
    }

    @Test
    fun unGuardadoSinPersonajeConservaElActual() {
        ajustes.savePlayerSkin(PlayerSkin.robot)

        listOf("", null).forEach { guardado ->
            assertEquals(PlayerSkin.robot, ajustes.restorePlayerSkin(guardado))
            assertEquals(PlayerSkin.robot, elQueVenLosDemas())
        }
    }

    @Test
    fun unPersonajeQueYaNoExisteConservaElActual() {
        ajustes.savePlayerSkin(PlayerSkin.escomboy)

        assertEquals(PlayerSkin.escomboy, ajustes.restorePlayerSkin("REY_BROMAS"))
        assertEquals(PlayerSkin.escomboy, elQueVenLosDemas())
    }

    @Test
    fun sinNadaQueRestaurarNoSeEscribeNada() {
        assertEquals(PlayerSkin.LAZARO, ajustes.restorePlayerSkin(""))
        assertTrue(almacen.keys.isEmpty())
    }
}
