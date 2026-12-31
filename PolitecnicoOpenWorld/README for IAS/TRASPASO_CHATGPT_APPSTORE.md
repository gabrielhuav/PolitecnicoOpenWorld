# Traspaso para ChatGPT / Codex — subir POW 1.0.2 (4) a la App Store (2026-12-30)

Léelo entero antes de tocar nada. Es para una IA que trabaja **en la misma Mac del dueño**.

> Eres mi asistente para **POW** (juego de peleas en Kotlin Multiplatform + Compose Multiplatform; Android en
> Google Play, iOS en la App Store). Responde en español. El código de la 1.0.2 ya está hecho y probado: tu
> trabajo es **archivar, subir, llenar la ficha y enviar a revisión**, pidiéndome el OK antes de subir y antes de
> enviar. No cambies código. No unas PRs.

## Dónde estamos

- En la App Store está la **1.0.1 (3)** desde el 2026-12-05:
  https://apps.apple.com/mx/app/pow-titulaci%C3%B3n-por-combate/id6840441613
- La **1.0.2 (4)** está en la rama `ios/1.0.2`, [PR #214](https://github.com/gabrielhuav/PolitecnicoOpenWorld/pull/214).
  La versión y el número de compilación ya están puestos en el proyecto: **no los subas**.
- Qué trae: Titulación abre "3 golpes y a dormir", arreglos de pantallas en horizontal, avisos de red en el idioma
  del juego y, sobre todo, **mucha menos memoria y dos cierres corregidos** (`09_CONVENTIONS_GOTCHAS.md` §14).
- App Store Connect: app ID 6840441613, bundle `ovh.gabrielhuav.POW`, SKU `POW-IOS-01`, equipo FRNJ5FXYDY.

## El orden (decisión del dueño, 2026-12-30)

1. Subir el build 4 **desde la rama `ios/1.0.2`**, sin unir nada antes.
2. Enviar la 1.0.2 a revisión.
3. Con la versión ya en revisión, **el dueño** une el PR #214. Tiene que conservar la etiqueta
   `manual-play-upload`: sin ella, al unir, `android-release.yml` sube un AAB a la prueba cerrada de Google Play.
4. El PR #216 (campaña de Android) va después y no es parte de este envío. Al 2026-12-30 **no lleva** la etiqueta
   `manual-play-upload`: hay que ponérsela antes de unirlo si no se quiere subir a Google Play.

## Paso a paso

Todo desde `~/Documents/GitHub/PolitecnicoOpenWorld/PolitecnicoOpenWorld` (la carpeta con `gradlew`), en la
carpeta principal: el esquema `iosApp.POW` vive en `xcuserdata`, que git ignora, y en otro clon no existe.

**1. Comprobar de dónde sale el build.** Rama `ios/1.0.2`, sin cambios pendientes y al día con GitHub (los dos
hashes iguales), y el CI del PR en verde.

```bash
git status --short; git branch --show-current; git rev-parse HEAD; git ls-remote --heads origin ios/1.0.2
```

**2. Construir el framework de Kotlin.** Xcode **no** lo hace ni avisa si está viejo. Tarda unos 8 minutos y
necesita los 6 GB (con menos: `OutOfMemoryError`). Si ya está al día, termina en segundos.

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"; ./gradlew :shared:assembleIosSimulatorArm64MainResources :shared:linkReleaseFrameworkIosArm64 '-Dorg.gradle.jvmargs=-Xmx6g -Dfile.encoding=UTF-8'
```

**3. Archivar.** El equipo se pasa aquí; no se guarda en el proyecto.

```bash
D="$HOME/Library/Developer/Xcode/Archives/$(date +%F)"; mkdir -p "$D"; xcodebuild archive -project iosApp/POW.xcodeproj -scheme iosApp.POW -configuration Release -destination 'generic/platform=iOS' -archivePath "$D/POW 1.0.2 (4).xcarchive" DEVELOPMENT_TEAM=FRNJ5FXYDY CODE_SIGN_STYLE=Automatic -allowProvisioningUpdates
```

**4. Revisar lo archivado.** Versión 1.0.2, compilación 4 y el manifiesto de privacidad completo.

```bash
A="$HOME/Library/Developer/Xcode/Archives/$(date +%F)/POW 1.0.2 (4).xcarchive/Products/Applications/POW.app"; plutil -extract CFBundleShortVersionString raw "$A/Info.plist"; plutil -extract CFBundleVersion raw "$A/Info.plist"; bash tools/check_ios_required_reason_apis.sh "$A"
```

**5. Subir — pide antes el OK del dueño.** El archivo de opciones es el mismo que subió la 1.0.1.

```bash
D="$HOME/Library/Developer/Xcode/Archives"; xcodebuild -exportArchive -archivePath "$D/$(date +%F)/POW 1.0.2 (4).xcarchive" -exportOptionsPlist "$D/2026-12-04/POW 1.0.1 (3) - verificacion/UploadOptions.plist" -exportPath "$D/$(date +%F)/POW 1.0.2 (4) - subida" -allowProvisioningUpdates
```

- La señal de que subió es **`Upload succeeded`**. En esa carpeta hay también un `ExportOptions.plist`: **no
  sirve**, solo crea el IPA (dice `EXPORT SUCCEEDED` y no sube nada).
- Si hay que volver a escribir el plist: `method` = app-store-connect, `destination` = upload, `teamID` =
  FRNJ5FXYDY, `signingStyle` = automatic, `uploadSymbols` = true, `manageAppVersionAndBuildNumber` = false.
- `Failed to Use Accounts…`: el dueño vuelve a iniciar sesión en Xcode → Settings → Accounts, y se repite.
- Avisos normales, no son errores: `swift_name` y `SharedUi_graphicsPathSegmentType` en `Shared.h`, "Metadata
  extraction skipped", y el archivo firmado como "Apple Development" (la exportación lo vuelve a firmar).
- Tiempos de la 1.0.1: Gradle 8 min, archivar 13 s, subir 6 min. El IPA pesa unos 278 MB.

**6. App Store Connect** (inicia sesión el dueño). Los textos están en
[`APPSTORE_FICHA.md`](APPSTORE_FICHA.md), sección **"Actualización 1.0.2 (4)"**; son lo único que hay que pegar.

1. App POW → **+** junto a iOS → versión `1.0.2`. La descripción, las capturas y lo demás se copian solos.
2. **App Information → Age Ratings:** desde noviembre de 2026 Apple pide declarar *Shared Location* y *Dating and
   Relationships*. Comprueba si ya están contestadas; en POW las dos son **No**. Sin eso no deja enviar.
3. **What's New** en español y en inglés.
4. **Build → +** y elegir el 4. Aparece cuando Apple termina de procesarlo (llega un correo). No debe pedir nada de
   cifrado: `ITSAppUsesNonExemptEncryption` ya está en `Info.plist`.
5. **App Review Information → Notes:** la nota en inglés de la ficha. Un video es opcional; si lo hay, en `.mp4`.
6. **Version Release:** la opción que diga el dueño.
7. **Add for Review** solo prepara el envío (`Ready for Review`). **Pide el OK del dueño** y pulsa **Submit for
   Review**: ahí pasa a `Waiting for Review`. Cuando Apple empieza, `In Review`.

**7. Después de enviar.** Avisa al dueño con el estado exacto para que una el PR #214. Anota fecha, hora y commit en
`RESULTADO_MAC_appstore_final.md` y `_SESION_ACTUAL.md`.

**Si Apple responde:** para una pregunta o un dato de la ficha se contesta en *Resolve → Reply to App Review*, sin
reenviar. Un build nuevo exige retirar el envío y subir `CURRENT_PROJECT_VERSION` a 5.

## Antes de enviar, pregúntale al dueño

- **¿Ya tiene por escrito los permisos de Prankedy, Rey Grupero y Alexis Syntaxis?** La nota de la ficha dice que dieron
  permiso, pero no ofrece mandar los papeles. Si ya los tiene, se puede añadir la frase que está debajo de la nota.
- ¿Probó la 1.0.2 en un iPhone? Lo ideal es TestFlight en uno viejo (8, X, XR, SE): una pelea 3 contra 3 completa y
  entrar por Wi-Fi a una sala de otro teléfono. Todo lo demás se probó en simulador.

## Dónde está cada cosa

| Qué | Ruta (desde `PolitecnicoOpenWorld/`) |
|---|---|
| Estado vivo del proyecto | `README for IAS/_SESION_ACTUAL.md` |
| Por qué se cerraba la app y cómo se comprueba | `README for IAS/09_CONVENTIONS_GOTCHAS.md` §14 |
| Bitácora de los envíos a Apple | `README for IAS/RESULTADO_MAC_appstore_final.md` |
| Textos de la tienda | `README for IAS/APPSTORE_FICHA.md` |
| Respuesta que Apple aprobó en la 1.0 | `README for IAS/RESPUESTA_APP_REVIEW_2026-11-29.md` |
| Compilar e instalar | `README for IAS/14_INSTALAR_EN_IPHONE_Y_SIMULADOR.md`, `iosApp/README.md` |
| Qué se ve en cada plataforma | `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/domain/platform/PowModos.kt` |
| Info.plist y manifiesto de privacidad | `iosApp/Info.plist`, `iosApp/POW/PrivacyInfo.xcprivacy` |
| Política y soporte de iOS (rama `gh-pages`) | `policy_ios_en_es.html`, `support_ios_en_es.html` |

## Reglas del dueño

- Responder en español. No unir PRs ni empujar a `main`: eso lo hace él. La Mac no tiene credenciales de git en la
  terminal: se publica con GitHub Desktop.
- Contraseñas, Apple ID y códigos los escribe él. **Subir builds y enviar a revisión, solo con su OK.**
- No tocar lo de Google Play: `account-deletion.html`, `PLAYSTORE_formulario_seguridad_datos.md`,
  `policy_en_es.html`, la versión de Android (`app/build.gradle.kts`) ni `distribution/whatsnew/`.
- No commitear `DEVELOPMENT_TEAM`: va solo en la línea de `xcodebuild`.
- No crear carpetas, clones ni worktrees extra del repo sin preguntarle.
- Los nombres de tests de Kotlin no llevan `(`, `)` ni `,` (lo revisa `tools/check_kmp_test_names.sh`).

## Para la siguiente versión de iOS

Subir `MARKETING_VERSION` y `CURRENT_PROJECT_VERSION` en `iosApp/POW.xcodeproj/project.pbxproj` (Debug y Release),
pasar las pruebas y repetir estos pasos:

```bash
bash tools/check_kmp_test_names.sh && ./gradlew :shared:iosSimulatorArm64Test :shared:testAndroidHostTest :app:testDebugUnitTest
```
