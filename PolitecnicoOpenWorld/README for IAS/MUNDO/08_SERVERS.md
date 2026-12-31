# 08 · Servidores Node.js + Protocolo de red / Node.js servers + Wire protocol

**ES:** Tres servidores **independientes** `Node.js 18 + Express + ws`, todos dockerizados, todos
escuchan en contenedor **`:8080`** (`GET /status`, `WS /`). Los dos primeros comparten el mismo
`WebSocketManager` en el cliente; el del modo pelea usa su propio `SfMatchClient` (ver §3).
Comentarios en español (mantener). Validar: `node --check server.js`.
**EN:** Three **independent** `Node.js 18 + Express + ws` servers, all dockerized, all listen on
container **`:8080`** (`GET /status`, `WS /`). The first two share the client `WebSocketManager`;
the fight mode uses its own `SfMatchClient` (§3). Spanish comments (keep). Validate: `node --check server.js`.

```bash
cd Multiplayer       && docker compose up -d   # host :8080
cd MultiplayerInteriores && docker compose up -d   # host :8081 → contenedor :8080
cd MultiplayerSF     && docker compose up -d   # host :8082 → contenedor :8080 (modo pelea)
```
URLs inyectadas / injected: `BuildConfig.MULTIPLAYER_SERVER_URL`, `BuildConfig.INTERIORS_SERVER_URL`,
`BuildConfig.SF_SERVER_URL` (viva / live: `wss://politecnicoopenworld-2.onrender.com`; en iOS está fija en
`IosStreetFighterEnvironment.kt`).

> **🆕 AUTENTICACIÓN (Firebase) en los TRES servidores (`auth.js`):** cada servidor tiene un módulo
> **`auth.js`** (`initFirebaseAuth`, `verifyClient`) que verifica el **ID token de Firebase** que el
> cliente manda en el **handshake** del WebSocket (cabecera `Authorization: Bearer <token>`, o `?token=`
> de respaldo). Se pasa como opción `verifyClient` a `new WebSocket.Server({ server, verifyClient })`, así
> se valida **ANTES de aceptar** la conexión. **Modo SUAVE por defecto:** si no hay token (cliente
> anónimo) o no hay credenciales `firebase-admin`, se PERMITE la conexión; con
> `AUTH_REQUIRED=true` (env) y credenciales configuradas, se **rechaza** (401) toda conexión sin token
> válido. Credenciales por env: `FIREBASE_SERVICE_ACCOUNT` (JSON string) o `GOOGLE_APPLICATION_CREDENTIALS`
> (ruta). Al verificar, el `uid` decodificado se adjunta a `info.req.firebaseUid` y el handler
> `wss.on('connection', (ws, req) =>` lo usa como **`ws.sessionId = ws.firebaseUid || uuidv4()`** (el UID
> de Firebase reemplaza al device id como identidad del jugador). Dependencia nueva: `firebase-admin` en
> ambos `package.json`. **El cliente** adjunta el token vía `WebSocketManager` leyéndolo de
> `AuthSession.idToken` (lo publica `AuthManager` tras el login con Google). ⚠️ El de peleas (`SfMatchClient`, Android
> e iOS) NO manda token: `MultiplayerSF` se queda SIN `AUTH_REQUIRED=true`.

> **🆕 Detección de modo (3 modos) / mode detection:** el servidor debe distinguir **mapa global**,
> **interiores** y **modo zombies**. Señales del cliente: el **mundo abierto** manda `JOIN_INSTANCE`
> con `instance` `"normal"` (mapa global) o `"apocalipsis"` (zombies global). El **servidor de interiores**
> recibe un campo nuevo **`mode`** en `JOIN_ROOM`/`PLAYER_UPDATE`: `"interiores"` (lobby tranquilo) o
> `"zombies"` (edificio con horda / lobby con apocalipsis) — `ZombieGameViewModel.currentNetMode()`. Los
> `server.js` **no están en este checkout**; deben leer estas señales (instancia + `mode`) para enrutar,
> contabilizar y separar a los jugadores por modo. / Servers must tell apart global map, interiors and
> zombie mode using `JOIN_INSTANCE.instance` (open world) and the new `mode` field (interiors server).

