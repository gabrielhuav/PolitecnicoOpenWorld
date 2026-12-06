# Evidencia visual — Supervivencia

**Issue:** gabrielhuav/PolitecnicoOpenWorld#202 · **PR:** #209
**Dispositivo:** emulador Medium_Phone, Android 17 / API 37, arm64, build `assembleDebug` de `main` (`d4c814ab`), idioma del sistema en inglés.

**Qué muestra:** la parte visible de estas reglas: el contador de día de supervivencia (`DayRules.daysSurvived`) y el modo supervivencia activo.

**Qué no muestra:** las ventanas, el generador y el apagón (`WindowRules`, `PowerRules`, `BlackoutRules`): requieren entrar a un interior generado y llegar al día 3, y no se reprodujeron. Tampoco hay antes y después, porque el PR solo agrega pruebas (`InteriorSurvivalRulesTest`, 13 casos).

## Capturas

![Mundo abierto en estilo Zomboid: el HUD inferior muestra el **día 1** (`DayRules`) y las barras de hambre, sed y energía.](01-world-3.png)
Mundo abierto en estilo Zomboid: el HUD inferior muestra el **día 1** (`DayRules`) y las barras de hambre, sed y energía.
