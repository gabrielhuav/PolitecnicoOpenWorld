# README for IAS — Índice / Index

> **ES:** Esta carpeta es el **contexto comprimido** de *Politécnico Open World (POW)* para
> pasárselo a un asistente de IA (Gemini, Claude Free, etc.) **en lugar de subir todo el
> código**. Cada archivo documenta una parte del proyecto con detalle profundo: propósito,
> archivos, clases, funciones con firmas reales, campos de estado, constantes, protocolo de
> red y *gotchas*. Con leer esto basta para programar nuevas funcionalidades sin ver el código.
>
> **EN:** This folder is the **compressed context** of *Politécnico Open World (POW)*, meant to
> be handed to an AI assistant (Gemini, Claude Free, etc.) **instead of uploading the whole
> codebase**. Each file documents a part of the project in depth: purpose, files, classes,
> functions with real signatures, state fields, constants, wire protocol, and gotchas. Reading
> this is enough to build new features without seeing the source.

---

## Cómo usar / How to use

**🎮 Mundo 3D (2026-12-31):** en Android el mundo abierto se juega en 3D estilo PS1, en tercera persona, en primera o desde
arriba, y empieza en la UAM Azcapotzalco. Todo en [`MUNDO/09_MUNDO_3D.md`](MUNDO/09_MUNDO_3D.md).

