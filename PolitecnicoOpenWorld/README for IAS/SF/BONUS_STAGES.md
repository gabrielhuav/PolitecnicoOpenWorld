# 🎁 BONUS STAGES del arcade (rondas de bonificación) · 2026-12-01

> Rondas aparte entre peleas del arcade, al estilo SF clásico (romper el coche), con humor propio:
> impresora, piñata, costal y exámenes. **Hoy son jugables los CUATRO** (Impresora, Piñata, Costal y Lluvia de exámenes). `SfBonusKind.implemented`
> permite apagar uno sin tocar el calendario.
> ⚠️ NO confundir con los **poderes bonus** (`BONUS_POWER_*`, `bonusPowerCount`): esos son
> movimientos extra de cada peleador. Aquí el prefijo es `SfBonusStage*` / `SfBonus*`.

## Cómo se juega
- **Calendario** (`SfBonusSchedule.AFTER_FIGHT`): tras ganar la pelea **4 → Impresora**, **6 → Piñata**,
  **10 → Costal**, **13 → Exámenes** (final de cada grupo de rivales). `bonusAfterFight(step)` ignora los
  tipos no implementados. La escalera de 16 rivales NO cambia (`isBoss`/`isFinal` siguen por índice).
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
Hoja fuente en `newSFAssets/BonusStages/Impresora/Impresora_01_Estados.jpeg` →
`python3 tools/slice_sf_bonus_props.py` (solo Pillow; `--list` = dry-run) → `IMAGES/BonusImpresora.webp` +
`DATA/bonus_impresora.json` (`estado-1..6` + `destruida`; `drawScale` 0.5 → 130 px en juego). Si el atlas falta
o falla, el renderer cae al placeholder y el bonus se juega igual.

**Piñata:** `Pinata/Pinata_01_Estados` (estado-1..4 + rota-1/2) y `Pinata/Pinata_02_Dulces` (dulce-1..14 +
confeti-1..4) → `python3 tools/slice_sf_bonus_props.py pinata dulces` → `BonusPinata`/`BonusDulces` (webp + json).
Los estados anclan en la PUNTA DE LA CUERDA (se dibujan rotados alrededor de ese pivote); el daño elige el cuadro
(`SfBonusRules.pinataFrameKey`). Al romperse caen las 2 mitades y sale una ráfaga de dulces y confeti
(`SfBonusEffects`, puro y determinista por tiempo). El recortador detecta las celdas como regiones de lo que NO es el
verde de fondo (sirve con o sin paneles). Las anclas (`origin`) se pueden ajustar a mano
en el JSON. Costal: `Costal/Costal_01_Estados` (golpe-1..5, rompe-1..3; todos anclan en la PUNTA DE LA CADENA, que no cae al centro
cuando el costal se balancea) y Examen: `Examen/Examen_01_Hojas` (hoja-1..4, rota-1..4, piso-1..2) →
`python3 tools/slice_sf_bonus_props.py costal examen`. Para agregar otro bonus: tipo en `SfBonusKind`, números en `SfBonusRules`, dibujo en
`SfBonusStageRenderer` y poner `implemented = true`.

## Limitación conocida: cámara y salto
En un bonus la cámara es FIJA, pero `drawScene` conserva el parallax vertical del fondo al saltar (`jumpFrac`, según la
altura del peleador). Resultado: al saltar el fondo baja y el blanco no, así que parece que el blanco "sigue" al jugador.
No se corrigió a propósito (pendiente). Arreglo de una línea: `jumpFrac = 0f` cuando `state.bonusVisual != null`.

## Pendiente
- Arreglar la limitación de cámara de arriba.
- Sonidos propios (hoy se reusan los golpes), balance afinado en dispositivo.
- En iOS/Android esto se verificó solo por lectura de código y pruebas puras: jugarlo en dispositivo.
