package ovh.gabrielhuav.pow.domain.models.zombie

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.data.repository.WaypointRepository

/**
 * Las puertas de fábrica (`assets/waypoints.json`) no pueden dejar sin entrada una sala del catálogo.
 *
 * Al arrancar los interiores, la lista de puertas de cada sala presente en el JSON SUSTITUYE a la del
 * catálogo (`ZombieInteriorViewModel`, «Aplicar waypoints»). Así se perdió la puerta «Salón 2009» del
 * Edificio Principal y la Misión 2 no se podía terminar (D-01 de CAMPAIGN/05). Este test repite esa
 * sustitución y comprueba que, desde cada sala, se sigue llegando a todas las salas a las que se llega
 * con el catálogo solo. Se mira desde TODAS las salas porque el anillo de ESCOM no tiene una sala sin
 * puertas de entrada (todas tienen «Volver al Lobby» o «EXIT»), y el motor puede arrancar en cualquiera.
 */
class ZombieWaypointsFabricaTest {

    private val assets = sequenceOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull(File::isDirectory) ?: error("No se encontró app/src/main/assets")

    private val sentinelas = setOf(ZombieRoomCatalog.EXIT_TO_WORLD, ZombieRoomCatalog.EXIT_TO_STORY_OUTRO)

    private fun alcanzables(desde: String, puertas: Map<String, List<ZoneDoor>>): Set<String> {
        val vistas = mutableSetOf(desde)
        val pendientes = ArrayDeque(listOf(desde))
        while (pendientes.isNotEmpty()) {
            for (puerta in puertas[pendientes.removeFirst()].orEmpty()) {
                val destino = puerta.targetRoomId
                if (destino !in sentinelas && vistas.add(destino)) pendientes.addLast(destino)
            }
        }
        return vistas
    }

    @Test
    fun `el JSON de fabrica no deja sin entrada ninguna sala del catalogo`() {
        val catalogo = ZombieRoomCatalog.rooms.associate { it.id to it.doors }
        val fabrica = WaypointRepository.decodeRooms(File(assets, "waypoints.json").readText())
        // Misma regla que el VM de interiores: una lista NO vacía del JSON sustituye a la del catálogo.
        val efectivas = catalogo.mapValues { (id, doors) -> fabrica[id]?.takeIf { it.isNotEmpty() } ?: doors }

        val perdidas = catalogo.keys.flatMap { entrada ->
            (alcanzables(entrada, catalogo) - alcanzables(entrada, efectivas)).map { "$it (desde $entrada)" }
        }
        assertTrue(
            "Salas del catálogo que se quedan sin entrada con assets/waypoints.json: $perdidas",
            perdidas.isEmpty()
        )
    }

    @Test
    fun `las puertas del JSON de fabrica llevan a salas que existen`() {
        val ids = ZombieRoomCatalog.rooms.map { it.id }.toSet()
        val fabrica = WaypointRepository.decodeRooms(File(assets, "waypoints.json").readText())
        val rotas = fabrica.flatMap { (sala, puertas) ->
            puertas.map { it.targetRoomId }
                .filter { it !in ids && it !in sentinelas }
                .map { "$sala → $it" }
        }
        assertTrue("Puertas de fábrica que llevan a salas inexistentes: $rotas", rotas.isEmpty())
    }
}
