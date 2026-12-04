# Peleadores v2, transformaciones y selector ilustrado

QA y evidencias: [`pr-screenshots/peleadores-v2/README.md`](../../../pr-screenshots/peleadores-v2/README.md).

## Peleadores y transformaciones

| Base (seleccionable) | Transformación | Atlas / datos |
|---|---|---|
| `TITAN_BIENESTAR` | `ALEBRIJE_ESPIRITUAL` | `TitanBienestar.webp` / `AlebrijeEspiritual.webp` |
| `ESPIA_ASIATICA` | `CEO` | `EspiaAsiatica.webp` / `CEO.webp` |
| `MILITAR_FUTURISTA` | `INFECCION_BIOMEDICA` | `MilitarFuturista.webp` / `InfeccionBiomedica.webp` |
| `CUAUHTLI` | `GUERRERO_MICTLAN` | `Cuauhtli.webp` / `GuerreroMictlan.webp` |

- La transformación ocurre al llegar a 0 de vida, en cualquier ronda, una vez por pelea
  (`SfMetamorphosis.planFor`, estado `BONUS_POWER_2`). Revive con vida completa y conserva la
  forma entre rondas. Una pelea nueva vuelve a la forma base.
- Las transformaciones no están en `SELECTOR_ROSTER`: no se eligen en ningún selector.
- `sfMetamorphosisPartner` (en `StreetFighterScreen.kt`) precarga la otra forma junto con el peleador.

## Importador `tools/import_v2_fighters.py`

Entrada: hojas 1536×1024 con fondo magenta en `newSFAssets/<Nombre>_v2/` (bloques B01…B19,
`T1` para la transformación) más `original.json` (tiempos, cajas y eventos de referencia).
Salida: `IMAGES/<Atlas>.webp` y `DATA/<datos>.json`.

```
python PolitecnicoOpenWorld/tools/import_v2_fighters.py militar
```

Configuraciones: `titan`, `alebrije`, `espia`, `ceo`, `militar`, `infeccion`, `cuauhtli`, `mictlan`.

Para generar una vista previa fuera de la carpeta de producción e incluir el informe de validación:

```
python PolitecnicoOpenWorld/tools/sf_fighter_pipeline.py build PolitecnicoOpenWorld/tools/sf_fighters/militar_futurista.json
```

Las recetas del Titán, la Espía y Cuauhtli recuperan los recortes y las anclas del atlas del PR
cuando las hojas de croma contienen otra versión. El Titán conserva las 22 poses de B09.
La Espía conserva los cuadros de B02–B09 y la calibración de escala de la guardia.
Cuauhtli conserva las poses de B09 y los efectos de B18.

- Corta cada fila por bandas de tinta y escala por fila (`scale_fix`, `same_scale`, `alias`).
- Alinea los pies de las poses quietas (`STILL_ROWS`) para que la guardia no brinque.
- Color: toma la fila 0 del bloque 1 (guardia) como referencia y ajusta cada fila con paleta
  k-means en Lab y medias de matiz (`match_colors`, `match_hues`); `match_light` iguala además
  el brillo (activado en `militar`).
- `SUPER_FIX`: duración, momento del impacto, alcance y duración de la caja de la súper (R2).
  Sin esto la súper heredaba el arranque lento del JSON original y su caja de golpe corto.

## Selector ilustrado

- `IMAGES/SELECTOR/<ID>.webp` (252 px) para la vitrina; `grid.webp` (10 columnas × 128 px)
  para la cuadrícula; `arcade_arena.webp` de fondo. Son ilustraciones hechas con IA.
- Posición en `grid.webp` = índice en `SfArcadeLadder.SELECTOR_ROSTER` (columna `i % 10`,
  fila `i / 10`). Cambiar el orden de la lista exige regenerar `grid.webp`.
- Piezas en `SfFighterSelectArt.kt`; pantallas en `SfArcadeFighterSelect.kt`,
  `SfMenuOverlays.kt` (`CharacterSelectOverlay`) y `SfTeamSelectOverlay.kt`.
- Un peleador fuera de la lista cae a un cuadro de su atlas de pelea (lento: decodifica el atlas).

## Otros cambios

- Mapas al azar: `SfStageCatalog.randomMapFile` / `randomMapSequence`.
- Barra de navegación oculta: `MainActivity.hideNavigationBar`.
- GPU: `decodificarAtlasGpu` y `subirAGpu` (`PowImagenReducida`), Android 8+.
- Se conserva el sistema de bonus stages de `main`; esta rama no trae bonus propio.
