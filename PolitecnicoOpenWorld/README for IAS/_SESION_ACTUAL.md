# Memoria compartida — estado vivo

Actualizado: **2026-11-28 · PR #188 (unido), PR #189 y rama `ios/appstore-final` (Mac) ·
prioridad: lanzar Titulación por Combate en la App Store**.
Ventana de dos días, máximo 200 líneas. La sesión anterior (QA física del 2026-11-15/16) está en
[`_ARCHIVO/SESION_previa_2026-11-16.md`](_ARCHIVO/SESION_previa_2026-11-16.md).

## Decisión del dueño (2026-11-21)

- **iPhone se publica en la App Store SOLO con Titulación por Combate** (+ Coleccionables y Ajustes).
  Android ya está en Google Play y conserva TODO: mundo abierto, Modo Historia, zombis y multijugador.
- **No se borra código**: lo exclusivo de Android solo deja de pintarse en iOS.
- El README público presenta Titulación por Combate como la estrella del juego.
- Nunca tocar las páginas de políticas de Play Store (`account-deletion.html`,
  `PLAYSTORE_formulario_seguridad_datos.md`, la política en `gh-pages`).

## Hecho en esta sesión (Windows, rama del PR #188)

- `PowModos.kt`: `MODOS_EN_OBRAS_VISIBLES = false` → iOS ya no pinta MUNDO LIBRE / MODO HISTORIA /
  MULTIJUGADOR marcados EN OBRAS (Guideline 2.1).
- `sfMultijugadorDisponible()` (nuevo, `PowModos.kt`) + `SfMenuOverlays.kt`: el botón MULTIJUGADOR del
  menú del modo pelea solo se pinta en Android. En iOS quedaba muerto: `PowAppIos` no pasa
  `onlinePlatformOverlays` y pulsarlo no abría nada.
- `PowModosTest`: +2 tests (multijugador de Titulación solo en Android; interruptor apagado en el repo).
- Tests en Windows: **153 `:app` + 350 `:shared` (`testAndroidHostTest`) PASS**. iOS NO se compiló aquí.
- README: Titulación como estrella, tabla de plataformas, 9 capturas visibles (Llorona/Charro,
  Policía/Presidenta y Tzitzimime/Yoalli en sus tres luces) + 52 en 18 desplegables, changelog podado,
  arquitectura y servidores corregidos (`MultiplayerInteriores/`, `MultiplayerSF/`).
- Docs: retirados 5 traspasos ya ejecutados; `12_PLAN_MUNDO_ABIERTO_iOS.md` marcado EN PAUSA; regla
  nueva en `09` (§ "Qué puede enseñar iOS").

## Hecho después, en el PR #189 (Windows, 2026-11-21)

- PR #188 unido: release 1.0.0.27 (corrida 87) bien; con `manual-play-upload` el AAB quedó como
  artefacto sin subir a Play; `main` en 1.0.0.28.
- PR #189 (cámara norte-arriba y colisiones del mundo abierto, de NagaPams) actualizado con `main` y con
  la etiqueta `manual-play-upload`. QA en emulador: cámara, rumbos 0/90/180/270, mover y recentrar,
  bajar del coche, choques. Encontrado y corregido: un coche encimado en un edificio con la calle detrás
  quedaba clavado (`resolveVehicleDrivingStep`) y el punto del escenario DEV-08 estaba dentro del techo.
- Notas de Play de la 1.0.0.28 reescritas (las de antes eran de septiembre).
- Purga de docs: 30 archivos ejecutados o sin referencias fuera de `README for IAS` (prompts de traspaso,
  checkpoints, historiales, QA viejas, maquetas HTML); 0 enlaces rotos en 62 docs. Siguen en git.
- App Store: ícono 1024, `PrivacyInfo.xcprivacy` e `ITSAppUsesNonExemptEncryption` en `iosApp/`, y
  traspaso `PROMPT_MAC_appstore_final.md` (ejecutado en la Mac y retirado; ver abajo).

## Hecho en la Mac (2026-11-21/22, rama `ios/appstore-final`, sobre la cabeza del PR #189)

Resultado completo: [`RESULTADO_MAC_appstore_final.md`](RESULTADO_MAC_appstore_final.md). El traspaso
`PROMPT_MAC_appstore_final.md` quedó ejecutado y se retiró.

- Tests: **362** `:shared` en iOS + **362** en JVM + **164** `:app`, todos en verde. Frameworks Debug y
  Release de simulador e iPhone. ⚠️ `linkRelease*` necesita `-Xmx6g` (con 2 GB: OutOfMemoryError).
- Recorrido en simulador de iPhone y de iPad y en un iPhone 15 real; **18 capturas de tienda** (9 de
  iPhone 6,9″ y 9 de iPad 13″: las tres escenas del README, La Planchada con su especial, el selector y
  elige el escenario; elegidas por el dueño el 2026-11-28) en `pr-screenshots/appstore-final-2026-11/tienda/`.
