# 07 · Menú, Ajustes, ShineCTO, Coleccionables / Menu, Settings, ShineCTO, Collectibles

---

## Menú principal / Main menu (`features/main_menu/`)

> 🍏 **Desde 2026-07-30 esta pantalla es MULTIPLATAFORMA.** `MainMenuScreen` vive en
> `shared/commonMain` y la alimenta un **`MainMenuController`**: `AndroidMainMenuController`
> (envuelve el `MainMenuViewModel` de Hilt que se describe abajo) o `IosMainMenuController`.
>
> Consecuencias que hay que tener presentes al editar esta sección:
> - Lo que sigue (warm-up de servidores, multijugador del MUNDO ABIERTO, `BuildConfig.VERSION_NAME`) es **el lado
>   Android**. En iOS esos métodos del controller no hacen nada, a propósito. El multijugador de Titulación sí está en iOS.
> - **Los botones que se pintan los decide `PowModo.disponible()`**, no la pantalla: en iOS solo
>   salen AJUSTES, COLECCIONABLES y TITULACIÓN POR COMBATE.
> - **La insignia PREALPHA/BETA y el número de versión NO se pintan en iOS** (`mostrarInsignias =
>   false`, `versionName = null`): la App Store rechaza apps anunciadas como beta. No lo "arregles".
>
> Detalle del patrón en `11_SEPARACION_IOS_ANDROID.md` §4.

### `viewmodel/MainMenuViewModel.kt` + `MainMenuState.kt` *(solo Android)*
- `MainMenuState` incluye `mapProvider (default CARTO_VOYAGER)`, `showCacheWidget`, `showFpsWidget`,
  `showMultiplayerDialog`, `playerName`, estado del warm-up.
- API: `onStartGame()`, `setMapProvider(provider)`, `toggleCacheWidget/FpsWidget`,
  `updateShowMultiplayerDialog(show)`, `updatePlayerName(name)`, `onMultiplayerPressed()`,
  `cancelWarmup()`, `dismissWarmupError()`.

### `ui/ServerWarmupManager.kt` (paquete `data.network`)
**ES:** Render (tier gratis) duerme los servidores. Al tocar **MULTIJUGADOR**, hace `GET <server>/status`
por HTTPS **antes del diálogo de nombre**, bloqueando con un spinner cancelable hasta `200 OK` (reintenta
en timeout). Pings exitosos se cachean 60 s.
**EN:** Render free tier sleeps servers. On tapping **MULTIPLAYER**, polls `GET <server>/status` over
HTTPS **before the name dialog**, blocking with a cancellable spinner until `200 OK` (retry on timeout).
Successful pings cached for 60 s.

### `ui/MainMenuScreen.kt`
Menú principal; título ligado a `BuildConfig.VERSION_NAME` con auto-shrink que nunca parte de línea.
**Botones (renombrados):** `menu_start_game` ahora es **"MUNDO LIBRE"** (open world sin campaña, spawn por
defecto) y `menu_load_game` es **"MODO HISTORIA"** (antes deshabilitado; ahora navega a `story_mode` vía
`onNavigateToStory`).
**🆕 Botón "TITULACIÓN POR COMBATE" (`menu_street_fighter`, 2026-07-09 · PÚBLICO desde 2026-07-15):**
SIEMPRE visible (el Modo Desarrollador desbloquea todos los peleadores y mapas y añade Autojuego/Showcase; en iOS
solo existe en builds Debug); desde la 1.0.2 de iOS abre «3 golpes y a dormir», también en Android; navega a la ruta `street_fighter`
(callback `onNavigateToStreetFighter` con default `{}`).

---

## 🥊 TITULACIÓN POR COMBATE — modo de pelea 1v1 y 3 vs 3 (`features/streetfighter/`, en `:shared` para Android e iOS) — 🆕 2026-07-09 · PÚBLICO desde 2026-07-15 (RYU/KEN ya no existen)

> **NOMBRES:** en UI/UX el modo se llama **"TITULACIÓN POR COMBATE"** (strings `menu_street_fighter`
> ES+EN); en CÓDIGO se conserva el nombre técnico (paquete `features/streetfighter/`, ruta
> `street_fighter`, clases `Sf*`/`StreetFighter*`) — NO renombrar el código. Los docs usan el
> nombre de UI; "Street Fighter" a secas se refiere al CLON original del que se portó el motor.

> **Estado actual (1.0.2 de iOS, 2026-12-30).** Al entrar se abre **3 golpes y a dormir** (3 contra 3), en iOS y Android.
> «Otros modos» lleva al menú: ARCADE, 3 golpes y a dormir, Práctica, IA vs IA, Combos y tutorial, Récords, Examen
> Extraordinario, Bonus y Multijugador. **Multijugador:** Android, por internet (Render, con WebRTC directo entre dos
> Android), Wi-Fi y Bluetooth; iOS, por internet (siempre por Render) y Wi-Fi escribiendo la IP del anfitrión. Los dos
> juegan entre sí. **Salir de una pelea:** Pausa → Continuar, Movimientos, Reiniciar, «Cambiar equipos» y Salir al menú;
> la ✕ pregunta antes. Si quedó un Arcade a medias, al entrar sale encima el diálogo para continuarlo, y tocar fuera lo
> descarta. **Memoria y cierres en iPhone:** `09` §14.

**ES:** Nació (2026-07-09) como port del clon JS `StreetFighter-main/` (hermano del repo, Ryu vs Ken); hoy los
peleadores, escenarios y HUD son de POW (24 peleadores, 23 en iOS; Ryu y Ken ya no existen) y la música es la de Prankedy. Los assets viven en
**`app/src/main/assets/STREETFIGHTER/`** (`IMAGES/` 7 png, `SOUNDS/` 12 ogg, `DATA/` ryu.json+ken.json).
Los JSON se generaron **automáticamente desde Ryu.js/Ken.js** (77/78 frames con recorte+origen+pushbox+
hurtbox+hitbox POR FRAME y las 30 animaciones con sus frame-delays); regenerables con el conversor
**`tools/convert_streetfighter_frames.py`** (parsea el JS con ast; ajusta las rutas si mueves los repos). *(La 1ª iteración fue un port del
fork StreetFighter-Maths con quiz; se descartó — el tombstone `SfMathQuiz.kt` se BORRÓ el 2026-07-16.)*
**EN:** Started (2026-07-09) as a port of the sibling `StreetFighter-main/` JS clone (Ryu vs Ken); today the
fighters, stages and HUD are POW's own (24 fighters, 23 on iOS; Ryu and Ken are gone) and the music is Prankedy's. Per-frame boxes and animations live in JSON.

