package ovh.gabrielhuav.pow.assets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** El dibujo de un aviso sale del emoji con que empieza su texto (`TextoDeAviso`): en los dos idiomas tiene que ser el mismo. */
class EmojiDeLosTextosTest {

    private val raiz = listOf(File(".."), File(".")).first { File(it, "shared/src/commonMain").isDirectory }

    private fun emojis(archivo: String): Map<String, String> = Regex("<string name=\"(\\w+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        .findAll(File(raiz, archivo).readText())
        .associate { it.groupValues[1] to it.groupValues[2].takeWhile { c -> c.code >= PRIMER_SIMBOLO } }
        .filterValues { it.isNotEmpty() }

    @Test
    fun `cada texto empieza con el mismo emoji en espanol y en ingles`() {
        for (carpeta in listOf("app/src/main/res", "shared/src/commonMain/composeResources")) {
            val espanol = emojis("$carpeta/values/strings.xml")
            assertTrue(carpeta, espanol.isNotEmpty())
            assertEquals(carpeta, espanol, emojis("$carpeta/values-en/strings.xml"))
        }
    }

    private companion object {
        /** Desde las flechas en adelante ya no hay letras, comillas ni guiones de estos dos idiomas. */
        const val PRIMER_SIMBOLO = 0x2190
    }
}
