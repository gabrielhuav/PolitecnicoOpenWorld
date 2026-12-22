package ovh.gabrielhuav.pow.domain.models.zombie

import java.io.File
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.features.interiores.zombies.viewmodel.M2_BACKPACK_X_FRAC
import ovh.gabrielhuav.pow.features.interiores.zombies.viewmodel.M2_BACKPACK_Y_FRAC

/** La matriz de fábrica del Salón 2009 encaja con su fondo (`z_salon_2009.webp`): se llega a la mochila y no se entra en la pared. */
class SalonM2MatrizTest {

    private val assets = sequenceOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull(File::isDirectory) ?: error("No se encontró app/src/main/assets")

    private val salon = ZombieRoomCatalog.roomById(ZombieRoomCatalog.ESCOM_SALON_M2_ID) ?: error("Falta el salón")

    private val filas: List<String> = PowJson.parseToJsonElement(File(assets, "collision_matrices.json").readText())
        .jsonObject.getValue("rooms").jsonObject.getValue(salon.id).jsonArray.map { it.jsonPrimitive.content }

    private fun celda(xFrac: Float, yFrac: Float) = (yFrac * filas.size).toInt() to (xFrac * filas[0].length).toInt()

    /** Celdas (fila, columna) a las que se llega andando desde el punto donde se aparece al entrar. */
    private val alcanzables: Set<Pair<Int, Int>> = run {
        val entrada = ZombieDoorSpawn.besideBackDoor(salon, "za_edificio") ?: error("El salón no tiene puerta de vuelta")
        val inicio = celda(entrada.x, entrada.y)
        val vistas = mutableSetOf(inicio)
        val cola = ArrayDeque(vistas)
        while (cola.isNotEmpty()) {
            val (f, c) = cola.removeFirst()
            listOf(f + 1 to c, f - 1 to c, f to c + 1, f to c - 1)
                .filter { (nf, nc) -> filas.getOrNull(nf)?.getOrNull(nc)?.let { it != '#' } == true }
                .forEach { if (vistas.add(it)) cola.add(it) }
        }
        vistas
    }

    @Test
    fun `el fondo del salon existe`() {
        assertTrue(salon.backgroundAsset, File(assets, salon.backgroundAsset).isFile)
    }

    @Test
    fun `se llega andando a la mochila`() {
        assertTrue(celda(M2_BACKPACK_X_FRAC, M2_BACKPACK_Y_FRAC) in alcanzables)
    }

    @Test
    fun `las dos esquinas de la izquierda son pared`() {
        // El salón de la ENCB tenía ahí una puerta (arriba) y un entrante de piso (abajo); en este fondo es pared lisa.
        val esquinas = (7..10).flatMap { f -> (10..13).map { f to it } } + (58..61).flatMap { f -> (7..13).map { f to it } }
        assertTrue("Se entra en la pared por ${esquinas.filter { it in alcanzables }}", esquinas.none { it in alcanzables })
    }
}
