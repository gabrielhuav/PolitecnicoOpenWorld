package ovh.gabrielhuav.pow.data.repository

import ovh.gabrielhuav.pow.domain.models.map.FootprintWay
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * Contrato entre la app y la rama `datos-edificios` (tools/edificios/generar_celdas_edificios.py). Si la clave de
 * celda o el formato cambian de un solo lado, la app pide archivos que no existen o no los entiende y vuelve a
 * depender de Overpass en vivo, sin ningún error visible.
 */
class EdificiosEstaticosTest {

    @AfterTest
    fun limpiar() = EdificiosEstaticos.olvidar()

    @Test
    fun `la url de ESCOM apunta a la rama datos-edificios con la clave de las calles`() {
        assertEquals(
            "https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/datos-edificios/v1/celdas/975_-4958.json",
            EdificiosEstaticos.url(19.504603, -99.145985),
        )
    }

    @Test
    fun `una celda del generador se lee con sus etiquetas`() {
        // Recorte con el formato exacto de generar_celdas_edificios.py.
        val celda = """{"source":"© OpenStreetMap contributors, ODbL","celda":"975_-4958","ways":[""" +
            """{"id":10,"tags":{"building":"university","name":"ESCOM","building:levels":"3"},""" +
            """"pts":[[19.504,-99.147],[19.504,-99.146],[19.505,-99.146],[19.505,-99.147],[19.504,-99.147]]},""" +
            """{"id":12,"tags":{"building":"yes"},"pts":[[19.504,-99.147],[19.504,-99.146],[19.504,-99.147]]}]}"""
        val ways = OverpassRepository().parseStaticBuildingsJson(celda)!!
        assertEquals(listOf(10L), ways.map { it.id }) // el polígono de 3 puntos no sirve para dibujar ni chocar
        assertEquals("3", ways[0].tags["building:levels"])
        assertEquals(listOf(19.504, -99.147), ways[0].pts.first())
    }

    @Test
    fun `una pagina de error o un JSON sin ways no es una celda`() {
        val repo = OverpassRepository()
        assertNull(repo.parseStaticBuildingsJson("<html><body>404: Not Found</body></html>"))
        assertNull(repo.parseStaticBuildingsJson("404: Not Found"))
        assertNull(repo.parseStaticBuildingsJson("""{"elements":[]}"""))
        assertNull(repo.parseStaticBuildingsJson("""{"ways":[{"id":"""))
    }

    @Test
    fun `una celda vacia es una respuesta valida`() {
        assertEquals(emptyList(), OverpassRepository().parseStaticBuildingsJson("""{"source":"x","ways":[]}"""))
    }

    @Test
    fun `solo se recuerda la ultima celda leida`() {
        val ways = listOf(FootprintWay(1, mapOf("building" to "yes"), emptyList()))
        EdificiosEstaticos.guardar("975_-4958", ways)
        assertSame(ways, EdificiosEstaticos.enMemoria("975_-4958"))
        assertNull(EdificiosEstaticos.enMemoria("976_-4958"))
        EdificiosEstaticos.guardar("976_-4958", emptyList())
        assertNull(EdificiosEstaticos.enMemoria("975_-4958"))
    }
}
