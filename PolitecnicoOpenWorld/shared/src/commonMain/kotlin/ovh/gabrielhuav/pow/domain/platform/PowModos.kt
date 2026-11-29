package ovh.gabrielhuav.pow.domain.platform

import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId

/**
 * 🍏 QUÉ MODOS OFRECE CADA PLATAFORMA.
 *
 * POR QUÉ EXISTE: iOS ofrece **AJUSTES, COLECCIONABLES y el modo pelea**, y nada más. El mundo
 * abierto, la campaña y el multijugador dependen de cosas que hoy NO existen allí (osmdroid/WebView
 * con datos, Bluetooth RFCOMM, WebRTC de Android). En vez de esparcir `if (esAndroid)` por la UI,
 * el catálogo de modos vive aquí, en un solo sitio, y la pantalla solo pregunta.
 *
 * ⚠️ Nota de diseño: lo ÚNICO que se resuelve por `expect/actual` es **en qué plataforma estoy**.
 * La decisión de qué modos hay es LÓGICA PURA ([modosDe]), así que se puede testear el
 * comportamiento de iOS **desde Android**, sin un Mac. Si esto fuese un `expect` entero, la regla
 * de iOS solo se podría comprobar compilando para iOS.
 */
enum class PowModo {
    /** Mundo abierto sin campaña. Necesita mapa con datos, NPCs y red. */
    MUNDO_LIBRE,

    /** Campaña con prólogo, escuelas y partidas guardadas. Vive sobre el mundo abierto. */
    MODO_HISTORIA,

    /** Multijugador del mundo abierto. */
    MULTIJUGADOR,

    /** Ajustes. Solo lee/escribe preferencias: multiplataforma desde la Fase 4. */
    AJUSTES,

    /** Coleccionables. Solo lee la base de datos: multiplataforma desde la Fase 4. */
    COLECCIONABLES,

    /**
     * "Titulación por Combate", el modo pelea. El PRIMERO que llega a iOS.
     *
     * ⚠️ El nombre de CARA AL JUGADOR vive en `menu_street_fighter` (strings), no aquí: ya cambió
     * una vez ("Huelum vs. Goya" → "Titulación por Combate") y esta constante se llama como el
     * código (`street_fighter`/`Sf*`) justamente para no tener que renombrarla en la siguiente.
     */
    STREET_FIGHTER,
}

/** Plataformas en las que corre POW. */
enum class PowPlataforma { ANDROID, IOS }

/**
 * Los modos que se ofrecen en [plataforma].
 *
 * ⚠️ En iOS es una lista CORTA A PROPÓSITO, no una limitación temporal disfrazada: cada modo que
 * falta necesita trabajo real que aún no está hecho (ver `PLAN_MIGRACION_KMP.md`). Antes de añadir
 * uno aquí, comprueba que de verdad funciona en el simulador — este `Set` no habilita nada por sí
 * solo, solo deja de esconder el botón.
 */
fun modosDe(plataforma: PowPlataforma): Set<PowModo> = when (plataforma) {
    PowPlataforma.ANDROID -> PowModo.entries.toSet()
    PowPlataforma.IOS -> setOf(
        PowModo.AJUSTES,
        PowModo.COLECCIONABLES,
        PowModo.STREET_FIGHTER,
    )
}

/** En qué plataforma se está ejecutando. Es lo ÚNICO que cambia por plataforma. */
expect val plataformaActual: PowPlataforma

/** Atajo: ¿está disponible este modo AQUÍ? O sea: ¿se puede JUGAR? */
fun PowModo.disponible(): Boolean = this in modosDe(plataformaActual)

/**
 * ¿Ofrece Titulación por Combate su MULTIJUGADOR (1v1 en línea, Bluetooth y LAN) en [plataforma]?
 *
 * Solo en Android. Los menús y transportes del 1v1 viven en `:app` (`SfOnlineOverlays.kt`,
 * Bluetooth RFCOMM, LAN) y en iOS el modo pelea es sin multijugador (ver
 * `11_SEPARACION_IOS_ANDROID.md` §9). Antes, el botón MULTIJUGADOR del menú del modo se pintaba
 * también en iOS y al pulsarlo no pasaba nada: un botón muerto que la App Store rechaza
 * (Guideline 2.1).
 *
 * ⚠️ No confundir con [PowModo.MULTIJUGADOR], que es el multijugador del MUNDO ABIERTO.
 */
