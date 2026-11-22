package ovh.gabrielhuav.pow.domain.platform

/**
 * Idioma ("es" o "en") de los textos que el modo pelea saca de sus **datos** y no de Compose
 * Resources: combos y lecciones del tutorial (`combos.json`), remates, rangos del Examen
 * Extraordinario y subtítulos de voz. Llega al ViewModel como `StreetFighterEnvironment.languageTag`.
 *
 * Sigue la misma regla que los recursos (`values-en` para inglés, `values` en español para todo lo
 * demás), para que la pantalla no mezcle idiomas:
 * - manda lo elegido en Ajustes (`APP_LANGUAGE`: "es", "en", o vacío = idioma del sistema);
 * - si está vacío, el primer idioma preferido del sistema;
 * - solo "en…" da inglés; cualquier otro idioma (o ninguno) da español.
 *
 * Por qué existe: en iOS el entorno de pelea no sobrescribía `languageTag` y quedaba fijo en "es",
 * así que con la app en inglés el tutorial decía "LESSON 1 / 38" (recurso) encima de "Mueve el
 * joystick…" (dato). Medido el 2026-11-21. Android ya lo resolvía con `Locale.getDefault()`.
 */
fun idiomaDelJuego(elegidoEnAjustes: String?, idiomasDelSistema: List<String>): String {
    val elegido = elegidoEnAjustes?.trim().orEmpty()
    val fuente = elegido.ifEmpty { idiomasDelSistema.firstOrNull()?.trim().orEmpty() }
    return if (fuente.take(2).lowercase() == "en") "en" else "es"
}
