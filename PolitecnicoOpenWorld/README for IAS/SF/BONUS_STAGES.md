# 🎁 BONUS STAGES del arcade (rondas de bonificación) · 2026-12-01

> Rondas aparte entre peleas del arcade, al estilo SF clásico (romper el coche), con humor propio:
> impresora, piñata, costal y exámenes. **Hoy son jugables los CUATRO** (Impresora, Piñata, Costal y Lluvia de exámenes). `SfBonusKind.implemented`
> permite apagar uno sin tocar el calendario.
> ⚠️ NO confundir con los **poderes bonus** (`BONUS_POWER_*`, `bonusPowerCount`): esos son
> movimientos extra de cada peleador. Aquí el prefijo es `SfBonusStage*` / `SfBonus*`.

## Cómo se juega
- **Calendario** (`SfBonusSchedule.AFTER_FIGHT`): tras ganar la pelea **4 → Impresora**, **6 → Piñata**,
  **10 → Costal**, **13 → Exámenes** (final de cada grupo de rivales). `bonusAfterFight(step)` ignora los
  tipos no implementados. Los bonus se juegan entre las 21 peleas de la escalera (20 en iOS, sin el paramédico: ahí caen una pelea después del final de cada grupo; `isBoss`/`isFinal` siguen por índice).
- **Reglas** (`SfBonusRules`, todo constantes ajustables jugando): Impresora 30 s en Medio (40 s Fácil,
  25 s Difícil) y vida 550 (400 / 700). Nota S/A/B/C por puntaje; **S y A** → la siguiente pelea nace con el
  medidor de súper lleno. El bonus **nunca** cuenta como derrota ni toca `arcadeLossStreak`; hay botón SALTAR.
  **Piñata:** 25 s en Medio (30 / 20) y vida 400 (300 / 500); cuelga de una cuerda y se balancea ±28° (periodo
  2200 ms; 2600 Fácil, 1800 Difícil), así que su caja de golpe se mueve (`SfBonusRules.swing/targetBoxAt`,
  `SfBonusRun.tick` la actualiza). Misma nota que la impresora. Solo se le pega a la altura del torso/cabeza.
  **Costal (pera de combos):** no se rompe durante la partida; se mide la habilidad. Combo = golpes con menos de
  `comboWindowMs` entre sí (1000 / 800 / 650 ms). 40 / 30 / 25 s. Nota = 0.5·min(1, combo máx / 20) +
  0.5·min(1, daño total / 700). Con nota **S o A** el costal se rompe al terminar (`rompe-1..3`) y el resultado aparece
  1.6 s después (`SfBonusRules.COSTAL_BREAK_DELAY_MS`).
  **Lluvia de exámenes:** caen hojas con gravedad (`SfExamRain`, modelo puro): una cada 1100 / 900 / 750 ms, cada sexta es
  dorada y vale doble. Un golpe o proyectil las rompe; si tocan el piso se pierden. El Súper Art rompe todas las del aire.
  Nota = puntos acertados / (acertados + perdidos). El rival oculto sigue al jugador a 70 px hacia el centro.
- **Práctica suelta:** menú de modos → **BONUS** → elegir bonus → peleador.
- **Guardado:** `SfArcadeSession.pendingBonus` (y su espejo `SfArcadeRepository.ArcadeSession`) recuerda un
  bonus pendiente; al retomar la campaña se reinicia ese bonus. Es opcional y con default, así que los
  guardados viejos cargan igual.

## Cómo está hecho
- **Lógica pura** (`domain/models/streetfighter/`): `SfBonusStage.kt` (tipos, calendario, reglas, `SfBonusTarget`)
  y `SfBonusRun.kt` (máquina de estados: reloj por `dt`, daño, resultado, nota; `SfBonusHit`).
  Tests: `SfBonusStageTest`, `SfBonusRunTest`, `SfArcadeSessionBonusTest`, `SfArcadeRepositoryTest`.
