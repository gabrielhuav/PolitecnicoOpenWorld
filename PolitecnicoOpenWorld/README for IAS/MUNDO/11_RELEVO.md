# 11 · Relevo: cómo seguir el mundo 3D sin perder nada

> Para el agente que continúe (ChatGPT u otro). **Empieza solo cuando el dueño te lo diga**: mientras Claude trabaja en el código, dos
> agentes escribiendo a la vez se pisan. Lee antes [`09_MUNDO_3D.md`](09_MUNDO_3D.md) y [`10_FASES_MUNDO_3D.md`](10_FASES_MUNDO_3D.md).

## Dónde
- Carpeta: esta misma copia de trabajo (`.claude/worktrees/fix-campana-hito0-salon2009-escolta-6ee21e/PolitecnicoOpenWorld`).
- Rama `claude/fix-campana-hito0-salon2009-escolta-6ee21e`, **PR #216, el único abierto**. Todo va ahí; no abras otro ni otra rama.

## Lo que no se hace
- No unir ni empujar a `main`. No crear clones ni worktrees. No usar `git stash` a secas.
- No tocar `account-deletion.html`, `PLAYSTORE_formulario_seguridad_datos.md`, `policy_en_es.html`, la versión de Android ni
  `distribution/whatsnew/`. No quitar la etiqueta `manual-play-upload` del PR.
- En el teléfono solo se instala la copia `ovh.gabrielhuav.pow.prueba`. **Nunca** `ovh.gabrielhuav.pow` (partidas del dueño) ni las apps
  de Salones. No sobrescribir las partidas guardadas 1 y 3.
- No subir ni publicar las ramas `feature/mundo-ligero` de Salones: falta permiso del dueño.
- Las decisiones de diseño son del dueño: se le dan opciones con una recomendación.

## Ciclo de trabajo
1. `bash tools/mundo3d/telefono/pow.sh todo` (pruebas + detekt + APK de prueba). Debe terminar en 0 y 0.
2. `… pow.sh instalar` (el dueño toca «Instalar»), `abrir`, `esc …`, `foto <nombre>`, `log`. Mira la foto antes de dar algo por bueno.
   La pantalla del Xiaomi se dejó siempre encendida con el cable (`svc power stayon true`; antes estaba apagado). Si está bloqueado, solo
   el dueño puede desbloquearlo.
3. Documenta aquí o en el 10, commit en la rama y push. Comentarios del código en español.

## Qué sigue, en orden
0. **El campus debe verse como en Salones y seguir sus cambios** (petición del dueño, 31 dic; es lo primero). Hoy no se parece porque
   `hornear_campus.mjs` y `hornear_escom.mjs` **rehacen** el mapa en vez de conservarlo:
   - Los modelos de Salones traen 447 906 triángulos (ESCOM) y 592 095 (UAM Azcapotzalco); a ESCOM le quedan 98 959.
   - `hornear_escom.mjs` descarta grupos completos a propósito (`FUERA`): el aparejo del adoquín de la explanada, la barda, la vegetación y
     los accesos. Por eso la explanada es ladrillo liso.
   - Cada bola de follaje de un árbol especial se cambia por un árbol entero a esa altura: se ven **troncos flotando** en la explanada.
   - Plan: un solo importador para cualquier plantel que conserve forma, color y posición, y que se vuelva a correr cuando Salones cambie
     (Salones IPN tuvo 119 commits en 7 días). Los repositorios de Salones son de **solo lectura**: se leen de `origin/main`.
   - Hay un estudio y un diseño completos, sin crítica final, en `tools/mundo3d/salida/estudio_mapa/estudio.md` (solo en la PC del dueño).
   - Comparación de la que se parte: `tools/mundo3d/salida/respaldo_guiones/fotos/antes.jpg` (solo en la PC del dueño).
0b. **Fallas que hacían lento el mundo**: corregidas el 31 dic (`NpcAiManager.kt`, `NpcSeparation.kt`, `VehicleCollisionGeometry.kt`,
   `WorldMapMovement.kt`, `WorldMapViewModel.kt`) y con pruebas en `NpcAiManagerReglasTest`. **Falta medirlas en el teléfono**, caminando y
   manejando lejos. Si aún hay tirones, lo siguiente es partir `BarrierIndex` en bloques de ~32.