---

> **🔀 INSTANCING (Normal vs Apocalipsis):** el mundo abierto está **sharded por `ws.instance`**
> (`"normal"` / `"apocalipsis"`). Los clientes de una instancia **no ven** a los de la otra ni sus
> NPCs/zombis. **Todo el relay y el roster van acotados por instancia:** `broadcastToOthers`,
> `broadcastToNearby` (AOI) y `broadcastToInstance(inst, msg)` filtran por `instOf(client)`; cada NPC se
> etiqueta con `instance`; el AOI/GC/cap/`SYNC_ALL_NPCS`/`MASTER_SYNC_CHECK` y la elección de Host se
> hacen **por instancia**. `broadcastAll` queda solo como compat (sin uso por-instancia). El cliente
> entra en `"normal"`; el toggle del apocalipsis envía `JOIN_INSTANCE "apocalipsis"` (y al salir
> `"normal"`), limpiando `remoteEntities` para no arrastrar el otro mundo (`WorldMapViewModel.setZombieInstance`).
> Las **hordas migratorias** las calcula el **Host** (en `NpcAiManager`, ya simula la IA), no el servidor;
> los zombis de la oleada se replican por `NPC_BATCH_UPDATE` como cualquier otro (el servidor solo relaya).

## 1) Open-world server — `Multiplayer/server.js` (~490 líneas)

**ES:** Patrón **Zone Host**: distribuye autoridad. **NO simula NPCs** (no hay pathfinding aquí); la IA
del open world vive en el cliente (`NpcAiManager`). El servidor **arbitra el rol de Host y RELAYA**.
**EN:** **Zone Host** pattern: distributes authority. It does **NOT simulate NPCs** (no pathfinding
here); open-world AI lives in the client (`NpcAiManager`). The server **arbitrates the Host role and
RELAYS**.

> **Importante — está en v3 (más allá del README):** el servidor es ahora el **DUEÑO del roster
> persistente**. Los NPCs civiles **ya no se borran** cuando su Host se desconecta: se marcan
> **huérfanos** (`ownerId=null`) pero se conservan y se reenvían (`SYNC_ALL_NPCS`) para que el Host más
> cercano los **adopte**. El GC periódico ya **no** borra por antigüedad; solo aplica un **cap duro**
> (`MAX_SERVER_NPCS=150`, evict del más viejo priorizando huérfanos). / **It's v3 (beyond the README):**
> the server now **owns a persistent roster**; civilian NPCs are **not deleted** when their Host leaves —
> they're orphaned (`ownerId=null`), kept, and re-broadcast so the nearest Host adopts them. Periodic GC
> no longer deletes by age; it only enforces a hard cap.

**Constantes / constants:**
```
PORT=8080  HOST_RADIUS=0.004  AOI_RADIUS=0.02  HOST_EVAL_MS=200
MAX_MSGS_PER_SEC=80  MAX_MSG_BYTES=8192  MAX_DAMAGE=100  MAX_SERVER_NPCS=150
```

**Funciones / functions:** `safeCoord`, `safeNum`, `safeDamage` (saneamiento), `broadcastToOthers`,
`broadcastAll`, `broadcastToNearby(senderWs, msg, ox, oy, radius)` (AOI), `enforceNpcCap`,
`orphanNpcsOf(ownerId)`, `rateLimited(ws, now)`.

**Endurecimiento v2 / v2 hardening:**
- **AOI:** `NPC_SPAWN/UPDATE/BATCH` solo a clientes dentro de `AOI_RADIUS` (~2 km) del Host emisor;
  los globales (`PLAYER_UPDATE`, `PLAYER_DAMAGE`, `NPC_DESTROY`, `DISCONNECT`, sync) van a todos.