**🍏 Estado (2026-12-31): Titulación por Combate está en la App Store (1.0.1 (3) desde el 2026-12-05); el código de la 1.0.2 (4) ya está en `main` (PR #214) y su envío a Apple falta por anotar en `_SESION_ACTUAL.md`. En Android, la campaña hasta la M2 y su arte van en el PR #216.** En iPhone solo existen
TITULACIÓN POR COMBATE, COLECCIONABLES y AJUSTES; lo decide `PowModos.kt` (`modosDe(IOS)` y
`MODOS_EN_OBRAS_VISIBLES = false`). El mundo abierto con su multijugador, el Modo Historia y los zombis
siguen en el código, **exclusivos de Android** (ya publicado en Google Play). El multijugador de
Titulación está en las dos desde la 1.0.1 (iOS: internet y Wi-Fi por IP). No se borra
código para lanzar iOS. Instalar y firmar: `14_INSTALAR_EN_IPHONE_Y_SIMULADOR.md`; límites de tienda:
`13_ASSETS_Y_TAMANO.md`; estado vivo: `_SESION_ACTUAL.md`. **Prueba final en la Mac (2026-11-21):**
[`RESULTADO_MAC_appstore_final.md`](RESULTADO_MAC_appstore_final.md) — tests, builds Release, bundle,
recorrido en simulador, iPad e iPhone real, decisiones del dueño y bitácora de los envíos a Apple (cuenta de
pago activa desde el 2026-11-28; publicada desde el 2026-11-30; el cierre intermitente se vigila en `_SESION_ACTUAL.md`). Textos de la ficha para pegar en App Store
Connect: [`APPSTORE_FICHA.md`](APPSTORE_FICHA.md).

**QA del PR #188 (2026-11-15/16, anterior a la App Store; lo más reciente, en `_SESION_ACTUAL.md`):** [iPhone 15 real](SF/QA_IPHONE_PR188_2026-11-15.md) y
[Android](SF/QA_ANDROID_PR188_2026-11-15.md). Galería pública: el README raíz
muestra 9 capturas (las tres peleas elegidas por el dueño, cada una en sus tres luces) y 52 en
desplegables; `pr-screenshots/iphone15-pr188/README.md` conserva las 61.

**Para agregar peleadores:** [`SF/CI_CD_agregar_peleador.md`](SF/CI_CD_agregar_peleador.md).

**ES (ORDEN DE LECTURA para una IA nueva — sobre todo si es poco potente):**
1. `GUIA_mantenimiento_no_senior.md` ← EMPIEZA AQUÍ (las 7 reglas + chuleta + qué NO hacer).
2. **`10_ARQUITECTURA_SEPARACION.md`** (dónde vive cada cosa) + `09_CONVENTIONS_GOTCHAS.md` COMPLETO.
   Si vas a tocar código de las DOS plataformas: **`11_SEPARACION_IOS_ANDROID.md`**.
3. El doc del feature que vayas a tocar (03-08 / CAMPAIGN) y su tabla "Key files".
4. Si vas a REFACTORIZAR: `CHECKPOINT_SENIOR_refactor.md` (programa 2026-07-04 TERMINADO Y
   AUDITADO: managers+fachada, Hilt, tests, detekt — ahí está la receta y lo que NO se movió).
   Los `PLAN_*.md` y demás docs de `_ARCHIVO/` están ✅ EJECUTADOS: referencia histórica, NO tareas.
5. Pídele la tarea y dile que **siga el MVVM y las convenciones del archivo 09** (incluida la
   política de comentarios y los campos "⚠️ LO POSEE XManager").
6. Si el asistente necesita un archivo concreto, búscalo en la tabla "Key files" (archivo 04/05)
   y pásale solo ese.
7. **Tras cualquier cambio, actualiza estos docs (00–14)** y, si es user-facing, el README **público** de la raíz del repo (ver 09). Las **1436 ejecuciones de tests** (198 `:app` + 612 `:shared` JVM + 626 `:shared` iOS) deben seguir en verde. Las 810 de Android, medidas el 2026-12-31 en Windows (PR #216 con el #214 ya unido); las de iOS son la suma esperada: las 612 comunes y 14 que son de `shared/src/iosTest`. El CI corre las tres (`pr-quality-gate.yml` e `ios-quality-gate.yml`).

**EN:**
1. Upload/paste this whole folder (or just the relevant files) to the assistant.
2. Give it the task and tell it to **follow MVVM and the conventions in file 09**.
3. If it needs a specific source file, find it in the "Key files" table (file 04/05) and pass
   only that one.
4. **After any change, update these docs (00–14)** and, if user-facing, the **public** root README (see 09).

---

## Mapa de archivos / File map

> **🆕 (2026-07-21) La carpeta está dividida por ARQUITECTURA.** El juego tiene **dos modos
> principales** y su documentación ya no se mezcla:
>
> | Carpeta | Modo |
> |---|---|
> | **`MUNDO/`** | 🌎 **Mundo libre POW** — open world, misiones, zombis, interiores, servidores |
> | **`SF/`** | 🥊 **Peleas "Titulación por Combate"** — empieza por `SF/00_SF_INDEX.md` |
> | raíz | lo COMPARTIDO por ambos (arquitectura, datos, convenciones) |
>
> **➡️ Empieza SIEMPRE por [`_SESION_ACTUAL.md`](_SESION_ACTUAL.md):** estado vivo del trabajo,
> qué está pendiente y a qué IA conviene delegar cada cosa.

> ### 🧠 Cómo funciona la memoria entre IAs (LÉELO SI VAS A TRABAJAR AQUÍ)
>
> A este proyecto entran **varias IAs distintas** (Opus, Fable, Sol, Gemini…) y **ninguna
> recuerda nada** de otra sesión ni de otro asistente. La memoria del proyecto es esta carpeta,
> y se divide en tres capas con reglas distintas:
>
> | Capa | Archivo | Regla |
> |---|---|---|
> | **Memoria de trabajo** | `_SESION_ACTUAL.md` | **Ventana de 2 días · máx. 200 líneas.** Lo único que se lee SIEMPRE. Lo que pase de ahí se purga. |
> | **Conocimiento estable** | `00`–`13`, `MUNDO/`, `SF/`, `../iosApp/README.md` | Se ACTUALIZA cuando cambia el código. No lleva historia de sesiones. |
> | **Histórico** | `_ARCHIVO/` | Solo lectura, para arqueología. **NO son tareas.** |
>
> **La regla que hace que esto funcione:** `_SESION_ACTUAL.md` se lee en cada arranque, así que
> cada KB de más se paga en tokens **todas las veces**. Mantenerlo corto no es estética: es lo
> que deja presupuesto para trabajar. Al cerrar sesión, **purga a `_ARCHIVO/` lo que ya pasó de
> 2 días** y deja solo el estado vivo. El procedimiento exacto está en su propia cabecera.

### Compartido (raíz)

| # | Archivo / File | Contenido / Contents |
|---|---|---|
| — | `_SESION_ACTUAL.md` | **🧠 MEMORIA COMPARTIDA ENTRE IAs.** Ver el recuadro de abajo: es el ÚNICO punto de traspaso entre asistentes. **Ventana de 2 días, techo de 200 líneas.** Se actualiza SIEMPRE antes de cerrar. |
| 00 | `00_INDEX.md` | Este índice + prompt de reuso / This index + reuse prompt |
| 01 | `01_ARCHITECTURE.md` | Visión general, MVVM, navegación, build, stack / Overview, MVVM, navigation, build, stack |
| 02 | `02_DATA_LAYER.md` | Room (DB v8), DAOs, entidades, cachés, repos, red / Room, DAOs, entities, caches, repos, network |
| 07 | `07_OTHER_FEATURES.md` | Menú principal, ajustes, ShineCTO, coleccionables (+ 🥊 SF; ⚠️ su parte de SF debería migrar a `SF/`) |
| 09 | `09_CONVENTIONS_GOTCHAS.md` | Convenciones, reglas de gama baja, protocolo de actualización de docs |
| 10 | `10_ARQUITECTURA_SEPARACION.md` | 🧭 **¿EN QUÉ ARCHIVO TOCO ESTO?** Mapa de la separación tras el refactor de la Fase 5: los 2 módulos, MVVM, el patrón PARCIAL, tabla de "quiero cambiar X → archivo Y" y los 6 errores que más caro salen. **Pensado para que hasta una IA pequeña pueda trabajar aquí.** |
| 11 | `11_SEPARACION_IOS_ANDROID.md` | 🧭 **iOS y Android: dónde va cada cosa. EMPIEZA AQUÍ si vas a tocar código que corre en las dos.** Árbol de decisión (¿commonMain, `expect/actual` o Controller?), las 10 costuras que existen, los 4 controllers, dónde vive la navegación de cada plataforma, qué se queda en `:app` y por qué, gama baja, y **las 6 trampas que solo se ven abriendo el simulador** (§8bis). **Escrito para alguien que acaba de entrar al equipo.** |
| — | `PLAYSTORE_formulario_seguridad_datos.md` | 🛡️ **Play Store: formulario de Seguridad de los datos + políticas.** Valores EXACTOS aprobados, errores que nos rechazaron y checklist antes de cada envío. **Léelo antes de tocar la ficha o subir versión.** |
| — | `PLAN_MIGRACION_KMP.md` | 🍏 **Migración a Kotlin Multiplatform / iOS — el plan global.** Acoplamiento MEDIDO, estado de las libs KMP, decisión del mapa y qué NO se puede portar. **Estado (07-30): el modo pelea CORRE ENTERO en iOS, con menú, Ajustes y Coleccionables.** **Decisión 2026-11-21: iOS se publica solo con Titulación por Combate; el mundo abierto queda exclusivo de Android.** |
| — | `SETUP_PC_NUEVA.md` | 🖥️ **Poner el repo a compilar en una PC Windows nueva.** Los 4 archivos que NO viajan por git (⚠️ `gradle-wrapper.jar` bloquea hasta `gradlew`), la prueba de humo y cómo se verifica iOS desde Windows. |
| 12 | `12_PLAN_MUNDO_ABIERTO_iOS.md` | ⏸️ **EN PAUSA (2026-11-21):** iOS se lanza solo con Titulación; no retomar sin decisión del dueño. 🌎🍏 **Portar el MUNDO ABIERTO a iOS — plan medido.** Cuánto es (30 302 líneas), los 2 bloqueadores contados (osmdroid y `R.string`) y las 8 fases en orden, con **la cadena exacta que bloquea el `WorldMapViewModel`** y por qué se paró donde se paró. El tamaño y los límites de tienda están en el doc 13. **Léelo antes de tocar `map_exterior` o `interiores`.** |
| 13 | `13_ASSETS_Y_TAMANO.md` | 🗜️ **Qué se sube a cada tienda y cuánto puede pesar.** Los límites REALES verificados en la fuente (**Play: 500 MB de módulo base ← el que aprieta · App Store: 4 GB, los 200 MB son solo un aviso**), dónde está el peso del AAB medido, **qué formato de audio va en cada sitio y por qué** (Ogg solo-Android por el bucle; `.m4a` para lo compartido porque iOS no lee Ogg) y el plan de adelgazamiento con `tools/optimizar_assets_produccion.sh`. **Léelo antes de añadir cualquier asset.** |
| 14 | `14_INSTALAR_EN_IPHONE_Y_SIMULADOR.md` | 📲 **Instalar POW en un iPhone y en el simulador, paso a paso.** Cada paso a mano (Android Studio / Xcode) y por terminal (lo que hace una IA). Firma con cuenta gratuita sin tocar el proyecto, "Desarrollador no confiable", el límite de 7 días, ⚠️ **Xcode 27 ya no trae `Simulator.app`**, y la tabla de errores (incluido "el combate no suena" = modo silencio). **MEDIDO 2026-11-15.** |
| 15 | `15_ESTANDAR_ARTE.md` | 🎨 **Estándar de arte: medidas, estilo y ropa fija de todo lo que se dibuja** (cómic, isométrico, 2D, objetos y fondos). Lo vigila `ArtStandardTest`. Léelo antes de pedir o integrar arte. |
| — | `RESULTADO_MAC_appstore_final.md` | 🍏 **Prueba final de iOS para la App Store (Mac, 2026-11-21).** Tests de `:shared` en iOS y JVM, builds Release (heap de 6 GB, `ARCHS=arm64`), bundle (ícono, manifiesto ampliado y medido, cifrado), recorrido en simulador de iPhone/iPad y en un iPhone 15 real, decisiones del dueño (Modo Desarrollador solo en Debug, iPad a pantalla completa, personas reales con nota al revisor), capturas de tienda y **pasos de App Store Connect**. Sustituye al traspaso `PROMPT_MAC_appstore_final.md` (retirado). |
| — | `APPSTORE_FICHA.md` | 🛍️ **La ficha de la App Store, lista para pegar.** Nombre, subtítulo, texto promocional, palabras clave y descripción en español e inglés con sus longitudes medidas, categoría, privacidad ("Actividad en juegos", sin vincular a la identidad ni rastreo), cuestionario de edad, disponibilidad (desmarcar Mac y Vision Pro), orden de capturas y nota para App Review. Lo que decide el dueño va marcado 🟡. |
| — | `TRASPASO_CHATGPT_APPSTORE.md` | 📦 **Archivar, subir y enviar una versión de iOS, comando por comando.** Es lo que se le entrega a ChatGPT; al día para la 1.0.2 (4). |
| — | `PR_214_DESCRIPCION.md` | 📝 **Descripción al día del PR #214 (iOS 1.0.2).** La que se ve en GitHub quedó atrasada; vale esta. |
| — | `RESPUESTA_APP_REVIEW_2026-11-29.md` | ✉️ La nota con la que Apple aprobó la 1.0. |
| — | `../iosApp/README.md` | 🍏 **El proyecto Xcode.** Cómo compilarlo (⚠️ el framework de Kotlin NO se construye solo), qué assets entran en el bundle y qué ajustes de Xcode no se tocan. **Para añadir una pantalla a iOS se toca `PowAppIos.kt`, no este proyecto.** |

### 🌎 `MUNDO/` — mundo libre POW

| # | Archivo / File | Contenido / Contents |
|---|---|---|
| 03 | `MUNDO/03_DOMAIN_MODELS.md` | Modelos puros + IA (NpcAiManager, PoliceManager, PrankedyManager) + modelos zombi |
| 04 | `MUNDO/04_MAP_EXTERIOR.md` | Open world: WorldMapViewModel + parciales, estado, render, policía |
| 05 | `MUNDO/05_ZOMBIE_MINIGAME.md` | Minijuego zombi: VM, tick offline/online, constantes, render, diseñador |
| 06 | `MUNDO/06_INTERIOR_METRO.md` | Interiores ESCOM + metro + CollisionGrid |
| 08 | `MUNDO/08_SERVERS.md` | Servidores Node.js (open world v3 + zombi) + protocolo de red |
| 09 | **`MUNDO/09_MUNDO_3D.md`** | 🎮 Mundo abierto en 3D estilo PS1: cómo funciona, medidas, trampas y cómo regenerar sus archivos |
| 12 | **`MUNDO/12_PUENTE.md`** | 🌉 Con el dueño fuera: él le escribe a Claude, Claude dirige a Astra; rutas y apagado final |
| 13 | **`MUNDO/13_INTERIORES_3D.md`** | 🏫 Diseño de los interiores 3D de los campus: qué hay publicado, formato, etapas y decisiones pendientes del dueño |
| — | `MUNDO/CAMPAIGN/` | Campaña: overview + misiones 1-3 + secundarias |
| — | **`MUNDO/CAMPAIGN/05_DIAGNOSTICO_Y_PROPUESTA_CAMPANA.md`** | 🧭 **Diagnóstico del Modo Historia y propuesta de campaña (2026-12-19).** Arranque y misiones 1 a 3 contrastados con el código y con reproducciones en emulador, bug de la Misión 3 confirmado y reproducido, 29 hallazgos `D-xx`, propuesta (reglas de contagio, etapa del brote, Prankedy, Rey Grupero, Misión 4 en adelante), plan de cambios `C-xx` por hitos y 38 preguntas de diseño `Q-xx` para el dueño. **Es análisis y diseño: en el código solo está lo que dice su fila «Seguimiento».** |
| — | `MUNDO/NPC_SPRITES_PIPELINE.md` | Pipeline de sprites de NPC |
| — | **`MUNDO/CONTEXTO_MUNDO_Y_CAMPANA.md`** | 🔎 **Foto del mundo abierto y del Modo Historia tal como están en el código (2026-12-17):** cómo empieza la historia paso a paso, misiones, guardado, sistemas, bugs, diferencias con estos docs y preguntas de diseño abiertas. **Léelo antes de rediseñar la campaña.** |

### 🥊 `SF/` — peleas "Titulación por Combate"

Índice propio en **`SF/00_SF_INDEX.md`** (diseño, assets gráficos, audio, herramientas y las
reglas que más caro han salido). En el CÓDIGO el modo se sigue llamando `street_fighter`/`Sf*`.

### Estado vigente — dónde mirar

> **El estado VIVO vive en [`_SESION_ACTUAL.md`](_SESION_ACTUAL.md).** Empieza SIEMPRE ahí.
>
> El changelog acumulado (2026-07-20 → 07-22c: moveset 3rd Strike, fatality, combos, tutorial,
> subtítulos, STUN, crash de La Llorona, gama baja, WebP, motor Fase 1/2a/2b…) vive en el historial
> de git (se retiró del repo el 2026-11-21) para no pagarlo en tokens en cada sesión. El diseño de SF está en `SF/DISENO_ARCADE_SF_POW.md`.

**TITULACIÓN POR COMBATE — lo estable:**
- Al entrar se abre **3 GOLPES Y A DORMIR** (equipos 3 vs 3, iOS y Android). "Otros modos" lleva al menú: ARCADE /
  3 GOLPES Y A DORMIR / PRÁCTICA / IA VS IA / COMBOS Y TUTORIAL / RÉCORDS / EXAMEN EXTRAORDINARIO / BONUS /
  MULTIJUGADOR (Android: Render, P2P, Wi-Fi y BT; iOS: Render y Wi-Fi por IP).
- **Arcade:** cualquier peleador disponible (iOS: los 23; Android: los desbloqueados, 3 estudiantes al inicio) → Fácil/Medio/Difícil →
  escalera de 21 peleas en Android y 20 en iOS (`SfArcadeLadder`). Mapas al azar sin repetir; la dificultad pone la luz.
  Tabla peleador→mapa: **`SF/SF_STAGES_MAPS_UNLOCK.md`**.
- **Roster:** 24 seleccionables en Android y 23 en iOS (sin el Paramédico Cruz Roja; en iOS, todos desde el inicio). NO seleccionables: Lázaro / Granadero / Paramédico (alpha+shared) y las 4 transformaciones (Alebrije, CEO, Infección Biomédica, Guerrero Mictlán).
- **Escenarios:** 18 desbloqueables × 3 luces + Planetario IPN y CET 1 (se eligen solo con Modo Desarrollador; al azar pueden salir en IA vs IA, Extraordinario y Práctica).
- **Metamorfosis:** Presidenta ↔ Yoalli (≤1/4 de vida, ronda 2); Titán → Alebrije, Militar → Infección, Cuauhtli → Guerrero Mictlán y Espía → CEO (al acabarse la vida). **Gama baja:** tick ~30 fps, atlas ≤2048, CARGANDO.

### 📱 Qué corre en cada plataforma (actualizado 2026-11-21)

| Modo | Android | iOS | Nota |
|---|:---:|:---:|---|
| Menú principal, Ajustes, Coleccionables | ✅ | ✅ | Misma pantalla de `commonMain`, distinto Controller |
| 🥊 Titulación por Combate — 3 golpes y a dormir (lo que abre al entrar), arcade, práctica, IA vs IA, combos, récords, extraordinario, bonus | ✅ | ✅ | QA en iPhone 15 real (PR #188) |
| 🥊 Multijugador de Titulación (Render / Wi-Fi / BT / P2P) | ✅ | ✅ | iOS desde la 1.0.1: Render y Wi-Fi escribiendo la IP del anfitrión. Solo Android: BT, descubrir salas Wi-Fi (`sfDescubrimientoLanDisponible()`) y P2P |
| 🌎 Mundo libre, interiores, zombis | ✅ | — | Exclusivo de Android (decisión 2026-11-21). Plan iOS en pausa: `12_PLAN_MUNDO_ABIERTO_iOS.md` |
| 📖 Modo Historia | ✅ | — | Exclusivo de Android; vive sobre el mundo abierto |

**— = no se pinta en iOS.** Desde el 2026-11-21 `MODOS_EN_OBRAS_VISIBLES = false`: el menú de iOS ya no
enseña botones EN OBRAS (Apple rechaza funciones anunciadas que no funcionan, Guideline 2.1) y
`PowModosTest` falla si alguien lo sube encendido. Encenderlo solo en una build local de comparación.

⚠️ **Quien decide esta tabla es `PowModos.kt`**, no la UI, y hay TRES preguntas distintas:
`disponible()` (¿se juega?), `enObras()` (¿se pinta sin jugarse?) y `sePinta()` (¿aparece?).
Añadir un modo a `modosDe(IOS)` **no lo porta**. Detalle en `11_SEPARACION_IOS_ANDROID.md` §5.

### Docs de trabajo / Working docs (no son 00–13)

> ⚠️ **La RUTA de esta tabla importa.** Casi ninguno de estos archivos está en la raíz de la
> carpeta: viven en `SF/`, `MUNDO/` o `_ARCHIVO/`. Buscarlos por el nombre suelto no los encuentra.

| Archivo / File | Contenido / Contents |
|---|---|
| **`SF/FLUJO_ASSETS_SF.md`** | **⭐ FLUJO COMPLETO de assets de pelea: identificar → recortar → empacar → QA + trampas conocidas.** |
| `GUIA_mantenimiento_no_senior.md` | **EMPEZAR AQUÍ si eres IA/dev nuevo:** 7 reglas, chuleta, qué NO hacer. *(sí está en la raíz)* |
| `SF/DISENO_ARCADE_SF_POW.md` | Diseño + avance del ARCADE POW (escalera, desbloqueos, IA por fases). |
| **`SF/SF_STAGES_MAPS_UNLOCK.md`** | **18 mapas × 3 luces, peleador→hogar (tabla dueño), desbloqueos MP.** |
| **`SF/AUDIO_INVENTARIO_SF.md`** | **Qué audio tiene cada peleador, globales vs por-peleador, qué borrar, y el fix de tamaño AAB (atlas lossless→lossy 221→82 MB). Script `tools/sf_audio_review.sh`.** |
| `SF/AUDIT_SF_MULTIPLAYER.md` | Multijugador 1v1: protocolo, server `MultiplayerSF/`, BT/LAN. |
| `SF/ASSETS_STREETFIGHTER_MIGRACION.md` | Pipeline assets pelea (JSON, pack, migración SF→POW). |
| **`SF/SF_SPECIAL_VOICES_SFX.md`** | Voces/SFX v3: 21/21 español, cortes locales, Whisper, hashes, `MediaPlayer`; v1/v2 queda histórico. ✅ **2026-07-22: subtítulos de frases ACTIVOS** (`voiceSubtitlesEnabled=true`; frases curadas en `voice_phrases.json`, 64 `es` + `en` completo). |
| `SF/GUIA_regeneracion_sprites_croma.md` | Regenerar sprites croma pelea+mundo (proceso VIGENTE de recorte). |
| **`SF/PROMPT_SOL56_TANDAS_NUEVAS.md`** | **⭐ Prompt de las 10 hojas NUEVAS (20–29, moveset 3rd Strike) por personaje + rutas de assets + estándar de calidad.** |
| **`SF/PIPELINE_agregar_movimientos_y_personajes.md`** | **⭐ (2026-08-30) Receta reutilizable para agregar un movimiento nuevo (18 peleadores) o un peleador nuevo (19º): fases de diseño→motor→arte→pipeline→verificación, y quién hace qué (Claude/IA de imagen/dueño).** |
| **`SF/PROMPT_hoja30_contraataque_derribo.md`** | **⭐ (2026-08-29/30) Prompt de la hoja 30 (Contraataque + Derribo con Poder), 18/18 completos: layout de 3 filas y el historial de las 4 rondas de corrección (espaciado, rival dibujado, agarre reinterpretado a distancia, Fila 3 corta por 1 cuadro).** |
| `MUNDO/NPC_SPRITES_PIPELINE.md` | Recorte estándar de NPCs del mundo. |
| `CHECKPOINT_SENIOR_refactor.md` | Receta del patrón manager/Hilt/detekt (referencia). *(raíz)* |
| `MUNDO/CAMPAIGN/` | Guion Modo Historia (misiones 1–3 + side). |
| **`MUNDO/CAMPAIGN/PROMPT_GPT_ASSETS_CAMPANA_M2.md`** | **Prompts para generar con GPT el arte de campaña que falta hasta la Misión 2** (cómic de la M2, fondo del Salón 2009 y hojas isométricas de los protagonistas), con rutas de referencia y de salida dentro del repo. |
| **`MUNDO/CAMPAIGN/PROMPT_GPT_COMIC_M3_M4.md`** | **Prompts para rehacer con GPT las viñetas 19 a 30 del cómic** (Misiones 3 y 4) en el estilo de las primeras, con las elecciones por confirmar (P-12 a P-15) y cómo integrarlas. |
| **`MUNDO/CAMPAIGN/PROMPT_GPT_ASSETS_FINAL.md`** | **El encargo único con el arte de campaña que faltaba** (20 imágenes, hecho) y cómo se integró. Sirve de modelo. |
| **`MUNDO/CAMPAIGN/PROMPT_GPT_ASSETS_EXTRA.md`** | **El encargo de las 7 imágenes que faltaban** (ya integradas): Prankedy convertido, objetos y muebles isométricos. |
| `_ARCHIVO/` | **Histórico. NO son tareas.** Solo quedan los planes y traspasos que el código o los docs citan por nombre (`PLAN_DI_hilt.md`, `PLAN_SF_EN_iOS.md`, etc.). La purga del 2026-11-21 retiró 30 docs ejecutados o sin referencias; siguen en el historial de git. |

---

## Datos rápidos / Quick facts

- **Package root:** `ovh.gabrielhuav.pow`
- **Lenguaje / Language:** Kotlin + Jetpack Compose + Material 3
- **Arquitectura / Architecture:** MVVM estricto por *feature* / strict MVVM by feature
- **Servidores / Servers:** 3× Node.js + `ws` (open world `Multiplayer/`, zombi `MultiplayerInteriores/`, peleas `MultiplayerSF/`, que también usa iOS), dockerizados en Render
- **Room DB:** versión 8 (`MIGRATION_7_8` + destructive fallback)
- **336 archivos Kotlin / Kotlin files**, ~66k líneas (MEDIDO 2026-07-30), repartidos así:

  | Source set | Archivos | Líneas | Corre en |
  |---|---:|---:|---|
  | `shared/commonMain` | 101 | 20 576 | Android **+ iOS** |
  | `shared/androidMain` | 16 | 2 543 | Android |
  | `shared/iosMain` | 14 | **695** | iOS |
  | `app/src/main` | 205 | 42 632 | Android |

  **9 archivos pasan de 1000 líneas** (tabla con módulo en `10 §8`); solo 2 están en `:shared`.
  ⚠️ **`commonMain` tiene 0 imports de `android.*`** y eso no es negociable: es lo que hace que iOS
  compile.
- **🆕 Assets COMPARTIDOS SF⇄mundo (2026-07-15/17):** 3 de los 31 peleadores de "TITULACIÓN POR COMBATE"
  se arman EN RUNTIME desde los sets del mundo (`SPRITES/PLAYER|NPC/`) — sin sheets duplicados
  en el APK: Lázaro, Granadero y Paramédico. Los otros 28 (24 seleccionables y 4 transformaciones) tienen hojas
  dedicadas; Ryu/Ken **BORRADOS del repo (2026-07-26)** — eran huérfanos (no están en `SfFighterId`).
  Ver 07 y 09 §12.
- **Default map provider:** `CARTO_VOYAGER` (web, tiles reales hasta z20 / real tiles up to z20; no persistido / not persisted)
- **Auth / Autenticación:** Firebase Auth (Google Sign-In) en `data/auth/` (`AuthManager`, `AuthSession`).
  Obligatoria para el multijugador del mundo abierto; el de Titulación no pide cuenta (iOS no tiene cuentas); local/Modo Historia sin login.
  Los servidores verifican el ID token (`auth.js`, modo suave por `AUTH_REQUIRED`; no activarlo en `MultiplayerSF/`: su cliente no manda token). Política de privacidad (rama `gh-pages`): Android `policy_en_es.html`
  (Ajustes → Cuenta); iOS `policy_ios_en_es.html` (Ajustes → Privacidad).
- **Comentarios del código en español / Code comments in Spanish** (mantener / keep that style)

---

## Prompt de reuso / Reuse prompt

> **ES:** "Lee la carpeta `README for IAS` (ese es todo el contexto del proyecto POW).
> Implementa <tarea> siguiendo el patrón MVVM y las convenciones del archivo 09. No me pidas
> más código a menos que un archivo citado en las tablas 'Key files' (04/05) falte. Al
> terminar, dime qué líneas de estos docs (00–13) hay que actualizar (y del README público de la
> raíz si el cambio es user-facing)."
>
> **EN:** "Read the `README for IAS` folder (that is the full context of the POW project).
> Implement <task> following the MVVM pattern and the conventions in file 09. Don't ask me for
> more code unless a file referenced in the 'Key files' tables (04/05) is missing. When done,
> tell me which lines of these docs (00–13) to update (and the public root README if user-facing)."

---

## Relación con los otros docs / Relationship to the other docs

**ES:** La RAÍZ del repo tiene un `README.md` **público** (en inglés, orientado a humanos) que es la
visión general. Esta carpeta (`00`–`11`) es la versión **granular y por archivo** para alimentar a un
asistente de IA: incluye firmas de funciones, campos de estado, pseudocódigo y *gotchas* que el README
público no lista. *(Antes había aquí copias `README.md` (136 KB) y `plan.artifact.md` redundantes con
`00`–`09`; se eliminaron el 2026-06-22 para no mantener triplicado.)* Si hay contradicción, **el código
manda**; luego sincroniza estos docs y, si es user-facing, el README público de la raíz.

**EN:** The repo ROOT has a **public** `README.md` (English, human-oriented) = the overview. This folder
(`00`–`09`) is the **granular, per-file** version meant to be fed to an AI assistant: it includes function
signatures, state fields, pseudocode and gotchas the public README doesn't. *(Redundant `README.md` (136 KB)
and `plan.artifact.md` copies were removed from here on 2026-06-22.)* On contradiction, **the code wins**;
then sync these docs and, if user-facing, the public root README.

**Actualización SF 2026-07-18 (Fix 18l):** la IA de `StreetFighterViewModel` es compartida por
Arcade/VS/IA-vs-IA/Autoplay; se corrigió el aterrizaje eterno en `JUMP_*`, la orientación tras
cruces, hitboxes BODY/LEGS, variedad/defensa/cooldowns y el bucle de hit-stun. El auditor ahora
falla por pasividad o timeout y valida 306 cruces everyone-vs-everyone; detalle en `07` y
`SF/DISENO_ARCADE_SF_POW.md`.

**3 golpes y a dormir:** modo de equipos 3 contra 3, selección manual o aleatoria, con los sprites originales. Desde el 2026-12-19 es lo que se abre al entrar a Titulación (iOS y Android). New offline 3-vs-3 team mode with manual/random selection and original sprites. Ver `SF/TRES_GOLPES_Y_A_DORMIR.md`.
