# 🍏 RESULTADO MAC — prueba final de iOS para la App Store (2026-11-21)

> Ejecutado por Claude Code en la Mac del dueño siguiendo `PROMPT_MAC_appstore_final.md`.
> **Trabajo INCOMPLETO**: se cortó por límite de uso. El prompt NO se borra todavía.
> Rama `ios/appstore-final` (commit local, **sin push**), creada sobre la cabeza del **PR #189**
> (`2f436a70`), porque el PR #189 **aún no está unido** a `main` (`origin/main` = `5ef825c7`, que es
> ancestro de `2f436a70`). Se probó la rama del PR, no `main`. Los borradores sin commitear que había
> en `pr/184` quedaron en `git stash` ("borradores docs 2026-11-15…"); todos estaban ya en #188/#189.

## ¿Lista para subir? **NO** (todavía)

1. **Cierre real encontrado (SIGABRT)** en el simulador (Debug, iPhone 18 Pro Max, iOS 27.0):
   Práctica (La Llorona vs El Charro Negro, Isla de las Muñecas) → Pausa → Salir al menú →
   **"Cambiar personaje"** → la app se cierra. Excepción de Kotlin no capturada dentro de
   `androidx.compose.ui.window.SurfaceMetalRedrawer.draw` (bucle de dibujo de Compose).
   Informe: `~/Library/Logs/DiagnosticReports/POW-2026-11-21-212304.ips` (sin mensaje de la
   excepción). **Siguiente paso:** reproducir con `xcrun simctl launch --console-pty <sim>
   ovh.gabrielhuav.POW` para leer el mensaje, arreglar y añadir test. En Arcade, "Salir" sí funcionó.
2. **Falta la cuenta de pago** (Apple Developer Program): sin ella no hay Archive validado,
   TestFlight ni subida.
3. Decisiones pendientes del dueño (abajo): iPad, textos "próximamente"/ALPHA, política de privacidad.

## Tests y compilación (comandos y salidas clave)

| Qué | Resultado |
|---|---|
| `./gradlew :shared:iosSimulatorArm64Test :shared:linkDebugFramework…` (PR 189 tal cual) | BUILD SUCCESSFUL 1m32s · **358/358** tests iOS, 0 fallos |
| Igual, con los cambios de esta rama | BUILD SUCCESSFUL 1m48s · **361/361** (+3 de `PowModosTest`) |
| `:shared:testAndroidHostTest :app:testDebugUnitTest` | **361/361** JVM + **164/164** app, 0 fallos |
| `bash tools/check_kmp_test_names.sh` | ✅ |
| `:shared:linkReleaseFramework*` con el heap por defecto (2 GB) | ❌ `OutOfMemoryError: Java heap space` |
| Lo mismo con `'-Dorg.gradle.jvmargs=-Xmx6g -Dfile.encoding=UTF-8'` | ✅ BUILD SUCCESSFUL 11m17s (como el CI de Android usa `-Xmx4g`) |
| `xcodebuild … -configuration Release -destination 'generic/platform=iOS Simulator'` | ❌ enlaza también x86_64; hace falta **`ARCHS=arm64`** (el framework es solo arm64). La build de tienda (iphoneos) no se ve afectada |
| Release dispositivo sin firmar / firmado (Personal Team FRNJ5FXYDY) | ✅ BUILD SUCCEEDED; `.app` 179 MB |

Avisos: 30 `w:` de Kotlin (deprecaciones, ninguno `e:`); `ld: warning … libicu.icudtl_dat.o built for
newer iOS-simulator 18.5` solo en simulador.

## Sección 5 — bundle Release

- `POW.app/PrivacyInfo.xcprivacy` ✅ · `ITSAppUsesNonExemptEncryption = false` ✅ · versión **1.0 (1)** ✅
- `assetutil`: `AppIcon` / `AppIcon-1024.png` compilado ✅ · `otool -L`: solo frameworks del sistema,
  sin SDKs de analítica ✅ · ninguna `NS*UsageDescription` ✅
- **Escaneo `nm -u` del binario de dispositivo:** usa `stat/fstat/lstat` (SQLite de Room, Skia, ICU) y
  `statfs/fstatfs` (SQLite). El manifiesto del PR 189 solo declaraba UserDefaults → habría salido
  **ITMS-91053**. **Manifiesto ampliado:** FileTimestamp `C617.1` + DiskSpace `E174.1`.
- Nuevo guardián `tools/check_ios_required_reason_apis.sh <POW.app>`: con el manifiesto viejo sale 1,
  con el nuevo sale 0 (medido).
- Archive → Validate / Privacy Report: **no hecho** (requiere la cuenta de pago).

## Sección 4 — recorrido (capturas en `pr-screenshots/appstore-final-2026-11/`)