- **Elección de Host con throttle** (`HOST_EVAL_MS` = cada 200 ms/cliente).
- **Rate-limit por socket** (ventana 1 s, `MAX_MSGS_PER_SEC`) + `MAX_MSG_BYTES`.
- **Saneamiento:** coords finitas, daño finito y acotado (`MAX_DAMAGE`). Colores como ARGB Int.
- **GC de jugadores fantasma** periódico (no solo al cerrar socket).

**Policía v3.2:** `POLICE_BATCH_UPDATE` (AOI) y `POLICE_DESTROY` (global) se **relayan sin** meterse al
roster (la policía es transitoria y por-jugador; cada cliente la purga por *staleness*).

### Protocolo open world / open-world wire protocol

| Mensaje / Message | Dir | Ámbito / Scope | Significado |
|---|---|---|---|
| `SESSION_INIT` | S→C | — | El servidor asigna `sessionId` al conectar |
| `ROLE_UPDATE` | S→C | — | Cambio de rol de Host de zona |
| `PLAYER_UPDATE` | C↔S | **global** | Pose/estado de un jugador (`MultiplayerPlayer`) |
| `PLAYER_DAMAGE` | C↔S | **global** | Daño aplicado a un jugador |
| `PLAYER_ATTACK_HIT` | C→S→C | **global** | **Melee entre jugadores:** el atacante envía `{targetId, damage}` al golpear a otro jugador en melee. El servidor reenvía solo a la víctima para que aplique `takeDamage`. |
| `NPC_SPAWN` / `NPC_UPDATE` | C↔S | AOI | NPC individual del Host |
| `NPC_BATCH_UPDATE` | C↔S | AOI | Lote de NPCs activos del Host (`MultiplayerNpc[]`, incl. health/isDying/aggroUntil) |
| `NPC_DESTROY` | C↔S | **global** | NPC eliminado (despawn/muerte) |
| `SYNC_ALL_NPCS` | S→C | global | Roster completo (reenvío para adopción) |
| `MASTER_SYNC_CHECK` | C↔S | — | Sincronización maestra periódica |
| `DISCONNECT` | C↔S | global | Jugador se va |
| `POLICE_BATCH_UPDATE` | C↔S | AOI | Patrullas/cops del jugador buscado |
| `POLICE_DESTROY` | C↔S | global | Unidad de policía eliminada |
| `JOIN_INSTANCE` | C→S | — | **Instancing:** el jugador cambia de mundo (`{instance:"normal"\|"apocalipsis"}`). El servidor lo mueve de instancia, avisa `DISCONNECT` a la vieja y le manda `SYNC_ALL_NPCS` de la nueva. **Reemplaza a `ZOMBIE_MODE_SET`** (el apocalipsis ya NO es un flag global; es la instancia en la que estás). |
| `NPC_MARKER`, `POLICE_WAYPOINT`, `POLICE_CLEAN_ALLD` | C↔S | — | Usados por el cliente (marcadores/limpieza) |

> **ES:** `MultiplayerNpc` lleva `health`, `isDying`, `aggroUntil` para que **todos** pinten barra de
> vida, muerte y sepan que el NPC embiste (y cada cliente aplique daño por contacto a SU jugador). La
> vida del jugador viaja en `PLAYER_UPDATE`. / `MultiplayerNpc` carries `health`/`isDying`/`aggroUntil`
> so every client renders health/death and applies contact damage locally; player HP rides `PLAYER_UPDATE`.

---

## 2) Zombie-minigame server — `MultiplayerInteriores/server.js` (~740 líneas)

> ⚠️ **NO confundir con el Modo Zombi Global** (apocalipsis sobre el mapa): ese vive en el servidor del
> **mundo abierto** (`Multiplayer/server.js`, instancia `"apocalipsis"` vía `JOIN_INSTANCE`, zombis como
> `NpcType.ZOMBIE` en `NPC_BATCH_UPDATE`, **hordas** calculadas por el Host). **Este** servidor
> (`MultiplayerInteriores/`) es SOLO el **minijuego de interiores** (lobby + edificios), con su propia
> conexión `INTERIORS_SERVER_URL`. Son dos sistemas separados.

