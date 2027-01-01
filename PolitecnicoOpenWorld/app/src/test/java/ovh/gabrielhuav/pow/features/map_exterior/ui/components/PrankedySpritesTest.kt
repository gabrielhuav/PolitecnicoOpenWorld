package ovh.gabrielhuav.pow.features.map_exterior.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.ai.PrankedyAnimState
import java.io.File

/** Si falta un cuadro, Prankedy parpadea a un emoji en el mapa 2D sin avisar de nada. */
class PrankedySpritesTest {

    private val assets = listOf(File("src/main/assets"), File("app/src/main/assets"))
        .firstOrNull(File::isDirectory) ?: error("No se encontró app/src/main/assets")

    @Test
    fun `cada animacion tiene todos sus cuadros y ninguno de sobra`() {
        assertEquals(PrankedyAnimState.entries.toSet(), PrankedySpriteManager.ANIM_MAP.keys)
        PrankedySpriteManager.ANIM_MAP.values.forEach { anim ->
            val expected = (1..anim.frameCount).map { "${anim.prefix}$it.webp" }.toSet()
            assertEquals(anim.folder, expected, File(assets, "SPRITES/NPC/${anim.folder}").list().orEmpty().toSet())
        }
    }
}
