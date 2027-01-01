package ovh.gabrielhuav.pow.features.campaign.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Las viñetas dibujadas para cada protagonista tienen que estar en la lista: si no, el juego no las usa. */
class ComicSkinVariantsTest {

    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull(File::isDirectory) ?: error("No se encontró app/src/main/assets")

    private fun panelsWith(suffix: String) = File(assets, "STORY/INTRO").list().orEmpty()
        .filter { it.endsWith("$suffix.webp") }
        .map { "STORY/INTRO/" + it.removeSuffix("$suffix.webp") + ".webp" }
        .toSet()

    @Test
    fun `cada vineta con version de chica o de robot esta en la lista y tiene las dos`() {
        assertEquals(SKIN_VARIANT_PANELS, panelsWith("Girl"))
        assertEquals(SKIN_VARIANT_PANELS, panelsWith("Robot"))
    }
}