fun sfMultijugadorDisponible(plataforma: PowPlataforma = plataformaActual): Boolean =
    plataforma == PowPlataforma.ANDROID

/**
 * 🍏 ¿Están **todos** los peleadores disponibles desde el primer arranque en [plataforma]?
 *
 * - **iOS: sí.** Decisión del dueño (2026-11-29) para la primera versión de la App Store: el juego
 *   es gratis y se puede jugar con cualquiera desde el inicio. El Arcade sigue desbloqueando
 *   escenarios y coleccionables.
 * - **Android: no**, como hasta hoy: los peleadores se ganan en el Arcade (dificultad MEDIO o más).
 *
 * Lo leen el selector (roster y candados) y los textos del Arcade que prometían "desbloquear
 * peleadores". El Modo Desarrollador sigue desbloqueando todo por su cuenta.
 */
fun todosLosPeleadoresDesbloqueados(plataforma: PowPlataforma = plataformaActual): Boolean =
    plataforma == PowPlataforma.IOS

/**
 * ¿Se pintan avisos de **"en desarrollo"** o **"próximamente"** en [plataforma]? Hoy son dos: la
 * leyenda "ALPHA = peleador de POW en desarrollo (poses aproximadas)" del selector y el
 * "recompensas próximamente" de la dificultad DIFÍCIL del Arcade.
 *
 * - **Android: sí**, como hasta hoy.
 * - **iOS: no.** La App Store rechaza lo que se anuncia como sin terminar (Guideline 2.1) y la regla
 *   del dueño (`09` § "Qué puede enseñar iOS") prohíbe cualquier "próximamente" allí. Decisión del
 *   dueño (2026-11-21): ocultarlos solo en iOS.
 *
 * Si se añade otro aviso de ese tipo a una pantalla compartida, que pregunte aquí.
 */
fun avisosDeDesarrolloVisibles(plataforma: PowPlataforma = plataformaActual): Boolean =
    plataforma == PowPlataforma.ANDROID

/**
 * 🍏 Peleadores que [plataforma] **no enseña en ningún lado**: ni en el selector, ni en la escalera
 * del Arcade, ni en Coleccionables, ni en la galería.
 *
 * - **Android: ninguno**, como hasta hoy.
 * - **iOS: los dos paramédicos** ([SfFighterId.PARAMEDICO_CRUZ_ROJA] y [SfFighterId.PARAMEDICO]). Su
 *   arte lleva el emblema de la Cruz Roja y el texto "CRUZ ROJA MEXICANA", y el nombre dice "Cruz
 *   Roja": ninguno es de uso libre (Convenios de Ginebra; en México, la Ley para el Uso y Protección
 *   de la Denominación y del Emblema de la Cruz Roja). Decisión del dueño (2026-11-28): ocultarlos en
 *   la versión de la App Store hasta rehacer su arte.
 *
 * Toda lista de peleadores que llegue a la UI tiene que pasar por aquí (o por
 * `SfArcadeLadder.participantes()`), no por `SfFighterId.entries` ni `ALL_PARTICIPANTS` a secas.
 */
fun peleadoresOcultosEn(plataforma: PowPlataforma = plataformaActual): Set<SfFighterId> =
    if (plataforma == PowPlataforma.IOS) {
        setOf(SfFighterId.PARAMEDICO_CRUZ_ROJA, SfFighterId.PARAMEDICO)
    } else {
        emptySet()
    }

/** ¿Se enseña este peleador en [plataforma]? Ver [peleadoresOcultosEn]. */
fun SfFighterId.seEnsenaEn(plataforma: PowPlataforma = plataformaActual): Boolean =
    this !in peleadoresOcultosEn(plataforma)

/**
 * ¿Este binario es un binario **Debug de iOS**? Lo da Kotlin/Native (`Platform.isDebugBinary`):
 * `true` con el `debugFramework` (lo que se instala desde Xcode o Android Studio para probar) y
 * `false` con el `releaseFramework`, que es el que enlaza la configuración Release de Xcode, o sea
 * **Product → Archive → TestFlight / App Store**. En Android vale `false`: ahí no hay binario de iOS.
 */
expect val binarioDebugDeIos: Boolean