**ES:** Corre la **simulación de zombis de forma autoritativa por sala** y difunde `ZOMBIE_STATE`.
Coordenadas en el cable **fraccionarias `[0,1]`** (el cliente convierte a píxeles).

> **NPCs civiles + coords server-authoritative (nuevo):** cada sala BUILDING spawnea ~6 **civiles**
> (`spawnRoom` → `st.npcs`) que **deambulan** (`fallbackWander`) y **huyen** del zombi más cercano
> (`moveToward` en dirección opuesta); si un zombi los toca (`CONTACT_FRAC`) **se convierten en zombi**
> (`st.total++`). Viajan en `ZOMBIE_STATE.npcs` (`NetInteriorNpc`); el cliente los renderiza con
> `RemotePlayerView` (figura humana, `ZombieGameState.interiorNpcs`). Además el **movimiento del jugador
> se valida en el servidor**: en `PLAYER_UPDATE`, si la posición cae en pared (`isBlocked`) se rechaza y
> se manda `PLAYER_CORRECT`. Los interiores ya estaban **instanciados por `roomId`** (separación nativa).
**EN:** Runs the **zombie simulation authoritatively per room** and broadcasts `ZOMBIE_STATE`. Wire
coords are **fractional `[0,1]`** (client converts to pixels).

**Constantes / constants:**
```
PORT=8080  LOBBY_ID='lobby_campus'  BUILDING_MATRIX=borderOnly(30,20)  LOBBY_MATRIX=borderOnly(30,30)
TICK_MS=66  ZOMBIE_SPEED_FRAC=0.006  CONTACT_FRAC=0.03  DYING_MS=1000  SKILL_DROP_CHANCE=0.45
SPAWN_MIN=0.12  SPAWN_MAX=0.30  MARGIN=0.03
FIELD_TTL_MS=250  FIELD_PRUNE_MS=1000  WANDER_RESET_MS=1200
SEPARATION_FRAC=CONTACT_FRAC*1.15  SEPARATION_PUSH=ZOMBIE_SPEED_FRAC*0.5
BUILDING_ORDER=[...7 edificios...]   EFFECTS=[...6 SkillEffect...]
```
> Las matrices por defecto son **border-only** y deben coincidir filas/cols con las del cliente
> (`ZombieRoomCatalog`) hasta reemplazarse por `collision_matrices.json` (cargado con
> `loadMatrixOverrides`). / Default matrices are border-only and must match client rows/cols.
>
> **🆕 Campus FES (`FES_ID='fes_interior'` + `fes_edificio`):** `ROOMS` incluye el campus de FES Aragón:
> el **lobby `fes_interior`** (tipo `LOBBY`, zona segura, sólo relay — `ensureRoomState` no siembra zombis
> en `LOBBY`) y el **edificio `fes_edificio`** (tipo `BUILDING`, `zombieCount=4` → el server SÍ siembra
> zombis autoritativos). Deben coincidir con `ZombieRoomCatalog` del cliente (ids, tipos, matrices
> border-only). **Patrón expandible:** para añadir UAM, replica estas dos líneas con ids `uam_*`. El
> servidor del **mundo abierto** (`Multiplayer/`) **no cambia** con esto: la transición open-world→interior
> la maneja el cliente (VM Activity-scoped mantiene conexión y coordenadas; el back stack preserva
> `world_map`), así que al salir del interior vuelves al mismo punto.

### IA de zombis v2 / zombie AI v2

