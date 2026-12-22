package ovh.gabrielhuav.pow

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * C-13: ningún cómic ni interior deja que Atrás cierre la pantalla sin preguntar. Se mira el código porque las
 * pantallas necesitan un dispositivo; caza el descuido de añadir un interior con un `BackHandler` que sale directo.
 */
class BotonAtrasTest {

    private val codigo = sequenceOf(File("src/main/java"), File("app/src/main/java"))
        .firstOrNull(File::isDirectory)?.resolve("ovh/gabrielhuav/pow/features") ?: error("No se encontró app/src/main/java")

    private val salidaDirecta = Regex("""BackHandler(\([^)]*\))?\s*\{\s*(onExit|onBack|onExitToWorld)\b""")

    @Test
    fun `ninguna pantalla de interior o comic sale directo con Atras`() {
        val directas = listOf("interiores", "campaign").flatMap { carpeta ->
            codigo.resolve(carpeta).walkTopDown().filter { it.extension == "kt" && salidaDirecta.containsMatchIn(it.readText()) }
        }.map { it.name }
        assertEquals(emptyList<String>(), directas)
    }

    @Test
    fun `los comics y los interiores preguntan antes de salir`() {
        val sinPregunta = listOf(
            "campaign/ui/StoryIntroScreen.kt",
            "interiores/escom/ui/InteriorScreenBase.kt",
            "interiores/escom/ui/MetroStationInteriorScreen.kt",
            "interiores/escom/ui/MetrobusStationInteriorScreen.kt",
            "interiores/shinecto/ui/ShineCTOScreen.kt",
            "interiores/zombies/ui/ZombieGameScreen.kt",
        ).filterNot { "ConfirmLeave" in codigo.resolve(it).readText() }
        assertEquals(emptyList<String>(), sinPregunta)
    }
}
