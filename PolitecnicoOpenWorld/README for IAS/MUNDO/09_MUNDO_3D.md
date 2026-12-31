# 09 · Mundo 3D (estilo PS1)

> **Para qué.** Cómo está hecho el mundo abierto en 3D de Android, qué no hay que romper y cómo regenerar sus archivos.
> Nació el 2026-12-31 a petición del dueño: «jugarlo en 3ra persona tipo China Wars y también en primera persona», con
> aspecto PS1, elementos mexicanos, muy ligero para gama baja y apareciendo en la UAM Azcapotzalco.

## 1. Qué es

- **Una vista más del mismo juego**, no otro juego. Usa el mismo `WorldMapViewModel` y `WorldMapState` (latitud y longitud):
  tráfico, policía, campaña, coleccionables e interiores corren igual que en los mapas 2D.
- Se elige con `GameStyle.MUNDO_3D` → `MapProvider.WORLD_3D`. Es el estilo de fábrica; quien ya había elegido otro lo conserva.
  El modo supervivencia no existe en este estilo.
- Tres cámaras con el botón **Vista**: tercera persona, primera persona y desde arriba (como *Chinatown Wars*). Se recuerda la última.
- El jugador aparece en la plaza de la UAM Azcapotzalco (`Inicio3d`). Los otros estilos siguen apareciendo en ESCOM.

## 2. De los datos a la pantalla

1. `Recursos3d` lee `assets/WORLD3D/` una sola vez: campus horneado, kit de coches y objetos, y personajes.
2. `PaqueteCalles` trae las calles y edificios reales de la zona (OpenStreetMap). Fuera de ella se usan las calles de internet.
3. `CiudadPlan` reparte lotes, comercios, postes, puestos y árboles junto a las calles, y rellena el centro de las manzanas.
   Es **determinista**: la misma zona siempre queda igual.
4. `CiudadMallas` convierte cada zona de 64 × 64 m en una malla, en segundo plano. `Motor3d` las encola.
5. `Render3d` (hilo de OpenGL) sube pocas mallas por cuadro y dibuja: actores → sólidos → suelo → recortes → cielo → luces.
   Todo va a una imagen chica que se amplía sin suavizar por un número entero: de ahí el aspecto PS1.
6. `Escena3d` suaviza las posiciones del juego (llegan cada 33–100 ms) y elige pose y modelo.
7. `WorldMap3d.kt` es la única parte del ViewModel que sabe de 3D: velocidades, choques, población y compuerta de carga.

| Archivo | Qué contiene |
|---|---|
| `shared/.../world3d/AtlasPs1.kt` | Nombres de las celdas del atlas y capas de dibujo |
| `shared/.../world3d/Malla3d.kt` | Constructor de mallas (16 bytes por vértice) |
| `shared/.../world3d/PaqueteP3d.kt` | Lector del formato `.p3d` |
| `shared/.../world3d/CiudadPlan.kt`, `CiudadMallas.kt` | Qué se pone en la ciudad y cómo se dibuja |
| `shared/.../world3d/CalleViva.kt` | Gente de los puestos, cosas sólidas de la banqueta y cuáles tumba un coche |
| `shared/.../world3d/Camara3d.kt`, `Escena3d.kt`, `Animacion3d.kt`, `Ambiente3d.kt` | Cámaras, actores, poses, hora del día y calidad |
| `shared/.../world3d/Movimiento3d.kt` | Velocidades reales a pie y en coche |
| `app/.../world3d/Motor3d.kt`, `Render3d.kt`, `Sombreadores3d.kt` | Carga en segundo plano, dibujo y sombreadores |
| `app/.../world3d/Hud3d.kt`, `Cabina3d.kt`, `MundoVista3d.kt` | Minimapa y botones, interior del coche, vista de Compose |
| `app/.../viewmodel/WorldMap3d.kt` | Conexión con el juego |

### La calle viva

- **Plazas.** `CiudadPlan.plaza` arma una frente a cada puerta peatonal de un campus (kiosco, papel picado, puestos, sonidero) y
  otra en cada parque grande donde quepa. Afuera de la puerta van los puestos de comida; en las canchas, porterías o canastas.
- **Vecinos (`Vecino3d`).** Quien atiende, come, baila, juega o pasea. **No son NPC del juego:** existen solo en el dibujo, cerca
  del jugador, y no viajan por la red en multijugador. Corren si les echan el coche encima; atropellarlos sube la búsqueda
  (`Escena3d.atropellos`). Quién atiende qué está en la tabla `OFICIOS`.
- **Bultos (`Bultos3d`).** Postes, troncos y puestos son círculos sólidos **solo para el jugador**. La demás gente conserva su
  línea y los rodea al dibujarse (`rodeo`), siempre por el lado de la calle.
- **Lo que se tumba (`DERRIBABLES`).** Botes, letreros y puestos vuelan al pasarles el coche encima (`Motor3d.derribar`): se marca
  el objeto, se rehace la malla de su zona con una `revision` más alta y `Resto3d` anima el vuelo. Se levantan solos después de
  40 s, si el jugador está a más de 130 m. Un modelo nuevo de banqueta se agrega a `FORMAS` y, si es ligero, a `DERRIBABLES`.

