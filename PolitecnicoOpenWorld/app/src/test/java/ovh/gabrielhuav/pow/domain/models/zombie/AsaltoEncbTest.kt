package ovh.gabrielhuav.pow.domain.models.zombie

import java.io.File
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.data.json.PowJson

/** El lobby de la ENCB en el asalto de la M3: tiene salida al mapa, se llega andando a ella y ahí se revive. */
class AsaltoEncbTest {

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
    fun `al morir en el asalto se revive en el lobby desde cualquier sala`() {
        ZombieRoomCatalog.ENCB_STORY_ROOM_IDS.forEach { id ->
            val sala = ZombieRoomCatalog.roomById(id) ?: error("Falta $id")
            assertEquals(ZombieRoomCatalog.ENCB_LOBBY_ID, ZombieRoomCatalog.assaultCheckpoint(sala, mission3Assault = true))
            assertNull(ZombieRoomCatalog.assaultCheckpoint(sala, mission3Assault = false))
        }
    }

    @Test
    fun `el punto de control de la ENCB no afecta a las demas salas`() {
        val otras = ZombieRoomCatalog.rooms.filter { it.id !in ZombieRoomCatalog.ENCB_STORY_ROOM_IDS }
        assertTrue(otras.isNotEmpty() && otras.all { ZombieRoomCatalog.assaultCheckpoint(it, mission3Assault = true) == null })
    }

    @Test
    fun `Atras saca al mapa en todas las salas menos en la ENCB de la Mision 1`() {
        ZombieRoomCatalog.rooms.forEach { sala ->
            val encb = sala.id in ZombieRoomCatalog.ENCB_STORY_ROOM_IDS
            assertEquals(sala.id, !encb, ZombieRoomCatalog.backLeadsToMap(sala, mission3Assault = false))
        }
        assertTrue(ZombieRoomCatalog.backLeadsToMap(lobby, mission3Assault = true))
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