/**
 * ¿Se ofrece el **Modo Desarrollador** (el interruptor de Ajustes y lo que desbloquea) en
 * [plataforma]?
 *
 * - **Android: siempre**, como hasta hoy.
 * - **iOS: solo en binarios Debug.** Decisión del dueño (2026-11-21): "cuando esté en la App Store,
 *   que se esconda; mientras, déjalo". La build de la tienda se archiva en Release, así que ahí el
 *   interruptor no se pinta y el valor guardado se ignora (un Debug anterior pudo dejar
 *   `DEVELOPER_MODE = true` en UserDefaults, y TestFlight instala encima conservándolo).
 *
 * Por qué importa: el Modo Desarrollador desbloquea todos los peleadores y escenarios (también los
 * extras de desarrollo) y añade Autojuego/Showcase al menú del modo pelea. En la App Store sería un
 * atajo que se salta todo el Arcade.
 *
 * ⚠️ TestFlight también es Release: ahí tampoco sale. Para probar con él, instala un Debug por cable.
 */
fun modoDesarrolladorDisponible(
    plataforma: PowPlataforma = plataformaActual,
    binarioDebugIos: Boolean = binarioDebugDeIos,
): Boolean = plataforma == PowPlataforma.ANDROID || binarioDebugIos

// ─────────────────────────────────────────────────────────────────────────────────────────────
// 🚧 MODOS EN OBRAS — la vitrina de iOS
// ─────────────────────────────────────────────────────────────────────────────────────────────

/**
 * # ⚠️⚠️ EL INTERRUPTOR DE LA APP STORE ⚠️⚠️
 *
 * **Ponlo en `false` ANTES de firmar y subir la build de iOS. Es lo único que hay que tocar.**
 *
 * Con `true`, el menú de iOS pinta también MUNDO LIBRE, MODO HISTORIA y MULTIJUGADOR, marcados
 * como **EN OBRAS**: no llevan a ninguna parte, solo abren un aviso. Sirve para comparar los dos
 * menús lado a lado mientras se porta el mundo abierto.
 *
 * **Por qué hay que apagarlo para publicar:** Apple rechaza apps con funciones anunciadas que no
 * funcionan (App Store Review Guideline 2.1 — *"apps that are not yet complete"*). Un botón que
 * abre un cartel de "en obras" es exactamente eso.
 *
 * En Android no cambia NADA: allí los tres modos están de verdad y `disponible()` ya es `true`.
 *
 * **Estado: APAGADO desde el 2026-11-21** para lanzar Titulación por Combate en la App Store. En
 * iOS el menú pinta solo TITULACIÓN POR COMBATE, COLECCIONABLES y AJUSTES. Encenderlo solo en una
 * build local de comparación, nunca en una build firmada.
 */
const val MODOS_EN_OBRAS_VISIBLES: Boolean = false

/**
 * Modos que [plataforma] **enseña sin poder jugarlos todavía**.
 *
 * ⚠️ **Esto NO es lo mismo que [modosDe].** Un modo en obras se PINTA pero no se JUGA: la pantalla
 * no navega, avisa. Se mantienen separados a propósito, porque `disponible()` es lo que consulta,
 * por ejemplo, Ajustes para decidir si enseña las opciones de mapa y controles — y esas siguen sin
 * tener sentido en iOS.
 */
fun modosEnObrasDe(plataforma: PowPlataforma): Set<PowModo> = when {
    !MODOS_EN_OBRAS_VISIBLES -> emptySet()
    plataforma == PowPlataforma.IOS -> setOf(
        PowModo.MUNDO_LIBRE,
        PowModo.MODO_HISTORIA,
        PowModo.MULTIJUGADOR,
    )
    // En Android no hay nada en obras: lo que se pinta, se juega.
    else -> emptySet()
}

/** ¿Se pinta el botón pero NO se puede jugar? */
fun PowModo.enObras(): Boolean = !disponible() && this in modosEnObrasDe(plataformaActual)

/**
 * ¿Se pinta el botón de este modo en el menú?
 *
 * Es `disponible() || enObras()`. **Úsalo solo para PINTAR.** Para decidir si algo funciona de
 * verdad —navegar, guardar, abrir una sección de Ajustes— la pregunta sigue siendo [disponible].
 */
fun PowModo.sePinta(): Boolean = disponible() || enObras()