**ES:** Por cada jugador objetivo se computa **UN campo de flujo de Dijkstra** (distancia-al-jugador
sobre toda la matriz) que **comparten todos** los zombis que persiguen a ese jugador, cacheado
`FIELD_TTL_MS` (250 ms) con un `MinHeap` binario. Cada zombi:
**EN:** Per target player, **ONE Dijkstra flow-field** (distance-to-player over the whole matrix) is
computed and **shared by all** zombies chasing that player, cached `FIELD_TTL_MS` via a binary
`MinHeap`. Each zombie:

```
stepZombie(z, target, def, st, now):
  1. LOS directo (hasLineOfSight) → moveToward en línea recta (suave, sin lookup de campo).
  2. si no → gradiente del campo: getField(...) → gradientTarget(...) → moveToward al centro de la celda cuesta abajo.
  3. si no hay campo finito ni LOS → fallbackWander (deambular, re-elige rumbo cada WANDER_RESET_MS).
  + separationNudge: empuja zombis cercanos (<SEPARATION_FRAC) para que no se apilen.
```
Funciones núcleo / core: `borderOnly`, `loadMatrixOverrides`, `makeRoomDef`, `zoneOf`, `clampFrac`,
`safeFrac`, `safeDamage`, 🆕 `isSolidCell` (**2026-07-10: `'#'` Y `'^'` bloquean — paridad de
oclusión con el cliente**; antes el server solo bloqueaba `'#'` y los zombis online atravesaban
los objetos `'^'`), `isBlocked`, `isCellBlocked` (ambos delegan en `isSolidCell`), `cellOf`,
`cellCenterFrac`, `nearestWalkable`,
`class MinHeap`, `buildFlowField(def, goalCell)` (Dijkstra 8-conn sin corte de esquina),
`getField(st, def, goalCell, now)` (cache+TTL), `gradientTarget(field, def, zCell, tx, ty)`,
`hasLineOfSight(def, ax, ay, bx, by)`, `moveToward`, `fallbackWander`, `separationNudge`, `stepZombie`,
`nearestPlayer`, `spawnAround`, `spawnRoom`, `ensureRoomState`, `buildStatePayload`, `broadcastRoomState`,
`zombieTick` (loop cada `TICK_MS`), `sendRoomSnapshot`, `broadcastToRoom`.

**ES:** El estado de IA (wander, etc.) vive en **campos NO serializados**; el formato `ZOMBIE_STATE` en
el cable **no cambia**. / AI state lives in non-serialized fields; the `ZOMBIE_STATE` wire format is unchanged.

### Protocolo zombi / zombie wire protocol

| Mensaje / Message | Dir | Significado |
|---|---|---|
| `SESSION_INIT` | S→C | Asigna `sessionId` |
| `JOIN_ROOM` | C→S | Entrar a una sala (`roomId`, `displayName`, `x`, `y`, **`mode`**) |
| `ROOM_SNAPSHOT` | S→C | Estado inicial de la sala al unirse |
| `PLAYER_UPDATE` | C↔S | Pose del jugador (x,y **fraccionarios**, action, facing, health, **`mode`**) |
| `PLAYER_LEFT_ROOM` | S→C | Otro jugador salió |
| `ZOMBIE_STATE` | S→C | **Autoritativo:** lista de `NetZombie` + `NetItem` + **`NetInteriorNpc[]` (civiles)** + `totalZombies` |
| `PLAYER_CORRECT` | S→C | **Coords server-authoritative:** el servidor rechazó una posición dentro de pared (validó contra la matriz de la sala con `isBlocked`) y manda la posición válida `{x,y}` (fracción) para que el cliente ajuste al jugador |
| `ZOMBIE_DAMAGE` | C→S | El cliente PIDE daño a un zombi (`zombieId`, `damage`) |
| `ITEM_PICKUP` | C→S | El cliente PIDE recoger un item (`itemId`) |
| `ITEM_GRANTED` | S→C | Item concedido (`effect`) |
| `ROOM_CLEARED` | S→C | Edificio despejado (`cleared`) |

> Coordenadas de jugador y zombi/item son **fraccionarias [0,1]** en este servidor. El cliente las
> convierte a píxeles de la `ZombieRoom` actual. / Player and zombie/item coords are fractional here;
> client co

