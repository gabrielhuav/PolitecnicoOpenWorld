# Evidencia visual — Estilo de juego

**Issue:** gabrielhuav/PolitecnicoOpenWorld#199 · **PR:** #206
**Dispositivo:** emulador Medium_Phone, Android 17 / API 37, arm64, build `assembleDebug` de `main` (`d4c814ab`), idioma del sistema en inglés.

**Qué muestra:** la regla `GameStyleRules.mapProvider` funcionando en la app: cada estilo fija su mapa.

**Qué no muestra:** un antes y un después: el PR solo agrega pruebas (`GameStyleRulesTest`, 6 casos) y no cambia el comportamiento.

## Capturas

![Ajustes → Gameplay con **Classic** seleccionado.](01-206-1-classic-gameplay.png)
Ajustes → Gameplay con **Classic** seleccionado.

![Con Classic el proveedor de mapa es **OpenStreetMap (Web)**.](02-206-2-classic-map.png)
Con Classic el proveedor de mapa es **OpenStreetMap (Web)**.

![Ajustes → Gameplay con **Zomboid** seleccionado.](03-206-3-zomboid-gameplay.png)
Ajustes → Gameplay con **Zomboid** seleccionado.

![Con Zomboid el proveedor de mapa es la **vista isométrica**.](04-206-4-zomboid-map.png)
Con Zomboid el proveedor de mapa es la **vista isométrica**.