| Punto | Simulador iPhone 18 Pro Max (6,9″) | iPhone 15 real (iOS 26.7.1) |
|---|---|---|
| 1 Ícono | ✅ escudo POW (`01-…`) | ✅ confirmado por el dueño |
| 2 Menú | ✅ solo AJUSTES/COLECCIONABLES/TITULACIÓN, sin insignias ni versión (`02-…`) | ✅ (`02b-…`) |
| 3 Modo pelea | ✅ horizontal, **sin MULTIJUGADOR** (`03b/03c`); Arcade completo (perdí 0–2, sin cierre); Práctica, Combos/Tutorial, Examen Extraordinario, IA vs IA, Récords abren; IA vs IA 310 s sin cierre, KO final a media pantalla (compatible con proyectil, muestreo 1 s) | ✅ el dueño jugó Arcade rematando con especial, sin cierres; voces Charro/Tzitzimime **confirmadas por el dueño** (mis capturas de ese rato solo muestran el menú) |
| 4 Coleccionables | ✅ galería, detalle y zoom (`04*`) — bug "Zoom: 400%%" **arreglado** | — |
| 5 Ajustes | ✅ ES↔EN; Debug muestra Modo Desarrollador, **Release no** (`05d`) | ✅ Release sin Modo Desarrollador (`05f`) |
| 6 Persistencia | ✅ idioma y récords tras cerrar y reabrir (`06*`) | ✅ (dueño) |
| 7 Modo avión | n/a en simulador (sin red: sin SDKs ni permisos) | ✅ (dueño) |
| 8 Permisos | ✅ ninguno | ✅ |
| 9 iPad 13″ | ⚠️ ver abajo | — |

## Sección 6 — decisiones del dueño

- **a. Modo Desarrollador:** "que cuando esté en la App Store se esconda; mientras, déjalo".
  Aplicado: `modoDesarrolladorDisponible()` en `PowModos.kt` (Android siempre; iOS solo binario Debug,
  `Platform.isDebugBinary`). Ajustes no lo pinta y `SettingsRepository`/`IosStreetFighterEnvironment`
  ignoran el valor guardado en Release. **Medido:** Release con `DEVELOPER_MODE=true` forzado → sin
  interruptor y todo sigue bloqueado; Debug → todo desbloqueado. ⚠️ TestFlight también es Release.
- **b. iPad:** el dueño quiere iPad si salen las capturas. **Hallazgo:** en iPad el modo pelea **no gira
  a horizontal** (iPadOS ignora el bloqueo de orientación con multitarea) y en vertical la pelea se ve
  recortada (`09b/09c`); girado a mano se ve muy bien (`09d`). Probado en local: con
  `UIRequiresFullScreen = true` sí gira solo (`09e`), pero renuncia a la multitarea y Apple lo marcó
  como obsoleto en iPadOS 26. **Pendiente que el dueño elija:** `UIRequiresFullScreen`, o solo iPhone.
  El `Info.plist` quedó como en el PR 189.
- **c. Personas reales:** se quedan + nota al revisor (borrador abajo).
- **d/e.** Ícono y nombre "POW" se mantienen.

## Otros hallazgos (no arreglados; decidir)

1. "DIFÍCIL — IA agresiva · **recompensas próximamente**" contradice la regla de `09` (nada
   "próximamente" en iOS) → Guideline 2.1.
2. "ALPHA = peleador de POW en desarrollo (poses aproximadas)" en el selector.
3. Paramédico **Cruz Roja**: emblema y nombre protegidos (Convenios de Ginebra / ley mexicana) → riesgo
   5.2.1, aparte de las personas reales.
4. Combos/Tutorial: textos sin traducir al inglés y sin acentos ("dano", "punio", "atras"); la hoja de
   combos no respeta el área segura en horizontal (texto bajo la Dynamic Island).
5. "CARGANDO" en inglés; diálogo de Coleccionables con "Cerrar" recortado en horizontal.
6. **Política de privacidad** (gh-pages, 17 jun 2026): describe Android (Google Sign-In, Firebase,
   ubicación, borrado de cuenta) y **no menciona iOS**. No se tocó (regla 3). Propuesta: añadir "La
   versión de iOS no usa cuentas, ubicación ni multijugador y no recopila datos; ajustes y récords se
   guardan solo en el dispositivo".

## Borrador de nota para App Review (EN)

> POW – Titulación por Combate is a parody fighting game set in Mexico City universities. Some
> characters are satirical caricatures of public figures (e.g., "La Presidenta"); they are fictional
> parodies, not endorsements. No login, no data collection, no in-app purchases; everything works offline.

## Capturas para la tienda

Hechas: iPhone 6,9″ (2868×1320) La Llorona vs El Charro Negro — Isla de las Muñecas (Noche), en
`pr-screenshots/appstore-final-2026-11/tienda/`. **Faltan:** Policía vs La Presidenta (CU, Día),
Tzitzimime vs Yoalli (UAM, Noche 2) y las de iPad 13″ (2752×2064, girando el simulador).

## Lo que falta para la App Store

1. Arreglar el cierre de "Cambiar personaje" y repetir el recorrido corto.
2. Decidir iPad (`UIRequiresFullScreen` o solo iPhone) y los textos 1–2.
3. Terminar capturas; docs (`00`, `09`, `11`, `14`, `iosApp/README.md`, `_SESION_ACTUAL.md`); borrar el prompt.
4. Cuenta de pago → App Store Connect (bundle `ovh.gabrielhuav.POW`) → Archive/Validate/Privacy Report
   → TestFlight → ficha y política → enviar cuando el dueño lo diga.
5. El perfil gratuito del iPhone caduca el **2026-11-22 17:32 UTC**.
