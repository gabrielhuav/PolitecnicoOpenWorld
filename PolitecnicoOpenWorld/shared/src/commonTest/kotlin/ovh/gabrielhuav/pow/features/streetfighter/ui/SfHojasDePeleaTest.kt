package ovh.gabrielhuav.pow.features.streetfighter.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterData
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId

class SfHojasDePeleaTest {

    // ───────────── cuánta memoria tiene el teléfono ─────────────

    @Test
    fun solo_los_iphone_de_2_y_3_GB_van_justos() {
        val gb = 1_000_000_000L
        assertTrue(esMemoriaJusta(2 * gb), "iPhone 8")
        assertTrue(esMemoriaJusta(3 * gb), "iPhone XR")
        assertFalse(esMemoriaJusta(3_900_000_000L), "iPhone 11: dice algo menos de 4 GB")
        assertFalse(esMemoriaJusta(6 * gb), "iPhone 15")
        assertFalse(esMemoriaJusta(0), "si no se sabe, no se quita resolución")
    }

    // ───────────── el almacén ─────────────

    @Test
    fun no_vuelve_a_decodificar_lo_que_ya_tiene() = runBlocking {
        val almacen = SfAlmacenDeHojas()
        var veces = 0
        repeat(3) { almacen.cargar(SfFighterId.ROBOT) { veces++; hoja() } }
        assertEquals(1, veces)
        assertEquals(setOf(SfFighterId.ROBOT), almacen.de(SfFighterId.entries.toSet()).keys)
    }

    @Test
    fun una_hoja_que_no_se_pudo_decodificar_no_rompe_la_pelea() = runBlocking {
        val almacen = SfAlmacenDeHojas()
        almacen.cargar(SfFighterId.ROBOT) { null }
        almacen.cargar(SfFighterId.ESCOMBOY) { hoja() }
        assertFalse(SfFighterId.ROBOT in almacen)
        assertTrue(SfFighterId.ESCOMBOY in almacen)
    }

    @Test
    fun un_relevo_a_media_carga_no_tira_lo_que_ya_se_decodifico() = runBlocking {
        val almacen = SfAlmacenDeHojas()
        val empezo = CompletableDeferred<Unit>()
        val termina = CompletableDeferred<Unit>()
        val pedidas = mutableListOf<SfFighterId>()

        // La primera carga pide dos peleadores; el relevo la cancela mientras decodifica al primero.
        val primera = launch {
            listOf(SfFighterId.ROBOT, SfFighterId.ESCOMGIRL).forEach { id ->
                almacen.cargar(id) { pedidas += id; empezo.complete(Unit); termina.await(); hoja() }
            }
        }
        empezo.await()
        primera.cancel()
        val segunda = launch { almacen.cargar(SfFighterId.ROBOT) { pedidas += SfFighterId.ROBOT; hoja() } }
        yield()
        termina.complete(Unit)
        primera.join()
        segunda.join()

        assertTrue(SfFighterId.ROBOT in almacen)
        // Ni se repite el primero ni se sigue con el segundo, que ya no hacía falta.
        assertEquals(listOf(SfFighterId.ROBOT), pedidas)
    }

    @Test
    fun una_hoja_que_llega_despues_de_salir_no_se_guarda() = runBlocking {
        val almacen = SfAlmacenDeHojas()
        val empezo = CompletableDeferred<Unit>()
        val termina = CompletableDeferred<Unit>()
        val carga = launch { almacen.cargar(SfFighterId.ROBOT) { empezo.complete(Unit); termina.await(); hoja() } }
        empezo.await()

        almacen.vaciar() // el jugador vuelve al selector
        termina.complete(Unit)
        carga.join()

        assertFalse(SfFighterId.ROBOT in almacen)
    }

    @Test
    fun nunca_se_decodifican_dos_a_la_vez() = runBlocking {
        val almacen = SfAlmacenDeHojas()
        var ahora = 0
        var maximo = 0
        val cargas = listOf(SfFighterId.ROBOT, SfFighterId.ESCOMBOY, SfFighterId.ESCOMGIRL).map { id ->
            launch {
                almacen.cargar(id) {
                    ahora++
                    maximo = maxOf(maximo, ahora)
                    repeat(3) { yield() }
                    ahora--
                    hoja()
                }
            }
        }
        cargas.forEach { it.join() }
        assertEquals(1, maximo)
        cargas.forEach { it.cancelAndJoin() }
    }

    @Test
    fun al_quedar_eliminado_un_peleador_se_suelta_su_hoja() = runBlocking {
        val almacen = SfAlmacenDeHojas()
        listOf(SfFighterId.ROBOT, SfFighterId.ESCOMBOY).forEach { almacen.cargar(it) { hoja() } }
        almacen.conservarSolo(setOf(SfFighterId.ESCOMBOY))
        assertEquals(setOf(SfFighterId.ESCOMBOY), almacen.de(SfFighterId.entries.toSet()).keys)
    }

    private fun hoja() = SfHojaDePelea(SfFighterData(emptyMap(), emptyMap()), 1f, emptyMap(), atlas = null)
}
