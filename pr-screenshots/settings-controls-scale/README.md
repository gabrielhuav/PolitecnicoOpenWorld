# Evidencia visual — Escala de controles

**Issue:** gabrielhuav/PolitecnicoOpenWorld#198 · **PR:** #205
**Dispositivo:** emulador Medium_Phone, Android 17 / API 37, arm64, build `assembleDebug` de `main` (`d4c814ab`), idioma del sistema en inglés.

**Qué muestra:** que el rango de la escala sigue acotado (0.6–1.0 en vertical, hasta 1.4 en horizontal) al arrastrar el slider más allá de sus extremos.

**Qué no muestra:** el antes y el después son iguales: el slider ya limitaba el rango. El cambio protege el estado interno del ViewModel cuando el valor llega por otro camino (código o ajustes importados), y eso lo verifican las 5 pruebas de `SettingsViewModelScaleTest`.

## Capturas

![Ajustes → Controls con el tamaño por defecto: 100 %.](01-205-1-default.png)
Ajustes → Controls con el tamaño por defecto: 100 %.

![Slider arrastrado más allá del extremo izquierdo: se queda en **60 %**.](02-205-2-min.png)
Slider arrastrado más allá del extremo izquierdo: se queda en **60 %**.

![Slider arrastrado más allá del extremo derecho: se queda en **100 %** (en vertical el máximo es 100 %; en horizontal, 140 %).](03-205-3-max.png)
Slider arrastrado más allá del extremo derecho: se queda en **100 %** (en vertical el máximo es 100 %; en horizontal, 140 %).
