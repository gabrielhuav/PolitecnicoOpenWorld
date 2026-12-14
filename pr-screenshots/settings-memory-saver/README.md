# Evidencia visual — Modo de ahorro

**Issue:** gabrielhuav/PolitecnicoOpenWorld#200 · **PR:** #207
**Dispositivo:** emulador Medium_Phone, Android 17 / API 37, arm64, build `assembleDebug` de `main` (`d4c814ab`), idioma del sistema en inglés.

**Qué muestra:** el control de usuario que activa el modo de ahorro que usa `MemoryPressureRules.lowDetail(factor, npcDensity)`: con densidad ≤ 50 % se omiten los adornos.

**Qué no muestra:** la presión real de memoria (no se provocó memoria baja en el emulador) ni un antes y un después del PR, que solo agrega pruebas (`MemoryPressureRulesTest` 10 casos y `CampusPedestrianCapTest` 5).

## Capturas

![Ajustes → Gameplay con la cantidad de NPC en **100 %**.](01-207-1-antes.png)
Ajustes → Gameplay con la cantidad de NPC en **100 %**.

![Tras pulsar «Optimize for my device»: **40 %** (el mínimo).](02-207-2-despues.png)
Tras pulsar «Optimize for my device»: **40 %** (el mínimo).