- Decisiones del dueño aplicadas: Modo Desarrollador **solo en Debug** de iOS
  (`modoDesarrolladorDisponible()`), leyenda ALPHA y "recompensas próximamente" ocultas en iOS
  (`avisosDeDesarrolloVisibles()`), iPad con `UIRequiresFullScreen`, personas reales se quedan (nota al
  revisor redactada), ícono y nombre "POW" sin cambios.
- Manifiesto de privacidad ampliado y **medido** con `nm` (FileTimestamp y DiskSpace, por SQLite/Skia/ICU
  dentro del framework estático) + guardián `tools/check_ios_required_reason_apis.sh`.
- Arreglado "Zoom: 400%%" (Compose Resources no desescapa `%%`).
- Cierre visto UNA vez (SIGABRT en `SurfaceMetalRedrawer.draw` tras Pausa → Salir → Cambiar personaje en
  Práctica); no se reprodujo en 5 intentos más (3 en iPhone, 2 en iPad con el build final). Nuevo gancho
  `FallosIos.kt`: la próxima vez el registro trae la excepción de Kotlin (marca `POW-CRASH`).
- **2026-11-22 (iPhone al 100 %):** reinstalado en el iPhone 15 (perfil gratuito nuevo hasta el
  29-nov; el dueño inició sesión en Xcode, el equipo no se guarda en el proyecto). Arreglado: combos,
  tutorial, remates y subtítulos en inglés en iOS (`idiomaDelJuego()`, antes fijo en "es"); pasos de
  combo bilingües (`SfEtiquetasDeAccion.kt`); "CARGANDO" traducido; 44 acentos en `combos.json`
  (llega también a Android); hoja de combos fuera de la Dynamic Island; diálogo de Coleccionables que
  cabe en horizontal. Ficha de la tienda lista para pegar: [`APPSTORE_FICHA.md`](APPSTORE_FICHA.md).
- **2026-11-22 (noche):** el dueño probó el build final en el iPhone 15 y en otro aparato: "todo bien";
  registro de la app sin `POW-CRASH` en 4,5 h. Hecho después: pestaña **Privacidad** en Ajustes de iOS
  (Guideline 5.1.1(i); Android sin cambios) y página `policy_ios_en_es.html` en la rama local
  `pages/politica-ios` (sobre `gh-pages`; solo agrega ese archivo, las de Play no se tocan). Tests
  **377 iOS + 377 JVM + 164 app**; probado en el simulador e instalado en el iPhone 15. Lista al día de
  lo que falta al final de `RESULTADO_MAC_appstore_final.md`.
- **2026-11-28 (tarde):** membresía de pago **activa** (persona física, equipo FRNJ5FXYDY); página de
  soporte publicada (PR #191, `bb9641b7`); **paramédicos ocultos en iOS** (`peleadoresOcultosEn()` en
  `PowModos.kt`; arte con la Cruz Roja); app creada en App Store Connect ("POW: Titulación por Combate",
  SKU `POW-IOS-01`); build **1.0 (1)** archivado; la subida falló porque la cuenta de Xcode no tenía aún
  acceso a App Store Connect (hay que refrescarla en Xcode → Ajustes → Cuentas). Tests 383 + 383 + 164.
- **2026-11-28:** página de privacidad de iOS **publicada** (PR #190 a `gh-pages`, `f11f8fbd`), hecha
  desde la web de GitHub con la sesión del dueño y unida con su bypass (lo autorizó él). Solo agregó
  `policy_ios_en_es.html`; las de Play idénticas; el ruleset de `gh-pages` sigue igual. Responde 200.

## Siguiente

1. ⚠️ El perfil gratuito del iPhone 15 caduca el **2026-11-29 12:49 CST**: con la cuenta de pago,
   TestFlight; sin ella, reinstalar desde la Mac (doc 14). Lo que más urge es la inscripción de pago:
   el dueño se inscribió como **persona física** y **pagó** el 2026-11-28 (suscripción anual, $1,749.00
   MXN). Apple tarda hasta 48 h en procesarla: cuando llegue el correo de bienvenida, la cuenta deja de
   decir "Compra tu membresía" y sigue Archive → Validate → subida (confirmar con el dueño antes de subir).
2. Si el cierre de "Cambiar personaje" reaparece: leer `POW-CRASH` en el registro y arreglar con test.
3. El dueño: cuenta Apple Developer → App Store Connect (`ovh.gabrielhuav.POW`) → Archive/Validate →
   TestFlight → ficha (capturas en `pr-screenshots/appstore-final-2026-11/tienda/`) → enviar cuando él diga.
   Pasos detallados al final del resultado. Abrir el PR de `ios/appstore-final` cuando #189 esté unido.
4. La política de Google Play (gh-pages) sigue sin tocarse; iOS tiene la suya. Decidido el 2026-11-28:
   página de soporte propia en `gh-pages` (`support_ios_en_es.html`), sin personas reales (creadores de
   internet con permiso), groserías sí, alcohol no. Falta que el dueño decida: Cruz Roja (ocultarlo en
   iOS o rehacer el arte) y el estatus de comerciante de la UE (DSA).