0c. **El arte de GPT debe pesar poco sin que se note** (petición del dueño): comparar niveles de WebP en el teléfono, quedarse con el más ligero
   que se vea igual y poner un tope de peso por lote. Los originales no van en el paquete.
   Medido el 31 dic con `atlas.webp` + `fachadas.webp` (una por celda, contra el original): q90 6.0 MB, **q85 4.5 MB**, q80 3.6 MB, q75 3.0 MB.
   Se queda q85: a ojo no se distingue; bajar a q75 ahorra 1.5 MB y ya ensucia las letras finas.
0d. **Interiores en 3D** (petición del dueño, 31 dic). Los de ahora no le gustaron porque siguen siendo tipo 2D: se deben poder recorrer en 3D
   como la calle, partiendo del arte que ya hay (`assets/INTERIORS/` y las 80 piezas `T09` del pedido 02) y generando lo que falte de dentro.
   **No empezar hasta que el dueño avise que Salones IPN está listo**: de ahí salen los edificios, y siguen cambiando.
0f. **Aspecto del campus en 3D: «Salones con arte de GPT»** (decisión del dueño, 31 dic). Edificios, formas, lugares y colores salen de las apps
   Salones IPN y Salones UAM; el arte de GPT da textura a pisos, muros y árboles. Esas apps siguen en mejora: la herramienta
   (`tools/mundo3d/campus/`) debe aceptar cualquier versión, y el cambio definitivo en el juego espera el aviso del dueño.
   Ningún lote de GPT se da por terminado sin anotar qué piezas se usan, cuáles no y por qué.
0g. **Los puestos de la calle venden comida** (decisión del dueño, 31 dic). **Hecho en código; falta probarlo en el teléfono.** Reglas en
   `domain/models/survival/StreetFood.kt` (menú por modelo de puesto, precio, qué se vende y qué no); lo demás en `viewmodel/WorldMapStreetFood.kt` y
   `ui/StreetFoodDialog.kt`. A pie y a menos de 2.6 m del puesto sale el aviso y la X abre el menú; estaciones, puertas, objetos, gatos y vendedores
   ganan la X. Siempre cobra `playerMoney`; no cobra si no alcanza o no sirve de nada (supervivencia: hambre y sed; en lo demás, salud llena), y el
   apagón cierra los puestos como a la tienda del campus. El menú se cierra si te persiguen, mueres, falla la misión, te mueves de mundo o tiran el
   puesto. Un modelo nuevo de puesto solo necesita su línea en `StreetFoodRules`; una comida nueva, además, su icono, su texto ES/EN y `nameRes`.
   Los iconos salen de `tools/mundo3d/lote_iconos.py` y se copian a mano a `SPRITES/ICONS`; tienen su propia caché (`PowIconoCache`).
0e. **Disco de la PC del dueño**: quedan unos 85 GB en C:. No bajar de 70 GB; medir antes de generar o compilar en serie y borrar solo lo propio.
1. **Meter el arte del pedido 02** (`tools/mundo3d/pedidos_gpt/02_todo.md`; originales en `fuentes_gpt/02/`, fuera de git por peso):
   - `cd tools/mundo3d`; si falta `salida/atlas.png`, `python -B atlas_ps1.py --sin-cielo`; luego
     `python atlas_gpt.py --importar --hoja salida/antes_despues.jpg`. Eso escribe `celdas_gpt/` (va en git) y el atlas del juego.
   - Entran solas las piezas de `T01` que conservan el encuadre de su celda. Las que dice «fuera» se miran en la hoja: `--aceptar nombre`
     si están bien, o se repiten (hoy solo `malla`: le falta transparencia). Las puertas, ventanas y textos deben quedar en el mismo lugar: los mapas ya apuntan ahí.
   - El atlas mide 4096×2048 (celdas de 256 px) pero las coordenadas son proporcionales: **no hay que hornear los mapas otra vez**.
     ALTA lo lee entero, MEDIA a la mitad y BAJA a la cuarta parte (`Calidad3d.reduccion`), así la gama baja no gasta más memoria.
   - Alfa 191 = vidrio: refleja de día y se prende de noche. Lo pone `atlas_gpt.py` con `<pieza>_luz.png` o con el vidrio de la celda vieja.
   - `T02` (locales) y `T03` (casas, pisos altos y muros) **ya tienen lugar**: 128 de ellas van en una segunda textura, `WORLD3D/fachadas.webp`
     (lista `fachadas` de `celdas.json`), y la ciudad ya las usa (`CiudadMallas.kt`: `NEGOCIOS`, `PINTADAS`, `PISOS_EDIFICIO`, `BARDAS`…). El mismo
     `--importar` las mete conforme lleguen; la que falta se ve como una fachada vieja, no como un hueco. Las 128 ya están.
   - `T04` (materiales), `T06` (objetos de calle) y `T07` (plantas) **ya tienen lugar**: 128 piezas de exterior en la tercera textura,
     `WORLD3D/objetos.webp` (lista `objetos` de `celdas.json`), y 86 modelos en `objetos.p3d` (`kit_arte.mjs`). Las reparte `ArteCiudad.kt`; ver
     «Variedad de la ciudad» en el 09. Nada de eso se pone dentro de un campus (los pisos se cortan en su perímetro). Un piso nuevo que se encime con otro necesita su altura: «Alturas», en el 09.
     Sin usar, para los interiores: de `T04` los pisos y muros de adentro (alfombras, azulejos, duela, granito, losetas, mosaicos, plafones,
     tablarroca…), de `T06` las puertas, el cajero, la rockola, las vitrinas. Sin usar por falta de espacio o porque solo sirven de frente: triciclos,
     parada de autobús, juegos infantiles, caseta, andamio, escenario, arbusto seco, biznaga, helecho, hiedra, nochebuena, cempasúchil.
   - `T05` y `T09` a `T11` todavía no tienen lugar. Otra textura igual cuesta 42,7 MiB de tarjeta gráfica en ALTA: la de interiores debe
     **reemplazar** a fachadas y objetos mientras se está adentro, no sumarse. Los `.p3d` de los campus solo apuntan a la primera, así que no hay que
     rehacerlos. T08 (gente) va a `personajes.py`: hay que marcar cada hoja en `MARCAS`.
