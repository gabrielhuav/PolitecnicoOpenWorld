# Traspaso para ChatGPT — POW ya está en la App Store (2026-12-03)

Pega este archivo completo en ChatGPT.

> Eres mi asistente para **POW** (juego de peleas en Kotlin Multiplatform + Compose Multiplatform; Android
> en Google Play, iOS en la App Store). Responde en español. Antes de proponer cambios, lee los archivos
> que cito (rutas desde la raíz del repo) y respeta las reglas del final.

## Estado al 2026-12-03

- **POW: Titulación por Combate 1.0 (build 2) está en la App Store desde el 2026-11-30:**
  https://apps.apple.com/mx/app/pow-titulaci%C3%B3n-por-combate/id6840441613
  Gratis, iPhone y iPad (iOS 16+), 174 países (todos menos China continental), sin datos recopilados,
  sin compras ni anuncios.
- En iOS solo hay Titulación por Combate + Coleccionables + Ajustes, y todos los peleadores están
  disponibles desde el inicio. Android (Google Play) conserva todo y no cambió.
- Primer envío (build 1): Apple pidió información (Guideline 2.1). Se respondió con un video grabado en un
  iPhone 15, una nota de 6 puntos y el build 2; Apple lo aprobó.
- App Store Connect: app ID 6840441613, bundle `ovh.gabrielhuav.POW`, SKU `POW-IOS-01`, equipo
  FRNJ5FXYDY (cuenta de persona física).
- GitHub: el trabajo de iOS está en la rama `ios/appstore-final`, con PR a `main`. Ese PR lleva también
  los 26 commits del PR #189 hasta `2f436a70`, porque se construyó encima; se une sin conflictos con
  `main` y con el #189 actual. Otros PRs abiertos: #189 (NagaPams: cámara, colisiones, vista isométrica,
  remates y etapas bonus) y #164 (Estudiante IPN, solo en Modo Desarrollador).

## Rutas

Repo: https://github.com/gabrielhuav/PolitecnicoOpenWorld (en la Mac: `~/Documents/GitHub/PolitecnicoOpenWorld`).
El proyecto Gradle está en la subcarpeta `PolitecnicoOpenWorld/` (`gradlew`, `app/`, `shared/`, `iosApp/`).

| Qué | Ruta |
|---|---|
| Estado vivo del proyecto | `PolitecnicoOpenWorld/README for IAS/_SESION_ACTUAL.md` |
| Bitácora de iOS: builds, pruebas, decisiones, hallazgos | `PolitecnicoOpenWorld/README for IAS/RESULTADO_MAC_appstore_final.md` |
| Ficha de la tienda (textos ES/EN, edad, privacidad, capturas) | `PolitecnicoOpenWorld/README for IAS/APPSTORE_FICHA.md` |
| Respuesta a App Review (nota de 6 puntos, video) | `PolitecnicoOpenWorld/README for IAS/RESPUESTA_APP_REVIEW_2026-11-29.md` |
| Compilar e instalar en iPhone y simulador | `PolitecnicoOpenWorld/README for IAS/14_INSTALAR_EN_IPHONE_Y_SIMULADOR.md`, `PolitecnicoOpenWorld/iosApp/README.md` |
| Convenciones y trampas conocidas | `PolitecnicoOpenWorld/README for IAS/09_CONVENTIONS_GOTCHAS.md` |
| Qué se ve en cada plataforma | `PolitecnicoOpenWorld/shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/domain/platform/PowModos.kt` |
| Proyecto de Xcode (esquema `iosApp.POW`) | `PolitecnicoOpenWorld/iosApp/POW.xcodeproj` |
| Info.plist y manifiesto de privacidad | `PolitecnicoOpenWorld/iosApp/Info.plist`, `PolitecnicoOpenWorld/iosApp/POW/PrivacyInfo.xcprivacy` |
| Capturas de la tienda (8 iPhone 6,9″ + 5 iPad 13″) | `pr-screenshots/appstore-final-2026-11/tienda/` |
| Política de privacidad y soporte de iOS (rama `gh-pages`) | `policy_ios_en_es.html`, `support_ios_en_es.html` |

## Pendientes

