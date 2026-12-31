# 3 golpes y a dormir — equipos 3 vs 3

ES: Pantalla que se abre al entrar a Titulación por Combate desde la 1.0.2 de iOS (también en Android); su botón «Otros modos» lleva al menú de modos, donde están ARCADE y esta misma opción. Selector con los retratos ilustrados de 24 peleadores (23 en iOS, sin el paramédico),
tres espacios J1 y tres CPU. Elegir manualmente; tocar un espacio para quitarlo. Aleatorio
por equipo y Sortear los 6; sin duplicados dentro de cada equipo, espejos entre equipos válidos.
El orden de selección es el orden de entrada. En iOS se puede elegir a los 23; en Android,
solo a los desbloqueados (los demás salen en silueta con «?»). Las reglas del arcade siguen independientes.

Combate por eliminación, no al mejor de tres rondas. KO o timeout elimina al perdedor;
el ganador conserva su vida restante, súper e identidad metamorfoseada. El siguiente
peleador entra con vida completa, salvo que ya hubiera salido con «Relevo» (botón del HUD, espera de 1.5 s): vuelve con la vida y el súper que tenía. Hay un máximo de cinco duelos. Gana quien elimina
a los tres rivales. Revancha reinicia los seis; Cambiar equipos vuelve al selector de equipos.
Fácil / Medio / Difícil ajustan CPU. Mapa y luz al azar al empezar, fijos durante la serie.
Pausa y carga congelan el reloj; no hay guardado persistente de la serie ni premios arcade.

EN: Entry screen of Titulación por Combate since iOS 1.0.2 (also on Android). Offline 3-vs-3 elimination mode with manual or random teams, illustrated portraits,
24 fighters (23 on iOS; on Android only the unlocked ones can be picked), unique teammates and optional mirror opponents. The survivor
keeps remaining HP and super meter. Defeat all three opponents to win; rematch resets teams.

Archivos: dominio `SfTeamBattle`; parcial `StreetFighterTeamBattle`; selector `SfTeamSelectOverlay`;
enlaces de menú/controller/pantalla y rama de fin/relevo del ViewModel compartido.
El selector usa los retratos ilustrados, sin abrir atlas de combate.
Assets: `IMAGES/SELECTOR/grid.webp` e `IMAGES/SELECTOR/<ID>.webp` en STREETFIGHTER (ver `PELEADORES_V2.md`).
Regenerar `grid.webp` si cambia el orden de `SELECTOR_ROSTER`. Al combatir se cargan los activos y el siguiente de cada equipo.

## Validación realizada — 2026-11-06

- Compilación Android y suite completas correctas: `:app:compileDebugKotlin :shared:testAndroidHostTest :app:testDebugUnitTest`.
- Shared: 249 pruebas; app: 129 pruebas; cero fallos. Incluye diez pruebas de equipos y dos de recursos.
- `git diff --check` sin errores. Hoja de veinte sprites revisada visualmente (1280x256, 185444 bytes).
- Recursos de texto ES/EN en paridad. Generador reproducible (entonces): `python tools/build_team_roster.py` (Pillow); hoy no está en el repo, ver «Selector ilustrado» en `PELEADORES_V2.md`.
- Sin prueba manual en dispositivo/emulador ni compilación iOS desde Windows.
- Prueba manual pendiente: Otros modos → 3 golpes y a dormir; elegir 3+3 manualmente,
  quitar/cambiar un espacio y probar sorteo individual y de los seis; iniciar, perder/ganar
  duelos, verificar HP del superviviente, entradas de relevo, tercera eliminación, pausa,
  revancha y regreso a Cambiar equipos. Probar selección horizontal y vertical en pantalla pequeña.
