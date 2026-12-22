package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerSkin

/**
 * Los tres personajes que se eligen al empezar tienen su hoja isométrica completa, con los mismos 40 cuadros que
 * la figura de respaldo. Se comparan los nombres del disco tal cual: Android distingue mayúsculas y Windows no.
 */
class IsoPlayerSheetsTest {

    private val player = sequenceOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull(File::isDirectory)?.resolve("SPRITES/PLAYER") ?: error("No se encontró app/src/main/assets")

    private fun frames(folder: String): Set<String> = player.resolve(folder).walkTopDown().filter { it.isFile }
        .map { it.relativeTo(player.resolve(folder)).invariantSeparatorsPath }.toSet()

    @Test
    fun `cada protagonista trae sus 40 cuadros isometricos`() {
        val expected = frames("EstudianteIso")
        assertEquals(40, expected.size)
        val folders = player.list().orEmpty().toSet()
        listOf(PlayerSkin.escomboy, PlayerSkin.escomgirl, PlayerSkin.robot).forEach { skin ->
            val folder = "${skin.skinFolder}Iso"
            assertTrue("Falta la carpeta $folder", folder in folders)
            assertEquals(folder, expected, frames(folder))
        }
    }
}