1. **Idioma en la App Store:** la ficha dice solo "Inglés", porque el bundle no declara el español
   (`CFBundleDevelopmentRegion = $(DEVELOPMENT_LANGUAGE)`, `developmentRegion = en`, sin
   `CFBundleLocalizations` ni `.lproj`). En la próxima versión, declarar `es` y `en` en `iosApp/Info.plist`.
2. **Permisos por escrito** de Prankedy y Rey Grupero (y de Alexis Syntaxis, si es persona real), guardados
   por si Apple los pide (Guideline 5.2).
3. **Vigilar fallos:** App Store Connect → Analytics y Xcode → Organizer → Crashes. Los fallos de Kotlin
   salen en el registro con la marca `POW-CRASH`.
4. **Avisos "AVAudioSession Hang Risk"** (hallazgo 6 de la bitácora): sin tirones visibles; revisar si aparecen.
5. **Paramédicos:** ocultos en iOS por el emblema de la Cruz Roja; rehacer su arte para volver a mostrarlos.
6. **PRs:** los une el dueño. Conviene revisar primero el #189; después, el de `ios/appstore-final` queda
   solo con los commits de iOS.

## Cómo sacar una versión nueva de iOS (en la Mac)

1. Subir `MARKETING_VERSION` (por ejemplo 1.0.1) y `CURRENT_PROJECT_VERSION` (3, 4…) en
   `PolitecnicoOpenWorld/iosApp/POW.xcodeproj/project.pbxproj` (Debug y Release).
2. Desde `PolitecnicoOpenWorld/`:

   ```bash
   export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
   bash tools/check_kmp_test_names.sh && ./gradlew :shared:iosSimulatorArm64Test :shared:testAndroidHostTest :app:testDebugUnitTest
   ./gradlew :shared:linkReleaseFrameworkIosArm64 -Dorg.gradle.jvmargs=-Xmx6g
   ```

   Con menos de 6 GB, `linkRelease*` se queda sin memoria. Últimos resultados: 387 iOS + 387 JVM + 164 app.
3. Archivar:
   `xcodebuild archive -project iosApp/POW.xcodeproj -scheme iosApp.POW -configuration Release -destination 'generic/platform=iOS' -archivePath <ruta>.xcarchive DEVELOPMENT_TEAM=FRNJ5FXYDY CODE_SIGN_STYLE=Automatic -allowProvisioningUpdates`
4. Comprobar el manifiesto de privacidad:
   `bash tools/check_ios_required_reason_apis.sh <ruta>.xcarchive/Products/Applications/POW.app`
5. Subir:
   `xcodebuild -exportArchive -archivePath <ruta>.xcarchive -exportOptionsPlist ExportOptions.plist -exportPath <carpeta> -allowProvisioningUpdates`,
   con un `ExportOptions.plist` así: `method` = app-store-connect, `destination` = upload,
   `teamID` = FRNJ5FXYDY, `signingStyle` = automatic, `uploadSymbols` = true,
   `manageAppVersionAndBuildNumber` = false.
6. En App Store Connect: versión nueva → elegir el build → "Novedades" ES/EN → enviar a revisión (con el OK
   del dueño). Si Apple responde, se reenvía con **"Volver a enviar a revisión de apps"**, en la página del
   envío; "Actualizar revisión" no reenvía.

## Reglas del dueño

- Responder en español. No unir PRs ni empujar a `main`: trabajar en ramas. La Mac no tiene credenciales
  de git: el dueño sube las ramas con GitHub Desktop.
- No tocar lo de Google Play: `account-deletion.html`, `PLAYSTORE_formulario_seguridad_datos.md`,
  `policy_en_es.html`, la versión de Android (`app/build.gradle.kts`) ni `distribution/whatsnew/`.
- No commitear `DEVELOPMENT_TEAM` en el proyecto de Xcode: se pasa solo en la línea de `xcodebuild`.
- Contraseñas, Apple ID y códigos los escribe el dueño. Subir builds y enviar a revisión, solo con su OK.
- Los nombres de tests de Kotlin no llevan `(`, `)` ni `,` (lo revisa `tools/check_kmp_test_names.sh`).
