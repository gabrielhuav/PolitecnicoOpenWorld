package ovh.gabrielhuav.pow.domain.platform

import kotlin.test.Test
import kotlin.test.assertEquals

class IdiomaDelJuegoTest {

    @Test
    fun `lo elegido en Ajustes manda sobre el idioma del telefono`() {
        assertEquals("en", idiomaDelJuego("en", listOf("es-MX")))
        assertEquals("es", idiomaDelJuego("es", listOf("en-US")))
    }

    @Test
    fun `sin eleccion se usa el primer idioma preferido del sistema`() {
        assertEquals("en", idiomaDelJuego("", listOf("en-US", "es-MX")))
        assertEquals("es", idiomaDelJuego(null, listOf("es-MX", "en-US")))
    }

    @Test
    fun `cualquier idioma que no sea ingles cae en espanol como los recursos`() {
        // Compose Resources usa values (español) para todo lo que no tiene carpeta propia.
        assertEquals("es", idiomaDelJuego("", listOf("fr-FR")))
        assertEquals("es", idiomaDelJuego("", emptyList()))
        assertEquals("es", idiomaDelJuego(null, emptyList()))
    }

    @Test
    fun `tolera mayusculas espacios y variantes regionales`() {
        assertEquals("en", idiomaDelJuego(" EN ", emptyList()))
        assertEquals("en", idiomaDelJuego("   ", listOf("en-GB")))
        assertEquals("es", idiomaDelJuego("es-419", listOf("en-US")))
    }
}
