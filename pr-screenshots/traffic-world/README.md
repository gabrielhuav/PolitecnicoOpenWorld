# Evidencia visual — Tráfico

**Issue:** gabrielhuav/PolitecnicoOpenWorld#203 · **PR:** #210
**Dispositivo:** emulador Medium_Phone, Android 17 / API 37, arm64, build `assembleDebug` de `main` (`d4c814ab`), idioma del sistema en inglés.

**Qué muestra:** la escena donde actúa `CarYieldRules`: calle con coches del tráfico y el jugador a pie.

**Qué no muestra:** el frenado o el ceder el paso de un coche en movimiento: los coches de estas capturas están estacionados y no se logró provocar el caso. Tampoco hay antes y después, porque el PR solo agrega pruebas (`CarYieldRulesTest`, 9 casos).

## Capturas

![Mundo abierto con coches y el jugador a pie (vista isométrica).](01-world-1.png)
Mundo abierto con coches y el jugador a pie (vista isométrica).

![Misma escena unos segundos después, con el HUD de supervivencia.](02-world-3.png)
Misma escena unos segundos después, con el HUD de supervivencia.
