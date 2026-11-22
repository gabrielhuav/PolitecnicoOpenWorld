package ovh.gabrielhuav.pow.domain.platform

/** En Android está TODO el juego: es la versión que llevan los jugadores hoy. */
actual val plataformaActual: PowPlataforma = PowPlataforma.ANDROID

/** En Android no hay binario de iOS. `modoDesarrolladorDisponible()` no lo mira aquí. */
actual val binarioDebugDeIos: Boolean = false
