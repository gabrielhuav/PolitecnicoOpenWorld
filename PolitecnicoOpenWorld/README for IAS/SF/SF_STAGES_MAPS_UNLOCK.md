# Mapas, peleadór hogar y desbloqueos (TITULACIÓN POR COMBATE)

> **Estado 2026-07-18h.** Fuente de verdad del código:
> - Escenarios: `domain/models/streetfighter/SfStageCatalog.kt`
> - Escalera: `SfArcadeLadder.kt` (24 peleadores, 23 en iOS; **no** Lázaro/alpha ni las 4 transformaciones)
> - Persistencia: `data/repository/SfArcadeRepository.kt`
> - Selector: `ui/SfStageSelectOverlay.kt` (solo desbloqueados, salvo Modo Dev)

---

## 1. Mapas base (18 lugares × 3 luces = 54 fondos)

| # | Nombre | Día (archivo) |
|---|--------|----------------|
| 1 | ESCOM | `fondo_escom_anim.webp` |
| 2 | Queso IPN | `fondo_queso_ipn_anim.webp` |
| 3 | ESIME Azcapotzalco | `fondo_esime_azc_anim.webp` |
| 4 | CECyT 9 | `fondo_cecyt_9_anim.webp` |
| 5 | CECyT 2 | `fondo_cecyt_2_anim.webp` |
| 6 | CU UNAM | `fondo_unam_biblioteca_cu_anim.webp` |
| 7 | FES Acatlán | `fondo_fes_acatlan_anim.webp` |
| 8 | FES Aragón | `fondo_fes_aragon_anim.webp` |
| 9 | UAM Azcapotzalco | `fondo_uam_azcapo_anim.webp` |
| 10 | UAM Cuajimalpa | `fondo_uam_cuajimalpa_anim.webp` |
| 11 | Isla de las Muñecas | `fondo_islamunecas_anim.webp` |
| 12 | Mictlán | `fondo_mictlan_anim.webp` |
| 13 | Campos de Agave Jalisco | `fondo_campos_agave_jalisco_anim.webp` |
| 14 | Facultad de Medicina | `fondo_facultad_medicina_anim.webp` |
| 15 | Pirámide del Sol | `fondo_piramidesol_anim.webp` |
| 16 | Zócalo | `fondo_zocalo_anim.webp` |
| 17 | Biblioteca Nacional IPN | `fondo_biblioteca_ipn_anim.webp` |
| 18 | Escuela Superior de Medicina IPN | `fondo_esm_anim.webp` |

Variantes: `_noche_1_anim` = noche · `_noche_2_anim` = apocalipsis.

**Arcade:** Fácil → día · Medio → noche · Difícil → apocalipsis  
(`SfStageCatalog.lightingForArcadeDifficulty`); el lugar sale al azar, sin repetir hasta agotar los 18 (`randomMapSequence`, desde 2026-12-03).

---

## 2. Asignación peleadór → mapa hogar (dueño, definitiva)

Solo peleadors **dedicados del arcade** (`ALL_PARTICIPANTS`).  
`homeStage()` en `SfStageCatalog.kt`.

| Peleador | Mapa hogar |
|----------|------------|
| ESCOMGIRL | ESCOM |
| ESCOMBOY | CECyT 9 |
| ROBOT | CECyT 2 |
| PRANKEDY | ESIME Azcapotzalco |
| REY_GRUPERO | **FES Aragón** |
| SENOR_TIENDA | Queso IPN |
| PAPARAZZI_1 | CU UNAM |
| PAPARAZZI_5 | UAM Azcapotzalco |
| PARAMEDICO_CRUZ_ROJA | Facultad de Medicina |
| CHARRO_NEGRO | Campos de Agave Jalisco |
| LA_LLORONA | Isla de las Muñecas |
| LA_TZITZIMIME | Pirámide del Sol |
| YOALLI_EHECATL | Mictlán |
| POLICIA_CDMX_HOMBRE | FES Acatlán |
| POLICIA_CDMX (mujer) | UAM Cuajimalpa |
| POLICIA_GRANADERO_HOMBRE | Zócalo |
| POLICIA_GRANADERO_MUJER | Biblioteca Nacional IPN |
| LA_PRESIDENTA | Zócalo *(comparte con Granadero H)* |
| LA_PLANCHADA | Escuela Superior de Medicina IPN |
| ALEXIS_SYNTAXIS, MILITAR_FUTURISTA, ESPIA_ASIATICA | CU UNAM *(comparten con Paparazzi 1)* |
| TITAN_BIENESTAR, CUAUHTLI | Mictlán *(comparten con Yoalli)* |

**Compartidos:** CU UNAM (4), Mictlán (3), Zócalo (2). El resto 1:1.  
**Los 18 mapas tienen al menos un hogar.**

### NO arcade / incompletos (no asignar mapa “oficial”)

| Id | Estado |
|----|--------|
| LAZARO | `isAlpha` + `sharedSet` mundo; **no** en `ALL_PARTICIPANTS` |
| GRANADERO | alpha shared (usar `POLICIA_GRANADERO_*`) |
| PARAMEDICO | alpha shared (usar `PARAMEDICO_CRUZ_ROJA`) |

