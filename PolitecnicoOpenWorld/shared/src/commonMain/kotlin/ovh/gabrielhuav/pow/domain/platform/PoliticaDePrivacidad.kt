package ovh.gabrielhuav.pow.domain.platform

/**
 * 🍏 Política de privacidad de la versión de iOS (App Store). La abre la pestaña "Privacidad" de
 * Ajustes y es la misma URL que va en App Store Connect: la Guideline 5.1.1(i) pide el enlace en la
 * ficha **y** dentro de la app.
 *
 * Vive en la rama `gh-pages` junto a las páginas de Google Play (`policy_en_es.html` y
 * `account-deletion.html`), que NO se tocan: la de Android describe cuentas, Firebase y ubicación,
 * que la versión de iOS no tiene. Android sigue enlazando la suya desde Ajustes → Cuenta.
 */
const val POLITICA_PRIVACIDAD_IOS_URL =
    "https://gabrielhuav.github.io/PolitecnicoOpenWorld/policy_ios_en_es.html"
