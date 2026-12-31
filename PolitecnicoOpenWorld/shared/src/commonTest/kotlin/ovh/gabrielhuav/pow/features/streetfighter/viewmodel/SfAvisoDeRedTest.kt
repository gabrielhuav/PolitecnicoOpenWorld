package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class SfAvisoDeRedTest {

    /** Textos que manda `MultiplayerSF/server.js` en ERROR y JOIN_REJECTED: si cambian allá, cambian aquí. */
    private val mensajesDelServidor = listOf(
        "Sala no encontrada o llena",
        "El anfitrión está atendiendo otra solicitud",
        "El anfitrión rechazó tu solicitud",
        "El anfitrión cerró la sala",
    )

    /** Textos fijos de `SfMatchClient` e `IosSfLanClient`, que llegan al ViewModel como motivo. */
    private val mensajesDeLaRed = listOf(
        "Conexión perdida",
        "La conexión no alcanza a enviar el estado de la pelea",
        "Red local",
        "Sin conexión LAN",
        "El anfitrión no respondió al saludo LAN",
    )

    @Test
    fun `en espanol cada aviso sale igual que antes`() {
        assertEquals(
            "No se pudo conectar con el servidor. Intenta de nuevo.",
            SfAvisoDeRed.SERVIDOR_NO_RESPONDE.texto("es"),
        )
        assertEquals("El anfitrión cerró la sala", SfAvisoDeRed.ANFITRION_CERRO_SALA.texto("es-MX"))
    }

    @Test
    fun `en ingles cada aviso tiene texto propio`() {
        for (aviso in SfAvisoDeRed.entries) {
            assertNotEquals(aviso.es, aviso.texto("en"), "$aviso sigue en español")
            assertEquals(aviso.en, aviso.texto("en-US"))
        }
    }

    @Test
    fun `los mensajes del servidor y de la red se traducen al ingles`() {
        for (mensaje in mensajesDelServidor + mensajesDeLaRed) {
            assertNotEquals(mensaje, SfAvisoDeRed.traducir(mensaje, "en"), "«$mensaje» no tiene traducción")
            assertEquals(mensaje, SfAvisoDeRed.traducir(mensaje, "es"))
        }
        assertEquals("Room not found or full", SfAvisoDeRed.traducir("Sala no encontrada o llena", "en"))
    }

    @Test
    fun `un mensaje desconocido se muestra tal cual`() {
        assertEquals("Timed out waiting for 4000 ms", SfAvisoDeRed.traducir("Timed out waiting for 4000 ms", "en"))
        assertEquals("Socket closed", SfAvisoDeRed.traducir("Socket closed", "es"))
    }

    @Test
    fun `conexion perdida traduce el motivo y no repite la frase`() {
        assertEquals("Lost the connection to the server", SfAvisoDeRed.conexionPerdida(null, "en"))
        assertEquals("Lost the connection to the server", SfAvisoDeRed.conexionPerdida("Conexión perdida", "en"))
        assertEquals("Conexión perdida con el servidor", SfAvisoDeRed.conexionPerdida(" ", "es"))
        assertEquals(
            "Connection lost: The connection is too slow to send the fight state",
            SfAvisoDeRed.conexionPerdida("La conexión no alcanza a enviar el estado de la pelea", "en"),
        )
        assertEquals("Conexión perdida: Broken pipe", SfAvisoDeRed.conexionPerdida("Broken pipe", "es"))
    }
}