---

## 3. Desbloqueos (guardado local)

`SfArcadeRepository` (SharedPreferences `pow_sf_arcade`):

| Clave | Contenido |
|-------|-----------|
| `UNLOCKED_FIGHTERS` | set de `SfFighterId.name` |
| `UNLOCKED_MAPS` | set de archivos `fondo_*.png` (las 3 luces por escenario) |
| `LADDER_STEP` | progreso escalera |
| `ARCADE_SESSION_JSON` | pelea a medias (pause/minimize) |

**Reglas:**
1. Al **desbloquear peleadór** (`unlockFighter`) → se desbloquean **día+noche+apocalipsis** de su `homeStage`.
2. Al ganar pelea arcade → `unlockFighter(rival)` + `unlockMap(mapFile de la pelea)`.
3. Lectura de `unlockedMaps()` **migra** peleadors viejos → sus mapas (lazy).
4. Starters: en Android ESCOMBOY/ESCOMGIRL/ROBOT/ALEXIS_SYNTAXIS con sus mapas hogar + ESCOM; en iOS se puede elegir a todos desde el inicio, pero de mapas solo ESCOM (familia completa).

### Dónde se usan los mapas desbloqueados

| Modo | Selector de mapa |
|------|------------------|
| Arcade | Automático (escenario al azar, sin repetir hasta agotar los 18, + luz por dificultad). No eliges mapa. |
| Práctica | Sí: solo desbloqueados (🔒 resto). Azar = entre todos los fondos. |
| IA vs IA | Azar entre los 18 mapas base, con luz al azar (sin paso de mapa). |
| 3 golpes y a dormir | Azar entre los 18 mapas base, con luz al azar; fijo toda la serie. |
| Examen Extraordinario | Azar entre todos los fondos. |
| Bonus suelto | Azar entre desbloqueados (todos en Modo Dev). |
| Multiplayer host (Render WS / LAN; BT solo en Android) | Sí: solo desbloqueados; azar filtrado. |
| Modo Desarrollador | Todos (`unlockedMaps = null`). |

---

## 4. Escalera arcade (21 peleas; 20 en iOS, sin el paramédico)

Ver `SfArcadeLadder.build`:

1 Paramédico CR · 2–4 {Pap1, Pap5, Tienda} · 5–6 {Rey, Prankedy} · 7–10 policías ·  
11–13 {Charro, Llorona, Planchada} · 14–18 Alexis, Titán, Militar, Espía, Cuauhtli · 19 Tzitzímime · **20 La Presidenta · 21 Yoalli Ehécatl (FINAL)**. En iOS falta la 1 y todas se recorren un lugar.

> 🆕 (2026-07-25) Orden de los 2 jefes finales INVERTIDO (antes 14 Yoalli · 15 Presidenta). El
> jefe FINAL es Yoalli, que a ≤1/4 de vida se **metamorfosea en La Presidenta** (segunda vida).

Flujo UI: **Titulación → «Otros modos» → ARCADE → peleador → Fácil/Medio/Difícil** (`ArcadeDifficultyOverlay`) → pelea.

---

## 5. Escenarios extra fuera del catálogo de arcade

Estos escenarios se registran en `SfTheme.kt` → `fullBackgrounds`, fuera de
`SfStageCatalog.ALL_STAGES` y de la asignación peleador → mapa hogar. No cambian la
escalera arcade ni los mapas que se desbloquean al ganar una pelea.

| Familia | Día | Noche | Noche tenebrosa |
|---------|-----|-------|----------------|
| Planetario IPN | `fondo_planetario_anim.webp` | `fondo_planetario_noche_1_anim.webp` | `fondo_planetario_noche_2_anim.webp` |
| CET 1 Walter Cross Buchanan | `fondo_cet1_anim.webp` | `fondo_cet1_noche_1_anim.webp` | `fondo_cet1_noche_2_anim.webp` |

- Sin Modo Desarrollador, permanecen bloqueados en el selector, pero «Al azar» en Práctica y el
  Examen Extraordinario sí pueden sacarlos: sortean entre todos los fondos.
- Con Modo Desarrollador activo, el selector compartido recibe `unlockedMaps = null`
  y permite elegir las tres variantes. En iOS ese modo solo existe en builds Debug, no en TestFlight ni en la App Store.
- Cada variante incluye atlas WebP de 480×270 por cuadro, 28 cuadros en cuadrícula
  4×7 (1920×1890, por debajo del límite de 2048), JSON a 6 fps y miniatura
  `*_anim_thumb.webp`. El movimiento de cámara está embebido en el atlas con vuelta
  ping-pong; no se usa el formato WebP animado.
- Las fuentes CET 1 y sus instrucciones de generación viven fuera del paquete Android,
  en `additional_assets/STREETFIGHTER/cet1/`. El pipeline
  `tools/build_map_backgrounds.py` añade el logo POW después del paneo para mantenerlo
  fijo y evitar duplicarlo en los cuadros.

---

*Actualizado 2026-11-05 — CET 1 completo con día, noche y noche tenebrosa; se conserva Planetario IPN.*
