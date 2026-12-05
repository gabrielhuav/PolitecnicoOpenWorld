@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class)

package ovh.gabrielhuav.pow.domain.platform

import kotlin.native.Platform

/**
 * iOS arranca solo con el modo pelea (+ ajustes y coleccionables).
 * El catálogo real está en `modosDe()`, en `commonMain`: aquí solo se dice DÓNDE estamos.
 */
actual val plataformaActual: PowPlataforma = PowPlataforma.IOS

/**
 * `true` en el `debugFramework` y `false` en el `releaseFramework` (el que enlaza Release en Xcode:
 * Archive → TestFlight / App Store). Ver `modoDesarrolladorDisponible()`.
 */
actual val binarioDebugDeIos: Boolean = Platform.isDebugBinary
