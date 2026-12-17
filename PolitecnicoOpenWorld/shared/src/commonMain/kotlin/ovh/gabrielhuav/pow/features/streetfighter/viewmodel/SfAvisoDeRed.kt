package ovh.gabrielhuav.pow.features.streetfighter.viewmodel

// ────────────────────────────────────────────────────────────────────────────
// Avisos del multijugador (internet, Wi-Fi local y Bluetooth) en el idioma del juego.
//
// Por qué existe: hasta la 1.0.1 de iOS estos avisos estaban fijos en español, así que
// con la app en inglés el diálogo "1v1 MULTIPLAYER" decía "No se pudo conectar con el
// servidor". Algunos los escribe el servidor de Render (`MultiplayerSF/server.js`) y otros
// las capas de red (`SfMatchClient`, `IosSfLanClient`); los dos siguen mandando el texto en
// español para no romper a los clientes publicados, y el ViewModel lo traduce aquí al
// mostrarlo. Un mensaje que no está en la lista (p. ej. un error técnico del sistema) se
// muestra tal cual.
// ────────────────────────────────────────────────────────────────────────────

internal enum class SfAvisoDeRed(val es: String, val en: String) {
    SERVIDOR_NO_RESPONDE(
        "No se pudo conectar con el servidor. Intenta de nuevo.",
        "Couldn't reach the server. Please try again.",
    ),
    NO_SE_PUDO_CONECTAR("No se pudo conectar", "Couldn't connect"),
    ERROR_DEL_SERVIDOR("Error del servidor", "Server error"),
    CONEXION_PERDIDA("Conexión perdida", "Connection lost"),
    CONEXION_PERDIDA_CON_SERVIDOR("Conexión perdida con el servidor", "Lost the connection to the server"),
    CONEXION_LENTA(
        "La conexión no alcanza a enviar el estado de la pelea",
        "The connection is too slow to send the fight state",
    ),
    ANFITRION_PERDIDO("Se perdió la conexión con el anfitrión", "Lost the connection to the host"),
    ANFITRION_CERRO_SALA("El anfitrión cerró la sala", "The host closed the room"),
    SALA_NO_ENCONTRADA("Sala no encontrada o llena", "Room not found or full"),
    ANFITRION_OCUPADO("El anfitrión está atendiendo otra solicitud", "The host is answering another request"),
    ANFITRION_RECHAZO("El anfitrión rechazó tu solicitud", "The host declined your request"),
    RED_LOCAL("Red local", "Local network"),
    SIN_CONEXION_LAN("Sin conexión LAN", "No local network connection"),
    SIN_SALUDO_LAN("El anfitrión no respondió al saludo LAN", "The host didn't answer on the local network"),
    ;

    /** Texto del aviso: inglés si [langTag] empieza por "en"; si no, español. */
    fun texto(langTag: String): String = if (esIngles(langTag)) en else es

    companion object {
        /**
         * Traduce un aviso que llegó en español (del servidor o de la capa de red) al idioma
         * [langTag]. Si no es uno de la lista, lo devuelve sin cambios.
         */
        fun traducir(mensaje: String, langTag: String): String =
            entries.firstOrNull { it.es == mensaje.trim() }?.texto(langTag) ?: mensaje

        /**
         * "Conexión perdida: <motivo>" con el motivo traducido si se conoce. Sin motivo, o si el
         * motivo es el mismo "Conexión perdida" de `SfMatchClient`, no se repite la frase.
         */
        fun conexionPerdida(motivo: String?, langTag: String): String =
            if (motivo.isNullOrBlank() || motivo.trim() == CONEXION_PERDIDA.es) {
                CONEXION_PERDIDA_CON_SERVIDOR.texto(langTag)
            } else {
                "${CONEXION_PERDIDA.texto(langTag)}: ${traducir(motivo, langTag)}"
            }

        private fun esIngles(langTag: String) = langTag.lowercase().startsWith("en")
    }
}
