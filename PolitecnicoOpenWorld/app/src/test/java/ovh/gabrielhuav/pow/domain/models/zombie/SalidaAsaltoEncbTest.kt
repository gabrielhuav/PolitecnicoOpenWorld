package ovh.gabrielhuav.pow.domain.models.zombie

import java.io.File
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.data.json.PowJson

/** La salida al mapa del lobby de la ENCB: solo en el asalto de la M3, y se llega andando hasta ella. */
class SalidaAsaltoEncbTest {

    private val assets = sequenceOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull(File::isDirectory) ?: error("No se encontró app/src/main/assets")

    private val lobby = ZombieRoomCatalog.roomById(ZombieRoomCatalog.ENCB_LOBBY_ID) ?: error("Falta el lobby")

    private fun salidas(room: ZombieRoom, asalto: Boolean) =
        ZombieRoomCatalog.activeDoors(room, asalto).filter { it.targetRoomId == ZombieRoomCatalog.EXIT_TO_WORLD }

    @Test
    fun `en el asalto solo el lobby tiene salida al mapa`() {
        val conSalida = ZombieRoomCatalog.ENCB_STORY_ROOM_IDS
            .filter { id -> salidas(ZombieRoomCatalog.roomById(id) ?: error("Falta $id"), asalto = true).isNotEmpty() }
        assertEquals(listOf(ZombieRoomCatalog.ENCB_LOBBY_ID), conSalida)
        assertTrue(ZombieRoomCatalog.activeDoors(lobby, mission3Assault = true).containsAll(lobby.doors))
    }

    @Test
    fun `fuera del asalto el lobby no tiene salida al mapa`() {
        assertTrue(salidas(lobby, asalto = false).isEmpty())
    }

    @Test
    fun `se llega andando a la salida y no se aparece encima`() {
        val filas = PowJson.parseToJsonElement(File(assets, "collision_matrices.json").readText())
            .jsonObject.getValue("rooms").jsonObject.getValue(lobby.id).jsonArray.map { it.jsonPrimitive.content }
        val zona = salidas(lobby, asalto = true).single().hitboxFrac.toWorldRect(1f, 1f)
        val entrada = lobby.playerSpawnFrac
        assertFalse(zona.contains(entrada.x, entrada.y))

        val inicio = (entrada.y * filas.size).toInt() to (entrada.x * filas[0].length).toInt()
        val vistas = mutableSetOf(inicio)
        val cola = ArrayDeque(vistas)
        while (cola.isNotEmpty()) {
            val (f, c) = cola.removeFirst()
            listOf(f + 1 to c, f - 1 to c, f to c + 1, f to c - 1)
                .filter { (nf, nc) -> filas.getOrNull(nf)?.getOrNull(nc)?.let { it != '#' } == true }
                .forEach { if (vistas.add(it)) cola.add(it) }
        }
        assertTrue(vistas.any { (f, c) -> zona.contains((c + 0.5f) / filas[0].length, (f + 0.5f) / filas.size) })
    }
}
