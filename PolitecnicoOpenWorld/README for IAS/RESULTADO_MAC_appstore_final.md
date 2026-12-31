# 🍏 RESULTADO MAC — prueba final de iOS para la App Store (2026-11-21/22)

> Ejecutado por Claude Code en la Mac del dueño siguiendo `PROMPT_MAC_appstore_final.md` (ya retirado;
> su §7, los pasos de App Store Connect, está copiada al final de este documento).
> Rama `ios/appstore-final` (el dueño la publica con GitHub Desktop), creada sobre la cabeza del
> **PR #189** (`2f436a70`) porque el PR #189 **aún no estaba unido** a `main`. Se probó la rama del PR,
> no `main`. El 2026-12-03 el dueño pidió abrir el PR sin esperar al #189: lleva también sus 26 commits
> hasta `2f436a70` (no los 284 que se subieron al #189 después). Se une sin conflictos con `main` y con
> la cabeza actual del #189.
> Los borradores sin commitear que había en `pr/184` quedaron en `git stash` ("borradores docs
> 2026-11-15…"); todos estaban ya en #188/#189.

## ✅ Publicada: **POW 1.0 (2) salió en la App Store el 2026-11-30** (desde el 2026-12-05 la versión vigente es la 1.0.1 (3))

- ✅ **En la App Store:** https://apps.apple.com/mx/app/pow-titulaci%C3%B3n-por-combate/id6840441613
  (gratis, iPhone y iPad, iOS 16 o más, 174 países). Aprobada tras el reenvío del 2026-11-29 (abajo).

- ✅ **Bundle listo:** tests en verde (**383** iOS + **383** JVM + **164** app, 2026-11-28),
  Release compila para iPhone y simulador, manifiesto de privacidad medido contra el binario, decisiones
  del dueño aplicadas y verificadas en el build final, la app ya no mezcla idiomas, y **13 capturas de
  tienda** (8 de iPhone 6,9″ y 5 de iPad 13″). Ficha lista para pegar: [`APPSTORE_FICHA.md`](APPSTORE_FICHA.md).
- ✅ **iPhone 15 con el build final** (2026-11-22): el dueño lo probó ("todo bien"); POW estuvo abierto
  4,5 h, con la pantalla bloqueada y en modo En espera, sin cierres ni `POW-CRASH`.
- ✅ **Cuenta de pago activa** (2026-11-28): Apple Developer Program como persona física, renovación
  automática el 28-nov-2027. El ID de equipo sigue siendo **FRNJ5FXYDY** (el mismo del equipo gratuito).
- ✅ **App creada en App Store Connect** (2026-11-28): "POW: Titulación por Combate", iOS 1.0, idioma
  principal Español (México), ID de pack `ovh.gabrielhuav.POW`, SKU `POW-IOS-01`, acceso ilimitado.
- ✅ **Build 1.0 (1) subido** el 2026-11-28 a las 17:11, con permiso del dueño (Release, ícono AppIcon
  1024 dentro, guardián del manifiesto en verde; lleva los paramédicos ocultos y el arreglo de la
  Facultad de Medicina). El primer intento falló porque Xcode tenía la cuenta del equipo gratuito; el
  dueño volvió a iniciar sesión en Xcode y el `-exportArchive` terminó con `Upload succeeded`. App Store
  Connect lo muestra en TestFlight → Cargas de compilaciones como **Procesando**.
- ✅ **Página de soporte publicada:** `support_ios_en_es.html` (PR **#191** a `gh-pages`, `bb9641b7`),
  `https://gabrielhuav.github.io/PolitecnicoOpenWorld/support_ios_en_es.html`.
- ✅ **Paramédicos ocultos en iOS** (decisión del dueño, 2026-11-28): su arte lleva el emblema y el texto
  de la Cruz Roja. Android no cambia; el arte se rehará más adelante (hallazgo 1).
- ✅ **Enlace a la política de privacidad dentro de la app:** pestaña **Privacidad** en Ajustes de iOS
  (hallazgo 5, arreglado el 2026-11-22; Android sin cambios).
- ✅ **Página de privacidad de iOS publicada:** `policy_ios_en_es.html`, publicada el **2026-11-28** con el PR **#190** a `gh-pages` (commit `f11f8fbd`); responde 200 y el
  botón de la app la abre (`12d`). Las páginas de Google Play no cambiaron y `gh-pages` sigue protegida.
- ⚠️ **Un cierre visto UNA sola vez** (abajo). No se reprodujo en 5 intentos más; la app ya registra la
  excepción de Kotlin (`POW-CRASH`) para poder arreglarlo si reaparece, también en TestFlight.

## Continuación 2026-12-30 — 1.0.2 (4), lista para subir

- Rama `ios/1.0.2`, PR #214. Trae la optimización de memoria, dos cierres corregidos y los arreglos de pantalla:
  `09_CONVENTIONS_GOTCHAS.md` §14 y `_SESION_ACTUAL.md`.
- Sin subir. El envío lo hace ChatGPT con el dueño siguiendo [`TRASPASO_CHATGPT_APPSTORE.md`](TRASPASO_CHATGPT_APPSTORE.md);
  al terminar, anotar aquí fecha, hora y commit.

## Continuación 2026-12-04 — 1.0.1 (3)

- Commit `c21731b3`. Subida el 2026-12-04 a las 19:48 (`Upload succeeded`, sin avisos de Apple) y publicada el
  2026-12-05. Gradle 8 min 11 s, archivar 13 s, subir 5 min 36 s. IPA de 278 MB.
- Registros y archivo en `~/Library/Developer/Xcode/Archives/2026-12-04/` de la Mac del dueño.

## Continuación 2026-11-29 — App Review pide información (Guideline 2.1) y build 2

- **Envío del 2026-11-28 rechazado como "Information Needed"** (Guideline 2.1, `b6da07ae-…`): no es por
  errores ni por contenido. Apple pide un video grabado en un iPhone real desde que se abre la app y
  respuestas sobre propósito, uso, servicios externos, diferencias por región y material de terceros.
  Respuesta lista para pegar en [`RESPUESTA_APP_REVIEW_2026-11-29.md`](RESPUESTA_APP_REVIEW_2026-11-29.md).
- **Build 1.0 (2): todos los peleadores disponibles desde el inicio en iOS** (decisión del dueño: primera
  versión, gratis). Regla `todosLosPeleadoresDesbloqueados()` en `PowModos.kt` (iOS sí, Android no),
  aplicada en el selector (`selectableFighters`, `lockedFighters`, `isFighterActuallyUnlocked`). Los
  textos del Arcade que prometían "desbloquear peleadores" tienen variante iOS (`*_ios`: elige tu
  peleador, Medio desbloquea el mapa del rival, la campaña desbloquea escenarios). El Arcade sigue
  desbloqueando escenarios y coleccionables. `PeleadoresDesbloqueadosTest` (2 tests).
  `CURRENT_PROJECT_VERSION = 2`. La descripción ya dice "19 peleadores, todos disponibles desde el
  inicio" y que el Arcade desbloquea escenarios y coleccionables.
- Material de terceros (dueño, 2026-11-29): Prankedy y Rey Grupero dieron permiso; la música de terceros
  se usa con permiso. ⚠️ Alexis Syntaxis: si es una persona real, conviene un permiso por escrito.
- **Video para App Review:** QuickTime por cable no sirve, porque la grabación se corta en cuanto el
  iPhone gira a horizontal (las peleas van en horizontal). Lo que funcionó: build 1.0 (2) Release
  instalado en el iPhone 15 (iOS 27.2.1) con `devicectl`; el dueño grabó con la Grabación de pantalla del
  Centro de control; el video pasó a la Mac con Captura de Imagen (USB, iPhone desbloqueado): 1 min 58 s,
  157 MB, empieza en la pantalla de inicio. El navegador del panel no puede elegir archivos de la Mac:
  Claude abrió "Seleccionar archivo" y el dueño eligió el video en el selector del sistema.
- **Build 1.0 (2)** subido el 2026-11-29 a las 11:20 ("Lista para enviar"). En la versión 1.0: build 2,
  descripciones ES/EN nuevas, la nota de 6 puntos en "Notas" y el video en "Archivo adjunto".
- **Reenviado el 2026-11-29 a las 11:52** por el dueño → "Pendiente de revisión". Ojo: "Actualizar
  revisión", en la página de la versión, lleva a la página del envío; ahí el elemento ya decía "1.0 (2) ·
  Listo para revisión", pero el envío siguió en "Problemas sin resolver" hasta pulsar **"Volver a enviar a
  revisión de apps"**.
- **Aprobada y publicada el 2026-11-30** (la API pública de Apple da las 21:00 UTC, 15:00 en CDMX).
- ✅ **Idioma en la App Store, resuelto en la 1.0.1:** la ficha de la 1.0 decía solo "Inglés" porque el bundle no
  declaraba el español. Ahora `iosApp/Info.plist` declara `es` y `en` (`CFBundleLocalizations`, más las carpetas `.lproj`).

## Continuación 2026-11-28 — cuenta de pago, página de soporte, paramédicos y build subido

- **Página de soporte** (`support_ios_en_es.html`, ES/EN): contacto por correo, Issues de GitHub,
  preguntas frecuentes con las rutas reales de la app (Ajustes → Interfaz → Idioma; COMBOS Y TUTORIAL →
  PROBAR (TUTORIAL GUIADO)), requisitos (iOS/iPadOS 16) y enlace a la política de iOS. Publicada igual que
  la de privacidad: rama nueva `pages/soporte-ios` + PR **#191** desde la web de GitHub (archivo idéntico
  al local, SHA-256) y unido con el **bypass del dueño, que lo autorizó para ese PR**. `gh-pages` en
  `bb9641b7`: solo agrega ese archivo; las otras tres páginas sin cambios; responde 200 a los 31 s.
- **Paramédicos ocultos en iOS:** los dos (`PARAMEDICO_CRUZ_ROJA` y el ALPHA `PARAMEDICO`) llevan la cruz
  roja y "CRUZ ROJA MEXICANA" en el chaleco. Regla en `PowModos.kt` (`peleadoresOcultosEn()` /
  `seEnsenaEn()`), aplicada en la escalera del Arcade (`SfArcadeLadder.build(..., plataforma)`: en iOS 15
  peleas, sin la pelea 1; jefes y final igual), en `SfArcadeLadder.participantes()` (selector, candados y
  bots), en la galería (`GalleryCatalog.fromPaths`) y en Coleccionables (`sinPeleadoresOcultos`, al leer).
  `PeleadoresOcultosTest` (6 tests) + `SfLaPlanchadaTest` fijado a la escalera de Android. Visto en el
  simulador: el selector salta de Robot a Paparazzi 1 (`12e`).
- **Cuenta y App Store Connect:** membresía activa (persona física, equipo FRNJ5FXYDY); el dueño aceptó
  los términos de App Store Connect; app creada (SKU `POW-IOS-01`). Avisos de App Store Connect: estatus
  de comerciante de la UE (el dueño decidió **no comerciante**), nuevas preguntas de edad (ubicación
  compartida y citas: no aplican) y requisitos para China continental (AIGC y evaluación de seguridad).
- **Build 1.0 (1):** `linkReleaseFrameworkIosArm64` (6 GB) → `xcodebuild archive` (firma automática con
  `DEVELOPMENT_TEAM=FRNJ5FXYDY` solo en la línea de comandos) → guardián del manifiesto en verde →
  `-exportArchive` con subida directa. El primer intento falló (`Failed to Use Accounts — App Store
  Connect access for "FRNJ5FXYDY" is required`: Xcode tenía la cuenta del equipo gratuito); el dueño
  volvió a iniciar sesión en Xcode. Se volvió a archivar con el arreglo de la Facultad (framework Release
  de las 15:34) y la subida terminó a las 17:11 (`Upload succeeded`, `** EXPORT SUCCEEDED **`). Tests:
  **385 iOS + 385 JVM + 164 app**, 0 fallos.
- App Store Connect enseña el ícono de la app solo cuando procesa el primer build; mientras no haya build,
  sale el genérico (el ícono sí está en el `.app`: `Assets.car` trae `AppIcon-1024.png`).

## Continuación 2026-11-22 — iPhone al 100 % y todo listo salvo el pago

El dueño pidió: "primero tenerlo al 100 % para iPhone y, cuando solo quede pagar, subimos; dejar todo lo
demás listo (capturas, video si hace falta…)".

- **Reinstalar en el iPhone 15:** el perfil gratuito caducó (17:32 UTC) y Xcode ya no tenía ninguna
  cuenta (`DVTDeveloperAccountManagerAppleIDLists` vacío → `xcodebuild` falla con "No Accounts"). Se
  abrió el proyecto y se dejó lista la hoja "Sign in to your Apple Account" (Signing & Capabilities →
  Add Account…); **el dueño escribió su Apple ID y contraseña**. El equipo NO se guardó en el proyecto
  (Team = None; se firma pasando `DEVELOPMENT_TEAM` solo en la línea de `xcodebuild`).
- **Arreglos para el iPhone** (los hallazgos que quedaban de la prueba anterior):
  1. **Idioma de los datos del modo pelea en iOS.** `IosStreetFighterEnvironment` no sobrescribía
     `languageTag` y valía siempre "es": con la app en inglés el tutorial decía "LESSON 1 / 38" encima de
     "Mueve el joystick…", y combos, remates, rangos del Extraordinario y subtítulos de voz salían en
     español. Nuevo `idiomaDelJuego()` (`domain/platform/IdiomaDelJuego.kt`, misma regla que los
     recursos: Ajustes → idioma del sistema → solo "en" da inglés) + `IdiomaDelJuegoTest` (4 tests).
  2. **"CARGANDO" fijo:** `SfLoadingOverlay` dibujaba "CARGANDO" en la fuente arcade aunque la app
     estuviera en inglés; ahora usa `sf_loading` ("CARGANDO" / "LOADING", solo letras A-Z).
  3. **Acentos en `combos.json`:** 44 textos en español sin tildes ("Puno", "Boton", "dano", "atras",
     "aerea"…). Corregidos solo `es`/`hintEs`, con un guion que comprueba que ids, pasos e inglés no
     cambian. ⚠️ El archivo vive en `app/src/main/assets/`: el arreglo también llegará a Android en su
     próxima versión (no se tocó la versión de Android).
  4. **Hoja de combos bajo la Dynamic Island** (`03k`): `SfComboSheetOverlay` aparta el contenido con
     `WindowInsets.safeDrawing` horizontal, como los demás menús del modo pelea.
  5. **Diálogo de Coleccionables cortado en horizontal** (`04b`, "Cerrar" fuera de la vista): la imagen
     del detalle ya no mide 220 dp fijos; cede alto según el espacio (96–220 dp) para que todo quepa
     (verificado: `11a`).
  6. **Pasos de los combos en inglés.** Arreglado el punto 1, los nombres y pistas ya salían en inglés
     pero los pasos seguían fijos en español ("PUÑO LIGERO (X)", "DOBLE TOQUE →") dentro de
     `actionLabel()`, y tres funciones leían esas palabras para el color del chip, el botón que se
     ilumina y el gesto del joystick. Nuevo `SfEtiquetasDeAccion.kt` con las etiquetas en los dos
     idiomas + `botonDeEtiqueta()` y `gestoDeEtiqueta()` bilingües; el español queda idéntico.
     `SfEtiquetasDeAccionTest` (6 tests) comprueba que en los dos idiomas cada paso ilumina el mismo
     botón y pide el mismo gesto. También llega a Android cuando la app está en inglés.
- **Verificado en el simulador (iPhone 18 Pro Max, app en inglés):** hoja de combos entera en inglés
  (nombres, pistas y pasos) y fuera de la Dynamic Island (`11b`); tutorial guiado en inglés con su chip y
  la pista del joystick (`11c`, compárese con `03l`); diálogo de Coleccionables completo en horizontal
  (`11a`). Tests de la corrida final: **372 iOS + 372 JVM + 164 app**, 0 fallos; el Release firmado lleva
  las etiquetas en inglés (buscadas en el binario) y el guardián del manifiesto sale en verde. ⚠️ Trampa medida: el Debug de Xcode **no
  reconstruye** el framework de Kotlin; si no se corre antes `linkDebugFrameworkIosSimulatorArm64`, la
  app sale con el código de ayer aunque los assets sí estén al día (doc 14 / `iosApp/README.md`).
- **iPhone 15 con el build final** (Release firmado; perfil gratuito hasta el **2026-11-29 12:49 CST**):
  tras "Confiar" en el iPhone, POW abre en el menú con solo AJUSTES / COLECCIONABLES / TITULACIÓN, en
  vertical y en horizontal (`12a`). El dueño hizo el recorrido en otro aparato y más pruebas en este iPhone:
  "todo bien". La ráfaga de capturas desde la Mac (`devicectl device capture screenshot` cada ~3 s) no
  vio esas pruebas: corrió mientras el iPhone seguía en el menú (19:12–19:19); las pruebas quedaron en
  el registro (20:19–20:21). Registro de la app (`devicectl device process launch --console`): POW vivo
  4,5 h (15:54–20:25, con pantalla bloqueada y modo En espera), **0 `POW-CRASH`**, sin cierres; terminó
  solo por el relanzamiento final (señal 9). Avisos: 151 "AVAudioSession Hang Risk" en 2 min de juego
  (hallazgo 6) y 14 "Unbalanced calls to begin/end appearance transitions" de la vista de Compose
  (habitual, inofensivo).
- **Privacidad en iOS (hallazgos 4 y 5), 2026-11-22 noche:**
  - **Pestaña "Privacidad" en Ajustes** con un botón "Ver política de privacidad" que abre
    `POLITICA_PRIVACIDAD_IOS_URL` (`domain/platform/PoliticaDePrivacidad.kt`) en Safari con
    `LocalUriHandler`. Solo aparece si la plataforma pasa `privacyPolicyUrl` a `SettingsScreen`: iOS sí;
    Android no, porque ya enlaza su política desde Cuenta, así que Android queda igual. Las pestañas
    salen de `categoriasDeAjustes()` (función pura) + `CategoriasDeAjustesTest` (3 tests) y
    `PoliticaDePrivacidadTest` (2: https en las páginas del repo y nunca las de Play).
  - **Página `policy_ios_en_es.html`** (ES/EN, mismo estilo que la de Android): no recopila datos, sin
    cuentas ni conexión, ajustes y récords solo en el dispositivo (se borran al eliminar la app),
    informes de fallos de Apple solo si el usuario los comparte, contacto. URL:
    `https://gabrielhuav.github.io/PolitecnicoOpenWorld/policy_ios_en_es.html`.
  - **Publicación (2026-11-28):** esta Mac no tiene credenciales de git, así que se hizo desde la web de
    GitHub en el navegador del panel, con la sesión que abrió el dueño: *Add file* en `gh-pages` → rama
    nueva `pages/politica-ios` + PR **#190** → unido con el **bypass del dueño** (el ruleset pide 2
    aprobaciones + code owner; el dueño lo autorizó para este PR). Antes de unir se comprobó que la rama
    de GitHub solo agregaba ese archivo y que era idéntico al local (SHA-256). Resultado: `gh-pages` en
    `f11f8fbd`; `git diff bb1dfa4b f11f8fbd` = solo `policy_ios_en_es.html`; las de Play idénticas. La
    página respondió **200 a los 21 s**, con el mismo contenido (SHA-256). El ruleset `19598411` sigue
    igual (sin borrar, sin force push, cambios solo por PR con 2 aprobaciones + code owner, updates
    restringidos): la página queda protegida como las de Play. La rama del PR en GitHub ya no se usa; la
    copia local se borró.
  - **Por qué en `gh-pages` y no en otra rama:** GitHub Pages publica una sola rama, y `gh-pages` está
    protegida por un ruleset (no se puede borrar ni forzar; los cambios entran solo por PR con 2
    aprobaciones y revisión del code owner). Al unirse el PR, la página nueva queda bajo esa misma
    protección. Un PR a `gh-pages` no dispara `pr-quality-gate` (solo corre en PRs a `main`).
  - **Verificado:** en el simulador (iPhone 18 Pro Max, Debug con el framework recién enlazado; `nm`
    encuentra el código nuevo) la pestaña sale debajo de Interfaz y Audio (`12b`) y el botón abre Safari
    en `…/policy_ios_en_es.html` (URL leída del historial de Safari del simulador). Por ahora GitHub
    respondía **404** (`12c`) porque la página no estaba publicada; tras el PR #190 sale la página (`12d`); `policy_en_es.html` y
    `account-deletion.html` responden 200. Release firmado (180 MB; la URL está en el binario) instalado
    en el iPhone 15 como 1.0 (1); no se abrió desde la Mac porque el iPhone estaba bloqueado. Tests:
    **377 iOS + 377 JVM + 164 app**, 0 fallos (los 5 nuevos corren en iOS y en la JVM).
- **Ficha de la App Store lista para pegar:** [`APPSTORE_FICHA.md`](APPSTORE_FICHA.md) — nombre,
  subtítulo, texto promocional, palabras clave y descripción en ES/EN (longitudes medidas), categoría,
  privacidad, cuestionario de edad, disponibilidad (desmarcar Mac/Vision Pro), orden de capturas y nota
  al revisor. Lo que solo puede decidir el dueño va marcado 🟡.

## Tests y compilación (comandos y salidas clave)

| Qué | Resultado |
|---|---|
| `./gradlew :shared:iosSimulatorArm64Test :shared:linkDebugFramework…` (PR 189 tal cual) | BUILD SUCCESSFUL 1m32s · **358/358** tests iOS |
| **Corrida final** (todos los cambios): `bash tools/check_kmp_test_names.sh && plutil -lint iosApp/Info.plist && ./gradlew :shared:iosSimulatorArm64Test :shared:testAndroidHostTest :app:testDebugUnitTest :shared:linkDebugFrameworkIosSimulatorArm64 :shared:linkDebugFrameworkIosArm64 :shared:linkReleaseFrameworkIosSimulatorArm64 :shared:linkReleaseFrameworkIosArm64 --continue '-Dorg.gradle.jvmargs=-Xmx6g -Dfile.encoding=UTF-8'` | ✅ nombres de test · `Info.plist: OK` · BUILD SUCCESSFUL **12m40s** · **362/362 iOS**, **362/362 JVM**, **164/164 app**, 0 fallos · los 4 frameworks (Debug/Release × simulador/iPhone) |
| `:shared:linkReleaseFramework*` con el heap del proyecto (`-Xmx2048m`) | ❌ `OutOfMemoryError: Java heap space` → con `-Xmx6g` ✅ (doc 14 §11) |
| `xcodebuild … -configuration Release -destination 'generic/platform=iOS Simulator'` | ❌ enlaza también x86_64; hace falta **`ARCHS=arm64`** (el framework es solo arm64). La build de iPhone no se ve afectada |
| **Build final** Debug simulador (`ARCHS=arm64`) y Release iPhone (`CODE_SIGNING_ALLOWED=NO`) | ✅ BUILD SUCCEEDED las dos · versión **1.0 (1)** · `.app` Release **179 MB** |
| Release iPhone firmado con el Personal Team del dueño (prueba en el iPhone 15) | ✅ instalado con `devicectl` (el equipo NO se guarda en el proyecto) |
| **Corrida 2026-11-22 noche** (pestaña Privacidad): mismos tests + `linkDebugFrameworkIosSimulatorArm64` + `linkReleaseFrameworkIosArm64`, con `JAVA_HOME` del JBR de Android Studio (sin él: "Unable to locate a Java Runtime") | ✅ BUILD SUCCESSFUL **6m20s** · **377/377 iOS**, **377/377 JVM**, **164/164 app** · 45 `w:` (los mismos; ninguno en líneas nuevas) |

Avisos de Kotlin: 45 `w:` en la corrida final (deprecaciones y código viejo), **0** en los archivos que
toca esta rama, ningún `e:`. `ld: warning … built for newer iOS-simulator` solo en simulador.

## Sección 5 — bundle Release (build final)

- `POW.app/PrivacyInfo.xcprivacy` ✅ · `ITSAppUsesNonExemptEncryption = false` ✅ ·
  `UIRequiresFullScreen = true` ✅ · versión **1.0 (1)** ✅
- `assetutil`: `AppIcon` / `AppIcon-1024.png` compilado ✅ · `otool -L`: solo frameworks del sistema,
  sin SDKs de analítica ✅ · ninguna `NS*UsageDescription` ✅
- **Escaneo `nm -u` del binario de iPhone:** usa `stat/fstat/lstat` (SQLite de Room, Skia, ICU) y
  `statfs/fstatfs` (SQLite). El manifiesto del PR 189 solo declaraba UserDefaults → habría salido
  **ITMS-91053**. **Manifiesto ampliado:** FileTimestamp `C617.1` + DiskSpace `E174.1`.
- Guardián nuevo `tools/check_ios_required_reason_apis.sh <POW.app>`: con el manifiesto viejo sale 1;
  sobre el **Release final** sale 0 ("✅ FileTimestamp / DiskSpace / UserDefaults declaradas").
- El gancho de fallos (`instalarRegistroDeFallosIos`) está en los dos binarios finales (`nm`).
- Archive → Validate / Privacy Report: **no hecho** (requiere la cuenta de pago).

## Sección 4 — recorrido (capturas en `pr-screenshots/appstore-final-2026-11/`)

| Punto | Simulador iPhone 18 Pro Max (6,9″) / iPad Pro 13″ | iPhone 15 real (iOS 26.7.1) |
|---|---|---|
| 1 Ícono | ✅ escudo POW (`01-…`, `09-ipad-icono`) | ✅ confirmado por el dueño |
| 2 Menú | ✅ solo AJUSTES/COLECCIONABLES/TITULACIÓN, sin insignias ni versión (`02-…`) | ✅ (`02b-…`) |
| 3 Modo pelea | ✅ horizontal, **sin MULTIJUGADOR** (`03b/03c`); Arcade completo (perdí 0–2, sin cierre); Práctica, Combos/Tutorial, Examen Extraordinario, IA vs IA y Récords abren; IA vs IA 310 s sin cierre | ✅ el dueño jugó Arcade rematando con especial, sin cierres; voces Charro/Tzitzimime **confirmadas por el dueño** |
| 4 Coleccionables | ✅ galería, detalle y zoom (`04*`); "Zoom: 400%%" **arreglado** y verificado en el build final (`10d`) | — |
| 5 Ajustes | ✅ ES↔EN; Debug muestra Modo Desarrollador, **Release no** (`05d`, `05e`) | ✅ Release sin Modo Desarrollador (`05f`) |
| 6 Persistencia | ✅ idioma y récords tras cerrar y reabrir (`06*`) | ✅ (dueño) |
| 7 Modo avión | n/a en simulador (sin red: sin SDKs ni permisos) | ✅ (dueño) |
| 8 Permisos | ✅ ninguno | ✅ |
| 9 iPad 13″ | ✅ build final: con el iPad en vertical la pelea **gira sola** a horizontal (`10a`); sin leyenda ALPHA (`10a`, `10c`); DIFÍCIL = "IA agresiva" (`10b`); 6 capturas de tienda | — |

## Sección 6 — decisiones del dueño (aplicadas)

- **a. Modo Desarrollador:** "que cuando esté en la App Store se esconda; mientras, déjalo".
  `modoDesarrolladorDisponible()` en `PowModos.kt`: Android siempre; iOS solo binario Debug
  (`Platform.isDebugBinary`). Ajustes no lo pinta y `SettingsRepository`/`IosStreetFighterEnvironment`
  ignoran el valor guardado en Release. **Medido:** Release con `DEVELOPER_MODE=true` forzado → sin
  interruptor y todo sigue bloqueado; Debug → todo desbloqueado. ⚠️ TestFlight también es Release.
- **b. iPad:** se publica en iPad con **`UIRequiresFullScreen = true`** (sin la clave iPadOS ignora el
  bloqueo de orientación y la pelea se queda en vertical, recortada: `09b/09c`). Verificado en el build
  final (`10a`). Precio: sin pantalla dividida en iPad; Apple marcó la clave como obsoleta en iPadOS 26
  (si un iPadOS futuro la ignora: diseño vertical de la pelea en iPad, o solo iPhone).
- **c. Personas reales (La Presidenta y otros):** se quedan + nota al revisor (abajo).
- **d/e.** Ícono y nombre "POW" se mantienen.
- **Textos "en desarrollo":** ocultos **solo en iOS** con `avisosDeDesarrolloVisibles()`: la leyenda
  "ALPHA = peleador de POW en desarrollo (poses aproximadas)" y el "· recompensas próximamente" de
  DIFÍCIL (`sf_arcade_diff_hard_desc_ios` = "IA agresiva" / "Aggressive AI"). Android no cambia.

## El cierre de "Cambiar personaje" (visto una vez, no reproducido)

- **Visto:** 2026-11-21 21:23, simulador iPhone 18 Pro Max, build Debug (todavía sin el gancho).
  Práctica (La Llorona vs El Charro Negro, Isla de las Muñecas) → Pausa → Salir al menú →
  **"Cambiar personaje"** → SIGABRT. Excepción de Kotlin no capturada relanzada en el `finally` de
  `androidx.compose.ui.window.SurfaceMetalRedrawer.draw`. El `.ips` no traía el mensaje.
- **Descartado al leer el código:** hilos del bucle de juego (en iOS el ViewModel corre en
  `Dispatchers.Main`), `SfPreviewCache` (con cerrojo y `runCatching`) y la liberación de audio (copia
  la lista y `runCatching`).
- **Intentos sin reproducir: 5.** Tres en el simulador de iPhone (Estudiante en ESCOM, Llorona/Charro
  en Isla Noche, tocando rápido) y dos en el iPad con el **build final** (tras el KO de Policía vs La
  Presidenta, y a media partida entre rondas de Tzitzimime vs Yoalli). Mismo proceso vivo, sin `.ips`
  nuevo, sin `POW-CRASH` en el registro.
- **Mitigación:** `shared/src/iosMain/.../platform/log/FallosIos.kt` (gancho
  `setUnhandledExceptionHook`, instalado en `crearAppIos()`). Probado con un fallo forzado (ya
  quitado): el registro del sistema trae tipo, mensaje y pila de Kotlin con la marca `POW-CRASH` y el
  `.ips` gana un "Last Exception Backtrace". Trampa medida por el camino: `NSLog("%@", textoKotlin)`
  daba SIGSEGV dentro del gancho (doc 09).
- **Si reaparece:** `xcrun simctl spawn <sim> log show --last 10m --predicate 'eventMessage CONTAINS "POW-CRASH"'`
  (o Console.app con el iPhone conectado; en TestFlight, Organizer de Xcode) → arreglar con test.

## Otros hallazgos (estado al 2026-11-22, noche)

1. ✅ *Resuelto en iOS el 2026-11-28* (los dos paramédicos se ocultan; Android igual; rehacer el arte
   queda pendiente). Paramédico **Cruz Roja**: emblema y nombre protegidos (Convenios de Ginebra / ley
   mexicana) → riesgo 5.2.1. Visto el 2026-11-28: el arte lleva la cruz roja en el chaleco y la manga y el texto "CRUZ ROJA
   MEXICANA"; el nombre sale en el selector, los coleccionables y el mundo abierto. Opciones para el dueño:
   ocultarlo en iOS para la 1.0, o rehacer el arte y renombrarlo.
2. ✅ *Arreglado el 2026-11-22* (Continuación, puntos 1, 3, 4 y 6): Combos/Tutorial sin traducir al
   inglés y sin acentos; hoja de combos bajo la Dynamic Island en horizontal (`03k`).
3. ✅ *Arreglado el 2026-11-22* (Continuación, puntos 2 y 5): "CARGANDO" también con la app en inglés;
   diálogo de Coleccionables que cortaba "Cerrar" en horizontal en el iPhone.
4. ✅ *Resuelto con una página aparte* (2026-11-22): la política de Google Play (gh-pages, 17 jun 2026)
   describe Android (Google Sign-In, Firebase, ubicación, borrado de cuenta) y no menciona iOS; no se
   tocó (regla 3). iOS tiene la suya, `policy_ios_en_es.html`, publicada el 2026-11-28 (PR #190).
5. ✅ *Arreglado el 2026-11-22* (Continuación, "Privacidad en iOS"): iOS no enlazaba la política dentro
   de la app (Guideline 5.1.1(i)); Android lo hace en Ajustes → Cuenta, sección que `PowAppIos`
   esconde con `accountContent = null`. Ahora iOS tiene la pestaña Privacidad.
6. **Avisos "AVAudioSession Hang Risk"** en el iPhone: 151 en 2 min de juego
   (`AVAudioSession_iOS.mm:978`: llamada síncrona a la sesión de audio en el hilo principal, "puede
   causar falta de respuesta"). `setActive` solo se llama una vez (`PowAudio.ios.kt`); sin investigar,
   lo probable es crear y reproducir los `AVAudioPlayer` en el hilo principal. El dueño no notó tirones;
   no bloquea la tienda. Si un día se notan al pegar, empezar por ahí.

## Borrador de nota para App Review de la 1.0 (EN, histórico: no pegar)

> POW – Titulación por Combate is a parody fighting game set in Mexico City universities. Some
> characters are satirical caricatures of public figures (e.g., "La Presidenta"); they are fictional
> parodies, not endorsements. No login, no data collection, no in-app purchases; everything works offline.

## Capturas para la tienda (`pr-screenshots/appstore-final-2026-11/tienda/`)

Las tres escenas del README principal, cada una en una toma limpia y otra con contador de golpes:

| Escena | iPhone 6,9″ (2868×1320) | iPad 13″ (2752×2064) |
|---|---|---|
| La Llorona vs El Charro Negro — Isla de las Muñecas (Noche) | `iphone69-01`, `iphone69-02` (3 golpes) | `ipad13-01`, `ipad13-02` (3 golpes) |
| Policía CDMX vs La Presidenta — Ciudad Universitaria (Día) | `iphone69-03` (2 golpes), `iphone69-04` | `ipad13-03` (2 golpes), `ipad13-04` |
| La Tzitzimime vs Yoalli Ehécatl — UAM Azcapotzalco (Noche 2) | `iphone69-05` (2 golpes), `iphone69-06` | `ipad13-05` (2 golpes) |
| La Planchada (especial) vs El Charro Negro — IA vs IA | `iphone69-07` (campos de agave, noche) | — |
| Selector: P1 La Llorona en azul, P2 El Charro Negro en rojo (Práctica) | `iphone69-08` | — |

Tomadas con builds Debug (Modo Desarrollador para tener a todos los peleadores); las pantallas son
iguales en Release. Las de iPad salen con la barra de estado del simulador (9:41, fecha); App Store
Connect las acepta así. La `iphone69-07` sale de una ráfaga de capturas (`simctl io screenshot` en
bucle) para atrapar el especial. Para tomar más en iPad: el simulador quedó en **Apps en pantalla
completa** (con "Apps en ventanas", iPadOS 26 dibuja el asa de cambiar el tamaño en la esquina). Las 13
van sin canal alfa. ⚠️ `iphone69-02`, `-03` y `-05` dicen "HITS" porque se tomaron con la app en inglés;
el dueño decidió dejarlas.

Revisadas y elegidas por el dueño el 2026-11-28, en dos vueltas: quitó la del tutorial guiado (Escomboy
vs Escomboy) y la de elegir escenario, eligió el selector con P1 azul + P2 rojo y, en iPad, quitó
también el especial de las galaxias, el de La Planchada y el selector. Quedan **8 de iPhone y 5 de iPad**. Las capturas viejas de
`appstore-final-2026-11/` no sirven para la tienda: casi todas están en inglés, cuatro enseñan al
paramédico (oculto en iOS) y la del selector trae la leyenda ALPHA.

## App Store Connect: pasos de la 1.0 (histórico; para una versión nueva, ver "Cómo sacar una versión nueva de iOS" en `TRASPASO_CHATGPT_APPSTORE.md`)

1. Inscribirse en el **Apple Developer Program** (99 USD/año) como **persona física** (decisión del dueño,
   2026-11-28; el vendedor en la tienda será su nombre legal). Requisitos de Apple: cuenta con verificación
   en dos pasos y con nombre, apellidos, domicilio y teléfono legales y al día (un apodo retrasa la
   aprobación). Ruta: app **Apple Developer** → Cuenta → *Enroll Now* (verifica la identidad con foto de
   una identificación; pago como suscripción anual con un método de pago de la cuenta de Apple, no con
   saldo de tarjetas de regalo). Apple no publica en qué regiones funciona la inscripción desde la app: si
   no aparece *Enroll Now*, usar la web (`developer.apple.com/programs/enroll` → *Start your enrollment*).
2. En App Store Connect, crear la app con el bundle id **`ovh.gabrielhuav.POW`**. El nombre de la ficha
   debe ser único en la tienda: si "POW" está tomado, algo como "POW – Titulación por Combate" (el
   nombre bajo el ícono sigue siendo POW).
3. En Xcode, **Signing & Capabilities → Team** = la cuenta de pago. El equipo NO se guarda en el
   proyecto, a propósito (doc 14 §4.2); no lo commitees.
4. Versión **1.0 (1)**. Cada subida necesita un `CURRENT_PROJECT_VERSION` nuevo (2, 3…).
5. Antes del Archive, enlazar los frameworks Release con 6 GB (doc 14 §11, paso 1): el proyecto usa
   2 GB y `linkRelease*` se queda sin memoria. Luego **Archive → Validate → Distribute (App Store
   Connect)** → **TestFlight** interno → instalar desde TestFlight en el iPhone y repetir el recorrido
   corto (puntos 1–3 de la sección 4). Recuerda: TestFlight es Release, sin Modo Desarrollador.
6. Ficha: descripción ES/EN y palabras clave; URL de soporte; **URL de política de privacidad**
   (`https://gabrielhuav.github.io/PolitecnicoOpenWorld/policy_ios_en_es.html`, la página de iOS, ya publicada);
   las 12 capturas de arriba; cuestionario de edad (peleas de caricatura y personajes de terror).
7. **Privacidad de la app:** en la 1.0, "No se recopilan datos"; desde la 1.0.1, "Actividad en juegos" (es lo que
   declara el manifiesto). Cumplimiento de
   exportación: ya lo responde `ITSAppUsesNonExemptEncryption` del `Info.plist`.
8. Enviar a revisión **solo cuando el dueño lo diga**, con la nota al revisor.

## Lo que faltaba para la App Store (2026-11-28) — ✅ todo hecho; publicada el 2026-11-30

**Hecho:** página de privacidad (PR #190) y de soporte (PR #191); paramédicos ocultos en iOS; cuenta de
pago activa; app creada en App Store Connect; build 1.0 (1) archivado.

✅ **Build 1.0 (1) subido** el 2026-11-28 a las 17:11; App Store Connect lo está procesando (TestFlight →
Cargas de compilaciones). La siguiente subida necesita compilación 2 (`CURRENT_PROJECT_VERSION`).

**En App Store Connect (falta):**

1. Esperar a que el build termine de procesarse (llega correo) y elegirlo en la versión 1.0.
2. Ficha: textos ES/EN de `APPSTORE_FICHA.md`, URL de soporte `https://gabrielhuav.github.io/PolitecnicoOpenWorld/support_ios_en_es.html`, URL de privacidad, categoría
   Juegos → Acción, copyright, y las **13 capturas**, 8 de iPhone y 5 de iPad (`pr-screenshots/appstore-final-2026-11/tienda/`;
   subirlas es arrastrar archivos, lo hace el dueño).
3. Privacidad de la app: "No se recopilan datos". Clasificación por edad: respuestas de la ficha.
4. Estatus de comerciante de la UE: **no comerciante** (decisión del dueño).
5. Precio gratis; disponibilidad: desmarcar Mac y Vision Pro; China continental pide trámites extra.
6. Información para la revisión (contacto y la nota de la ficha) → **enviar a revisión cuando el dueño
   lo diga.**

**Vigilar:** si el cierre de "Cambiar personaje" reaparece (también en TestFlight): leer `POW-CRASH` y
arreglar con test. El perfil gratuito del iPhone 15 caduca el **2026-11-29 12:49 CST**; con la cuenta
de pago, TestFlight lo reemplaza. Xcode 27.2 (build 27B52) es versión final, no beta: sirve para subir.