| Tema / Concern | Archivo / File |
|---|---|
| Modelos puros (constantes, enums de estados 1:1 con el JS, SfBox, snapshots, SfInput) | `domain/models/streetfighter/SfModels.kt` |
| Carga del frame data JSON (Gson, cache estático; 🆕 remap a rejilla runtime para compartidos) | `features/streetfighter/data/SfFrameCatalog.kt` |
| 🆕 HOJAS COMPARTIDAS con el mundo (armado runtime desde SPRITES/*, normaliza lienzos heterogéneos, LRU 3) | `features/streetfighter/data/SfSharedSheets.kt` |
| 🆕 Transporte común del multijugador (interfaz; WS online y LAN local en las dos plataformas; BT, descubrimiento LAN y WebRTC solo en Android) | `features/streetfighter/data/`: común `SfNetTransport.kt`, `SfMatchClient.kt`, `SfLocalPeer.kt`; iOS `IosSfLanClient.kt` (TCP 47645, por IP del anfitrión); Android `SfStreamPeer.kt`, `SfBtClient.kt`, `SfLanClient.kt`, `SfLanDiscovery.kt`, `SfWebRtcClient.kt` |
| 🆕 TEMA intercambiable (escenario/HUD/sombra/splashes/proyectil/sonidos como DATOS; hoy `SF_CLASSIC_THEME`) | `features/streetfighter/data/SfTheme.kt` |
| Estado UI (peleadores, fireballs, splashes, cámara, timer, fin de pelea) | `features/streetfighter/viewmodel/StreetFighterState.kt` |
| VM (común en `:shared`, sin Hilt; en Android lo extiende `AndroidStreetFighterViewModel`, que sí es `@HiltViewModel`; port de Fighter.js/BattleScene.js/Fireball.js: máquina de 30 estados, animación por frame-delays, cajas por frame, hit-freeze 15 frames, hadouken ↓↘→+P, IA CPU con 4 dificultades (Básica, Normal, Avanzada y Pesadilla), timer 99, sonidos por SharedFlow) | `features/streetfighter/viewmodel/StreetFighterViewModel.kt` |
| View (Canvas: sprite sheets con flip por ancla, escenarios de POW con parallax, sombras, HUD de sf_hud_pow.webp; efectos de sonido con `PowAudio` y música de Prankedy en loop; joystick POW + 6 botones) | `features/streetfighter/ui/StreetFighterScreen.kt` |

- **Reloj de juego VIRTUAL:** `gameNow` solo avanza si no hay pausa/diálogo → los timers absolutos
  (animaciones, timer, hit-freeze) NO se desplazan al pausar. `requestAnimationFrame` → coroutine 16 ms.
- **Controles (2026-07-09b, MISMO diamante Xbox de POW):** joystick (←→ caminar, ↑ saltar, ↓ agacharse;
  secuencia ↓ ↘ → + puño = **especial/hadouken**, ventana 800 ms) + diamante A/B/X/Y idéntico a
  `ActionButtonsController`: **X = puño ligero · Y = puño medio · B = puño fuerte · A = patada**
  (fuerza de la patada según el joystick: neutro = ligera, adelante = media, atrás = fuerte;
  `onKickPressed` en el VM). El joystick no emite release → timeout 150 ms.
- **🆕 SEPARACIÓN motor⇄assets (2026-07-09b):** la View ya no conoce recortes/rutas — todo viene del
  `SfTheme` (data). Migrar a assets propios de POW (Prankedy, escenario ESCOM, sin copyright) = nuevos
  PNG+JSON+tema, CERO lógica. **Receta completa + prompts de generación (QWEN/ChatGPT):**
  `ASSETS_STREETFIGHTER_MIGRACION.md` (esta carpeta).
- **🆕 PRANKEDY JUGABLE (2026-07-10):** P1 ya es **`SfFighterId.PRANKEDY`** (sheet
  `IMAGES/Prankedy.png` + `DATA/prankedy.json`, generados con el pipeline del doc de migración);
  la CPU sigue siendo Ken. VM y View cargan frame data/sheets **por identidad** (cache perezoso).
  Su especial lanza la **broma del tanque** con confeti: frames `proj-*` del JSON del dueño
  (fallback al fireball del tema). `winnerRows` por personaje (Prankedy aún sin fila → sin texto).
- **🆕 PRANKEDY REGENERADO POR CROMA (2026-07-16):** sus 19 hojas originales alimentan un único
  arte para pelea y mundo mediante `tools/slice_sf_chroma_sheets.py` (orden obligatorio 01→19;
  14/15 refinan y sobrescriben puños/patadas). SF queda en 123 frames/30 animaciones, incluido el
  proyectil de confeti; el mundo usa Idle relajado 6, Walk 6, Run 8, Special 5 y Talk 4. Fuente e
  intermedios viven fuera del APK en `newSFAssets/`; receta: `GUIA_regeneracion_sprites_croma.md`.
- **🆕 SEÑOR DE LA TIENDA REGENERADO POR CROMA (2026-07-16):** deja `sharedSet` y usa
  `IMAGES/SenorTienda.png` + `DATA/senortienda.json` propios (123 frames/30 animaciones/proyectil
  de barrido-polvo); mundo Idle 6, Walk 6, Run 8, Special 5, Talk 4. Prankedy y Tienda ya no son
  ALPHA. Ambos dedicados fuerzan cuerpo 100 px en SF; mundo croma = 512²/cuerpo base 360 px.
  El detector genérico de continuidad KO marca `fall-4/fall-5.flipX` y la UI los espeja al tenderse.
- **🆕 REY GRUPERO + PAPARAZZI 1 REGENERADOS POR CROMA (2026-07-16):** ambos dejan
  `sharedSet` y usan hojas/JSON propios de 123 frames y 30 animaciones. Sus sets del mundo quedan
  uniformes: Idle 6, Walk 6, Run 8, Special 5 y Talk 4, todos en lienzo 512² con cuerpo base
  360 px. En SF, idle/caminatas = 100 px y el agachado usa alturas fijas 90→80→68 px sin
  encoger cabeza/torso. Paparazzi acepta PROJECTILE de 4 efectos y duplica con seguridad el
  cuadro central para completar 2 de vuelo + 3 de impacto. Ambos pierden badge ALPHA.
- **🆕 COMBATE CROMA COMPLETO (2026-07-16/17):** los trece dedicados aprovechan 123/123 cuadros:
  puños y patadas conservan preparación/contacto/recuperación completos, salto atrás y aterrizaje
  usan sus hojas reales, STUN recorre sus tres poses y SPECIAL L/M/H usa cinco cuadros distintos.
  Cada JSON trae `events.projectile` por fuerza (`frame`, `offset`, `scale`), por lo que el efecto
  nace del tanque/escoba/megáfono/cámara/haz policial propio y ya no de un frame/offset global hardcodeado. La UI muestra
  permanentemente el comando `↓↘→ + X/Y/B` y la pausa explica las seis fuerzas.
- **🆕 SELECTOR DE PERSONAJE + 7 JUGABLES (2026-07-10b):** el modo arranca en
  `inCharacterSelect=true` (el reloj de juego NO corre) con un overlay de tarjetas
  (`CharacterSelectOverlay`; preview animado = regiones del Idle completo vía
  **BitmapRegionDecoder** + trim de transparencia — NO se decodifican los sheets completos).
  Roster: Ryu, Ken, **Prankedy, El Señor de la Tienda, Paparazzi 1, Paparazzi 5 y Rey Grupero**;
  los cinco POW ya tienen poses completas y no llevan badge ALPHA. `selectCharacter(id)` arranca la pelea (CPU = Ken,
  o Ryu si eliges a Ken); el menú de fin ganó **"Cambiar personaje"** (`backToCharacterSelect`).
  Los 5 POW se generaron originalmente con **`tools/gen_sf_frames_from_npc.py`** (77 poses desde el
  set NPC estándar Idle/Walk/Run/Special, con rotaciones/aplastados para golpes/reacciones/caídas
  y filtro de cuadros corruptos — `rg_w_4.webp` era 4×13 px) + `pack_sf_character.py` (parcheado:
  ya NO empaqueta `proj-*` inexistentes → esos personajes usan el fireball del tema). Prankedy,
  Tienda, ambos Paparazzi y Rey ya sustituyeron esas aproximaciones por sus hojas croma dedicadas.
- **🆕 RENOMBRE + MEJORAS ONLINE (2026-07-11b):** el modo se llama **"TITULACIÓN POR COMBATE"**
  (solo strings user-facing; los ids internos siguen siendo street_fighter/Sf*). Online ganó
  **SALA PÚBLICA** (lista de espera; el server empareja con `QUICK_MATCH`) y **resumen de
  partidas activas**. Botones con estilo POW (`PowButton`, esquinas cortadas + vino).
  Offline: ahora también se ELIGE AL RIVAL (flujo de 3 pasos: peleador → rival → mapa;
  `selectCharacter(id, rivalId?)`). Detalle: `AUDIT_SF_MULTIPLAYER.md` (banner "SESIÓN 2").
- **🆕 SESIÓN 3 ONLINE (2026-07-15) — los 6 pendientes del AUDIT resueltos:** la LISTA DE
  ESPERA pública muestra el resumen (`sf_mp_rooms_summary`; estado `activeRooms`/`queueCount`)
  y las **salas activas como TARJETAS tocables** (las 'waiting' con hueco te unen directo:
  `joinRoomFromQueue` = `CANCEL_QUEUE`+`JOIN_ROOM`), con refresh de `LIST_ROOMS` cada 5 s;
  `cancelOnline` avisa (`CANCEL_QUEUE`+`LEAVE_ROOM`) antes de cerrar el WS; **`PowButton` se
  movió COMPARTIDO a `map_exterior/ui/components/PowButton.kt`**; sweep visual vino/dorado
  (`OutlinedTextField`, `TextButton`, diálogo de salida). Server: `JOIN_ROOM`/`CREATE_ROOM`
  sacan de la cola pública y el matchmaker no empareja a quien ya está en sala. Detalle:
  `AUDIT_SF_MULTIPLAYER.md` (banner "SESIÓN 3").
- **🆕 SESIÓN 3b (2026-07-15) — LOBBY con APROBACIÓN + BLUETOOTH local:** (1) tocar una sala
  de la lista ahora **SOLICITA unirse** (estilo AoE2): el HOST ve ACEPTAR/RECHAZAR
  (`REQUEST_JOIN`/`RESPOND_JOIN`/`JOIN_REJECTED`; unirse por CÓDIGO sigue directo).
  (2) **Multijugador por BLUETOOTH sin internet:** interfaz común
  **`data/SfNetTransport.kt`** (el VM solo habla con `transport`) + **`data/SfBtClient.kt`**
  (RFCOMM, UUID fijo; el HOST genera localmente los mensajes del relay). Sección
  "BLUETOOTH (sin internet)" en el menú 🌐: ANFITRIÓN (visible+accept) / BUSCAR RIVAL
  (emparejados+discovery). Permisos BT en Manifest (SCAN con `neverForLocation`;
  runtime solo al tocar la sección, Android 12+; SIN foreground service). Detalle y
  protocolo: `AUDIT_SF_MULTIPLAYER.md` (banner "SESIÓN 3b").
- **🆕 MULTIJUGADOR 1v1 (2026-07-11):** 3er servidor **`MultiplayerSF/`** (relay puro en
  Render FREE; salas por código de 4 letras). Cada cliente simula a SU peleador; el rival
  llega por red (~15 Hz) y el daño lo aplica el RECEPTOR (decide bloqueo con su estado real).
  Cliente: `data/SfMatchClient.kt` (OkHttp WS + warmup del free tier) + `SfOnlineStatus` en el
  estado + botón 🌐 en el selector (crear/unir), el anfitrión elige el mapa, countdown 3-2-1
  del server, revancha bilateral y victoria por abandono. `BuildConfig.SF_SERVER_URL`.
  **Detalle completo + protocolo + cómo desplegar: `AUDIT_SF_MULTIPLAYER.md`.**
- **🆕 MÚSICA de Prankedy + SELECTOR DE MAPA (2026-07-10e/f):** el tema del clon SF se
  reemplazó por **`SOUNDS/prankedy-persecucion.mp3`** ("Persecución", la de sus videos; vol 0.3).
  `SfTheme.fullBackgrounds` = lista de `SfStageBg(file, name)` con 6 fondos de pantalla completa
  (**ESCOM, Queso IPN, ESIME Azcapotzalco, CECyT 9, CECyT 2, Biblioteca UNAM** en
  `IMAGES/fondo_*.png`). La selección pre-pelea ahora es en **2 pasos**: PELEADOR → **MAPA**
  (`StageSelectOverlay`: miniaturas submuestreadas `inSampleSize=8` + tarjeta "Al azar" 🎲 +
  "← Cambiar peleador"; el flujo vive en la View — `pendingFighter`/`chosenBgFile` — porque el
  fondo es solo presentación). Se decodifica SOLO el fondo elegido; se dibuja con **parallax de
  cámara** (`drawFullBackground`) y sin las capas del muelle clásico. Lista vacía = escenario
  clásico (fallback).
- **🆕 BLOQUEO estilo SF (2026-07-10d):** caminar HACIA ATRÁS = cubrirse. En `applyAttackHit`
  (VM), si el defensor está en `WALK_BACKWARD` el golpe entra "chip": daño /4 (mín 1), medio
  retroceso, SIN pose de HURT ni splash ni puntos, hit-freeze corto y sonido "land". Aplica
  igual a melee y proyectiles. El chip PUEDE noquear (KO clásico por chip).
- **🆕 FUENTE arcade del HUD (2026-07-10d):** `SfTheme.letterFont` expone el abecedario A-Z +
  dígitos que ya venían dentro de `hud.png` (filas score del StatusBar.js). Con
  `drawFontText` se dibujan los TAGS de nombre (por `SfFighterId.shortName`, campo nuevo),
  los marcadores P1/P2 y el **"<PERSONAJE> WINS" de CUALQUIER peleador** — `winnerText.png` y
  los campos `nameTags`/`winnerRows` del tema se RETIRARON (el png se BORRÓ de assets el 2026-07-16).
- **🆕 Anchura por sección (2026-07-10d):** `place()` ganó `stretch_x`; el idle de Rey Grupero
  (1.25) y Señor Tienda (1.15) se ensancha porque su hoja fuente los dibuja más grandes y al
  normalizar por altura quedaban flacos respecto a su caminata.
- **🆕 PAUSA AUTOMÁTICA (2026-07-10c):** al bloquear el celular/minimizar (`ON_PAUSE` del
  lifecycle, patrón de WorldMapScreen), el VM hace `forcePause()` (nunca des-pausa; no aplica en
  selector/fin de pelea) y la música se pausa (`ON_RESUME` la reanuda). Overlay "PAUSA" con
  botón Continuar (`togglePause`). El reloj de juego virtual ya se detenía solo.
- **Quirks del JS portados a propósito:** el chequeo de hitbox SALE al primer hurtbox que no traslapa;
  los ataques ligeros se re-disparan desde el frame 2; LEGS cae a estados de cabeza; empate del timer lo
  gana el jugador (>=).
- **🆕 POLICÍAS CDMX CROMA (2026-07-16):** la policía femenina usa
  `PoliciaCDMX.png`/`policiacdmx.json` y el policía masculino es una identidad independiente con
  `PoliciaCDMXHombre.png`/`policiacdmxhombre.json`. Ambos tienen 123 cuadros, especial de haz
  anclado al cuerpo y sets de mundo 512² (Idle 6, Walk 6, Run 8, Special 5, Talk 4). El masculino
  recupera sus cinco efectos reales de proyectil, incluidas las partículas finales dispersas.
- **🆕 PARAMÉDICO CRUZ ROJA CROMA (2026-07-16):** identidad dedicada independiente del
  `PARAMEDICO` genérico compartido. Usa `ParamedicoCruzRoja.png`/`paramedicocruzroja.json`
  (123 cuadros, 30 animaciones, descarga eléctrica con cinco efectos) y un set mundial 512²
  de Idle 6, Walk 6, Run 8, Special 5 y Talk 4. El KO corrige `fall-5` con `flipX` automático.
- **🆕 POLICÍA GRANADERO HOMBRE CROMA (2026-07-17):** identidad dedicada independiente del
  `GRANADERO` genérico compartido. Usa `PoliciaGranaderoHombre.png`/
  `policiagranaderohombre.json` (123 cuadros, 30 animaciones y pulso sónico de megáfono) y el
  set mundial `PoliciaGranaderoMasculinoCDMX` 512²: Idle 6, Walk 6, Run 8, Special 5, Talk 4.
  El KO no necesitó `flipX`. El pipeline ganó partición A→B para hojas con ambos grupos en una
  sola fila y `tools/validate_sf_chroma_character.py` para validar futuras entregas.
- **🆕 ESCOMBOY CROMA CON 18 HOJAS (2026-07-17):** deja de ser ALPHA/compartido y usa
  `EscomBoy.png`/`escomboy.json` propios (123 cuadros, 30 animaciones y portal tecnológico con
  proyectil USB). Falta solo la hoja opcional 15 de patadas refinadas; conserva las patadas base
  completas de 08/09 y mantiene el hueco numérico. Su mundo reemplaza ciclos antiguos
  16/25/16/16 por Idle 6, Walk 6, Run 8, Special 5 y Talk 4, todos 512²/360 px.
- **🆕 ESCOMGIRL CROMA (2026-07-17):** deja de ser ALPHA/compartida y conserva el mismo enum
  y progreso arcade, ahora con `EscomGirl.png`/`escomgirl.json` propios (123 cuadros,
  30 animaciones y portal tecnológico con cinco efectos). Sus 19 hojas incluyen ambos refuerzos
  14/15. Mundo reemplaza 6/5/4/6 por Idle 6, Walk 6, Run 8, Special 5 y Talk 4, 512²/360 px.
- **🆕 POLICÍA GRANADERO MUJER CROMA (2026-07-17):** identidad independiente con
  `PoliciaGranaderoMujer.png`/`policiagranaderomujer.json` (123 cuadros, 30 animaciones y
  cápsula de humo rosa con cinco efectos). Mundo `PoliciaGranaderoFemeninoCDMX` usa Idle 6,
  Walk 6, Run 8, Special 5 y Talk 4 en 512²/360 px. KO no necesitó `flipX`.
- **🆕 ESCOMROBOT CROMA (2026-07-17):** conserva el enum `ROBOT`, desbloqueos y progreso
  arcade, pero deja ALPHA/compartido por `Robot.png`/`robot.json` dedicados (123 cuadros,
  30 animaciones y pulso energético con cinco efectos). Mundo reemplaza cuatro ciclos de
  25 cuadros por Idle 6, Walk 6, Run 8, Special 5 y Talk 4, todos 512²/360 px.
- **🆕 YOALLI EHÉCATL CROMA (2026-07-17):** identidad femenina nueva con
  `YoalliEhecatl.png`/`yoalliehecatl.json` dedicados (173 cuadros, 40 animaciones,
  diez poderes; el décimo es la metamorfosis inversa a Presidenta). Mundo `YoalliEhecatl` usa Idle 6, Walk 6, Run 8,
  Special 5 y Talk 4 en lienzos 512², cuerpo mediano 360 px y caja UI uniforme.
- **🆕 CHARRO NEGRO CROMA (2026-07-17):** identidad nueva con
  `CharroNegro.png`/`charronegro.json` dedicados (123 cuadros, 30 animaciones y energía
  verde-negra con cinco efectos). Mundo `CharroNegro` usa Idle 6, Walk 6, Run 8, Special 5
  y Talk 4 en lienzos 512²; `flipX` corrige únicamente dos transiciones de su KO.
- **🆕 LA TZITZIMIME CROMA (2026-07-17):** identidad nueva con
  `LaTzitzimime.png`/`latzitzimime.json` dedicados (148 cuadros, 35 animaciones, eclipse base
  y cinco poderes Grok). Mundo `LaTzitzimime` usa Idle 6, Walk 6, Run 8, Special 5 y Talk 4
  en lienzos 512²/360 px; su KO no necesita `flipX`.
- **🆕 LA PRESIDENTA CROMA (2026-07-17):** identidad nueva con
  `LaPresidenta.png`/`lapresidenta.json` dedicados (178 cuadros, 41 animaciones, once poderes
  extra y metamorfosis final a Yoalli Ehécatl).
  Mundo `LaPresidenta`: Idle 6, Walk 6, Run 8, Special 5 y Talk 4, 512²/360 px.
- **🆕 PODERES GROK (2026-07-17):** botón central `P`, cinco poderes para La Tzitzimime y
  diez para Yoalli, y once para La Presidenta. Yoalli usa fuerza HEAVY, Tzitzimime MEDIUM;
  La Presidenta usa MEDIUM salvo `bonusPower11` (metamorfosis Presidenta → Yoalli), que es HEAVY. `Stellar Dominion`,
  `Void Reaver` y `Lich Ascendant` muestran sus metamorfosis. Son estados reales utilizables
  por jugador/IA y sincronizables online, no assets decorativos sin uso.
- **✅ LA LLORONA (2026-07-18):** las 19 hojas están completas, incluida la 12
  `SPECIAL HEAVY + PROJECTILE`; está empacada en 123 cuadros/30 animaciones y en el roster.
  Sus HURT de cabeza/cuerpo usan ahora 3–4 poses únicas; no confundir este caso con la omisión segura
  de una hoja refinada 14/15.
- **🆕 ASSETS COMPARTIDOS CON EL MUNDO — hojas armadas EN RUNTIME (2026-07-15d/16):** el roster
  se mantiene en **22** (20 sin Modo Dev) y **3 peleadores ya NO tienen sprite sheet propio en el
  APK**: su hoja se ARMA EN RUNTIME desde los MISMOS assets que usa el mundo abierto
  (`SPRITES/PLAYER/` y `SPRITES/NPC/`) — un solo juego de sprites alimenta AMBAS modalidades.
  Compartidos: **Lázaro, Granadero y Paramédico**.
  Paparazzi 5, Policía CDMX y los tres estudiantes ESCOM dejaron este grupo al recibir hojas croma;
  Policía CDMX (Hombre), Paramédico Cruz Roja y Policía Granadero Hombre nacieron directamente
  como dedicados. Piezas:
  - `SfFighterId.sharedSet: SfSharedSet(basePath, folder, prefix, flip)` — misma convención
    que `PlayerSkin`; `flip=true` en lázaro/escomboy (dibujados a la IZQUIERDA; SF exige DERECHA).
    Su `jsonAsset` apunta al TEMPLATE `sf_template.json` y su `spriteAsset` es VIRTUAL `RUNTIME/<X>.png`
    (solo key del mapa de imágenes — NUNCA abrirlo como asset).
  - **`data/SfSharedSheets.kt` (NUEVO):** port Kotlin de `gen_sf_frames_from_npc.py` +
    `pack_sf_character.py` — recorta cada cuadro a su bbox, **normaliza los LIENZOS
    HETEROGÉNEOS por código** 🆕 **POR ANIMACIÓN (2026-07-16)**: cada animación se mide
    (mediana de alturas de sus cuadros) y se escala a 100 px — antes la escala era única por
    personaje (medida del idle) y si el set traía otra acción dibujada a otra escala (lázaro
    idle 338×422 vs run 256², escomgirl run 542×681…) la figura CRECÍA/ENCOGÍA al caminar/
    correr/atacar; ahora mide lo MISMO en todas las acciones (`normalizeAnim`; el rebote
    natural DENTRO de una animación se conserva). Aproxima las 77 poses (rotaciones/
    aplastados, ALPHA) y pega la hoja 2560×2048 (misma RAM que decodificar el PNG que había).
    Cache LRU 3. Preview del selector = 1er cuadro del Idle del set del mundo (barato).
  - `SfFrameCatalog`: para compartidos parsea `ryu.json` y REMAPEA `src` a la rejilla runtime
    (`templateFrameOrder` fija el layout; cajas/timings de Ryu se conservan, igual que el packer).
  - **Quedan EMPAQUETADOS Ryu, Ken** (clon original/debug) y los diecisiete croma dedicados:
    **Prankedy, Señor de la Tienda, Rey Grupero, Paparazzi 1, Paparazzi 5, ambas policías CDMX,
    Paramédico Cruz Roja, ambos Policías Granadero, los tres estudiantes ESCOM, Yoalli Ehécatl,
    el Charro Negro, La Tzitzimime y La Presidenta**, y la skin jugable **La Planchada** (`LA_PLANCHADA` con set 512² y 25 frames WebP)
    (19 hojas por identidad + `proj-*`; escala común 100 px y KO con `flipX` automático).
  - **Rey de las Bromas y Pepe NO entran** (no jugables por diseño; comentados en `PlayerSkin`).
  - **Se BORRARON** los 11 sheets+JSON duplicados originales; Señor de la Tienda volvió después
    con arte dedicado completo. `STREETFIGHTER/GEN/` siempre sale del APK. Los tools offline siguen sirviendo para personajes
    con ARTE PROPIO (hoja de referencia → `pack_sf_character.py`, como Prankedy);
    `gen_sf_frames_from_npc.py` ganó `PLAYER:<skin>` y flag `flip` por si se quiere volver a
    empaquetar offline.
- **🆕 RONDAS ESTILO SF — MEJOR DE 3 (2026-07-16):** cada combate son hasta 3 rondas; gana
  quien tome 2 (`ROUNDS_TO_WIN`). Una ronda termina por KO o por TIMEOUT (más vida gana;
  **EMPATE exacto → AZAR**: offline `Random` real; online azar DETERMINISTA con semilla
  compartida `roundNumber+wins` para que ambos lados sorteen al MISMO ganador sin mensajes).
  Entre rondas: "X WINS" congelado ~3.5 s → reset de ronda (HP/posiciones/timer frescos,
  mismos peleadores y mapa) → banner **"RONDA N / PELEA"** (~1.8 s, input y timer congelados,
  fuente arcade → strings `sf_round_banner`/`sf_fight_banner` SIN acentos). HUD: cuadritos
  dorados bajo cada nombre = rondas ganadas. El menú de fin SOLO al decidirse el combate.
  ONLINE/BT/LAN: nuevo mensaje **`ROUND_ENDED{winner}`** (relay puro, NO toca la fase de la
  sala) reconcilia las rondas intermedias; `MATCH_ENDED` queda solo para el combate decidido;
  gracia post-reset (`ROUND_GRACE_MS`) ignora snapshots/daño en vuelo de la ronda anterior.
  ⚠️ Requiere REDEPLOY de `MultiplayerSF/` (case nuevo). El quirk viejo "empate del timer lo
  gana el jugador (>=)" quedó SUSTITUIDO por el azar.
- **🆕 SERVIDOR LOCAL LAN — el jugador HOSTEA su sala (2026-07-16):** tercera vía de
  multijugador, estilo LAN party y SIN servidor: sección **"SERVIDOR LOCAL (misma red
  Wi-Fi)"** en el menú 🌐 — **CREAR SERVIDOR** (abre un `ServerSocket` TCP en el puerto fijo
  `SF_LAN_PORT=47645` y muestra TU IP para compartir) / **UNIRSE** (tecleas la IP del host;
  botón habilitado con IPv4 completa). Piezas: base común **`data/SfStreamPeer.kt`** (extraída
  de SfBtClient para no duplicar: sesión de stream, handshake HELLO→WELCOME verificado,
  heartbeat 10 s, "server" local del host, reintentos) + **`data/SfLanClient.kt`** (TCP,
  `tcpNoDelay`, `localIpAddress()` sin permisos vía `NetworkInterface`). Reusa TODO el flujo
  del VM (`roomCode="LAN"`, `lanMode/lanLocalIp/lanHostAddress` en el estado) y el overlay de
  REINTENTAR de BT (hint propio `sf_lan_error_hint`). **⚠️ PLAY STORE: cero permisos nuevos
  (solo INTERNET ya declarado), sin foreground service, tráfico device-to-device efímero → NO
  cambia Data Safety ni formularios.** Requisito de red: misma Wi-Fi o hotspot de uno de los
  dos (el aislamiento AP de algunas redes públicas puede bloquearlo → hint del overlay).
- **🆕 BT CONFIABLE E INTUITIVO (2026-07-16, fix del crash de permisos):** en dispositivo,
  ANFITRIÓN crasheaba con `Need android.permission.BLUETOOTH_SCAN … cancelDiscovery()`: ese
  flujo solo pide CONNECT+ADVERTISE y `cancelDiscovery()` EXIGE SCAN en Android 12+ → ahora
  TODA llamada a `cancelDiscovery()` es best-effort (`runCatching`, 3 sitios). Además el flujo
  BT se rediseñó para ser a prueba de dudas: (1) **HANDSHAKE de verificación** `BT_HELLO` →
  `BT_WELCOME` — `ROOM_JOINED`/`OPPONENT_JOINED` solo se entregan con la conexión VERIFICADA
  en ambos sentidos (watchdog de 6 s si el host no contesta; sockets "a medias" ya no crean
  sala); (2) el connect del invitado **reintenta ×3** (el 1º suele morir con el diálogo de
  emparejamiento); (3) UI por etapas: "Conectando…" → "verificando la conexión…"
  (`BT_HANDSHAKE`/`btHandshaking`); (4) **si BT falla, JAMÁS se cae en silencio al selector
  offline** (regla: elegiste BT → nada de acabar peleando vs la IA): overlay BLOQUEANTE
  `BtRetryOverlay` (consume los toques) con el error claro + **REINTENTAR** (repite ANFITRIÓN
  o la conexión al mismo rival, RE-PIDIENDO permisos si hace falta) + Cancelar como única
  salida explícita. VM: `btError/btRetryAddress/btHandshaking` + `onBtFailed`/`dismissBtError`;
  el host ignora intentos de conexión muertos sin handshake (sigue aceptando). (5) **BT
  apagado → SIEMPRE se pide encenderlo** (`ACTION_REQUEST_ENABLE`, diálogo del sistema) en la
  cadena `withBtPerms → whenBtEnabled → acción` de la Screen — cubre ANFITRIÓN, BUSCAR RIVAL
  y REINTENTAR; si el jugador lo niega, el siguiente toque lo vuelve a pedir (igual que los
  permisos). Gotcha del launcher: capturar y LIMPIAR `pendingBtAction` ANTES de invocarla
  (la acción re-encola el paso "encender BT"; un null posterior rompía la cadena).
- **🆕 COPYRIGHT: RYU/KEN SOLO EN BUILDS DEBUG (2026-07-15e):** sus assets (`Ryu.png`,
  `Ken.png`, `ryu.json`, `ken.json` + `kens-theme.ogg` sin uso) se MOVIERON al source set
  **`app/src/debug/assets/STREETFIGHTER/`** → el build por CABLE (Android Studio, debug) los
  tiene y funcionan como siempre; el **bundle de Play Store (release) NO los incluye**.
  Cierres para que release no crashee: (1) `SF_CLASSIC_THEME.imageFiles` ya NO precarga
  Ryu.png/Ken.png (las hojas las resuelve `SfSharedSheets` por peleador); (2) el default de la
  CPU en `StreetFighterState` pasó de KEN a REY_GRUPERO (el default se decodifica al abrir el
  modo); (3) `classicFightersUnlocked` exige **`BuildConfig.DEBUG` + Modo Desarrollador** (en
  release ni el dev mode los muestra); (4) los COMPARTIDOS usan el template
  **`DATA/sf_template.json`** (copia de cajas/timings que SÍ viaja en release; `ryu.json` ya
  no se toca en release); (5) `sanitizeNetFighter` (VM): si un rival con build de cable elige
  Ryu/Ken online/BT, el lado release lo pinta como PRANKEDY (mismatch visual entre lados,
  aceptado). Sigue PENDIENTE del clon en release: hud.png (fuente/barras), sonidos, sombra,
  splashes, fireball y kenstage (fallback) — ver `ASSETS_STREETFIGHTER_MIGRACION.md`.
- **🆕 GATE INVERTIDO (2026-07-15c):** el modo ya es **PÚBLICO** (botón del menú principal
  SIEMPRE visible, `MainMenuScreen` sin `developerMode`); ahora el **Modo Desarrollador solo
  desbloquea a RYU y KEN** (los del clon original) en el selector:
  `StreetFighterViewModel.selectableFighters` (snapshot al crear el VM, scope NavBackStackEntry
  → se relee al re-entrar al modo) y `classicFightersUnlocked` para el rival default offline
  (sin dev: Prankedy, o Rey Grupero si eliges a Prankedy — nunca Ryu/Ken). Los 3
  `CharacterSelectOverlay` reciben `fighters` del VM. Online, si un jugador CON dev elige a
  Ryu/Ken, el rival sin dev lo VE igual (los assets van en el APK; solo se bloquea elegirlos).
- **🆕 BT ROBUSTECIDO (2026-07-15c, "persistencia"):** `SfBtClient` ganó **HEARTBEAT cada 10 s**
  (el receptor lo ignora; NO sube al VM) + **cierre del socket al fallar una ESCRITURA** (destraba
  el readLoop de inmediato → el abandono se detecta en segundos aunque el stack BT no reporte);
  `onPeerConnected` resetea TODA la "sala" local (incl. `char1` — un rival nuevo ya no dispara
  CHARACTERS_SELECTED con la selección vieja del host); visibilidad del host 120→**300 s**; y el
  VM al recibir `OPPONENT_JOINED` con `battleEnded`/pelea corrida hace **reset limpio** a
  SELECTING (como REMATCH_ACCEPTED) — antes quedaba el selector sobre el fin de pelea.
- **🆕 SESIÓN 4 — pulido de red + HUD (2026-07-16b; detalle: `AUDIT_SF_MULTIPLAYER.md`
  banner "SESIÓN 4"):** (1) **BUGFIX server:** el relay de PLAYER_STATE devolvía el type
  equivocado (`{ type: 'OPPONENT_STATE', ...msg }` — el spread DESPUÉS pisaba el type) → el
  rival se veía CONGELADO en online; BT/LAN no lo sufrían. Corregido (spread PRIMERO); sale
  en el 1er deploy. (2) **Interpolación del rival:** lerp exponencial de x/y por tick
  (`NET_LERP_RATE=14`, snap a >80 px = reset de ronda/teleport); proyectiles remotos
  EXTRAPOLADOS por la edad del snapshot (tope 0.25 s). (3) **Sincronía del timer:** campo
  `timer` en PLAYER_STATE (interfaz + WS + SfStreamPeer→BT/LAN); solo lo manda el HOST y el
  invitado re-ancla si drift ≥2 s, gateado por la gracia de ronda. (4) **Fireball-vs-fireball**
  (`collideFireballPairs`: dos ACTIVE de dueños opuestos se revientan; offline y online
  simétrico). (5) **Roll-up del HUD** (`displayHp0/1`: la barra drena a 200 HP/s hacia el HP
  real; subir instantáneo → el reset de ronda rellena solo; `drawHud` pinta con estos).
- **🆕 DIFICULTAD DE LA CPU — 3 niveles (2026-07-16c):** el flujo offline pre-pelea ahora es de
  **4 pasos**: peleador → rival → **DIFICULTAD** (`DifficultySelectOverlay`, 3 `PowButton` con
  descripción) → mapa. Enum **`SfCpuDifficulty`** (`SfModels.kt`): **BASICA** (decisiones cada
  ~0.8-1.5 s, camina/espera, solo golpes LIGEROS esporádicos; jamás bloquea/salta/lanza poderes —
  para aprender), **NORMAL** (la IA clásica del port, ~280-620 ms) y **AVANZADA** (reactiva cada
  ~90-180 ms, casi imposible: BLOQUEA tus ataques a rango (~85%), ANTI-AÉREO fuerte, CASTIGA tu
  recuperación (HURT/JUMP_LAND/CROUCH), brinca o contra-poderea hadoukens entrantes y lanza
  MUCHOS poderes — 55% lejos, 25% a media distancia, incluso a quemarropa). Vive en
  `state.cpuDifficulty` (default NORMAL; la fija `selectCharacter(id, rivalId, difficulty)` →
  `startBattle`); `resetRound` (s.copy) y la revancha la CONSERVAN. Solo offline: online el rival
  es humano y `buildCpuInput` no corre. La IA se partió en `basicCpuDecision`/`normalCpuDecision`/
  `advancedCpuDecision` + helper `cpuAttack` (VM); sets `cpuThreatStates`/`cpuPunishStates`.
  Strings `sf_choose_difficulty`/`sf_diff_*` (ES+EN, paridad). **🆕 (2026-07-17) 4ª dificultad
  `PESADILLA`** (`pesadillaCpuDecision`): combos casi constantes, ESQUIVA (salto/dash atrás) además
  de bloquear, castigo durísimo, reacción ~50-110 ms. El FINAL del arcade (Prankedy) la usa.
  **Modo Desarrollador** (Ajustes, `getDeveloperMode`) → `devUnlockAll()` desbloquea TODO
  (personajes y mapas). **Preview del selector** más lento (`PREVIEW_SLOWDOWN`/`PREVIEW_MIN_MS`) y
  ahora anima IDLE + `walkForwards` como complemento. **Ajustes → "Mostrar hitboxes"**
  (`SettingsRepository.getShowHitboxes`, estilo Minecraft F3+B): `drawFighter` dibuja las cajas
  push (blanca), hurt (cian) y hit (rojo) sobre los peleadores — diagnóstico del "cambio de
  tamaño" de los assets (la caja marca dónde debería estar). ⚠️ Al calibrar el fix del
  STUN-LOCK (ver `PENDIENTES_SF_2026-07-16.md` ②) probar también vs AVANZADA (castiga rápido).
- **🆕 IA VS IA — CPU vs CPU a PESADILLA (2026-07-18):** modo espectáculo/grabación en el
  menú de modos (`SfModeMenuOverlay` → "IA VS IA"). Eliges **dos peleadores** (roster =
  `selectableFighters()`; completo con Modo Desarrollador) y arranca
  `startAiVsAi(a, b)`: `state.aiVsAi = true`, `cpuDifficulty = PESADILLA`,
  `cpuIntensity = 1f` (máxima, como la final del arcade). La IA se generalizó a
  `buildCpuInput(now, sim, selfIndex)` con `cpuNextDecisionMs[]`/`cpuHold[]` **por
  índice** (0 y 1); en VS normal solo corre el índice 1 → comportamiento idéntico al de
  siempre. En pelea se **ocultan** joystick/botones y solo queda "Salir" al menú
  (`backToCharacterSelect`). Solo OFFLINE; arcade/práctica/online no cambian.
  Strings `sf_mode_ai_vs_ai`/`sf_exit`/`sf_ai_vs_ai_pick_*` (ES+EN).
- **🆕 FONDOS ANIMADOS CAPADOS A 2048 + THUMBS (2026-07-18):**
  `tools/build_map_backgrounds.py` regenera atlases con **CAP DURO ≤ 2048 px** por lado
  (GPU de gama baja topan ahí; >2048 no se veían), frames ~480×270 crop-to-fill 16:9,
  ~28 frames con ping-pong embebido, logo RGBA, y **miniatura**
  `<archivo>_thumb.png` (~256 px) por mapa. `loadStageBackground` /
  `drawAnimatedBackground` (combate) no cambian (leen el JSON; un frame por tick).
- **🆕 SELECTOR DE MAPA CON PREVIEW ANIMADO (2026-07-18b) — lógica SEPARADA:**
  archivo **`ui/SfStageSelectOverlay.kt`** (fuera del monstruo `StreetFighterScreen.kt`).
  Flujo: **tocar = focus/preview** → borde dorado → **"Elegir este mapa"** confirma
  (`onSelect`). Cada tarjeta muestra la **thumb estática**; **solo el focused** con
  `_anim.webp` carga UN atlas submuestreado (`inSampleSize=4`) y pinta **un sub-rect de
  frame** a la vez (`StageAnimFrameView` + `fps` del JSON) — **nunca** el filmstrip/
  spreadsheet completo ni 48 atlases a la vez. Estáticos focused = solo thumb + borde.
  "Al azar" = focus especial → `onSelect(null)`. Strings `sf_stage_tap_preview` /
  `sf_stage_confirm` (ES+EN).
- **🆕 GAMA BAJA + GUARDADO DE PELEA (2026-07-18c):**
  - **`SfDeviceTier`**: LOW si `isLowRamDevice` o ≤2.2 GB. En LOW: tick pelea **~30 fps**
    (33 ms), atlas de fondo `inSampleSize=2`, fps de fondo ×0.66, **sin** medición de
    contenido opaco por frame (era un scan al cargar = lag).
  - **Selector de personaje**: solo anima el **focused** (2.º toque confirma); en LOW
    **ningún** card anima (1 frame idle). Hojas de pelea **no** se decodifican en el
    selector (solo al pelear).
  - **CARGANDO**: overlay con fuente POW (`sf_hud_pow` letterFont) mientras se decodifica
    el atlas al entrar a pelea.
  - **Guardar/pausar arcade**: `SfArcadeRepository.saveSession` (JSON mínimo ids+rondas)
    en `forcePause`/salir — **no** cada tick. Al reabrir: diálogo CONTINUAR / Nueva partida
    (`resumeArcadeSession` / `discardArcadeSession`).
  - **PRIORIDAD copyright:** sustituir **`hadouken.ogg`** (+ golpes legacy) por SFX propios;
    Ken/Ryu ya NO están en el enum (solo restos de comentario/debug assets).
  - **🆕 Arcade Fácil/Medio/Difícil + mapas por rival (2026-07-18g/h):**
    - Flujo: peleadór → **Fácil / Medio / Difícil** (`startArcade(id, diff)`).
    - Mapas = `SfStageCatalog.homeStage(rival)` + día/noche/apocalipsis. Tabla dueño:
      **`SF_STAGES_MAPS_UNLOCK.md`** (REY_GRUPERO→FES Aragón, ESCOMGIRL→ESCOM, …).
    - Unlock peleadór → 3 luces del mapa (práctica + host MP BT/LAN/Render).
    - Fix parcial movimiento: `IDLE_TURN` cancelable; WALK en pushableStates.
    - Fix parcial IA: `cpuStaleApproach`, rates subidos, cooldowns ~700/650 ms.
    - **🆕 IA 2026-07-18i (mejora masiva pre-traspaso):**
      - Aproximación/retirada en **coords mundo** (no solo “forward” de la cara).
      - **Clinch break** si dist &lt; 58 px: retroceder, jump-back, golpes ligeros (IA vs IA prioriza separar).
      - Rangos clinch/melee/mid; footsies, block walk-back, anti-air, punish recovery.
      - Watchdog ofensivo (~420 ms IA vs IA); desync de decisiones P0/P1; `attackValidFrom` + IDLE_TURN.
      - Núcleo unificado `smartCpuDecision` (AVANZADA/PESADILLA).
      - Si aún falla en dispositivo: `_ARCHIVO/PROMPT_traspaso_IA_CPU_2026-07-18.md`.
- **🆕 Especiales por personaje (voces scrapeadas + curadas, 2026-07-18f/g) — 21/21 OK:**
    - **2026-07-18 voces v2:** diarización de hablantes (`diarize_special_voices.py`), best-of
      tienda `FdUblky8bV4` (Señor rank1 / Prankedy rank0), 3 de diana granaderos, policías
      H/M en `ASgdaRKHon8`, Cruz Roja `l89qiD3aqVQ` (t≥60s), Charro nahual, Rey `VPu6zFKcb7Y`.
      Salida nueva: `tools/sf_voice_scrape/out_diarized/`. Subtítulos: `SfSpecialPhrases` +
      `emitSpecialVoice`. **Deepfake lab NO implementado.** Pap5 `AEmVeK88HIs` age-gate.
    - Pipeline legacy: X (`scrape_sf_voices.py`) + **YouTube** (`scrape_sf_voices_youtube.py` / yt-dlp)
      + **curación pelea** `curate_sf_special_sfx.py --install` → `special_<fighter>.ogg` (21).
    - Curación: gritos/frases de broma (Prankedy, Paparazzi, Señor Tienda), speech Presidenta,
      **horror** (Llorona “Ay mis hijos”, Tzitzimime, Charro, Yoalli), radio policía, medic Cruz Roja.
    - Fuentes: YT @Prankedy, X @Claudiashein/@SSC_CDMX, audio Llorona, `nuevoMaterial17JUL/`.
    - VM emite `special_<id>`; View fallback `hadouken`.
    - **📘 Doc de trabajo futuro (completo):** `README for IAS/SF_SPECIAL_VOICES_SFX.md`
      (pipeline, recetas, gotchas, backlog P0–P3, cómo añadir peleadór). Tools: `tools/sf_voice_scrape/`.
- **🆕 IA vs IA: no salir de pantalla + menos spam de poderes (2026-07-18d):**
  - Clamp duro de X/Y al escenario (`STAGE_X_MIN/MAX`, piso) tras constraints; NaN → centro.
  - Especiales: cooldown 0.9 s (1.4 s en IA vs IA), **máx 1 proyectil activo por peleador**,
    tope global 4 fireballs (antes se acumulaban y lag + muro imbloqueable).
  - PESADILLA: al ver proyectil **prioriza salto/bloqueo** (no contra-spamear); rates de
    special bajados; bonus powers 3% (antes 10%).
  - Auditoría assets: `tools/audit_sf_fighters.py` (18 dedicados OK, 0 OOB / 0 miss anim).
  - **No se puede “probar todos vs todos” en emulador desde esta sesión de tooling**; el
    script de auditoría cubre integridad de frames. Prueba en dispositivo: IA vs IA con
    varios pares y mira clamp + cooldowns.
- **🆕 LA PRESIDENTA → YOALLI (metamorfosis real, 2026-07-18e):**
  - Al bajar a **≤1/4 de vida** (o daño letal), **no KO**: anima `bonusPower11` (invulnerable)
    y al terminar el **id pasa a `YOALLI_EHECATL` con 50% HP** (`metamorphosed=true`).
  - P11 **no** se elige con el botón P ni por la IA (solo 1..10); la transformación inicial
    es automática por umbral de vida. Ya como Yoalli, `bonusPower10` reproduce en reversa los
    cinco cuadros de P11 y vuelve a La Presidenta conservando HP.
  - Draw: fallback idle si falta frame; poderes/metamorfosis **sin** reescalado de contenido
    (evita “cambio de skin” / recortes raros); la Screen precarga ambas hojas en cualquiera
    de las dos direcciones.
- **🆕 IA melee-first (2026-07-18f):** deja de acampar en esquinas spameando poderes.
  - Si está en borde del stage → **siempre** camina hacia el rival.
  - AVANZADA/PESADILLA: special ~4–12% (antes mucho más); bonus solo cerca y raro.
  - Presión cuerpo a cuerpo (forward + combos). IA vs IA se ve pelear; vs Presidenta se puede ganar.
- **🆕 FIX regresiones IA/input (2026-07-18g, Claude):** arregla el downgrade reportado tras 18i.
  - **Jugador atascado en arcade / CPU congelada:** `isAnimationCompleted` ahora también da por
    terminada la animación al llegar al ÚLTIMO frame, no solo con el frame `-1`. Varias hojas
    ALPHA/compartidas (estudiantes del arcade) no traían el `-1` y `withAnimationFrame` hacía wrap
    a 0 → bucle infinito → estado atascado. No acorta animaciones bien formadas (su `-1` es el último).
  - **IA vs IA dejaba de pelear:** el watchdog ofensivo ya no se limita a `dist < 150`; a cualquier
    distancia, si pasa demasiado tiempo sin ofensiva fuerza **acercarse** (lejos) o **atacar/clinch**
    (en rango). Se acabó el "caminan y se miran".
  - Sin tocar red/online; MVVM y CRLF conservados. Tuning fino de agresividad: mejor con grabación IA vs IA.
- **🆕 RED DE SEGURIDAD + DIAGNÓSTICO (2026-07-18h, Claude):** `watchStuck` desatasca cualquier
  estado transitorio cuya animación no termine (asset sin frame `-1`) sacándolo a IDLE y lo
  registra; `watchStalemate` detecta peleas sin daño >12 s y pica a la IA. Los problemas se
  loguean en logcat (tag `SF-DIAG`) y en `diagnosticsReport()`.
- **🆕 AUTOJUEGO / GAUNTLET (2026-07-18h, Claude):** en el menú de modos, dos bots CPU vs CPU que
  recorren peleas encadenadas para PROBAR todos los peleadores y detectar assets rotos:
  **"Todos vs todos"** (round-robin, `startGauntletRoundRobin`) y **"Arcade (rotando)"**
  (`startGauntletArcade`: la escalera en orden rotando el peleador). Tope de 60 s por pelea
  (auto-avanza y loguea TIMEOUT), barra de progreso + botón DETENER, y al terminar escribe un
  `.txt` en `getExternalFilesDir` y muestra el reporte en pantalla (`GauntletReportOverlay`).
  strings `sf_gauntlet_*`/`sf_close` ES+EN.
- **🆕 SHOWCASE de assets (2026-07-18h, Claude):** tercer botón `startShowcase`: cada peleador
  recorre por SCRIPT todas sus animaciones (caminar/saltar/agachar/6 golpes/especial L-M-F/poderes)
  reproduciendo sonidos, y chequea que exista `special_<id>.ogg`. Para QA visual/auditiva; los
  assets rotos los caza `watchStuck`. ~~PENDIENTE: cubrir TODAS las animaciones y TODOS los SFX~~
  **✅ COMPLETO 2026-07-18j (abajo)**.
- **🆕 SHOWCASE COMPLETO + AUDITORÍA ESTÁTICA (2026-07-18j, Fable):**
  - El guion ahora cubre TAMBIÉN los estados inalcanzables por input: `showcaseExtraStates`
    (IDLE_TURN, CROUCH_TURN, los 6 HURT_*, KO, VICTORY) y — solo La Presidenta — la
    **metamorfosis** (BONUS_POWER_11 → termina como Yoalli). Se aplican con
    `forceShowcaseState` (bypass de `validFrom`; si la anim no existe, lo reporta en vez de
    crashear). `showcaseStepMs` 1600→**2000** (> `stuckLimitMs`=1800: watchStuck alcanza a
    registrar/rescatar un atasco antes del siguiente paso). Cap por pelea = POR PASOS
    (`gauntletFightCapCurMs`; el fijo de 60 s cortaba el guion de La Presidenta ~68 s).
  - En showcase el **timer no corre** (TIME OVER cortaba el guion) y los golpes espejados
    **no restan vida** (suenan + splash = QA de los .ogg de impacto; antes los 10 poderes de
    La Presidenta sumaban 200 de daño → KO a media pasarela). `watchStalemate` no aplica.
  - **Auditoría ESTÁTICA**: `auditFighterAssets(id)` por peleador (todas las claves
    `SfFighterState.jsKey` — poderes solo hasta su `bonusPowerCount` — faltantes/vacías,
    frames referenciados inexistentes, `special_<id>.ogg`; Lázaro usa hadouken a propósito) +
    `auditThemeSounds()` una vez por corrida (todos los `soundKeys` del tema + música). Todo
    cae al mismo reporte (`.txt` + `GauntletReportOverlay`).
- **🆕 IA vs IA VARIADA (2026-07-18j, Fable):** causa del "quietos / mismo ataque":
  - **Ofensiva fantasma:** `cpuLastOffenseMs` se actualizaba con la INTENCIÓN de atacar aunque
    el input se descartara (cooldown de special, `validFrom`, HURT en curso) → el watchdog creía
    que había pelea. Ahora se alimenta del **ESTADO real** del peleador (está atacando) y con
    pasividad extrema (>2× límite) el golpe es OBLIGATORIO en rango → nunca >~2 s sin acción cerca.
  - **Clinch espejo:** ambos índices rodaban la MISMA tabla → decidían lo mismo y quedaban
    pegados. `cpuClinchBreak` en IA vs IA usa **roles asimétricos** (alterna por índice+tiempo:
    uno golpea, el otro se separa/salta) → el clinch siempre se resuelve.
  - **Variedad:** `variedCpuAttack` (memoria de 1: nunca repite la firma fuerza×tipo anterior)
    sustituye a `randomCpuAttack` en watchdog/anti-walk-loop/NORMAL/AVANZADA-PESADILLA; el
    special a rango largo elige fuerza al azar (L/M/H).
- **🆕 SHOWCASE v2: ritmo, SALTAR, mapas y audio (2026-07-18k, Fable; feedback del dueño):**
  - **Ritmo:** avance automático — si la animación del paso ya terminó (ambos en IDLE, paso ya
    disparado, ≥400 ms) no espera los 2 s fijos. Botón **"Saltar animación"** en pantalla
    (`skipShowcaseStep`, string `sf_showcase_skip` ES+EN; solo visible en showcase vía
    `state.showcaseRunning`). En el hotfix de entrega ya no corta solo la pose: marca terminado
    el bloque del peleador y su timer para avanzar en el tick siguiente.
  - **Fix salto perdido:** los pasos de UN toque esperan al IDLE para disparar (el input del
    SALTO caía durante CROUCH→CROUCH_UP y `JUMP_START` no es válido desde ahí → se perdía).
    `showcaseInput` ahora recibe el `SfFighter` (no solo el id).
  - **Mapas:** cada pelea del autojuego usa el **mapa HOGAR** del peleadór en turno
    (`state.gauntletMapFile`; showcase = día, gauntlets IA vs IA = apocalipsis acorde a
    PESADILLA). La Screen lo prioriza en `effectiveBgFile`.
  - **Audio:** los pasos forzados EMITEN sonido reutilizando .ogg correctos (HURT →
    `<fuerza>-punch-hit`, KO → `heavy-kick-hit`, VICTORY y metamorfosis → voz
    `special_<id>.ogg`; solo idx 0 para no duplicar volumen). Además, **en pelea real**
    VICTORY ahora suena con la voz del peleadór (`changeState`). La nota de 18k sobre audio
    pendiente es histórica y queda superada por RELEASE 1/9 inmediatamente abajo.
- **✅ RELEASE 1/9: audio final, arte y auditoría completa de IA (2026-07-18, Sol):**
  - **Audio 21/21:** `sf_audio_cuts_v3.json` es la verdad canónica. Los cortes provienen solo de
    material ya local (`raw_yt/`, `out_diarized/`, material nuevo); no se re-scrapeó YouTube.
    Cada duración se decidió por contenido: voces ~2.4–13.8 s y la banda completa de Granadero
    27.5 s. Presidenta = voz auténtica de Claudia, 8.3 s; Lázaro ya no cae a hadouken.
  - **Contenido:** `transcribe_sf_voice_sources.py` genera transcripciones con timestamps;
    `verify_sf_audio_content.py` vuelve a transcribir los OGG finales y exige idioma español y
    coincidencia con `phrase_es`. `audio_final_audit.json` queda PASS técnico + contenido 21/21.
    Los SFX no verbales (Yoalli, Charro, Llorona, Tzitzimime y banda) no tienen frases inventadas.
  - **Reproducción:** `special_*.ogg` pasa por `MediaPlayer`, uno por asset y liberado en
    completion/error/pause/dispose. `SoundPool` queda para impactos cortos; así una banda de
    27.5 s termina completa. El audio es único en español; `phrase_en` traduce solo subtítulos.
  - **Política de voz:** no se clonaron voces identificables. Al existir audio auténtico, el
    recorte verificado es más fiel que un deepfake; únicamente el Robot ficticio usa SAPI + FX.
    Esto SUPERA la nota pendiente de 18k.
  - **Arte:** Llorona `hurtHeadLight`/`hurtBodyLight`/`hurtBodyMedium` usan poses visibles únicas;
    Yoalli suma `bonusPower10`, inversión real de Presidenta P11, y termina como La Presidenta
    conservando HP. Ambas hojas y JSON se regeneraron/validaron.
  - **IA/campaña:** `startGauntletArcade` ya no rota una muestra: ejecuta 3 protagonistas × 3
    dificultades × 15 escalones = **135 peleas**, respetando dificultad, intensidad y mapa de
    cada paso. El bot QA simula 6 ticks estables por frame, cediendo la UI entre ellos, y su
    límite permite las tres rondas completas (325 s virtuales) para evitar falsos TIMEOUT.
    `watchStalemate` sigue picando a la IA tras 12 s y deja telemetría recuperable tras 45/35/25 s
    según dificultad, pero no la mezcla con fallos de assets/TIMEOUT; sus relojes se reinician
    en cada pelea para no arrastrar falsos avisos.
    En BÁSICA el watchdog ofensivo se habilita únicamente cuando ambos lados son bots (3.5 s,
    solo golpes LIGHT); contra el jugador conserva su comportamiento lento y aprendible.
    `SfArcadeCampaignAuditTest` revisa además 600 órdenes/configuraciones y todos
    los assets de rival/mapa/voz. La auditoría estática detecta animaciones relleno estrictas.
- **✅ HOTFIX ENTREGA 1.0.0.12 — peso, skip y CI (2026-07-18, Sol):** el primer AAB se firmó
  pero Play rechazó `base` por exceder 500 MB. Los 48 atlas `fondo_*_anim` migraron a WebP
  lossless `-exact` y cada RGBA fue comparado contra su PNG; 29 fondos fijos heredados sin
  referencias runtime se conservan en `_ORPHAN_ASSETS/STREETFIGHTER/legacy_static_backgrounds`.
  AAB comprobado: **434.47 MiB**; `base` comprimido: **433.84 MiB (454.91 MB)**; margen: **45.09 MB** bajo el límite decimal de Play.
  El botón SALTAR ahora termina peleador+timer. Workflows: Actions Node 24 actuales,
  `tracks: alpha`, notas `distribution/whatsnew`, chequeo preventivo 500 MB y AAB firmado
  descargable; label `manual-play-upload` omite únicamente el envío automático.
- **✅ HOTFIX FONDOS/SHOWCASE/LALLORONA (2026-07-18, Sol):**
  - **Fondos:** causa raíz = el pipeline tomaba 15 cuadros contiguos a 12 fps, solo 1.25 s del
    centro de videos de ~10 s; técnicamente eran distintos, pero visualmente parecían fijos.
    Ahora distribuye 15 cuadros fuente sobre 5 s y reproduce a 6 fps en ping-pong. Auditoría:
    48/48 WebP decodificables, 15 únicos/28 pasos; 16 día, 16 noche y 16 noche tenebrosa.
    `logoPOW.png` se compone en cada cuadro antes del atlas. Los PNG fijos/intermedios viven en
    `additional_assets/STREETFIGHTER/`, fuera de `PolitecnicoOpenWorld/` y del AAB.
  - **Showcase visual:** `Siguiente animación` expira solo el paso actual y conserva personaje;
    `Siguiente personaje` termina su bloque; `Velocidad` cicla 1×/2×/4× sobre tiempo virtual;
    `Repetir audio` vuelve a emitir la voz del peleador actual.
  - **Showcase de audio:** botón independiente recorre los 21 `special_*.ogg`, muestra progreso,
    peleador y frase española, y espera la duración real del OGG mediante
    `MediaMetadataRetriever`; detener libera los `MediaPlayer` activos.
  - **La Llorona:** la hoja 09 entregaba 14 HURT HEAD pegados como siete componentes; dos
    `hit-face-*` contenían dos personajes. `maybe_split` usa ahora el paso horizontal esperado
    y el pack elige cuatro poses completas. El validador rechaza un cuerpo HURT anormalmente
    ancho. Resultado: 123 frames/30 animaciones y contrato croma OK.
    ⚠️ **CORREGIDO el 2026-07-21f:** ese "separa 14/14" **nunca llegó a cumplirse**. La hoja
    09 vieja seguía fundiendo las 14 poses en 8 blobs (uno de 478 px = 4 figuras en
    `hit-face-1`) y el arreglo se revirtió. Se cerró de verdad regenerando la hoja: ver
    §"La Llorona: cerrados los 3 recortes malos (2026-07-21f)" más abajo.
  - **Peso final:** AAB 438.52 MiB; `base` comprimido 459.16 MB; 40.84 MB de margen Play.
- **🆕 Botón CONFIRMAR en el selector (2026-07-18h, Claude):** `CharacterSelectOverlay` ahora
  muestra un botón explícito para confirmar el peleador resaltado (antes solo el 2.º toque).
  string `sf_confirm` ES+EN.
- **🆕 MODO ARCADE POW — escalera de 11 peleas (2026-07-17):** botón **ARCADE** en el selector.
  El jugador elige uno de los 3 estudiantes DESBLOQUEADOS (ESCOMBOY/ESCOMGIRL/ROBOT) + dificultad
  base; pelea una escalera FIJA (`SfArcadeLadder.build`): 1-2 los otros 2 estudiantes (azar), 3-5
  Paramédico CR/Señor Tienda/Paparazzi 1 (azar), 6-9 Policía CDMX H/M + Granadero×2 (placeholder),
  10 semifinal **Rey Grupero**, 11 final **Prankedy**. **Dificultad HÍBRIDA** (base + rampa a los
  jefes = AVANZADA) + **IA POR FASES** (`cpuIntensity` 0→1 según el avance: reacciona más rápido y
  bloquea/ataca más entre más lejos llegas; en VS = 0, sin cambios). Al GANAR desbloquea al rival + su mapa y **guarda LOCAL** (`SfArcadeRepository`,
  SharedPreferences `pow_sf_arcade`); al PERDER retrocede 1 pelea (`ArcadeResultOverlay`:
  GANASTE/PERDISTE/CAMPEÓN). **Todo bloqueado hasta ganarlo:** `selectableFighters()` (ahora
  función) devuelve solo desbloqueados, y `CharacterCard`/`StageCard` pintan los bloqueados con
  **candado 🔒**. Estado: `arcade*` + enum `SfArcadeOutcome`. Solo OFFLINE (no toca red). Diseño y
  pendientes (assets Granadero H/M, mapa↔rival, quitar RYU/KEN del enum): `DISENO_ARCADE_SF_POW.md`.
- **Pendiente:** reconexión a sala tras caída, espectadores y anti-cheat (conscientes, ver
  AUDIT §4). *(i18n ✅ 2026-07-11; abrirlo sin dev ✅ 2026-07-15; fireball-vs-fireball y
  roll-up del HUD ✅ 2026-07-16 SESIÓN 4; ARCADE ✅ 2026-07-17.)*

---

## Modo Historia / Campaña (`features/main_menu/`)

**ES:** Pantalla de campaña accesible desde **"MODO HISTORIA"** (ruta `story_mode`). Muestra el **prólogo**
(brote del Politécnico: Prankedy crea por accidente una sustancia corrosiva en la ENCB), un **selector de
escuela** y **"CARGAR PARTIDA"** (habilitado solo si hay una partida guardada). "COMENZAR" pasa por la
**intro** (`story_intro/{schoolId}`, "Listo para Iniciar") antes de entrar al mundo.
**EN:** Campaign screen from **"STORY MODE"** (`story_mode`): prologue + school picker + **"LOAD GAME"**
(enabled only if a save exists). "START" goes through the **intro** (`story_intro/{schoolId}`) first.

### `viewmodel/StoryModeViewModel.kt` + `StoryModeState.kt`
- Alcance **NavBackStackEntry** (se instancia con `viewModel(factory = Factory(context))`, así re-lee el
  guardado cada vez que se entra). `StoryModeState`: `selectedSchoolId` + `hasSave`/`savedSchoolId`/`savedAt`.
- API: `selectSchool(id)` (ignora escuelas no disponibles), `selectedSchool()`, `savedSchool(): CampaignSchool?`.
- Lee la partida de **`data/repository/CampaignRepository.kt`** (SharedPreferences `pow_campaign`:
  `saveCampaign(schoolId)`/`hasSave`/`getSavedSchoolId`/`getSavedAt`/`clearCampaign`).

### 🆕 Sistema de guardado COMPLETO en JSON con SLOTS — `data/repository/SaveGameRepository.kt`
**ES:** `CampaignRepository` (prefs) solo dice QUÉ escuela. El **estado completo** se guarda en **JSON con
`SLOT_COUNT`=7 SLOTS**, 1-2 automáticos y 3-7 manuales (`filesDir/pow_campaign_save_<n>.json`):
`GameSaveData(schoolId, lat, lon, health, wantedLevel, isDriving, isDrivingPoliceCar, vehicleModel,
vehicleColor, skin, nearbyNpcs: List<SavedNpc>, objectiveId, objectiveDone, interiorRoomId,
inventoryKeys: List<String>, lab1KeyFound, saveType, savedAt)` — `inventoryKeys`/`lab1KeyFound`
persisten el INVENTARIO y el progreso del puzzle de llave de ENCB_lab1 (puente
`WorldMapViewModel.currentInteriorInventory/…Lab1KeyFound`, restaurado en `ZombieGameViewModel`). API del repo:
`save(slot,data)`, `load(slot)`, `hasSave(slot)`, `anySave()`, `firstEmptyManualSlot()`, `nextAutoSlot()`, `summaries(): List<SaveSlotSummary>`, `clear(slot)`.
- **Selector de slots:** `features/main_menu/ui/SaveSlotsDialog.kt` (`SaveSlotsMode.LOAD`/`SAVE`) muestra los 7
  slots con escuela + fecha. Lo hospeda **`MainActivity`** a nivel de Activity (un diálogo de GUARDAR común a
  mapa e interiores; otro de CARGAR en `story_mode`).
- **Guardado MANUAL** desde el ítem **"Guardar partida"** — disponible en el menú de Opciones del **mapa
  global Y en interiores** (`ZombieGameScreen`); ambos llaman `onRequestSaveGame` → abre el selector y eliges
  slot. **AUTO-GUARDADO** al salir/cerrar rota entre los **slots 1 y 2** (`nextAutoSlot()`), solo si `inCampaign`.
- **API del VM (extensiones en `viewmodel/WorldMapSaveGame.kt`):** `saveGame(context, slot)`,
  `loadGame(context, slot): Boolean`, `buildSaveData(schoolId)`, `restoreSaveData(data)`,
  `setCampaignObjective(obj)`, `checkObjectiveProgress(loc)`. Campos del VM: `campaignSchoolId`, `inCampaign`,
  `campaignSlot` (los fija `MainActivity`).
- **"COMENZAR"** pide personaje y **slot manual** (avisa si sobrescribe), vacía los 2 automáticos, fija el
  objetivo de la Misión 1 y arranca en el Lobby de la ENCB. **"CARGAR PARTIDA"** abre el selector de slots y
  restaura el estado completo del elegido (posición/vida/buscado/vehículo/skin/objetivo + NPCs cercanos). La
  skin vuelve por `SettingsRepository.restorePlayerSkin`: el mapa, los interiores y el cómic la leen de ahí.

### 🆕 Intro como CÓMIC + Objetivos (Misión 1) 
**ES:** `StoryIntroScreen` ahora es un **visor de cómic**: muestra los 8 paneles de `StoryComicCatalog`
(`assets/STORY/INTRO/IntroPOW1..8.webp`, imágenes **HORIZONTALES** → la pantalla **fuerza orientación
landscape** mientras dura la intro vía `requestedOrientation` y la restaura al salir; `MainActivity` declara
`configChanges` para que el giro no recree la Activity). Tienen un **recuadro blanco** donde el código dibuja
el `text` de cada panel. Navegas tocando la mitad derecha (siguiente) / izquierda (anterior). **🆕 (2026-06-22) NO
hay botón "Saltar"** (`story_intro_skip` quedó sin uso): el pill superior-derecha **solo aparece en el ÚLTIMO panel**
como **INICIAR** (no se puede saltar el cómic; para avanzar se toca rápido). En el último panel (IntroPOW8), tocar → **INICIAR**: guarda la partida, fija spawn ESCOM + objetivo, y
**transiciona al primer interior JUGABLE de la campaña: el Lobby de la ENCB** (ruta `encb_lobby`), en vez
de ir directo al mundo. El lobby **reusa el motor de salas** (`ZombieGameScreen` con
`startRoom=ZombieRoomCatalog.ENCB_LOBBY_ID`, ver 05): mismos controles/cámara/colisiones/aura que el lobby
de ESCOM, pero sala `LOBBY` **sin zombis, sin mano zombi y sin puertas/waypoints** (`doors=emptyList()`),
con el banner **"Objetivo: Investiga qué pasó"** superpuesto. El lobby es la entrada de una **cadena LINEAL de
4 salas** `encb_lobby → encb_salon1 → encb_lab1 → encb_lab2` (todas LOBBY, fondos `INTERIORS/ENCB/*.webp`): cada
una tiene UNA puerta de AVANCE (waypoint X → `goToRoom(next)`), ninguna tiene salida al mapa entre medias (flujo
"atrapado"), y el banner de objetivo se mantiene en las 4 (`ZombieRoomCatalog.ENCB_STORY_ROOM_IDS`). Las
transiciones internas ocurren en el mismo `ZombieGameScreen`/VM. La navegación a la intro usa
`popUpTo("main_menu") { inclusive = true }`, lo que **destruye `StoryIntroScreen` y libera los bitmaps
IntroPOW1..8**. Si una imagen falta, se muestra un panel oscuro con el texto (no crashea). Las imágenes (1920×1080) se
descomprimen en segundo plano y solo se guardan la que se ve y la siguiente (`rememberComicImages`): hacerlo en el
hilo principal congelaba el juego al pasar paneles rápido.
- **🆕 OUTRO / 2ª parte de la intro (`ENCB_OUTRO`):** el **waypoint final de `encb_lab2`** (X) cierra la
  exploración y reanuda la narrativa: `goToRoom(EXIT_TO_STORY_OUTRO)` → `onPlayStoryOutro` → ruta `story_outro`,
  que **reusa `StoryIntroScreen`** con `sequenceId = StoryComicCatalog.ENCB_OUTRO_ID` (paneles
  `STORY/INTRO/IntroPOW9..11.webp`, vía la nueva `StoryComicCatalog.sequence(id)`). Al ser otra pantalla, la
  **UI de juego (joysticks/indicadores/objetivo) queda oculta**. Al terminar `IntroPOW11` (o "Saltar"/"Volver")
  **`AppNavGraph` llama `startMission1EscortCheckpoint()`: `setStorySpawn(MISSION1_SPAWN_LAT, _LON)` y el objetivo de la M1 que arma la escolta (19.50102, -99.14421 =
  CHECKPOINT de la Misión 1, donde se entra al mapa global; antes eran las coords de la ENCB)** y
  entra al mundo: `navigate("world_map") { popUpTo("story_outro"){inclusive=true} }`. `setStorySpawn` activa
  `inCampaign=true`. El **MUNDO LIBRE** del menú NO se altera: `onNavigateToMap` fuerza `inCampaign=false` y
  `fetchCurrentLocation`→`updateInitialLocation(SPAWN_ESCOM_LAT/LON)` (spawn ESCOM canónico intacto).
- **🆕 Prankedy se TELETRANSPORTA contigo:** si usas el teletransporte (`teleportTo`), el acompañante (fase
  `HIRED`) se reubica en tu nueva posición vía `WorldMapPrankedy.warpPrankedyCompanionTo` →
  `PrankedyManager.warpTo` (su `location` tiene private set). Sin esto se quedaba caminando media ciudad.
- **🆕 REINTENTAR MISIÓN (pantalla "MISIÓN FALLIDA"):** ya no vuelve sola al menú; muestra **"REINTENTAR
  MISIÓN"** (recarga el slot activo vía `retryCampaignMission` → `loadGame`, re-arma policía y limpia el
  estado) y **"Salir al menú"**. Al reintentar, **Prankedy vuelve contigo** (`respawnPrankedyCompanionHere`,
  no depende del gate de vecindario ENCB del game loop). Callback `onRetryMission` (WorldMapScreen→MainActivity).
- **⚠️ REINTENTAR en la Misión 3 (2026-11-28):** `retryCampaignMission` tiene ramas `m2_` y `m3_`; en ambas NO se llama a
  `respawnPrankedyCompanionHere()` (fija el objetivo `ESCOLTAR_PRANKEDY` y el tick de la M3 solo corre con un objetivo `m3_*`).
  Además `setStorySpawn` re-arma `prankedyCompanionActivated` y el punto de reintento cae en el vecindario de la ENCB:
  lo que evita que `maybeSpawnPrankedyCompanion` pise el objetivo, aquí y al cargar partida (D-08), es
  `CampaignRules.armsMission1Escort` (`:shared`), que solo deja armar la escolta con `ir_encb` o `escoltar_prankedy`. Síntoma si se rompe: tras REINTENTAR el HUD muestra «Lleva a Prankedy a la puerta de la ESCOM».
- **🆕 MORIR en una misión = MISIÓN FALLIDA (checkpoint):** si te matan estando en una misión de campaña
  (`inCampaign` && objetivo `ESCOLTAR_PRANKEDY`/`INGRESAR_ESCOM`/cualquier `m2_*`), `triggerWastedSequence`
  NO hace el respawn normal cerca del lugar de muerte: tras un WASTED breve pone `showMissionFailed = true`
  → reintentas desde el **último checkpoint** (mismo botón REINTENTAR). Fuera de misión, respawn normal a ~77 m.
- **🆕 Persecución final de la Misión 1 = HUIDA de Prankedy (⚠️ RENOMBRADA `mission2*`→`mission1Chase*`,
  2026-07-03):** al arrancar la persecución, Prankedy ya **no te sigue**: `runMission1ChasePrankedyEscape`
  (en vez de `runPrankedyTick`) lo hace **CORRER hacia la puerta de la ESCOM** (reusa `tickFollow` con la
  puerta como objetivo); la **policía lo persigue** (en `runMission1ChaseTick`, `target` = Prankedy mientras
  está vivo; aparecen por el **lado contrario a la puerta**) y la **multitud sale** de la puerta. Al llegar
  (~6.6 m, `MISSION1_CHASE_PRANKEDY_ENTER_DEG`) **ENTRA** (desaparece) con el diálogo **"Ahí nos vemos"** y
  `mission1ChasePrankedyEntered=true` (deja de animarse; la policía pasa a perseguir al jugador). Renombres:
  `startMission1Chase`, `isMission1ChaseActive`, `consumePendingMission1ChaseIntro`, estado
  `pendingMission1ChaseIntro`, crowd `mission1ChaseCrowd`, cómic `MISSION1_CHASE_INTRO_ID`, ruta nav
  `story_mission1_chase`.
- **🆕 REGISTRO/SELECTOR DE MISIONES (2026-07-04, estilo Witcher):** el diálogo R7 tras la escolta
  se ELIMINÓ (la escolta encadena directo con el cómic + chase). El jugador SIEMPRE está en mundo
  libre; sigue/pausa misiones desde **Opciones → "Misiones"** (`MissionLogDialog`; estados
  bloqueada/disponible/activa/completada; `completedMissions` persistida). Las misiones 2 y 3 ya
  NO arrancan solas. Ver `CAMPAIGN/00_OVERVIEW` y 09.
  - **🆕 (2026-07-04b):** "Misiones" también en el menú de Opciones de **INTERIORES** — el diálogo
    se hospeda a nivel `AppNavGraph` (`MissionLogHost`, patrón SaveSlotsDialog, VM del mundo
    Activity-scoped). Las ✔ completadas ganan **REJUGAR** (sin tocar el progreso guardado:
    `replayingMissionId` transitorio + clamp de fases en `buildSaveData`). Con Modo Desarrollador:
    seguir misiones 🔒 y **"TP al objetivo"**. Además, "Elegir personaje" del MAPA GLOBAL ahora es
    solo de Modo Desarrollador (el de interiores se queda). Detalle en 09.
- **🆕 MISIÓN 3 · "Regreso a la ENCB" (2026-07-04):** cordón de granaderos con sigilo + asalto
  interior ENCB con zombis + evidencia 🧪 → recompensa **primera ARMA DE FUEGO** (`hasFirearm`,
  desbloquea RANGED en campaña). La mochila de la M2 ahora **desbloquea los 4 slots** del
  inventario. Ver `CAMPAIGN/03_MISSION_3.md`.
- **🆕 MISIÓN 2 · "El rumor" (2026-07-03):** campaña REAL post-Misión 1, 5 fases sobre el campus ESCOM:
  esconderse de la policía de búsqueda → rumor zombie (2 estudiantes, conversación con subtítulos que se
  PAUSA si te alejas) → primer brote público (conversión + sometimiento + radio "refuerzos en la ENCB") →
  plática con Prankedy (REY GRUPERO + mochila) → salón `escom_salon_m2` con LATA APESTOSA y mochila 🎒.
  Fase persistida en `GameSaveData.mission2Phase` (JSON). Guion/constantes: `mission2/Mission2.kt`; tick:
  `WorldMapMission2.kt`; subtítulos: `WorldMapState.storyConvoSpeaker/Text` (overlay en
  `WorldMapScreenOverlays`). Detalle completo: `CAMPAIGN/02_MISSION_2.md`.
- **🆕 Controles EN VIVO:** al **Guardar** D-pad/joystick (escala/swap) en Ajustes, un `LaunchedEffect` de
  `MainActivity` (key = settings COMMITTEADOS) llama `updateControlSettings`, así el cambio se aplica sin salir
  al menú y volver a entrar.
- **🆕 Audio: la música se CORTA al volver a un menú.** El listener de orientación de `MainActivity`
  (`OnDestinationChangedListener`), al entrar a una ruta de menú (`main_menu`/`story_mode`/`settings`/
  `collectibles`), llama `stopInvestigarMusic`/`stopLugarSeguroMusic`/`stopMainMusic`/`stopPrankedyRemixMusic`/
  `stopAllStorySounds`, así ningún MediaPlayer de fondo sigue sonando al salir del juego/cómic.
- **🆕 Prankedy ACOMPAÑANTE (solo campaña ENCB):** al entrar al mundo en la ENCB,
  `WorldMapPrankedy.maybeSpawnPrankedyCompanion` (en el game loop, gateado por `inCampaign` && objetivo de la M1 (`CampaignRules`) && vecindario ENCB,
  bandera `prankedyCompanionActivated` re-armada por `setStorySpawn`) enciende a Prankedy en fase **`HIRED`**
  (`spawnCompanion`): te **sigue** con animaciones `p_walk`/`p_run` (sin atacarte) y fija el objetivo
  **`MissionCatalog.ESCOLTAR_PRANKEDY`** → el widget muestra **"Lleva a un lugar seguro a Prankedy"**. En
  MUNDO LIBRE no aparece (sigue el Prankedy hostil manual del menú de Opciones). Ver 03 (fase HIRED) y 04.
- **🆕 Línea GPS de campaña (ENCB → ESCOM):** al encender el acompañante, `maybeSpawnPrankedyCompanion`
  calcula con **A*** (`findRoadRoute`, sobre la red vial) una ruta de la ENCB a la ESCOM ("lugar seguro") y la
  guarda en **`WorldMapState.campaignRouteWaypoints`**. Se dibuja como **línea VERDE VIVO (`#00E676`) sólida y gruesa** por encima de las
  teselas y **por debajo de personajes/HUD**: en OSM nativo es un `Polyline` rojo (tag `route_overlay_tag+900`,
  `overlays.add(0,…)`); en web/Leaflet la función JS **`updateCampaignRoute`** (`WorldMapLeafletHtml`) dibuja un
  `L.polyline` rojo en el overlayPane. **Desaparece** cuando el jugador entra a ~100 m de la ESCOM
  (`maybeHideCampaignRouteNearEscom` vacía la lista en el game loop). Solo en campaña.
- **🆕 Editor in-game del cuadro de texto:** como el recuadro blanco está a distinta altura por panel, el botón
  **"Editar"** activa un editor para **mover** (arrastrar o Subir/Bajar), **redimensionar** (Alto ±) y cambiar
  el **tamaño de letra** (Letra ±) del cuadro, **por panel**. Se persiste en
  **`data/repository/StoryLayoutRepository.kt`** (`StoryBoxLayout(topFrac, heightFrac, fontSp)` en
  SharedPreferences `pow_story_layout`); "Guardar" guarda ese panel, "Todas" aplica a todos. También ajusta
  el **ancho** (`Ancho ±`, `boxWidthFrac`) — el cuadro va centrado. Los defaults viven en `ComicPanel`
  (`boxTopFrac/boxHeightFrac/boxWidthFrac/fontSp`). **⚠️ El ajuste se guarda SOLO en el dispositivo**
  (SharedPreferences), no en el repo: por eso hay un botón **"Exportar"** que vuelca TODOS los paneles a un
  **JSON** (vía selector de archivo) y además escribe en **Logcat** (tag `STORY_LAYOUT`) las líneas
  `ComicPanel(...)` listas para PEGAR como defaults en `StoryComicCatalog.kt` (así la config queda en el código).
- **Objetivos:** `domain/models/campaign/CampaignObjective.kt` (+ `mission1/Mission1.kt`; `MissionCatalog.first = ir_encb`).
  `title`/`description` son **`@StringRes`** (`titleRes`/`descriptionRes`, F 2026-06-23; resueltos en ObjectivesWidget/VM). Al COMENZAR se fija el objetivo; el **game loop** (`checkObjectiveProgress`, solo si
  `inCampaign`) lo marca cumplido al entrar en `arriveRadiusMeters` del destino. **Widget de Objetivos
  SIEMPRE visible** (`ui/components/ObjectivesWidget.kt`, HUD **arriba-centro** con título + distancia; se
  dibuja UNA sola vez — antes había un duplicado arriba-izquierda, ya eliminado). El
  objetivo se guarda/restaura en `GameSaveData`. ⚠️ Las coords de la ENCB en `MissionCatalog` son aproximadas.

### `ui/StoryModeScreen.kt` + `ui/StoryIntroScreen.kt`
- `StoryModeScreen`: prólogo + tarjetas de escuela (`SchoolCard`) + "CARGAR PARTIDA" (on solo con guardado;
  reanuda en la escuela guardada vía `onLoadCampaign`) + "COMENZAR" (`onStartCampaign` → navega a la intro) +
  "VOLVER". Usa `windowInsetsPadding(WindowInsets.systemBars)` para no chocar con la barra de navegación.
- `StoryIntroScreen` ("Listo para Iniciar"): **placeholder** narrativo (futuros banners/sprites del prólogo).
  Al **INICIAR** (`onBegin`) `MainActivity` **guarda** la partida (`campaignRepository.saveCampaign(school.id)`),
  fija el spawn (`setStorySpawn`) + objetivo y navega a **`encb_lobby`** (Lobby ENCB) con `popUpTo("main_menu")
  { inclusive = true }`; el lobby sale a `world_map`. Antes del primer guardado llama a `resetProgressForNewGame()`
  (misiones completadas, arma, dinero, vida, estrellas y vehículo en blanco): el ViewModel del mundo dura lo que la
  actividad, y sin eso la partida nueva heredaba lo de la anterior (D-29). ⚠️ Un dato nuevo del guardado que
  viva en ese ViewModel hay que reiniciarlo ahí. "CARGAR PARTIDA" entra directo a `world_map` **sin** guardar de nuevo.
- El guardado lo escribe **`MainActivity`** (punto de DI), no las Views. La partida ligera (escuela) va a
  `CampaignRepository`; el **estado completo** (posición/vida/buscado/vehículo/skin/NPCs) va al JSON de
  `SaveGameRepository` (ver "Sistema de guardado COMPLETO" arriba).

### `domain/models/SchoolCatalog.kt`
`CampaignSchool(id, displayName, latitude, longitude, available)` + `object SchoolCatalog.schools`.
Solo la 1ª está `available = true` (= `TeleportCatalog.zones[0]`); las otras quedan en desarrollo
(`available = false`, deshabilitadas en la UI). `displayName` es nombre propio (no se traduce).
> **🆕 Nombres visibles = institución:** `displayName` ahora muestra la institución: **`escom` → "IPN"**
> y **`fes_aragon` → "UNAM"** (UAM se queda como "UAM"). Los **`id` NO cambian** (`"escom"`/`"fes_aragon"`
> alimentan spawn/guardado); solo cambia el texto que ve el jugador (`SchoolCard` usa `school.displayName`).
> El botón **"COMENZAR" → "NUEVA PARTIDA"** (`R.string.story_start`, es/en).

### `WorldMapViewModel.setStorySpawn(lat, lon)` (miembro)
Fuerza el punto de aparición de la campaña y re-arma las compuertas de carga
(`isMapReady`/`isRoadNetworkReady`/`npcsWarmedUp = false`) para descargar el mundo alrededor de la escuela
elegida. A diferencia de `updateInitialLocation` (gateada por `isLoadingLocation`, ya consumida en
`MainActivity.onCreate`), **no** está gateada. Sin gemelo de extensión.

---

## Coleccionables / Collectibles (`features/main_menu/`)

> 🍏 **Multiplataforma desde 2026-07-29.** `CollectiblesViewModel`, `CollectibleRepository`, la
> pantalla y los diálogos viven en `shared/commonMain`; Android conserva un adaptador Hilt pequeño.
>
> ⚠️ El sembrado NO puede ser `@Insert(REPLACE)`: borraría el progreso del jugador. Solo
> actualiza la columna de la ruta, conservando `isCollected`. Hay 5 tests que lo fijan.
> Las tarjetas de peleador recortan la primera celda de 256²; nunca encogen todo el atlas de combate
> a tamaño de retrato. La hoja completa se consulta en el visor ampliable.

- **`viewmodel/CollectiblesViewModel.kt`** conserva la inicialización y el flujo de inventario;
  `gallery` expone carga/error/catálogo. `loadGallery()` descubre recursos con `PowAssets.listar`
  en `Dispatchers.Default`, al entrar a Coleccionables.
- **`ui/CollectiblesScreen.kt`** conserva el degradado guinda/negro, dorado y formas de esquinas
  recortadas. La ruta `collectibles` tiene exactamente **Peleadores** y **Mapas**. Ya no muestra
  Objetos, Personajes generales ni Diseños; tampoco existe un botón/ruta `multimedia` separado.
  Se mantiene el botón **VOLVER** (`menu_back`). El progreso de Room y los desbloqueos no cambian.
- **`gallery/GalleryCatalog.kt`** (commonMain) limita Peleadores a `SfFighterId`: roster de
  **Titulación por Combate**. Incluye los atlas dedicados y los fotogramas Idle/Walk/Run/Special
  de los peleadores compartidos cuyo atlas se genera en ejecución. No incluye otros NPCs,
  jugadores o zombis. Mapas reúne escenarios de combate y variantes día/noche/apocalipsis,
  interiores y mapas de Metro/Metrobús. Atlas y miniatura comparten tarjeta; también se conserva
  el arte de escenarios que solo existe como miniatura. `GalleryAssetsTest` verifica todos los
  peleadores, mapas empaquetados y variantes de iluminación, así como las rutas de sus imágenes.
- **`ui/CollectiblesGallery.kt`** añade búsqueda, retratos y detalle; **`ui/GalleryZoomViewer.kt`**
  abre una ventana amplia para los fotogramas o mapas. Permite pellizcar para ampliar de 1× a 12×,
  desplazar sin perder la imagen, usar botones de zoom y ajustar a la ventana. Los fotogramas
  individuales de peleadores compartidos conservan anterior/siguiente dentro del visor.
  Textos ES/EN; pestaña, búsqueda y selección usan `rememberSaveable`. `GalleryZoomTest` verifica
  el punto de anclaje y los límites de desplazamiento/escala.
- **`gallery/GalleryImageLoader.kt`** carga fuera del hilo de UI y serializa la decodificación.
  La caché conserva 12 miniaturas de hasta 512²; el visor carga el original en una única imagen
  fuera de esa caché, con lado máximo 4096 y área máxima de 6 Mi píxeles (24 MiB RGBA).
  Android usa muestreo al decodificar y recorta retratos con `BitmapRegionDecoder`; iOS usa el
  decodificador Skia existente (su buffer nativo puede ser mayor durante la reducción).
  Solo se listan recursos presentes en el bundle; no se copian imágenes ni se amplía el bundle iOS.
- **Lógica de spawn/recogida** está en el open world: `WorldMapCollectiblesLogic.kt` (ver 04). 6
  coleccionables de lore sembrados en Room (`CollectibleRepository`). Una **Mano Zombi** especial solo
  aparece dentro del bounding box de ESCOM y dispara la cinemática al minijuego.
- En el open world: spawn 1 cada ~1 s a 300–600 m (snapeado a calle), prompt a 15 m, **X** recoge,
  diálogo temático (`CollectibleClaimDialog.kt`).

---

## Ajustes / Settings (`features/settings/`)

> 🍏 **Multiplataforma desde 2026-07-29.** `SettingsViewModel`, estado, categorías y UI viven en
> `shared/commonMain` tras `SettingsController`. `SettingsSections.kt` (742 líneas) ya no existe:
> `settings/ui/` son **11 ficheros, 1338 líneas, el mayor de 331** (medido 07-30).
>
> - **En iOS solo aparecen Interfaz, Audio y Privacidad** (enlace a la política, Guideline 5.1.1(i)). Mapa/Controles/Gameplay se gatean con
>   `PowModo.MUNDO_LIBRE.disponible()`; la sección Cuenta entra por un *slot* (`accountContent`)
>   que en iOS va a `null` porque allí no hay Google Sign-In.
> - **La clave `DEVELOPER_MODE` es la MISMA en las dos plataformas** y la comparte con el selector
>   de peleadores. En iOS solo cuenta en builds Debug: en TestFlight y la App Store no hay interruptor y se ignora. No escribas lógica de desbloqueo nueva: ya está conectada.
> - ⚠️ **Cambiar el idioma no es igual en las dos.** Android hace `activity.recreate()`; iOS **no
>   tiene eso**, y Compose Resources no expone API de locale. Se escribe `AppleLanguages` en
>   `NSUserDefaults` y se rehace el árbol de Compose. Ambas entran por el mismo callback
>   `onLanguageApplied`. Detalle en `11_SEPARACION_IOS_ANDROID.md` §8bis.

### Modelos
```kotlin
enum class ControlType { DPAD, JOYSTICK }                 // models/ControlType.kt
enum class SettingsCategory { ... }                       // models/SettingsCategory.kt (pestañas)
```

> **🆕 Default = `JOYSTICK`:** el tipo de control por defecto es **JOYSTICK** (antes DPAD). Lo fija
> `SettingsRepository.getControlType()` (default JOYSTICK) y se replica en los defaults de los `*State`
> (`WorldMapState`, `SettingsState.controlType`/`tempControlType`; los interiores ya eran JOYSTICK). Las
> "flechitas" (DPAD) siguen disponibles en Ajustes → Controles.

### `viewmodel/SettingsViewModel.kt` + `SettingsState.kt`
**ES:** Pestañas: Mapa / Controles / Gameplay / Interfaz / **🆕 Audio**. **Los controles son "staged":** los cambios
viven en campos `temp*` y **solo se aplican al pulsar GUARDAR**; salir descarta.
**EN:** Tabs: Map / Controls / Gameplay / Interface. **Controls are staged:** changes live in `temp*`
fields and **only apply on SAVE**; leaving discards.

- `selectCategory(category)`, `changeMapProvider(provider)`, `toggleCacheWidget/FpsWidget(enabled)`,
  `toggleZoomWidget(enabled)` y `toggleSpeedometer(enabled)` (ambos persisten; pestaña Interfaz:
  widget de nivel de zoom en vivo + velocímetro km/h visible solo al conducir, default activado).
- `toggleCoordsWidget(enabled)` (persiste; pestaña Interfaz: **widget de coordenadas X/Y/Z**, default
  oculto). Mismo patrón que zoom/velocímetro: `SettingsRepository.get/saveShowCoordsWidget`, se empuja al
  mapa en vivo desde `MainActivity` (`worldMapViewModel.toggleCoordsWidget`) y los interiores lo leen al
  entrar (`ZombieGameState`/`InteriorState.showCoordsWidget` desde el repo). Render → ver 04/06.
- **🆕 Audio (pestaña nueva):** `changeMusicVolume(v)` / `changeSfxVolume(v)` (0f..1f, persisten al instante en
  `SettingsRepository.get/saveMusicVolume`/`SfxVolume`). `SettingsState.musicVolume`/`sfxVolume` (default 1.0).
  La UI son 2 sliders (`AudioSettings` en `SettingsScreen`). `MainActivity` los empuja en vivo al
  **`SoundManager`** (`setMusicVolume`/`setSfxVolume`); además `SoundManager` los lee del repo en su `init`
  (se aplican al arrancar). Música = `MediaPlayer.setVolume`; efectos = se multiplican en cada `play()` del
  `SoundPool` y se ajustan en vivo los streams en loop. Nueva categoría `SettingsCategory.Audio`.
- **🆕 Fix "siempre se escuchan pasos" (2026-06-22):** `SoundPool.load()` es ASÍNCRONO; reproducir un loop antes
  de que el sample cargue devolvía 0 y en algunos equipos dejaba un **loop HUÉRFANO** (sin `streamId` capturado)
  que `stopWalk()` no podía parar. Además `SoundManager` es **singleton** compartido por el mapa exterior (game
  loop, `Dispatchers.Default`) y los interiores (drivers en coroutines), así que `play`/`stop` se entrelazaban.
  Fix: (a) `setOnLoadCompleteListener` → set `loadedSounds`; `playWalk/Run/Car` SOLO reproducen si su sample ya
  cargó (se acabó el reintento que generaba huérfanos); (b) `@Synchronized` en `playWalk/stopWalk/playRun/stopRun/
  playCar/stopCar`. Ver 09.
- Staged: `changeControlType(type)`, `changeControlsScale(scale)`, `toggleSwapControls(swap)` → escriben
  `tempControlType/tempControlsScale/tempSwapControls`.
- `saveControlsSettings()` (commit + persiste vía `SettingsRepository` + empuja al mapa),
  `discardControlsChanges()` (al salir).
- **🆕 TUTORIAL DE CONTROLES optativo (2026-07-11, `settings/ui/ControlsTutorial.kt`):** overlay
  paginado (páginas con el botón A/B/X/Y dibujado con su color real + título + explicación) en dos
  variantes: `exteriorTutorialPages()` (mover/correr/X interactuar/B golpe/Y coche/Y-hold teleport)
  e `interiorTutorialPages()` (sin conducción; B ataque, Y-hold menú de golpe+inventario).
  `ControlsTutorialFirstRun(interior)` se monta al final del Box raíz de `WorldMapScreen` (gated a
  mundo cargado) y de `ZombieGameScreen`: OFRECE el tutorial UNA vez por mundo (diálogo "¿Ver
  tutorial?"; flags `TUTORIAL_EXTERIOR/INTERIOR_SEEN` en `SettingsRepository`, se marcan acepte o
  no). En **Ajustes → Controles** hay sección "Referencia y tutorial" con 2 botones que lo re-abren
  cuando se quiera (en un `Dialog` fullscreen). Strings `tutorial_*`/`settings_tutorial_*` (ES+EN).
  Composables SIN VM (overlays puros); la lectura puntual de prefs sigue el patrón MissionLogDialog.
- `toggleRoadNetwork(show)`. `Factory(context)`.
- **Jugabilidad / Gameplay:** `changeNpcDensity(v: Float)` (0.4–1.6, persiste al instante),
  `toggleNpcEmojiLod(b)` y `toggleNpcFullEmoji(b)`. La pestaña **Jugabilidad** tiene:
  - **"Cantidad de NPCs"** (slider) → `SettingsState.npcDensity` → `WorldMapViewModel.setNpcDensity` →
    `NpcAiManager.userPopulationFactor` (se combina con gama del teléfono + densidad urbana, ver 03).
  - **"Optimizar dibujado de NPCs"** (switch; antes se llamaba "Optimizar para gama baja") → `npcEmojiLod`
    → `WorldMapState.npcEmojiLod` → render LOD de emojis (NPCs lejanos como 🧍🚗🧟, ver 04).
    Default = `isLowRamDevice` (`SettingsRepository`).
  - **"Optimizar para gama baja"** (switch NUEVO) → `npcFullEmoji` → `WorldMapState.npcFullEmoji` →
    TODOS los NPCs como emoji 🧍🚗🧟👮 sin importar distancia, en los TRES renderers (OSM nativo,
    Google nativo y web). Default = false.
  - Todos persisten en `SettingsRepository` (`getNpcDensity`/`getNpcEmojiLod`/`getNpcFullEmoji`) y se
    aplican **en vivo** al mapa desde `MainActivity` (llaman a `settingsViewModel` + `worldMapViewModel`).

> **🆕 Pestaña "Cuenta" (`SettingsCategory.Account`):** `AccountSettings` en `SettingsScreen` — inicio de
> sesión con Google (Firebase Auth), mostrar la sesión actual, cerrar sesión y **"Eliminar mi cuenta y
> datos"** (con diálogo de confirmación). Recibe `authManager` + `onAccountDeleted` desde `MainActivity`.
> El borrado elimina la cuenta en Firebase (`AuthManager.deleteAccount`) y los datos locales (slots de
> `SaveGameRepository` + `CampaignRepository`). El multijugador del mundo abierto exige sesión; el juego local y el multijugador de Titulación, no. Ver 09.

### `ui/SettingsScreen.kt` (+ `ui/SettingsSections.kt`)
**2026-06-23 (E):** las 7 secciones (`GameplaySettings`/`MapProviderSetting`/`ControlsSettingsConfig`/`LanguageSetting`/
`AudioSettings`/`AccountSettings`/`DiagnosticWidgetsSetting`) se extrajeron a `SettingsSections.kt` (`internal`, mismo paquete);
`SettingsScreen` quedó con la raíz + `CategoryItem*` + `SettingsContent`. Pestañas + sliders. Escala adaptativa 60%–140% (cap 100% en portrait), swap de zurdos, botones A/B/X/Y.
`GameplaySettings` (Jugabilidad): slider de cantidad de NPCs + switches "Optimizar dibujado de NPCs"
(LOD) y "Optimizar para gama baja" (emoji total). `DiagnosticWidgetsSetting` (Interfaz): widgets de
caché, FPS, **zoom** (nivel de zoom actual en vivo) y **velocímetro** (km/h al conducir).
> **🆕 Botón "VOLVER" (antes "SALIR AL MENÚ"):** el botón inferior de salida (portrait y landscape) ahora
> dice **"VOLVER"** (`R.string.menu_back`) con el MISMO diseño que coleccionables: `Button` relleno rojo
> `0xFF6B1C3A`, `CutCornerShape(16,16)`, `height 56.dp` + `shadow`. Su acción NO cambió (`onExitToMainMenu`
> → vuelve al menú principal). `R.string.settings_exit_to_menu` queda sin uso.
> **🆕 Descripciones justificadas:** en `DiagnosticWidgetsSetting` cada fila envuelve título+descripción en
> `Column(Modifier.weight(1f))` y la descripción usa `TextAlign.Justify`; así los textos de 2+ líneas (p. ej.
> Coordenadas X/Y/Z) se reparten a lo ancho (la última línea queda a la izquierda → en 1 línea no se nota).
> Patrón a reusar en cualquier widget que crezca a 2+ líneas.
> **🆕 Modo Desarrollador (`developerMode`, Interfaz, default oculto):** switch nuevo arriba de la pestaña
> Interfaz. Mismo patrón que zoom/velocímetro: `SettingsRepository.get/saveDeveloperMode`,
> `SettingsState.developerMode`, `SettingsViewModel.toggleDeveloperMode`, wired en `MainActivity`
> (`onDeveloperModeToggled`). Pensado para ocultar botones de prueba en la versión final: las pantallas que
> tengan esos botones deben observar `developerMode` para mostrarlos/ocultarlos (aún por cablear caso por caso).
> Strings `settings_developer_mode`/`_desc` (es+en).
> **🆕 Ajustes desde el JUEGO se mantiene HORIZONTAL:** la ruta de Ajustes acepta el arg `fromGame`
> (`settings?fromGame={fromGame}`, BoolType default false). Las navegaciones in-game (WorldMapScreen, ZombieHud,
> encb_lobby) llaman `navigate("settings?fromGame=true")`; las del menú principal siguen en `settings`. El
> listener de orientación de `MainActivity` lee el `fromGame` del Bundle del destino: si es `true`, Ajustes NO
> cuenta como menú vertical y queda `SENSOR_LANDSCAPE`. Sigue la convención del 09 (orientación SOLO por ruta;
> las pantallas no la fijan).

---

## ShineCTO easter egg (`features/interiores/shinecto/`)

> **🆕 Reestructura:** antes `features/shinecto/`; ahora **`features/interiores/shinecto/`** (subpaquete de
> la umbrella `interiores`). Usa `PlayerView`/`PlayerHealthBarFixed` desde **`interiores.core.ui`** (antes de
> `zombie_minigame`). Su asset es `PLACES/shine_cto/` (antes `LUGARES/shineCTO/`). / Now under the `interiores`
> umbrella; shared player views come from `interiores.core.ui`.

**ES:** Interior easter-egg accesible al acercarse a `ShineCTOLocation` (lat 19.459049, lon -99.163251,
`TRIGGER_RADIUS` 0.00015). Mini-juego social de bebidas.
**EN:** Easter-egg interior reached by approaching `ShineCTOLocation`. Social drinks mini-game.

### `viewmodel/ShineCTOViewModel.kt` + `ShineCTOState.kt`
```kotlin
data class ShineCTOState( ... )
data class ActiveDrink( ... )
enum class ShineCTOInteractable(val label: String) { ... }
```
- Movimiento: `moveByAngle`, `moveDirection`, `applyMovement`, `effectiveStep(s)`, `setRunning`, `setSpecial`.
- Interacción: `updateNearbyInteractable(px, py)`, `onInteract(): Boolean`, `consumeDrink()`,
  `claimShineCollectible()`, `dismissShineClaimedPopup()`. Spawns: `spawnInitialDrinks`,
  `randomDrinkPosition(currentDrinks)`. `Factory(...)`.

### UI
- `ui/ShineCTOScreen.kt` — interior (ruta `shinecto_interior`).
- `ui/EasterEggDiscoveryDialog.kt` — diálogo de descubrimiento (disparado por `showShineCTODiscovery`
  en `WorldMapState`).

---

## Tema / Theme (`ui/theme/`)
`Color.kt`, `Theme.kt`, `Type.kt` — Material 3. Sin lógica de negocio.

### TITULACIÓN POR COMBATE — Fix IA 18l (2026-07-18)

El motor CPU es compartido por práctica, Arcade, IA vs IA y Autoplay. Se corrigió el bloqueo
permanente de `JUMP_*` al tocar exactamente `STAGE_FLOOR`, el giro al intercambiar lados y la
búsqueda de zonas BODY/LEGS en colisiones. La dificultad ajusta reacción/defensa/agresión; perfiles
ligeros por peleador sesgan presión o poderes sin duplicar la IA. Hay memoria de tres ataques,
cooldowns separados para especiales/poderes, defensa reactiva y escape anti-hit-stun. El auditor
considera fallo cualquier estancamiento o ronda por tiempo y reporta los totales KO/timeout.

### TITULACIÓN POR COMBATE — 👻 La Llorona: cerrados los 3 recortes malos (2026-07-21f)

Últimos defectos de arte que quedaban del roster, los tres de La Llorona. **Solo se
re-recortaron las hojas 09 y 29**; los otros 17 peleadores no se tocaron.

| Defecto | Causa real | Arreglo |
|---|---|---|
| `crouchTurn` invertido | **ESPEJO**, no recorte | `{"flipX": true}` en `crouch-turn-1/2/3` del `_frame_meta.json` de la staging |
| `hit-face-1` con 4 figuras | hoja 09 con 14 poses SOLAPADAS → el slicer las fundía en 8 blobs (uno de 478 px) | hoja 09 regenerada (vieja en `.BAK.png`) + `SHEET_OVERRIDES` |
| `super-4/5/6` | ya estaba bien en la staging | solo faltaba `pack_sf_character.py` |

**`flipX` no necesitó Kotlin nuevo.** La cadena ya existía y es genérica:
`_frame_meta.json` → `pack_sf_character.py:624` → `DATA/lallorona.json` →
`SfFrameCatalog.kt:87` → `StreetFighterScreen.kt:3336` (`drawDirection = direction.opposite()`).
La usan también Señor Tienda, Paramédico, Charro Negro y Prankedy. Revertir = borrar 3 claves.

> ⚠️ **`SHEETS` lo comparten los 18 peleadores.** La hoja 09 regenerada de La Llorona trae la
> fila HURT HEAD **bien separada pero con solo 3 poses** en vez de 14. Bajar el `14` global a
> `3` habría roto la hoja 09 de los otros 17; dejarlo en 14 hacía que `maybe_split` **troceara
> cada figura en rebanadas verticales** (`HURT HEAD 11/14`). Por eso se añadió
> `SHEET_OVERRIDES = {("lallorona", 9): {"HURT HEAD": 3}}` — excepción por `(personaje, hoja)`.
>
> **Deuda asumida (decisión del dueño):** 3 poses para 4 cuadros ⇒ `pick()` repite el central
> y **`hit-face-2` y `hit-face-3` son el mismo pixel** (rects distintos en el atlas, contenido
> idéntico). Si algún día se regenera la hoja 09 con 4+ poses separadas, actualizar el
> override y quitar la duplicación.

**`super-7` (Tarea 2) NO es fallo de recorte.** Verificado en las hojas 29 fuente: en
**ESCOMBOY** el artista dibujó ese cuadro como **efecto puro** (explosión sin personaje; el
personaje vuelve en `super-8`), mientras que **Policía CDMX Hombre** (puño en alto, estallido
azul) y **Rey Grupero** (brazos abiertos, estallido dorado) **sí llevan personaje**. Mismo
caso que los `bonusPower` de La Presidenta: un cuadro de efecto puro es arte válido.

Detalle completo: `DISENO_ARCADE_SF_POW.md` §2026-07-21f.

### TITULACIÓN POR COMBATE — 🎓 COMBOS data-driven + TUTORIAL interactivo (2026-07-21b)

Catálogo en `assets/STREETFIGHTER/DATA/combos.json` (**23 básicos + 12 universales**
— incluye `fatality`, `b_meter` (medidor) y `b_crouchchain` (cadena baja), 2026-07-22 —
+ 1 de firma por peleador) cargado por `features/streetfighter/data/SfCombos.kt`. La **IA** encola rutas y
las ejecuta en orden (`queueCombo`/`nextComboInput`, filtradas por `canPerform` y por
`cpuIntensity`); el **tutorial** valida cada paso con `stateForAction`. Ambos comparten
`inputForAction` como única fuente de verdad de cómo se ejecuta cada movimiento.

Entrada **"COMBOS Y TUTORIAL"** en `SfModeMenuOverlay` (siempre visible): elegir peleador
desbloqueado → `SfComboSheetOverlay` (controles + recetas) → **PROBAR** →
`SfTutorialOverlay` + campos `tutorial*` de `StreetFighterState`. Muñeco inerte, sin reloj
y sin daño al muñeco. Detalle: `DISENO_ARCADE_SF_POW.md` §2026-07-21b.

### TITULACIÓN POR COMBATE — 🥊 MOVESET completo estilo 3rd Strike (2026-07-21)

21 estados nuevos en `SfFighterState` (hojas 20-29), todos con guarda `hasAnim`: dash y
backdash (doble toque), bloqueo alto/bajo con pose propia, **parry** alto/bajo (ventana
260 ms: anula el golpe y castiga al atacante 320 ms), golpes agachado con cadena propia,
antiaéreo, **barrida** (derriba → `THROWN`/`GET_UP`, invulnerable en el suelo), aéreos (uno
por salto), **patada larga**, **overhead** (rompe guardia baja), **agarre→lanzamiento**
(atraviesa el bloqueo), burla y **Super Art** con medidor (`SfFighter.superMeter`, barra en
el HUD). La IA los usa vía `cpuNewMove`. 🆕 (2026-07-22b) **MAREO/STUN clásico**: `dizzyMeter`
(sube al recibir, decae tras 1.5 s) → `SfFighterState.STUN` ~2 s con pose `stun-3` (anim
"stun" SINTETIZADA en `SfFrameCatalog`), estrellitas procedurales y barra de mareo; el súper
BRILLA al llenarse y decae lento si no conectas (lleno no decae). Todo en `applyMeterDecay`
(VM), todos los modos; detalle en `SF/DISENO_ARCADE_SF_POW.md` §2026-07-22b. Si a un peleador le falta una hoja, el movimiento
igual se juega con **placeholder ALPHA** (silueta del estudiante de su género + rótulo).
Detalle y tabla de controles: `DISENO_ARCADE_SF_POW.md` §2026-07-21. Pipeline de los
assets: `FLUJO_ASSETS_SF.md`.

### TITULACIÓN POR COMBATE — 🥊 COMBOS estilo 3rd Strike (2026-07-20)

Primer corte del combate "SF original" (P1): **chain cancel** (golpe normal que CONECTA se
cancela en el de mayor fuerza: ligero→medio→fuerte, puño o patada) y **special cancel**
(golpe conectado → especial, con su cooldown). Gate único en `tryChainCancel` (VM): exige
`attackStruck`, así que en whiff no hay cancel. **Contador "N GOLPES/HITS"** en el HUD
(`comboCount`/`comboPlayerId` en `StreetFighterState`, string `sf_combo_hits` ES+EN, dibujo
en `drawScene`) y **escalado de daño** −10%/golpe (piso 50%). Offline only (online el HP del
rival es autoridad remota). Detalle y pendientes: `DISENO_ARCADE_SF_POW.md` §2026-07-20.