2. **Peso.** GitHub falla si el paquete pasa de 500 000 000 bytes y ver «Espacio» abajo.
3. **Sonido** (`T12`): los archivos nuevos entran como OGG mono en `assets/AUDIO/MUNDO3D/`; ver «Sonido» en el 09.
4. **Gente nueva** (`T08`): `gente.py` y `gente.mjs` arman personajes desde las hojas de GPT. Está a medias; falta conectarlos en Kotlin.
5. **Revisar en el teléfono** lo del 31 dic que solo pasó pruebas: subida de texturas (cristales de noche), corte de edificios en la vista
   aérea y que el jugador no tape la pantalla contra una pared. Además, lo que dice «Sin probar en teléfono» en el 10.

## Espacio
GitHub mide el paquete firmado completo y falla si pasa de 500 000 000 bytes. El 31 de diciembre de 2026 ya se pasaba por poco (500.15 MB).
- **Hecho, sin perder calidad (≈45 MB):** 116 imágenes que ningún código abre pasaron a `app/src/main/_ORPHAN_ASSETS/` con la misma ruta (hojas
  fuente de NPC y jugador, cuadros `Talk` sin conectar, dos fotos de Plaza Lindavista y una copia de FES Aragón). Para usar una, regrésala a
  `assets/`. Siete voces de pelea (`special_paparazzi_5*`, `special_prankedy_attack_1`, `special_prankedy_hurt_*`) llevaban dentro un video de la
  pantalla de la computadora: se quitó y el sonido es idéntico. Al agregar audios: `ffmpeg -i X -vn -map_metadata -1 -c:a copy Y`.
- **Se puede hacer sin perder calidad (≈25 MB más):** música `AUDIO/BGM/*.wav` a FLAC (14.9 MB; cambia los nombres en `SoundManager.kt` y **exige**
  `androidResources { noCompress += "flac" }`, si no queda muda), los 3 íconos de 1254 px a WebP de su tamaño (5.2 MB) y recomprimir WebP sin
  pérdida (5 MB, menos `LaPlanchada`, que CI compara byte a byte).
- **Decide el dueño:** quitar x86 y x86_64 del paquete de tienda (13.5 MB; deja fuera emuladores y algunas Chromebook) y bajar la calidad de los
  dos videos o de los fondos grandes. Las hojas de peleador no se tocan: `sf-fighter-assets.yml` exige pixeles iguales.

## Lecciones
- Un material con una mancha o grieta reconocible delata la repetición en una calle larga.
- En la UAM los marcos, rejas y puertas son guinda; en la muestra se pidieron oscuros por error y se repintan en `ventana_uam`.
- Compara siempre con una foto de antes en el mismo punto: `esc --es x 404 --es z 40 --es mirar 0 --es hora 9`, `416 40 180` y `417 70 330`.
- `--es lineas 540` cambia el alto de la imagen interna (0 = la de la calidad). En el Xiaomi, 540 líneas corre igual que 360.
