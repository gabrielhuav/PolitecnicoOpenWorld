package ovh.gabrielhuav.pow.domain.models.zombie

import java.io.File
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.data.json.PowJson

/**
 * Dónde aparece el jugador al cruzar la puerta «Salón 2009» del Edificio Principal (Misión 2, fase 5).
 *
 * El salón es tipo LOBBY (zona segura) pero no es un lobby de campus. Si `goToRoom` lo tratara como la
 * vuelta de un edificio a su lobby, calcularía el punto con la puerta «Edificio Principal» de
 * `lobby_campus` (otra imagen) y el jugador aparecería fuera del aula dibujada.
 */
class ZombieDoorSpawnTest {

    private val assets = sequenceOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull(File::isDirectory) ?: error("No se encontró app/src/main/assets")

    private fun room(id: String) = ZombieRoomCatalog.roomById(id) ?: error("Falta la sala $id")

    private fun matrizDeFabrica(id: String): CollisionMatrix {
        val raiz = PowJson.parseToJsonElement(File(assets, "collision_matrices.json").readText())
        val filas = raiz.jsonObject.getValue("rooms").jsonObject.getValue(id).jsonArray
        return CollisionMatrix(filas.map { it.jsonPrimitive.content })
    }

    @Test
    fun `entrar al salon desde el edificio no es volver al lobby del campus`() {
        assertFalse(ZombieDoorSpawn.returnsToCampusLobby(room("za_edificio"), room(ZombieRoomCatalog.ESCOM_SALON_M2_ID)))
        // La vuelta de verdad a un lobby de campus conserva su regla.
        assertTrue(ZombieDoorSpawn.returnsToCampusLobby(room("za_edificio"), room(ZombieRoomCatalog.LOBBY_ID)))
    }

    @Test
    fun `al entrar al salon se aparece dentro del aula junto a la puerta de vuelta`() {
        val salon = room(ZombieRoomCatalog.ESCOM_SALON_M2_ID)
        val punto = ZombieDoorSpawn.besideBackDoor(salon, "za_edificio")
        assertNotNull("El salón no tiene puerta de vuelta al Edificio Principal", punto)
        punto!!
        val vuelta = salon.doors.first { it.targetRoomId == "za_edificio" }.hitboxFrac
        // Fuera del hitbox de la puerta (si no, la siguiente X devolvería al jugador al edificio).
        assertFalse(
            "El punto ($punto) cae dentro de la puerta de vuelta $vuelta",
            punto.x in vuelta.left..vuelta.right && punto.y in vuelta.top..vuelta.bottom
        )
        // Sobre piso libre de la matriz de fábrica, por encima de la puerta (dentro del aula).
        assertFalse("El punto ($punto) cae en una celda bloqueada", matrizDeFabrica(salon.id).isBlockedFrac(punto.x, punto.y))
        assertTrue("El punto ($punto) no queda por encima de la puerta de vuelta", punto.y < vuelta.top)
    }
}
