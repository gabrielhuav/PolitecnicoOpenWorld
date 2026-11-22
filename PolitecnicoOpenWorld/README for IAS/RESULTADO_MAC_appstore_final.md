# 🍏 RESULTADO MAC — prueba final de iOS para la App Store (2026-11-21/22)

> Ejecutado por Claude Code en la Mac del dueño siguiendo `PROMPT_MAC_appstore_final.md` (ya retirado;
> su §7, los pasos de App Store Connect, está copiada al final de este documento).
> Rama `ios/appstore-final` (commits locales, **sin push**: el dueño publica con GitHub Desktop), creada
> sobre la cabeza del **PR #189** (`2f436a70`) porque el PR #189 **aún no estaba unido** a `main`. Se
> probó la rama del PR, no `main`. El PR de esta rama conviene abrirlo cuando #189 esté unido.
> Los borradores sin commitear que había en `pr/184` quedaron en `git stash` ("borradores docs
> 2026-11-15…"); todos estaban ya en #188/#189.

## ¿Lista para subir? **NO, todavía** — el código sí; faltan cosas que no son de código

- ✅ **Código y bundle listos:** tests en verde (**372** iOS + **372** JVM + **164** app, 2026-11-22),
  Release compila para iPhone y simulador, manifiesto de privacidad medido contra el binario, decisiones
  del dueño aplicadas y verificadas en el build final, la app ya no mezcla idiomas, y **12 capturas de
  tienda** (6 de iPhone 6,9″ y 6 de iPad 13″). Ficha lista para pegar: [`APPSTORE_FICHA.md`](APPSTORE_FICHA.md).
- ❌ **Falta la cuenta de pago** (Apple Developer Program): sin ella no hay Archive → Validate,
  TestFlight ni subida.
- ⚠️ **Política de privacidad** (gh-pages): no menciona iOS. La decide el dueño (no se toca sin él).
- ⚠️ **Un cierre visto UNA sola vez** (abajo). No se reprodujo en 5 intentos más; la app ya registra la
  excepción de Kotlin (`POW-CRASH`) para poder arreglarlo si reaparece, también en TestFlight.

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

## Otros hallazgos (no arreglados; decidir)

1. Paramédico **Cruz Roja**: emblema y nombre protegidos (Convenios de Ginebra / ley mexicana) → riesgo
   5.2.1, aparte de las personas reales.
2. Combos/Tutorial: textos sin traducir al inglés y sin acentos ("dano", "punio", "atras"); la hoja de
   combos no respeta el área segura en horizontal en el iPhone (texto bajo la Dynamic Island, `03k`).
3. La pantalla de carga dice "CARGANDO" también con la app en inglés; en el iPhone, el diálogo de
   Coleccionables corta "Cerrar" en horizontal.
4. **Política de privacidad** (gh-pages, 17 jun 2026): describe Android (Google Sign-In, Firebase,
   ubicación, borrado de cuenta) y **no menciona iOS**. No se tocó (regla 3). Propuesta: añadir "La
   versión de iOS no usa cuentas, ubicación ni multijugador y no recopila datos; ajustes y récords se
   guardan solo en el dispositivo".

## Borrador de nota para App Review (EN)

> POW – Titulación por Combate is a parody fighting game set in Mexico City universities. Some
> characters are satirical caricatures of public figures (e.g., "La Presidenta"); they are fictional
> parodies, not endorsements. No login, no data collection, no in-app purchases; everything works offline.

## Capturas para la tienda (`pr-screenshots/appstore-final-2026-11/tienda/`)

Las tres escenas del README principal, cada una en una toma limpia y otra con contador de golpes:

| Escena | iPhone 6,9″ (2868×1320) | iPad 13″ (2752×2064) |
|---|---|---|
| La Llorona vs El Charro Negro — Isla de las Muñecas (Noche) | `iphone69-01`, `iphone69-02` (3 golpes) | `ipad13-01`, `ipad13-02` (3 golpes) |
| Policía CDMX vs La Presidenta — Ciudad Universitaria (Día) | `iphone69-03` (2 golpes), `iphone69-04` | `ipad13-03` (2 golpes), `ipad13-04` |
| La Tzitzimime vs Yoalli Ehécatl — UAM Azcapotzalco (Noche 2) | `iphone69-05` (2 golpes), `iphone69-06` | `ipad13-05` (2 golpes), `ipad13-06` (especial) |

Tomadas en Práctica con builds Debug (Modo Desarrollador para tener a todos los peleadores); la
pantalla de pelea es igual en Release. Las de iPad salen con la barra de estado del
simulador (9:41, fecha); App Store Connect las acepta así.

## App Store Connect (la §7 del prompt retirado; lo hace el dueño)

1. Inscribirse en el **Apple Developer Program** (99 USD/año).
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
   (`https://gabrielhuav.github.io/PolitecnicoOpenWorld/policy_en_es.html`, hoy sin iOS: hallazgo 4);
   las 12 capturas de arriba; cuestionario de edad (peleas de caricatura y personajes de terror).
7. **Privacidad de la app:** "No se recopilan datos" (coincide con el manifiesto). Cumplimiento de
   exportación: ya lo responde `ITSAppUsesNonExemptEncryption` del `Info.plist`.
8. Enviar a revisión **solo cuando el dueño lo diga**, con la nota al revisor.

## Lo que falta para la App Store

1. La cuenta de pago y los pasos de arriba (bloqueante).
2. Que el dueño decida la política de privacidad (hallazgo 4) y, si quiere, Cruz Roja y los textos de
   Combos/Tutorial (hallazgos 1–3).
3. Si el cierre de "Cambiar personaje" reaparece (también en TestFlight): leer `POW-CRASH`, arreglar con
   test.
4. El perfil gratuito del iPhone 15 caduca el **2026-11-22 17:32 UTC**: después de esa hora hay que
   reinstalar desde Xcode (o, con la cuenta de pago, usar TestFlight).