- **Parcial del VM** (`features/streetfighter/viewmodel/StreetFighterBonusStage.kt`): `startBonusStage`,
  `tickBonusStage`, `bonusAttackCollided`, `bonusFireballs`, `bonusSkip/bonusContinue`. `bonusRun != null`
  ⇔ hay un bonus: el rival es un peleador **inerte y oculto** (mismo id que el jugador, clavado al centro del
  blanco cada tick), la cámara es fija, y los golpes/proyectiles dañan el **blanco** (`SfBonusTarget`), no al
  rival. Guardas `if (bonusRun != null) return` en `applyAttackHit/applyThrow/applyCounterThrow/applyPowerThrow`
  evitan que el rival oculto reciba daño o cierre la ronda. `resetInternals()` apaga `bonusRun`.
- **Dibujo** (`features/streetfighter/ui/`): `SfBonusStageRenderer.kt` (placeholder por código + HUD),
  `SfBonusArt.kt` (carga del atlas), `SfBonusOverlays.kt` (resultado, SALTAR, selector).
- **Entrada al arcade:** `arcadeContinue()` arranca el bonus si toca; el checkpoint de `handleArcadeMatchEnd`
  guarda el bonus pendiente solo al GANAR.

## Arte
Cada bonus carga su arte **directo** de `app/src/main/assets/STREETFIGHTER/BONUS/`: un atlas `<nombre>.webp` (RGBA, fondo
transparente) y su `<nombre>.json`. No hay herramienta de recorte en el repo ni paso de build: para cambiar el arte se
reemplaza el WebP y se ajusta el JSON.

| Bonus | Archivos | Cuadros |
|---|---|---|
| Impresora | `impresora` | `estado-1..6` (reposo ×2 y 4 fases de daño), `destruida` |
| Piñata | `pinata` + `dulces` (efectos) | `estado-1..4`, `rota-1/2` · `dulce-1..14`, `confeti-1..4` |
| Costal | `costal` | `golpe-1..5`, `rompe-1..3` |
| Lluvia de exámenes | `examen` | `hoja-1..4`, `rota-1..4`, `piso-1..2` |

Formato del JSON: `{ "drawScale": 0.5, "frames": { "<cuadro>": { "src": [x, y, w, h], "origin": [ox, oy] } } }`.
`src` es el recorte dentro del WebP (px), `origin` el ancla dentro de ese recorte (px del atlas) y `drawScale` la escala con
que se dibuja (los atlas van al doble del tamaño de juego: 0.5). Anclas: la impresora, centro-abajo; los estados de la piñata
y el costal, **la punta de la cuerda/cadena** (se dibujan rotados alrededor de ese pivote); piezas sueltas (mitades, dulces,
hojas, confeti), el centro.

Los atlas viven en `STREETFIGHTER/BONUS/` y **no** en `IMAGES/` ni `DATA/` a propósito: no son atlas de peleadores y el CI
(`sf-fighter-assets.yml`) exige una receta reproducible para los JSON con `frames` que aparecen en `DATA/`. iOS los incluye
solo (el `rsync` copia todo `STREETFIGHTER/`). Si falta un atlas o falla al decodificar, `loadBonusArt` devuelve null y el
renderer dibuja un placeholder por código: el bonus se juega igual.

Se generaron una sola vez a partir de hojas con fondo croma verde (una por bonus, en `newSFAssets/BonusStages/<Bonus>/`),
que se conservan como referencia del arte original; el juego no las usa. Para agregar otro bonus: tipo en `SfBonusKind`,
números en `SfBonusRules`, dibujo en `SfBonusStageRenderer`, atlas en `BONUS/` y `implemented = true`.

## Limitación conocida: cámara y salto
En un bonus la cámara es FIJA, pero `drawScene` conserva el parallax vertical del fondo al saltar (`jumpFrac`, según la
altura del peleador). Resultado: al saltar el fondo baja y el blanco no, así que parece que el blanco "sigue" al jugador.
No se corrigió a propósito (pendiente). Arreglo de una línea: `jumpFrac = 0f` cuando `state.bonusVisual != null`.

## Pendiente
- Arreglar la limitación de cámara de arriba.
- Sonidos propios (hoy se reusan los golpes), balance afinado en dispositivo.
- En iOS/Android esto se verificó solo por lectura de código y pruebas puras: jugarlo en dispositivo.
