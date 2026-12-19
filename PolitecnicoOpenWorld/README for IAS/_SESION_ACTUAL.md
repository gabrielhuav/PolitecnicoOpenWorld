# Memoria compartida — estado vivo

Actualizado el **2026-12-17**. La App Store distribuye POW **1.0.1 (3)** desde el 2026-12-05, con la ficha en español e inglés.
La rama `ios/1.0.2` prepara la **1.0.2 (4)**; ver la sección "iOS 1.0.2" al final.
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
- Recorrido en simulador de iPhone y de iPad y en un iPhone 15 real; **13 capturas de tienda** (8 de
  iPhone 6,9″: las tres escenas del README, La Planchada con su especial y el selector; 5 de iPad 13″:
  las tres escenas; elegidas por el dueño el 2026-11-28) en `pr-screenshots/appstore-final-2026-11/tienda/`.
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
  SKU `POW-IOS-01`); build **1.0 (1) subido a las 17:11** (el primer intento falló por la cuenta vieja
  de Xcode; el dueño volvió a iniciar sesión). Capturas elegidas por el dueño: 8 de iPhone y 5 de iPad.
  Tests 385 + 385 + 164.
- **2026-11-28:** página de privacidad de iOS **publicada** (PR #190 a `gh-pages`, `f11f8fbd`), hecha
  desde la web de GitHub con la sesión del dueño y unida con su bypass (lo autorizó él). Solo agregó
  `policy_ios_en_es.html`; las de Play idénticas; el ruleset de `gh-pages` sigue igual. Responde 200.
- **2026-11-29:** App Review pidió información (Guideline 2.1). El dueño decidió que en iOS todos los
  peleadores estén disponibles desde el inicio → build **1.0 (2)** (`todosLosPeleadoresDesbloqueados()`
  en `PowModos.kt`; Android igual). Video grabado en el iPhone 15, nota de 6 puntos
  ([`RESPUESTA_APP_REVIEW_2026-11-29.md`](RESPUESTA_APP_REVIEW_2026-11-29.md)) y reenvío a las 11:52.
  Tests 387 + 387 + 164.
- **2026-11-30: POW 1.0 (2) publicada en la App Store** (gratis, iPhone y iPad, 174 países):
  https://apps.apple.com/mx/app/pow-titulaci%C3%B3n-por-combate/id6840441613
- **2026-12-03:** PR de `ios/appstore-final` a `main`, pedido por el dueño (lleva también el #189 hasta
  `2f436a70`); traspaso para ChatGPT al día en [`TRASPASO_CHATGPT_APPSTORE.md`](TRASPASO_CHATGPT_APPSTORE.md).

## Estabilidad en iPhone (2026-12-03, rama `codex/estabilidad-iphone`)

- En un iPhone 15 con iOS 27.2.1, el sistema cerró POW 1.0 (2) el 29 de noviembre durante una
  transición a segundo plano. El watchdog de iOS registró `scene-update`, `0x8BADF00D` y 10 s
  sin respuesta. Con el dSYM del build 2, el hilo principal estaba en `ObjCBackRef::tryRetain`
  durante un gesto de UIKit y la cola de renderizado en `Canvas.drawPicture` al crear una textura
  Metal. En los cuatro informes Jetsam consultados, iOS terminó otros procesos.
- La rama aplica la corrección de [JetBrains para este bloqueo](https://youtrack.jetbrains.com/issue/CMP-10231)
  en Kotlin/Native 2.3.21. Las llamadas de Skia `DrawPicture` y `FlushAndSubmit` pasan a estado
  nativo, lo que permite que el GC avance mientras Metal espera. Se conserva el renderizado paralelo.
- Al volver al menú de iOS se cancela el bucle de pelea. La medición de alturas de sprites lee
  franjas de 256 filas. En el atlas de La Presidenta, el búfer de enteros pasa de 80 a 2.5 MiB.
- También se reportaron cierres durante peleas en otro iPhone. Falta su informe para identificar
  la firma y relacionarlo con el bloqueo del 29 de noviembre.
- Prueba física de la corrección, con una copia Release llamada **POW QA**: cuatro parejas en
  iPhone 15, un KO y dos salidas a segundo plano de más de 15 segundos. En Práctica se probaron
  joystick y cuatro ataques, se volvió al menú y se inició otra pelea en el mismo proceso.
  El teléfono conservó los dos juegos instalados y no generó un informe nuevo de POW QA.

## Voz y multijugador de Titulación (rama `codex/combate-multijugador-ios`)

- La reacción de voz a un especial sin bloquear corresponde al defensor Alexis Syntaxis.
- En LAN, el anfitrión comparte su IPv4 y el invitado la introduce en el menú de Titulación.
  Se conserva el protocolo TCP del Android publicado en el puerto 47645. Android también puede
  descubrir las salas que anuncian otros Android.
- Por internet se usa el servicio de peleas existente en Render. Android conserva la negociación
  WebRTC entre clientes compatibles. Las partidas con iOS usan el relay WebSocket.
- El permiso de red local del iPhone explica el uso del Wi-Fi en español e inglés. El bundle
  declara ambos idiomas. Los dos paramédicos de Android conservan su identidad de combate en
  la red y se muestran con el aspecto de Estudiante en la pantalla de iOS.
- Pasaron 395 pruebas en iOS, 392 compartidas en Android y 164 de la app Android. Dos pruebas
  de iOS abren sockets TCP reales y comprueban el intercambio entre iOS y la lectura de mensajes
  con el formato de Android, incluidos mensajes fragmentados por TCP.
- Pasaron las cinco pruebas de interfaz de `SfLanJoinValidationTest` en Android API 36, que
  cubren la IP, el código de sala, los errores en español e inglés y el botón de cancelar con
  texto ampliado en horizontal.
- Dos iPhone simulados sincronizaron movimiento y daño en ambos sentidos por TCP local y por
  una sala privada de Render. En Render también terminaron una pelea y aceptaron la revancha.
  La prueba local usó loopback entre dos procesos porque ambos simuladores corrían en la Mac.
- Dos Pixel 9 emulados con la candidata se unieron por IP en su Wi-Fi virtual, eligieron el
  escenario ESCOM e intercambiaron golpes. Repitieron la pelea en una sala privada de Render.
  Se verificó en las dos pantallas el daño de ambos peleadores en los dos transportes.
- Un Android emulado alojó una pelea TCP a la que entró un iPhone simulado. Se usó el
  reenvío de ADB al puerto 47645 para atravesar la red privada del emulador Android.
  La misma pareja entró por código a una sala privada en Render. En ambos transportes los dos
  jugadores atacaron y las dos pantallas reflejaron el daño.
- El iPhone 15 físico alojó peleas contra un Pixel 9 emulado. El Pixel entró por la IP Wi-Fi
  del teléfono y, en otra partida, por el código de una sala privada de Render. En esta última,
  el golpe del iPhone quitó alrededor del 19 % de la barra del Robot y la respuesta del Pixel
  quitó el 47 % de la barra del Estudiante. Los dos dispositivos mostraron ambos impactos.
  En Wi-Fi se verificó el golpe del iPhone al Android y se repitió el combate con la copia final
  instalada. El ataque del Pixel quitó un 33 % de salud en las dos pantallas.
- Antes de publicar esta función, actualizar la ficha y las páginas de privacidad y soporte de
  iOS que describen la versión 1.0 como enteramente offline. La rama mantiene la versión de tienda.

## 2026-12-03 — Peleadores v2, transformaciones y selector ilustrado (Jorge, rama `titulacion-peleadores-v2`)

- Peleadores v2 importados con `tools/import_v2_fighters.py` (color por fila igualado a la guardia):
  Titán, Espía Asiática, Militar Futurista y Cuauhtli, con sus transformaciones al perder toda la vida
  (Alebrije Espiritual, CEO, Infección Biomédica, Guerrero Mictlán). Una vez por pelea; no seleccionables.
- Súper (R2) de los peleadores v2: arranque más rápido y caja del tamaño del efecto (antes no conectaba).
- 3 golpes y a dormir (equipos 3 vs 3), selector ilustrado (`IMAGES/SELECTOR/`), mapas al azar en
  todos los modos, barra de navegación oculta, atlas en GPU (Android 8+) y relevo sin "Cargando".
- El bonus de impresora propio se descartó: se conserva el sistema de bonus stages de `main`.
- Detalle y QA: [`pr-screenshots/peleadores-v2/README.md`](../../pr-screenshots/peleadores-v2/README.md) y [`SF/PELEADORES_V2.md`](SF/PELEADORES_V2.md).

## Integración del rediseño de combate en las dos tiendas (2026-12-04)

- El PR [#193](https://github.com/gabrielhuav/PolitecnicoOpenWorld/pull/193) se integró en `main` a las 18:53 de Ciudad de México mediante el commit `60660008`. Su árbol es idéntico a la última revisión de ese PR e incluye el trabajo del #189.
- El PR #192 incorpora ese commit. Se reconciliaron 29 archivos en conflicto y se conservó el selector ilustrado, las transformaciones, los modos de equipo y los bonus junto con las reglas de iOS. Los 23 peleadores del selector están disponibles desde el inicio en iPhone.
- La integración `59c369d0` pasó 485 pruebas iOS, 482 de Kotlin para Android y 167 de la app Android. GitHub también aprobó los tests unitarios, Detekt y los recursos de peleadores.
- En el simulador iPhone 18 Pro Max, [Titán y Espía](../../pr-screenshots/ios-1.0.1/titan-espia.png) intercambiaron golpes, conservaron vida y puntuación tras 12 segundos en segundo plano, y se transformaron en [Alebrije y CEO](../../pr-screenshots/ios-1.0.1/alebrije-ceo.png).
- En la candidata con el texto corregido, Militar Futurista y Cuauhtli intercambiaron daño. Cuauhtli se transformó en Guerrero Mictlán y la pelea se reanudó en el mismo proceso tras otra salida a segundo plano.
- El AAB Android de prueba con el rediseño y la voz corregida pesó 495.543.225 bytes frente al límite del flujo de 500.000.000. Incluyó las 26 imágenes del selector y los ocho atlas de personajes y transformaciones.
- El PR [#194](https://github.com/gabrielhuav/PolitecnicoOpenWorld/pull/194) actualiza la política y el soporte públicos de iOS para el multijugador. Las novedades ES/EN y la nota para Apple están en [la ficha de la tienda](APPSTORE_FICHA.md).
- En [Android CI/CD #89](https://github.com/gabrielhuav/PolitecnicoOpenWorld/actions/runs/47457565350) GitHub bloqueó el evento `pull_request_target` antes de iniciar los trabajos. El PR [#195](https://github.com/gabrielhuav/PolitecnicoOpenWorld/pull/195) permite construir desde un commit ya integrado y conserva la etiqueta `manual-play-upload`. Para entregar el rediseño junto con la voz exclusiva de Alexis en Android se necesita el código del #192.

## iOS 1.0.2 (2026-12-17, rama `ios/1.0.2`)

- App Store Connect (2026-12-17): 1.0.1 (3) publicada; privacidad "Actividad en juegos". PR #214.
- Revisión de la 1.0.1: 1258 tests en verde y prueba en el simulador del iPhone 17 (CREAR SALA en
  Render, Práctica, 23 peleadores sin paramédicos). Problemas encontrados y corregidos en la 1.0.2:
  - El menú de pausa de una pelea 1 contra 1 no tenía scroll y "Salir al menú" quedaba fuera de la
    pantalla en horizontal (`StreetFighterScreen.kt`).
  - "MULTIJUGADOR 1v1" y el error de Wi-Fi sin márgenes de zona segura (bajo la Dynamic Island) y con
    fondo translúcido; la IP abría el teclado de letras (`SfOnlineOverlays.kt`, `SfLanIp.kt`).
  - Los avisos de red (del servidor, de `SfMatchClient` y de `IosSfLanClient`) salían en español con
    la app en inglés. Ahora los traduce `SfAvisoDeRed.kt`. El servidor no cambió.
  - Retirados "(para grabar)" (IA vs IA) y "(plan gratis de Render)" (al conectar) de la UI compartida.
  - Dueño, 2026-12-19: Titulación abre "3 golpes y a dormir" (botón "Otros modos"), no Arcade. iOS y Android.
- Pendiente físico: un iPhone como **invitado por Wi-Fi** con instalación limpia (aviso de red local)
  y un video del multijugador con dos aparatos para App Review.

## Siguiente

1. **Prioridad del dueño: cierres durante peleas en iPhone real.** Comparar cualquier informe nuevo
   con la traza simbolizada del 29 de noviembre y repetir el combate en la copia de pruebas.
2. Si el cierre de "Cambiar personaje" reaparece: leer `POW-CRASH` en el registro y arreglar con test.
3. Unir PRs (lo decide el dueño): el trabajo de #189 quedó incluido en #193, integrado en `main` el 4 de diciembre. Guardar por escrito los permisos de Prankedy y Rey Grupero (y de Alexis
   Syntaxis, si es persona real) por si Apple los pide.
4. La política de Google Play (gh-pages) sigue sin tocarse; iOS tiene la suya. Decidido el 2026-11-28:
   página de soporte propia en `gh-pages` (`support_ios_en_es.html`), sin personas reales (creadores de
   internet con permiso), groserías sí, alcohol no, paramédicos ocultos en iOS (Cruz Roja) y **no
   comerciante** en la UE (DSA).
