package ovh.gabrielhuav.pow.features.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.interior.PowerRules
import ovh.gabrielhuav.pow.domain.models.survival.SearchProfile
import ovh.gabrielhuav.pow.domain.models.survival.StreetFood
import ovh.gabrielhuav.pow.domain.models.survival.WeaponKind
import ovh.gabrielhuav.pow.domain.models.zombie.GeneratedInteriors
import ovh.gabrielhuav.pow.domain.models.zombie.ZombieRoomCatalog
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.sonidoAlServir
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.sonidoDeGolpe
import ovh.gabrielhuav.pow.features.map_exterior.world3d.LargoOgg
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d
import java.io.File

/** Qué suena con cada arma, en cada puesto y en cada interior. */
class SonidosDelJuegoTest {

    @Test
    fun cada_arma_suena_a_lo_que_es() {
        assertEquals(SonidoMundo3d.FILO_GOLPE_1, sonidoDeGolpe(WeaponKind.MACHETE, dio = true))
        assertEquals(SonidoMundo3d.SARTEN_GOLPE_1, sonidoDeGolpe(WeaponKind.SARTEN, dio = true))
        assertEquals(SonidoMundo3d.PALO_GOLPE_1, sonidoDeGolpe(WeaponKind.PALO_CLAVOS, dio = true))
        assertEquals(SonidoMundo3d.BATE, sonidoDeGolpe(WeaponKind.MARTILLO, dio = true))
        // A la lámina suena el coche, no el arma; a puñetazos suena el puño.
        assertEquals(SonidoMundo3d.BATE_LAMINA_1, sonidoDeGolpe(WeaponKind.SARTEN, dio = true, coche = true))
        assertEquals(SonidoMundo3d.GOLPE_PUNO_1, sonidoDeGolpe(WeaponKind.PUNOS, dio = true, coche = true))
        assertEquals(SonidoMundo3d.FILO_AIRE_1, sonidoDeGolpe(WeaponKind.HACHA, dio = false))
        assertEquals(SonidoMundo3d.GOLPE_FALLADO_1, sonidoDeGolpe(WeaponKind.PUNOS, dio = false))
    }

    /** Quien come antes de que le sirvan se oye raro: la espera tiene que cubrir la variante más larga. */
    @Test
    fun se_come_cuando_ya_sirvieron() {
        for (comida in StreetFood.entries) {
            val (servir, tarda) = sonidoAlServir(comida)
            val largo = (0 until servir.variantes).maxOf { duracionMs(SonidoMundo3d.variante(servir, it)) }
            assertTrue("$comida: $servir dura $largo y se esperan $tarda", tarda >= largo)
        }
    }

    @Test
    fun cada_sala_tiene_su_fondo() {
        val salas = ZombieRoomCatalog.rooms.map { it.id }
        for (id in listOf("za_auditorio", "za_biblioteca", "za_cafeteria", "za_palapas", "za_edificio", "za_canchas_futbol", "fes_edificio", ZombieRoomCatalog.ESCOM_SALON_M2_ID)) {
            assertTrue("Ya no existe la sala $id", id in salas)
            assertNotNull(id, fondoDeSala(id, supervivencia = false))
        }
        // Los de la ENCB ya traen su música.
        assertNull(fondoDeSala(ZombieRoomCatalog.ENCB_LOBBY_ID, supervivencia = false))
    }

    @Test
    fun los_edificios_del_campus_suenan_a_pasillo_solo_sin_supervivencia() {
        val escuela = GeneratedInteriors.idFor(7L, SearchProfile.ESCUELA, 20.0, 20.0)
        assertEquals(SonidoMundo3d.AMBIENTE_CAMPUS_PASILLO, fondoDeSala(escuela, supervivencia = false))
        assertNull(fondoDeSala(escuela, supervivencia = true))
        assertNull(fondoDeSala(GeneratedInteriors.idFor(7L, SearchProfile.TALLER, 20.0, 20.0), supervivencia = false))
    }

    @Test
    fun la_marcha_de_la_planta_espera_al_arranque_solo_si_acaba_de_encenderse() {
        assertTrue(faltaParaLaMarcha(PowerRules.GENERATOR_MS) >= duracionMs(SonidoMundo3d.PLANTA_LUZ_ARRANCA) - 100L)
        assertEquals(0L, faltaParaLaMarcha(PowerRules.GENERATOR_MS / 2))
    }

    @Test
    fun la_estacion_suena_a_taquilla_hasta_cruzar_el_torniquete() {
        assertEquals(SonidoMundo3d.AMBIENTE_METRO_TAQUILLA, fondoDeEstacion(viajando = false, llegaTren = false, enAnden = false))
        assertEquals(SonidoMundo3d.AMBIENTE_ANDEN_METRO, fondoDeEstacion(viajando = false, llegaTren = false, enAnden = true))
        assertEquals(SonidoMundo3d.AMBIENTE_METRO_FRENADO, fondoDeEstacion(viajando = false, llegaTren = true, enAnden = true))
        assertEquals(SonidoMundo3d.AMBIENTE_VAGON_MOVIMIENTO, fondoDeEstacion(viajando = true, llegaTren = true, enAnden = true))
    }

    private fun duracionMs(s: SonidoMundo3d): Long =
        LargoOgg.milisegundos(File("src/main/assets/${s.ruta}").readBytes())
}