### Sonido
Solo en 3D; los mapas planos suenan como siempre. `ReglasSonido3d.kt` y `MezclaSonido3d.kt` (`:shared`, puras) deciden qué se oye y
`Sonido3d.kt` lo reproduce unas diez veces por segundo con su propio `SoundPool`: motor que sube de tono con la velocidad, los 3 coches en
marcha más cercanos por distancia y lado, choque, derrape, puerta y ambiente de calle. Calla al salir del mundo, en pausa y en segundo plano.
- **Agregar uno:** el archivo en `assets/AUDIO/MUNDO3D/` y una línea en `SonidoMundo3d`; cuándo suena va en `MezclaSonido3d`.
  `SonidosMundo3dTest` falla si sobra un archivo o la carpeta pasa de 250 KB: ese tope se sube a propósito.
- OGG Vorbis mono a 22 050 Hz: `SoundPool` corta a 1 MB ya decodificado (unos 23 s a ese ritmo).
- Suelto: `ffmpeg -i x.wav -ac 1 -ar 22050 -c:a libvorbis -q:a 3 -map_metadata -1 -bitexact x.ogg`. Bucle de N muestras de salida, para que
  empalme: `ffmpeg -stream_loop 2 -i x.wav -af "aresample=22050,atrim=start_sample=N:end_sample=2N,asetpts=PTS-STARTPTS" -ac 1 …`

## 3. Medidas y convenciones

- **Ejes:** x = este, y = arriba, z = **sur**. Metros desde `lat0`/`lon0`. **Rumbo** en radianes: 0 = norte, + hacia el este.
  En los `.p3d` el yaw va en grados con 0 = sur y 90 = este, o sea `rumbo = 180 − yaw`.
- **Alturas:** calle 0, banqueta y campus 0.12, terreno −0.04.
- **Vértice (16 bytes):** x, y, z, w en int16 · u, v en uint16 · rgba en 8 bits. `rgb` = color × sol ya calculado; `a` = luz de
  farol de noche. `w`: 0 normal, 1 cristal que se enciende, 2 siempre encendido de noche, 3 se mece; en modelos es el hueso.
- **Capas:** `SUELO, MARCAS, SOLIDO, RECORTE, LUZ, DETALLE, LEJOS`. `DETALLE` solo se dibuja de cerca y `LEJOS` es su versión
  simple, que se dibuja justo donde el detalle ya no.
- **Coches:** son los de `carros/` de Salones IPN/UAM; allá se dibujan y aquí solo se importan (`FLOTA` en `importar_coches.mjs` dice
  cuáles). Cada uno trae malla sencilla (~600 triángulos) y `_fino` (~3000), que `Render3d.modeloDe` usa solo de cerca. La moto, el
  mototaxi, la bici y el triciclo siguen en `kit_vehiculos.mjs`. `CochesKitTest` revisa que no falte ninguno.
- **Huesos:** persona 0 cadera, 1 cabeza, 2–5 brazos, 6–9 piernas. Coche 0 fijo, 1 pintura, 2–3 ejes, 4 faros, 5 calaveras,
  6–7 torreta.
- **Atlas:** el archivo mide 4096 × 2048 (celdas de 256 px), pero el código cuenta en 2048 × 1024 y 128 px: las coordenadas son
  proporcionales. ALTA lo lee entero, MEDIA a la mitad y BAJA a la cuarta parte (`Calidad3d.reduccion`). Alfa 0 = hueco, 255 = sólido, 191 = cristal que se enciende de noche.

## 4. Presupuesto

| | BAJA | MEDIA | ALTA |
|---|---|---|---|
| Líneas de la imagen interna | 240 | 300 | 400 |
| Distancia / detalle (m) | 150 / 45 | 220 / 75 | 320 / 110 |
| Personas / coches | 18 / 14 | 30 / 24 | 48 / 36 |
| Fotogramas por segundo | 30 | 30 | 60 |

`Calidad3d.paraEquipo` elige por memoria y núcleos; si el teléfono no llega al ritmo, `Motor3d.medido` baja un nivel solo.
Una zona no debe pasar de **9 000 triángulos** (`CiudadRealTest`). En el paquete de la tienda el 3D ocupa unos 2,8 MB.

## 5. Lo que no hay que romper

- **Nada de 3D se carga hasta abrir el mundo** (`Estado3d.abierto`): el juego corre desde el menú y quien solo pelea no debe
  pagar esa memoria. Las calles incluidas sí se leen, porque el tráfico las usa y pesan poco.
- **Las velocidades de los mapas 2D son irreales** (el coche va a unos 200 km/h). En 3D se usan metros por segundo y factores
  `ESCALA_A_PIE` y `ESCALA_PATRULLA`. Todo personaje nuevo que se mueva por grados debe multiplicarse por `pasoNpc`.
