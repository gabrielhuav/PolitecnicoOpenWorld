# Contexto del mundo abierto y del Modo Historia (análisis del 2026-12-17)

> **Para qué sirve.** Es la foto del mundo abierto y de la campaña **tal como están en el código**
> en `main` (`91db59e4`, PR #210). Se escribió para que otra IA (Fable 5.2) pueda analizar y
> rediseñar esta parte del juego sin leer 40 000 líneas. Donde los docs `03`–`08` y `CAMPAIGN/`
> dicen otra cosa, **manda el código**; la §9 lista cada diferencia encontrada.
>
> **Cómo se hizo.** Lectura del código y de los docs. Nada se compiló ni se probó en emulador.
> Las afirmaciones llevan `archivo:línea`. Lo marcado **(verificado)** se volvió a leer a mano;
> lo marcado **(trazado)** se dedujo leyendo el código y falta reproducirlo en el juego.

Abreviaturas de rutas (desde `PolitecnicoOpenWorld/`):

| Abreviatura | Ruta |
|---|---|
| `APP` | `app/src/main/java/ovh/gabrielhuav/pow` |
| `SH` | `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow` |
| `ME` | `APP/features/map_exterior` |
| `VM` | `ME/viewmodel` |

---

## 1. Resumen en diez puntos

1. El mundo abierto y el Modo Historia son **exclusivos de Android**. En iOS no se pintan
   (`SH/domain/platform/PowModos.kt:55-62`, `MODOS_EN_OBRAS_VISIBLES = false` en `:182`).
2. La premisa es una **simulación de brote zombi** en el Politécnico (Zacatenco), con mundo abierto
   tipo GTA sobre mapas reales. El paciente cero nace de una broma de **Prankedy** en un laboratorio
   de la **ENCB** (`CAMPAIGN/00_OVERVIEW.md` §1-2).
3. Hay **dos entradas** desde el menú: **MUNDO LIBRE** (sandbox, sin guardado) y **MODO HISTORIA**
   (campaña offline con guardado JSON).
4. El Modo Historia **no empieza en el mapa**: empieza con un cómic de 8 paneles y luego con
   4 salas interiores de la ENCB. El mapa abierto aparece después del segundo cómic (§3).
5. Hay **3 misiones principales y 2 secundarias** jugables. La Misión 4 solo existe como cómics
   de relleno reservados, sin lógica (§4.6).
6. El mundo se dibuja por defecto en **vista isométrica** (estilo "Zomboid"), no sobre mapa OSM
   (`SH/domain/models/settings/GameStyle.kt:15-21`, `WorldMapState.kt:112`) **(verificado)**.
7. El jugador **siempre aparece en la ESCOM** (19.504603, -99.145985); el GPS real se ignora
   (`APP/MainActivity.kt:40-43, 261-266`) **(verificado)**.
8. Toda la lógica vive en un `WorldMapViewModel` de **1 780 líneas** más **43 archivos parciales**
   (`fun WorldMapViewModel.x()`), con un bucle de juego a ~30 Hz. Sigue en `:app` (Android).
9. Encima del mundo abierto creció un **modo supervivencia** grande (hambre, infección, botín,
   combustible, clima) que solo existe en el estilo Zomboid; los docs de campaña no lo mencionan.
10. Hay **un bug probable** en la Misión 3 (§8.1) y varias reglas de diseño sin fijar, como las
    reglas de contagio (§10).

---

## 2. Cómo se entra al juego

### 2.1 MUNDO LIBRE (`menu_start_game`)

`APP/AppNavGraph.kt:242-269`, en orden:

1. `resetSurvivalForNewGame()`.
2. `inCampaign = false` → **no hay autoguardado** en mundo libre.
3. Borra la sala interior y el objetivo de campaña; para la música de historia.
4. Si es multijugador: refresca el token de Firebase y conecta al servidor de Render. Si no,
   desconecta.
5. Navega a `world_map`.

Después, `MainActivity` fija el spawn en la ESCOM y el mundo pasa por una compuerta de carga de
tres pasos: tiles → red de calles → *warm-up* de NPCs (`VM/WorldMapViewModel.kt:1210-1215`).
Las calles salen de la caché Room, si no de Overpass (12 s) y, si falla, de una red offline
(`VM/OfflineRoadNetwork.kt:11`).

### 2.2 MODO HISTORIA (`menu_load_game` → ruta `story_mode`)

Pantalla `APP/features/campaign/ui/StoryModeScreen.kt` (`AppNavGraph.kt:304-380`):

- Título "El brote del Politécnico" y el **prólogo** (`story_prologue`, `app/src/main/res/values/strings.xml:41`).
- Tarjetas de escuela (`SH/domain/models/campaign/SchoolCatalog.kt`): solo **IPN / ESCOM** es
  jugable. UNAM (FES Aragón) y UAM tienen `available = false` ("Próximamente").
- **CARGAR PARTIDA** (activo si hay algún guardado) y **NUEVA PARTIDA**.

---

## 3. Cómo empieza la historia, paso a paso

Este es el recorrido real de una partida nueva:

| # | Qué ve el jugador | Dónde está en el código |
|---|---|---|
| 1 | Elige personaje: Hombre (`escomboy`), Mujer (`escomgirl`) o No binario (`robot`). Rey Grupero y Lázaro solo con Modo Desarrollador. | `NewGameCharacterDialog`, `AppNavGraph.kt:315-355` |
| 2 | Elige ranura de guardado manual (3-7). | `SaveSlotsDialog` en modo SAVE |
| 3 | **Cómic de intro**, 8 paneles `STORY/INTRO/IntroPOW1..8.webp`: unos tipos quieren agarrar a alguien para una broma, Prankedy huye y se esconde, llega la policía. No hay botón de saltar; "Iniciar" sale en el último panel. | `StoryIntroScreen.kt`, textos en `SH/domain/models/campaign/StoryComicCatalog.kt:24-58` |
| 4 | Al pulsar **Iniciar**: guarda la escuela, reinicia supervivencia, fija objetivo `ir_encb`, inventario vacío, guarda en la ranura, pone la música "investigar". La posición del mundo queda en la ESCOM aunque el jugador entra a la ENCB. | `AppNavGraph.kt:405-441` |
| 5 | **Interior de la ENCB**, 4 salas en línea, sin zombis y sin salida al mapa (en el asalto de la M3 sí tienen las dos cosas): `encb_lobby → encb_salon1 → encb_lab1 → encb_lab2`. Banner "Objetivo: Investiga qué pasó". | `APP/domain/models/zombie/ZombieRoomCatalog.kt:193-196` |
| 6 | **Puzzle de la llave**: en `lab1` hay 5 llaves; se prueban desde el inventario en `lab2`; la buena es `LLave4`. La puerta del fondo de `lab2` no abre sin ella. | `ZombieInteriorViewModel.kt:507-510, 603-640, 870-883, 1110-1127` |
| 7 | **Segundo cómic** (`IntroPOW9..11`): Prankedy, atrapado, pide ayuda ("Me metí en un pedo y necesito tu ayuda"). Los paneles 9-11 cambian según el personaje. | ruta `story_outro`, `AppNavGraph.kt:502-528` |
| 8 | **Entrada al mapa abierto** en `MISSION1_SPAWN` (19.50102, -99.14421), junto a la ENCB. Es el checkpoint de la Misión 1. Suena la música "lugar seguro". | `setStorySpawn`, `VM/WorldMapCampaign.kt:23-69` |
| 9 | Prankedy aparece como **acompañante** y el objetivo pasa a "Lleva a Prankedy a la puerta de la ESCOM", con línea GPS verde. | `VM/WorldMapPrankedy.kt:50-79` |

Detalles que conviene saber:

- El reloj del juego empieza a las **08:00** en cada sesión y no se guarda. 1 hora de juego =
  2 minutos reales; el ciclo dura 48 min (`VM/WorldMapDayNight.kt:18-53`).
- El jugador no tiene nombre; en los diálogos es "Tú" (`Mission2.kt:184`).
- El objetivo 1, `ir_encb`, **nunca se cumple llegando**: el punto de aparición ya está dentro del
  radio que activa a Prankedy, y eso lo sustituye por el de escolta. Además su destino
  (19.4986, -99.1489) está a unos 440 m del centro de la ENCB que usan el resto de sistemas.

---

## 4. Las misiones como están implementadas

Desbloqueo en cadena (`VM/WorldMapMissionLog.kt:33-45`): M2 requiere M1, M3 requiere M2,
side1 requiere M2, side2 requiere M3. Recompensas, solo la primera vez
(`VM/WorldMapEconomy.kt:22-31`): M1 $200, M2 $300, M3 $500, side1 $150, side2 $250.

El jugador elige qué seguir desde **Opciones → Misiones** (`MissionLogDialog`), que existe en el
mapa y en interiores. Las completadas se pueden **rejugar** sin perder progreso.

### 4.1 Misión 1, "El origen del brote" (`SH/domain/models/campaign/mission1/Mission1.kt`)

| Objetivo | Cómo se cumple | Código |
|---|---|---|
| `ir_encb` | Se salta en el flujo normal (ver §3). | `Mission1.kt:41-98` |
| `escoltar_prankedy` | Llegar a 25 m de la puerta de la ESCOM con Prankedy a menos de 60 m. Dos policías persiguen y dañan a Prankedy (1★). Si Prankedy muere: misión fallida. | `VM/WorldMapCampaignPolice.kt:111-148`, `VM/WorldMapSaveGame.kt:416-440` |
| `ingresar_escom` | Cómic `IntroPOW12..15`; Prankedy dice "Ahí nos vemos" y huye; 6 policías y una multitud de 55 NPC; hay que **entrar por la puerta**. A menos de 50 m de la puerta el coche solo da reversa. Si te atrapan: pantalla **BUSTED** y misión fallida. | `WorldMapCampaignPolice.kt:151-348`, `WorldMapViewModel.kt:872-881`, `VM/WorldMapMisc.kt:45-87` |
| `buscar_pistas_escom` | Solo aparece al rejugar la M1: en partida normal la M2 arranca antes. | `AppNavGraph.kt:1018-1022` |

Al entrar a la ESCOM se completa la M1 y **se sigue la M2 automáticamente**
(`VM/WorldMapInteractions.kt:199-215`).

### 4.2 Misión 2, "El rumor" (`mission2/Mission2.kt`, `VM/WorldMapMission2.kt`)

| Fase | Qué pasa |
|---|---|
| 1 Esconderse | Dentro del lobby de la ESCOM entran 4 policías. Si te ven más de 2,5 s a menos de 120 px: misión fallida. Aguantar 35 s. |
| 2 Rumor | Dos estudiantes platican 7 líneas sobre zombis. La plática avanza si estás cerca (~18 m) y se pausa si te alejas. Está implementada **en el lobby y también en el exterior**. |
| 3 Brote | Un estudiante se convierte en zombi frente a ti, llegan 2 policías, lo someten y la radio pide refuerzos en la ENCB. |
| 4 Plática | Prankedy confiesa su rivalidad con el **Rey Grupero** por ser el "Rey de las Bromas" y te da la **lata apestosa**. Cómic `IntroPOW16..18`. |
| 5 Mochila | Edificio Principal → "Salón 2009" (`escom_salon_m2`). Lanzar la lata evacúa la clase y aparece la mochila de Prankedy. Al recogerla, el inventario pasa de 2 a 4 espacios. |

Diálogos escritos a mano en español dentro del código (`Mission2.kt:162-194`). Al reintentar se
reaparece en la ESCOM y la misión arranca de la fase 1.

### 4.3 Misión 3, "Regreso a la ENCB" (`mission3/Mission3.kt`, `VM/WorldMapMission3.kt`)

Arranca sola con el cómic `IntroPOW19..22` al volver al mapa tras la M2
(`AppNavGraph.kt:580-594`).

| Fase | Qué pasa |
|---|---|
| 1 Viaje | Ir a la ENCB; a ~100 m se arma el cordón. |
| 2 Infiltración | 6 "granaderos" (se dibujan con el sprite de policía) patrullan un anillo y 3 paparazzi merodean. Si un granadero te tiene a ~21 m más de 2,5 s: misión fallida. Prankedy te escolta. A ~38 m estalla una **zona de guerra**: 5 zombis y 4 policías de contención; si un zombi toca a Prankedy 2,5 s, Prankedy **se convierte en zombi inmortal** y te caza. |
| 3 Asalto | Al llegar al centro entras a la cadena de la ENCB, ahora con 4 zombis por sala. La evidencia (un frasco) está en `encb_lab1`; al recogerla sales al mapa a los 2,6 s. |
| 4 Final | Recompensa: **primera arma de fuego** (`hasFirearm`, habilita el modo a distancia en interiores de campaña). Cómic `IntroPOW23..24`. |

### 4.4 Secundarias (`side/SideMissions.kt`, `VM/WorldMapSideMissions.kt`)

- **side1 "Suministros médicos"**: recoger un botiquín y llevarlo a un paramédico a ~1 km.
- **side2 "Contención en Zacatenco"**: ir a una zona al oeste y matar 5 zombis reales de 35 HP.
- No guardan fase, no tienen "misión fallida" y se reinician si se dejan de seguir.

### 4.5 Cómics y arte de relleno

`IntroPOW16..30` son **placeholders** marcados "SUSTITÚYELAS" en `StoryComicCatalog.kt:96-153`.
Los assets `IntroPOW16Girl/Robot.webp` existen pero ningún código los usa.

### 4.6 Misión 4

Solo existen los cómics reservados `MISSION4_INTRO_ID` (`IntroPOW25..28`: nadie les cree, radio
médica, primera horda, una paramédica recluta) y `MISSION4_OUTRO_ID` (`IntroPOW29..30`:
evacuación, un evacuado viene mordido). No hay ruta, objetivos ni lógica.

---

## 5. Guardado y estado de la campaña

- **No usa Room.** Usa:
  - `APP/data/repository/SaveGameRepository.kt`: un JSON por ranura,
    `pow_campaign_save_<n>.json`. **7 ranuras**: 1-2 automáticas y 3-7 manuales (`:223-225`).
  - `APP/data/repository/CampaignRepository.kt`: SharedPreferences, solo guarda la escuela.
- `GameSaveData` guarda posición, vehículo, personaje, objetivo, sala interior, inventario,
  `lab1KeyFound`, fases de M2/M3, `hasFirearm`, dinero, misiones completadas y ~30 campos de
  supervivencia.
- Los NPC de misión **no se guardan**; cada fase vuelve a crear los suyos al cargar.
- Autoguardado al salir al menú, al cerrar la app o en `onPause`, solo si `inCampaign`.
- El estado de las fases vive en campos sueltos del `WorldMapViewModel`
  (`mission2Phase:408`, `mission3Phase:424`, `hasFirearm:443`, `inCampaign:1473`…).
  `CampaignManager` solo posee el registro de misiones; mover el resto ("Parte B") está pendiente
  (`VM/CampaignManager.kt:17-24`).

---

## 6. El mundo abierto: qué hay hoy

### 6.1 Arquitectura

- `VM/WorldMapViewModel.kt` (1 780 líneas, `@HiltViewModel`, vive mientras viva la Activity).
  Su `init` arranca el bucle de juego, que **sigue corriendo dentro de los interiores**.
- 7 managers con subestado: Designer, Collectibles, Combat, Wanted, TransitTeleport, Campaign y
  Survival. El `uiState` público es un `combine` de todos.
- 43 parciales `fun WorldMapViewModel.x()`. Los más grandes: `WorldMapLoot.kt` (1 203),
  `WorldMapSurvival.kt` (901), `WorldMapCombat.kt` (596), `WorldMapMission2.kt` (576).
- La IA de NPC, policía y Prankedy ya está en `:shared` (`SH/domain/models/ai/`).
- Bucle (`WorldMapViewModel.kt:710-1285`), cada 33 ms y en este orden: misión fallida congela todo
  → puertas y audio → coleccionables y objetivos de campaña → física de manejo y colisiones →
  daño por contacto → Prankedy → **un solo `when` que elige la misión activa** (escolta, M1, M2,
  M3, secundarias o policía normal) → eventos dinámicos, vida del campus, día/noche,
  supervivencia → cada 3 ticks, IA de NPC y red.

### 6.2 Render

`ME/ui/WorldMapScreen.kt` (1 664 líneas) elige la capa según el proveedor:

| Proveedor | Capa |
|---|---|
| `ISOMETRIC` (por defecto) | `SH/features/map_exterior/ui/iso/IsoWorldView.kt` |
| `OSM` | `NativeOsmMap` (osmdroid) |
| `GOOGLE_MAPS_NATIVE` | `GoogleMapLayer` |
| resto | WebView con Leaflet |

Cámara norte-arriba centrada en el jugador; zoom 22 a pie y 21 manejando. **No hay minimapa.**
Niebla de visión de NPC a 70 m.

### 6.3 Controles

- A pie: joystick; **A** correr, **B** golpe, **X** interactuar (mantener: empujar zombis),
  **Y** subir al coche (mantener: inventario).
- Manejando: **A** acelerar, **B** frenar/reversa, **X** freno de mano, **Y** bajar.
- L1/L2/R1/R2 existen como opción pero **no hacen nada** (`ME/ui/WorldMapScreenControls.kt:171-183`).

### 6.4 Sistemas

| Sistema | Estado |
|---|---|
| Caminar | Pegado a la calle salvo dentro de los campus ESCOM/ENCB y sobre landmarks. |
| Coches | 6 modelos. Robar uno ocupado da +1★; una patrulla da 5★. Colisión con edificios en `:shared`. |
| Tráfico | Ceden el paso al jugador y entre sí (`SH/domain/models/ai/CarYield.kt`, PR #210). |
| Policía | Hasta 8 patrullas, persecución A*, disparan desde 3★. Se apaga durante el apocalipsis global. |
| Prankedy | En mundo libre es **hostil** y está apagado salvo con Modo Desarrollador. En campaña es acompañante. El flujo de "contratarlo" es código muerto. |
| Vida del campus | ~10 estudiantes fijos en la ESCOM y eventos dinámicos (pláticas, persecuciones, mini-brotes). |
| Interiores | Por puertas; ver §7. |
| Dinero | +$25 por coleccionable y recompensas de misión. **Los vendedores no cobran**: curan al 100 % gratis (`WorldMapViewModel.kt:1753-1778`) **(verificado)**. |
| Supervivencia | Necesidades, infección, mochila con peso, crafteo, combustible, clima, apagones, botín en edificios. Solo en estilo Zomboid. |
| Apocalipsis global | Instancia aparte del servidor (`JOIN_INSTANCE`); el interruptor es solo de desarrollador. |
| Multijugador | Servidor `Multiplayer/server.js`: posición de jugadores, NPC del anfitrión, policía y daño. **No** se sincronizan campaña, Prankedy, vida del campus, supervivencia ni la hora. La campaña siempre es offline. |

---

## 7. Interiores y zombis

- **Motor de salas** (`APP/features/interiores/zombies/`, ~7 000 líneas, ruta
  `interiores_zombies?startRoom=<id>`): lobby de la ESCOM con 7 edificios `za_*`, campus FES,
  **Palacio Municipal de Neza**, la cadena de la ENCB, el salón de la M2 e **interiores
  procedurales** `gen_*` (isométricos, solo con supervivencia).
- **Motor simple** (`APP/features/interiores/escom/`): 10 rutas, pero **solo Béisbol y Fútbol se
  pueden alcanzar**. Las 7 de la ESCOM (auditorio, biblioteca, cafetería…) no tienen entrada.
- Metro y Metrobús tienen su propio motor (`TransitInteriorViewModel`).
- **Zombis offline**: solo aparecen si se activa la "mano" del lobby, que **solo funciona en Modo
  Desarrollador**, o en el asalto de la M3. Un jugador normal ve interiores pacíficos.
- **Zombis online**: el servidor `MultiplayerInteriores/server.js` siempre los siembra en los
  edificios, pero solo conoce las salas de ESCOM y FES (no Neza, ENCB, el salón M2 ni `gen_*`).

---

## 8. Problemas encontrados en el código

### 8.1 La Misión 3 se podía reiniciar sola (arreglado en el PR #216)

Durante el asalto de la M3 el jugador recorre la cadena de la ENCB. La llave del laboratorio ya
cuenta como encontrada desde la M1 (`initialLab1KeyFound`), así que la puerta del fondo de
`encb_lab2` estaba abierta y seguía apuntando a `EXIT_TO_STORY_OUTRO`
(`ZombieRoomCatalog.kt:196`, `ZombieInteriorViewModel.kt:654-658`). Si el jugador la cruzaba:

1. Se mostraba otra vez el cómic de Prankedy atrapado (`AppNavGraph.kt:1078-1085` → `story_outro`).
2. `story_outro` llama a `startMission1EscortCheckpoint`, que pone `mission2Phase = 0` y `mission3Phase = 0`
   (`VM/WorldMapCampaign.kt`) y cambia el objetivo `m3_*` por el de la escolta de la M1.

Se reprodujo en el emulador (`CAMPAIGN/05` §4.3). Ahora esa puerta está cerrada durante el asalto
(`CampaignRules.encbExitDoor`).

### 8.2 Otros huecos

- El objetivo `ir_encb` nunca se cumple y su coordenada no coincide con la ENCB (§3).
- Los vendedores no cobran (§6.4).
- Los botones L1/L2/R1/R2 no tienen acción.
- Los granaderos de la M3 y el paramédico de side1 se dibujan con sprites genéricos: el exterior
  no tiene ruta de render para esos personajes (`WorldMapMission3.kt:29-30`,
  `WorldMapSideMissions.kt:79-80`).
- Las puertas de la ESCOM son coordenadas provisionales (`VM/WorldMapEscom.kt:15-18`).
- `WorldMapViewModel.kt:1683-1689` aún deja trazas de depuración `POW_DBG`.
- Cadenas sin uso: `story_intro_placeholder`, `story_intro_ready`, `story_intro_school`,
  `story_intro_begin`, `story_saved_at`, `story_intro_skip`, `wm_press_x_(de)activate_zombie`.
- `WorldMapGameLoop.kt` es una lápida de 15 líneas; el bucle es miembro del VM.

---

## 9. Dónde los docs no coinciden con el código

Estos docs siguen siendo útiles, pero hay que corregirlos. Hasta entonces, **cree esta tabla**.

| Doc | Dice | El código dice |
|---|---|---|
| `CAMPAIGN/00` §3 | 5 ranuras de guardado | 7 (2 automáticas + 5 manuales) |
| `CAMPAIGN/00` §5 | Pantallas de historia en `features/main_menu/` | En `APP/features/campaign/` |
| `CAMPAIGN/00`, `01` §5 | Textos de objetivos en `res/values*/strings.xml` | En `SH/…/composeResources/values*/strings.xml` |
| `CAMPAIGN/01` §2.4 | `MainActivity` llama `setStorySpawn` y enciende a Prankedy | Lo llama `AppNavGraph` con `startMission1EscortCheckpoint`; Prankedy se enciende en el bucle |
| `CAMPAIGN/01` §2.2 | Inventario de 1 espacio | 2 por defecto, 4 tras la M2 |
| `CAMPAIGN/01` §3 | `ir_encb` se cumple llegando; `buscar_pistas_escom` sale tras la M1 | Ninguno de los dos ocurre en una partida normal |
| `CAMPAIGN/02` §1 | La M2 se sigue desde el registro | Arranca sola al completar la M1 |
| `CAMPAIGN/02` §3 | El reintento usa `maybeStartMission2Story` | Esa función no existe; se llama `startMission2Story` |
| `CAMPAIGN/02`, `03` | Assets `.png` | Son `.webp` |
| `CAMPAIGN/04` | "Pendiente Rebuild" | Ya está en el código |
| `04_MAP_EXTERIOR` | VM de ~1 426 líneas; pantalla de ~1 325 | 1 780 y 1 664 |
| `04`, `09` §9 | Proveedor por defecto OSM_WEB / CARTO_VOYAGER, no persistido | `ISOMETRIC`, persistido vía `GameStyle` |
| `04` | 9 proveedores, 6 managers | 11 proveedores, 7 managers |
| `04` | 1 min real = 1 h; ciclo de 24 min | 2 min = 1 h; ciclo de 48 min |
| `04`, `08` | Mensaje `PLAYER_ATTACK_HIT` | No existe; se usa `PLAYER_DAMAGE` |
| `04` | No menciona 29 archivos (p. ej. `WorldMapCampaignPolice`, `ObjectivesWidget`, `PlayerSkin`) | Existen |
| `03_DOMAIN_MODELS` | Modelos en `:app`, `NpcType` sin `CAT` | Están en `:shared` y existe `CAT` |
| `05`, `06` | No mencionan Neza, `gen_*`, el render isométrico ni que los zombis offline requieren Modo Desarrollador; dicen que las 7 salas simples de la ESCOM funcionan | Ver §7 |
| `08_SERVERS` | Los `server.js` no están en el repo; ~490 y ~740 líneas | Sí están; 508 y 823 líneas |
| `08_SERVERS` | El servidor lee el campo `mode` | El cliente lo manda pero el servidor no lo lee |
| `02_DATA_LAYER` | Room v8 en `:app` | Room v9 en `:shared` (8→9 añade escala a landmarks) |
| `10`, `12` | `:shared` con 101 archivos; `map_exterior` 80 archivos / 18 766 líneas | 313 archivos; `map_exterior` 103 / 24 107 |

---

## 10. Preguntas de diseño abiertas

Son decisiones del dueño. El código no las responde.

1. **Reglas de contagio.** `CAMPAIGN/00` §2 pide fijarlas y nunca se fijaron: ¿mordida o contacto?,
   ¿hay incubación?, ¿se puede infectar el jugador? El modo supervivencia ya tiene "infección" y la
   M3 convierte a Prankedy por contacto: hay que decidir si esas reglas son las canónicas.
2. **¿Supervivencia dentro de la campaña?** Hoy la campaña la reinicia al empezar, pero ambos
   comparten el mundo y el guardado lleva campos de supervivencia.
3. **Misión 4.** Los cómics de relleno proponen paramédicos y primeras hordas. Falta diseño,
   arte final y la escalada hacia el "colapso" (ejército) que pide `CAMPAIGN/00`.
4. **Prankedy.** En mundo libre es un enemigo apagado; en campaña es aliado y luego zombi. ¿Qué
   papel tiene después de la M3?
5. **Rey Grupero.** Se presenta en la M2 como rival y no vuelve a aparecer.
6. **El comienzo.** El jugador pasa por dos cómics y cuatro salas interiores antes de ver el mapa abierto,
   y el primer objetivo del mapa se salta solo. ¿Es el arranque que se quiere?
7. **Escuelas.** UNAM y UAM aparecen como "Próximamente". ¿Siguen en el plan?
8. **Economía.** Hay dinero y recompensas pero casi nada en qué gastarlo (los vendedores no cobran).
9. **Interiores muertos.** Las 7 salas simples de la ESCOM no tienen entrada: ¿se borran o se
   conectan?

---

## 11. Archivos clave para empezar

| Tema | Archivos |
|---|---|
| Entrada y navegación | `APP/AppNavGraph.kt`, `APP/MainActivity.kt`, `SH/domain/platform/PowModos.kt` |
| Pantallas de historia | `APP/features/campaign/ui/StoryModeScreen.kt`, `StoryIntroScreen.kt` |
| Guion y misiones | `SH/domain/models/campaign/` (`MissionCatalog`, `StoryComicCatalog`, `SchoolCatalog`, `mission1-3/`, `side/`) |
| Lógica de misiones | `VM/WorldMapCampaign*.kt`, `WorldMapPrankedy.kt`, `WorldMapMission2.kt`, `WorldMapMission3.kt`, `WorldMapSideMissions.kt`, `WorldMapMissionLog.kt` |
| Guardado | `VM/WorldMapSaveGame.kt`, `APP/data/repository/SaveGameRepository.kt` |
| Mundo | `VM/WorldMapViewModel.kt` (bucle en `:710-1285`), `ME/ui/WorldMapScreen.kt` |
| IA | `SH/domain/models/ai/` (`NpcAiManager*`, `PoliceManager`, `PrankedyManager`, `CarYield`) |
| Interiores | `APP/domain/models/zombie/ZombieRoomCatalog.kt`, `APP/features/interiores/zombies/` |
| Servidores | `Multiplayer/server.js`, `MultiplayerInteriores/server.js` (raíz del repo) |

Docs que siguen valiendo, con las salvedades de la §9: `MUNDO/CAMPAIGN/*` (guion),
`MUNDO/04_MAP_EXTERIOR.md`, `09_CONVENTIONS_GOTCHAS.md` (reglas obligatorias),
`10_ARQUITECTURA_SEPARACION.md`.
