# QA — Peleadores v2, transformaciones y selector ilustrado (2026-12-03)

Rama `titulacion-peleadores-v2`, sobre `main` (`5810737e`, 2026-12-03).
Autor: Jorge López Ávila (`Jorge-Lopez-Avila`).

> Las casillas **Resultado** y las evidencias se llenan después de probar en un teléfono real.
> Pon los videos y capturas en esta misma carpeta con los nombres sugeridos y cambia
> `⏳ Pendiente` por `✅ OK` o `❌ Falla` con una nota corta.

## Qué cambia

| Área | Cambio |
|---|---|
| Peleadores nuevos | Titán del Bienestar, Espía Asiática, Militar Futurista y Cuauhtli (atlas v2, `preserveSpriteScale`) |
| Transformaciones | Al perder toda la vida, una vez por pelea, revive con vida completa y conserva la forma entre rondas: Titán → Alebrije Espiritual, Espía → CEO, Militar → Infección Biomédica, Cuauhtli → Guerrero Mictlán. No son seleccionables. Pelea nueva = forma base |
| Color | `tools/import_v2_fighters.py` iguala el color de cada animación al de la guardia (paleta + matiz por fila; brillo también en Militar). Hombreras del Militar corregidas a verde en sus 10 hojas |
| Súper (R2) | En los 6 peleadores con impacto por caja: 60 ticks (antes 88–111), impacto en el tick 22, caja de 170–230 de alcance activa ~24 ticks. Antes se veía pero no hacía daño |
| Proyectiles | Vuelo e impacto por fuerza desde el atlas del peleador (`proj-fly-*`, `proj-hit-*`). Se recorren por índice, igual que `SfFireballs` (sin `ListIterator`) |
| 3 golpes y a dormir | Modo 3 vs 3 con relevo manual, orden de entrada, sorteo y dificultad |
| Selector ilustrado | Retratos hechos con IA en `IMAGES/SELECTOR/` (24 × 252 px + `grid.webp` 128 px + `arcade_arena.webp`), usados en Arcade, Práctica, IA vs IA y 3 golpes. Orden = `SfArcadeLadder.SELECTOR_ROSTER` |
| Mapas | Al azar en todos los modos (Arcade sin repetir escenario, luz según dificultad; 3 golpes, IA vs IA y "Al azar" de Práctica entre los 54) |
| Pantalla | Barra de navegación oculta (deslizar la muestra un momento) |
| Rendimiento | Atlas en GPU (`Bitmap.HARDWARE`, Android 8+), subida en segundo plano, precalentado bajo CARGANDO, carga incremental en el relevo, medición de alturas por cuadro |
| Android 6 | `PriorityQueue(11, …)` y `Collections.newSetFromMap(…)` en el mundo abierto (las otras formas son API 24) |
| Bonus | **Se conserva el sistema de bonus stages de `main`.** El bonus de impresora propio de esta rama se retiró por completo |

## Cómo probar

Dispositivo: ________________ (modelo, versión de Android). APK: `assembleDebug` de esta rama.

| # | Prueba | Pasos | Resultado | Evidencia |
|---|---|---|---|---|
| 1 | Compilación y pruebas | `gradlew assembleDebug` y `gradlew :shared:testAndroidHostTest :app:testDebugUnitTest` | ⏳ Pendiente | `tests.txt` |
| 2 | Selector Arcade | Abrir Arcade: retratos ilustrados, cuadrícula sin caras revueltas, botón ↕ Otros modos | ⏳ Pendiente | `01-selector-arcade.png` |
| 3 | Selector Práctica / IA vs IA | Sin título superior; Confirmar y Volver (recuadro) junto al retrato | ⏳ Pendiente | `02-selector-practica.png` |
| 4 | 3 golpes y a dormir | Elegir 3 + 3, sortear, pelear, hacer relevo: sin "Cargando" y sin tirón | ⏳ Pendiente | `03-tres-golpes.mp4` |
| 5 | Transformación Titán | Perder toda la vida con Titán → Alebrije, vida completa, sigue en la siguiente ronda | ⏳ Pendiente | `04-titan-alebrije.mp4` |
| 6 | Transformación Espía | Igual que 5 → CEO | ⏳ Pendiente | `05-espia-ceo.mp4` |
| 7 | Transformación Militar | Igual que 5 → Infección Biomédica | ⏳ Pendiente | `06-militar-infeccion.mp4` |
| 8 | Transformación Cuauhtli | Igual que 5 → Guerrero Mictlán | ⏳ Pendiente | `07-cuauhtli-mictlan.mp4` |
| 9 | Pelea nueva | Revancha / nueva pelea: vuelve la forma base | ⏳ Pendiente | — |
| 10 | Color uniforme | Militar: guardia, especiales, súper, agarres; hombreras siempre verdes; sin brincos en guardia | ⏳ Pendiente | `08-militar-color.mp4` |
| 11 | Súper R2 | Con medidor lleno y rival cerca, R2 con los 6 peleadores: conecta y quita vida | ⏳ Pendiente | `09-super-r2.mp4` |
| 12 | Proyectiles | Especiales a distancia de los v2: vuelan, impactan y hacen daño; KO por proyectil sin cierre | ⏳ Pendiente | `10-proyectiles.mp4` |
| 13 | Bonus stages de `main` | Arcade hasta el primer bonus: se juega el de `main`, no aparece la impresora vieja | ⏳ Pendiente | `11-bonus-main.png` |
| 14 | Mapas al azar | Varias peleas en cada modo: cambian de escenario; Arcade no repite | ⏳ Pendiente | `12-mapas.png` |
| 15 | Barra de navegación | Pelear y elegir personajes: no se sale del juego al tocar el borde | ⏳ Pendiente | — |
| 16 | Arranque de pelea | Arcade y 3 golpes: sin trabas al iniciar | ⏳ Pendiente | `13-arranque.mp4` |
| 17 | Coleccionables | Retratos del mismo tamaño y sin repetidos | ⏳ Pendiente | `14-coleccionables.png` |
| 18 | Guardado del arcade | Cerrar a media campaña y volver: retoma en la pelea correcta | ⏳ Pendiente | — |

## Evidencias

<!-- Cambia o agrega archivos según lo que grabes. -->
- [Selector Arcade](01-selector-arcade.png)
- [Selector Práctica](02-selector-practica.png)
- [3 golpes y a dormir con relevo](03-tres-golpes.mp4)
- [Titán → Alebrije](04-titan-alebrije.mp4)
- [Espía → CEO](05-espia-ceo.mp4)
- [Militar → Infección](06-militar-infeccion.mp4)
- [Cuauhtli → Mictlán](07-cuauhtli-mictlan.mp4)
- [Color del Militar](08-militar-color.mp4)
- [Súper R2](09-super-r2.mp4)
- [Proyectiles](10-proyectiles.mp4)
- [Bonus de main](11-bonus-main.png)
- [Mapas al azar](12-mapas.png)
- [Arranque de pelea](13-arranque.mp4)
- [Coleccionables](14-coleccionables.png)

## Límites conocidos

- La fusión con `main` se hizo sin compilar; la prueba 1 es obligatoria antes de unir.
- En "3 golpes y a dormir", un peleador transformado que sale por relevo puede regresar en su forma base.
- iOS no se compiló ni se probó en esta rama.
- Android 6 y 7 no se han probado en un dispositivo real.