---

## 3) Servidor 1v1 del modo pelea "TITULACIÓN POR COMBATE" — `MultiplayerSF/server.js` (~340 líneas)

**ES:** **RELAY PURO** (tercer servidor; mismo patrón `Dockerfile`/`auth.js` modo suave/`GET /status`
para warmup): NO simula la pelea — cada cliente simula a SU peleador y el DAÑO lo aplica el RECEPTOR.
Protocolo completo, decisiones de autoridad, riesgos y deploy GRATIS en Render: **`AUDIT_SF_MULTIPLAYER.md`**.
Resumen: salas por código de 4 letras (`CREATE_ROOM`/`JOIN_ROOM`), **SALA PÚBLICA** (`publicQueue`:
`QUICK_MATCH` empareja al llegar el 2º — el que esperaba es p1/anfitrión —, `CANCEL_QUEUE`, `QUEUED`),
resumen de partidas `LIST_ROOMS` → `ROOMS_LIST{rooms:[{code,players,phase}], queue}`, selección de
personaje/mapa, countdown 3-2-1, `PLAYER_STATE`/`PLAYER_DAMAGE` (siempre al rival del emisor),
`MATCH_ENDED`, revancha BILATERAL y victoria por abandono. Salas expiran a 5 min sin actividad
(cualquier mensaje en sala refresca `lastActivityMs`). 🆕 (2026-07-15) el cliente en LISTA DE ESPERA
re-pide `LIST_ROOMS` cada 5 s y pinta las salas en `waiting` como **tarjetas tocables** (tocar una pide permiso al
anfitrión con `REQUEST_JOIN`, ver abajo); el server saca al ws de la cola en `JOIN_ROOM`/`CREATE_ROOM` y el
matchmaker poda de la cola a quien ya está en sala (`!wsToRoom.has(w)`) para no emparejar doble.
Cliente Kotlin, el mismo en Android e iOS (`:shared`): `features/streetfighter/data/SfMatchClient.kt` (WebSocket de
Ktor, ping 20 s, HEARTBEAT 45 s, `warmup` ≤90 s).
🆕 (2026-07-15b) **Lobby con APROBACIÓN (estilo AoE2):** tocar una sala de la lista SOLICITA unirse:
`REQUEST_JOIN{code}` → `JOIN_REQUESTED` al host → `RESPOND_JOIN{accept}` → aceptar reusa
`ROOM_JOINED`/`OPPONENT_JOINED`; rechazo/lleno = `JOIN_REJECTED{message}` (soft; el invitado re-encola
con `QUICK_MATCH`) y `JOIN_REQUEST_CANCELLED` si el solicitante se desconecta (`room.pendingJoin`,
UNA solicitud a la vez). Unirse por CÓDIGO sigue directo. 🆕 Además existe, solo en Android, un transporte
**BLUETOOTH local SIN servidor** (`SfBtClient` vía la interfaz común `SfNetTransport`): mismos
mensajes JSON sobre RFCOMM; el HOST genera localmente lo que aquí manda el relay. Ver
`AUDIT_SF_MULTIPLAYER.md` (banner "SESIÓN 3b").
🆕 (2026-07-16) **RONDAS mejor-de-3:** mensaje nuevo **`ROUND_ENDED{winner}`** (relay puro a
AMBOS, NO toca la fase — la pelea sigue); `MATCH_ENDED` queda solo para el combate decidido
(2 rondas). ⚠️ Requiere redeploy. Y **tercer transporte local: Servidor LAN** (`SfLanClient` en
Android, `IosSfLanClient` en iOS desde la 1.0.1; TCP puerto fijo 47645, unirse por IP del host; iOS declara el
permiso de red local). Solo Android encuentra salas por su cuenta (`SfLanDiscovery`, UDP 47646). El protocolo común
de BT y LAN está en `SfLocalPeer` (en Android, a través de `SfStreamPeer`; mismos mensajes JSON sin server).
🆕 (2026-07-16b, SESIÓN 4) **BUGFIX crítico del relay:** el reenvío de `PLAYER_STATE` era
`{ type: 'OPPONENT_STATE', ...msg }` — el spread DESPUÉS del type lo sobrescribía con
'PLAYER_STATE' y el cliente ignoraba el snapshot (rival CONGELADO en online; BT/LAN no lo
sufrían: `SfStreamPeer` usa `msg.copy`). Corregido a `{ ...msg, type: 'OPPONENT_STATE' }`.
**Regla: en relays con spread, el `type` nuevo va SIEMPRE al FINAL.** Además `PLAYER_STATE`
ganó el campo opcional `timer` (sincronía del reloj: solo lo manda el HOST; pasa por el
spread sin tocar el server). Sale en el 1er deploy.
**EN:** 🆕 AoE2-style approval lobby (`REQUEST_JOIN`/`RESPOND_JOIN`/`JOIN_REJECTED`, one pending
request per room; code join stays direct), serverless local **Bluetooth transport**
(`SfBtClient`, Android only) and 🆕 **LAN server transport** (`SfLanClient` on Android, `IosSfLanClient` on iOS; fixed
TCP port 47645, join by the host's IP; only Android auto-discovers LAN rooms) — both share the `SfLocalPeer` protocol
base (same JSON messages over a stream).
🆕 Best-of-3 **rounds**: new `ROUND_ENDED` relay message (doesn't touch room phase); redeploy needed.
**EN:** Pure-relay 1v1 fight-mode server (3rd server, same Docker/auth/warmup pattern); it does NOT
simulate the fight (each client simulates its own fighter; the RECEIVER applies incoming damage). Full
protocol + free Render deploy: `AUDIT_SF_MULTIPLAYER.md`. 4-letter code rooms + public queue
(quick match) + room list; 🆕 the waiting-list client polls `LIST_ROOMS` every 5 s and shows `waiting`
rooms as tappable cards (tapping one asks the host to approve); the server dequeues on `JOIN_ROOM`/`CREATE_ROOM` and skips
queued players already in a room. Kotlin client: `SfMatchClient.kt`.

---

## 4) CI/CD Android → Play Store (GitHub Actions) — `.github/workflows/android-release.yml`

Dos disparadores:
- **PR mergeado a `main`** → build **APK debug** + GitHub Release (`debug-latest`). [flujo original]
- **PR MERGEADO a `main`** → build **AAB firmado** (`:app:bundleRelease`) → subida a **PRUEBA CERRADA** de Play
  Store (track `alpha`) con la action `r0adkll/upload-google-play`. (Antes era "al aprobar"; se cambió a "al mergear":
  así solo llega a testers el código que SÍ entró a `main`, no un PR aprobado pero sin mergear.)
  Con la etiqueta **`manual-play-upload`** en el PR (ponla ANTES de unir), el AAB queda solo como artefacto: no se sube
  a Play ni cambia `versionName`. `iOS` e `iOS-Release` solo clasifican; ningún workflow las lee.

La firma de release vive en `app/build.gradle.kts` (`signingConfigs.release`) y lee keystore + credenciales de
**variables de entorno** (en CI = GitHub Secrets). Si las env NO están (build local), el release queda sin firmar y
todo lo demás compila igual. El `versionCode` se controla A MANO en `build.gradle.kts` (hoy = 10); súbelo en CADA PR de release (10 → 11 → …). Debe ser SIEMPRE mayor que el último subido a Play.

### GitHub Secrets requeridos
Repo en el navegador → **Settings** → **Secrets and variables** → **Actions** → **New repository secret**:

| Secret | Qué es | Cómo obtenerlo |
|---|---|---|
| `MAPS_API_KEY` | (ya existe) API key de Google Maps | Google Cloud Console |
| `RELEASE_KEYSTORE_BASE64` | `llave_pow.jks` en **base64** (la .jks NUNCA se commitea) | PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("llave_pow.jks")) > ks.b64.txt` → pega TODO el contenido del .txt |
| `RELEASE_STORE_PASSWORD` | Password del keystore | el que pusiste al crear la .jks |
| `RELEASE_KEY_ALIAS` | Alias de la clave | el alias de la .jks |
| `RELEASE_KEY_PASSWORD` | Password de la clave (alias) | el de la .jks |
| `PLAY_SERVICE_ACCOUNT_JSON` | JSON (texto plano) de la **cuenta de servicio** de Play | Play Console → Setup → API access → service account en Google Cloud → descargar JSON; permiso "Release to testing tracks" |
| `GOOGLE_SERVICES_JSON` (opcional) | `google-services.json` en **base64** (habilita Firebase/multijugador en el build) | base64 del archivo |

### Caveats (Play Store)
- El **primer** release de un track se crea **a mano** una vez en Play Console (ya hecho: la app está en producción/prueba cerrada). La API ya puede subir a la pista existente.
- La service account necesita permiso **"Release apps to testing tracks"**.
- `versionCode` SIEMPRE mayor que el último subido a Play (va a mano en `build.gradle.kts`, hoy = 11, con override por env `APP_VERSION_CODE`); súbelo en cada PR de release.
- Si tu pista cerrada tiene **nombre propio** (no "alpha"), cámbialo en `tracks:` del workflow.
- ⚠️ **El workflow nuevo debe estar EN `main`** para que dispare en merges futuros (como cualquier cambio de workflow):
  mergéalo una vez y a partir de ahí cada PR mergeado a `main` sube su AAB. **Recuerda subir el `versionCode` en cada PR**
  que quieras publicar; si mergeas sin subirlo, el job de Play falla por versionCode duplicado (el APK debug sí se genera).
- 🆕 (2026-07-15) **`gradle-version: wrapper` en los 3 jobs** (gate + release + playstore): usa la versión de
  `gradle-wrapper.properties`. El pin fijo `"9.4.1"` rompió el CI cuando el repo subió a AGP 9.3.0 + Gradle 9.5.0
  (AGP 9.3 exige Gradle ≥ 9.5) — NO volver a fijar la versión a mano. En el gate, el unzip de detekt lleva `-o`
  (su zip trae entradas duplicadas; el prompt interactivo moría con EOF → exit 1).

### 🔑 Firebase · huellas SHA (Play App Signing + cambiar de PC) — PENDIENTE del dueño
El login con Google (Firebase Auth) valida la firma del APK contra las huellas registradas en Firebase.
Hay que registrar **TODAS** estas huellas en **Firebase Console → Project settings → General → app Android
(`ovh.gabrielhuav.pow`) → "Add fingerprint"** (SHA-1 **y** SHA-256 de cada una):

1. **La clave de FIRMA DE PLAY (App Signing)** — ⚠️ la más importante y la que faltaba: Play RE-FIRMA el AAB
   con su propia clave, así que los builds instalados desde la prueba cerrada NO llevan tu firma de upload.
   Cópialas de **Play Console → (tu app) → Setup → App integrity → App signing → "App signing key
   certificate"** (SHA-1 y SHA-256). Sin esto, el login con Google FALLA en los builds bajados de Play.
2. **Tu clave de UPLOAD/release** (`llave_pow.jks`): `keytool -list -v -keystore llave_pow.jks -alias <alias>`.
3. **El debug.keystore de CADA PC de desarrollo** (cada máquina genera el suyo en `%USERPROFILE%\.android\`):
   `keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android`.
   Alternativa al cambiar de PC: copiar el `debug.keystore` viejo a la máquina nueva (misma huella, cero altas).

Tras agregar huellas: **re-descargar `google-services.json`** desde Firebase, reemplazar `app/google-services.json`
local y actualizar el secret `GOOGLE_SERVICES_JSON` (base64) — el json incluye los certificate_hash.