- **El 3D no pega al jugador a la calle.** Camina libre y choca con lo que se dibuja: `refrescarChoques3d` suma casas y campus
  a `exteriorCollisions` con el prefijo `Mundo3d.PREFIJO`, y los quita al cambiar de mapa.
- **Los campos que poseen los managers no se escriben con `_uiState.update`** (ver doc 09).
- **Sombreadores:** el visor de PC usa los mismos. Si cambian `Sombreadores3d.kt` o `Ambiente3d.kt`, corre
  `node tools/mundo3d/visor/generar.mjs`.
- **Hilos:** el renderer solo lee; las mallas llegan por `Motor3d.listas` con su versión y las viejas se descartan.

## 6. Regenerar los archivos (`tools/mundo3d/`)

| Archivo | Cómo |
|---|---|
| `atlas.webp` | `python -B atlas_ps1.py --sin-cielo` (celdas pintadas de 128 px, ≈1 min) y luego `python atlas_gpt.py`, que les pone encima el arte de `celdas_gpt/` a 256 px. Con `--importar` toma piezas nuevas de `fuentes_gpt/` |
| `fachadas.webp` | La escribe el mismo `atlas_gpt.py`: segunda textura, con las 128 fachadas de la lista `fachadas` de `celdas.json`. Solo la usa la ciudad que arma el juego (`Capa.FACHADA`); los `.p3d` nunca apuntan aquí |
| `cielo.webp` | `python -B atlas_ps1.py --solo-cielo` |
| `kit.p3d` | `node kit.mjs` |
| `tools/mundo3d/coches_salones.json.gz` | `node importar_coches.mjs <carpeta de Salones>` y luego `node kit.mjs` |
| `personajes.p3d`, `personajes.webp` | `python -B personajes.py` y `node personajes.mjs` |
| `uam_azc.p3d` | `node hornear_campus.mjs uam_azc --fuente <carpeta>` con `campus/uam_azc.json`, desde el modelo de Salones UAM |
| `escom.p3d` | `node hornear_escom.mjs --fuente <carpeta>`, desde `Salones-IPN/campus-escom` |
| `calles_uam_azc.json`, `calles_escom.json` | `node empaquetar_calles.mjs` con datos de Overpass y la red de caminos del campus |

Todos los `.p3d` se guardan como **P3D2**: cada malla por diferencias, para que el APK comprimido pese la mitad. `compactar.mjs`
convierte uno viejo y a los campus les pone la luz de las ventanas en el piso. Lo leen `PaqueteP3d.kt`, `p3d.mjs` y `visor/ligero.js`.

Los textos, marcas y letreros son **parodias propias**; nada de logotipos reales (doc 15).

**Verlo en la PC sin teléfono:** sirve la carpeta del proyecto en `127.0.0.1` y abre `tools/mundo3d/visor/index.html`. Para ver
la ciudad, expórtala con `CiudadRealTest` y `-Dmundo3d.exportar=tools/mundo3d/salida/ciudad.p3d`. Parámetros: `x`, `z`,
`rumbo`, `vista`, `hora`, `coche` y `campus=escom`. `visor.hoja([[x,z,rumbo,vista,hora],…], columnas)` dibuja varias vistas juntas.

**Verlo en el teléfono (solo depuración):** escenario `mundo3d` de `WorldMapDebugScenarios.kt`, con `vista`, `hora`, `x`, `z`,
`mirar`, `coche`, `estrellas` y `calidad` (`baja`, `media` o `alta`, para medir gama baja en cualquier teléfono).

## 7. Agregar otro campus

1. Hornea el modelo de Salones con su configuración en `tools/mundo3d/campus/` y deja el `.p3d` en `assets/WORLD3D/`.
2. Agrégalo a la lista `CAMPUS` de `Recursos3d`. El cargador lo coloca por su `lat0`/`lon0`.
3. Empaqueta sus calles y súmalas en `PaqueteCalles.incluidos`: sin eso esa zona necesita internet.
4. Revisa el peso del paquete (doc 13) y agrega una prueba como `CiudadRealTest`.

## 8. Lo que comparten las tres apps

El motor web (`tools/mundo3d/visor/ligero.js`), el formato `.p3d`, el atlas y los sombreadores también dibujarán la **vista
ligera** (sin terminar, ver [fases](10_FASES_MUNDO_3D.md)) de los mapas de Salones UAM y Salones IPN (carpeta `mundo-ligero/`, idéntica en esos dos repositorios). La fuente es
POW: se cambia aquí y allá se copia con su `actualizar.mjs`. La movilidad y las reglas del juego no se comparten.

## Puertas de los edificios
`puertas.mjs` → cabecera `puertas` → `Mundo3d.puertas` → `puertas3d()` / `entrarPorPuerta3d()` en `WorldMap3d.kt`. Las mallas P3D2 las
deshace `CompactoP3d.kt`. En `commonMain`, `@Volatile` necesita `import kotlin.concurrent.Volatile`: sin él Android compila y iOS no.
