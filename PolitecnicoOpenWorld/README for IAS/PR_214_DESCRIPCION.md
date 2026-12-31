# Descripción al día del PR #214 (iOS 1.0.2)

**Vale esta, no la que se ve en GitHub.** La del [PR #214](https://github.com/gabrielhuav/PolitecnicoOpenWorld/pull/214) se
quedó en el 2026-12-19: dice que primero se une y luego se sube a Apple (es al revés) y no menciona la memoria, el cierre
de los remates ni las pruebas nuevas. El dueño decidió el 2026-12-30 no editarla allá y dejarla aquí.

Está en inglés, como todos los PRs del repo. Si algún día se quiere poner en GitHub, se copia tal cual lo que sigue a la línea.

---

## Summary

Prepares **POW for iOS 1.0.2 (build 4)**. 1.0.1 (3) has been live on the App Store since 2026-12-05; a full review of that build on the iPhone 17 simulator found UI problems in Titulación por Combate, fixed here in shared code (Android gets the same fixes). It also makes "3 golpes y a dormir" the entry mode, **cuts the memory used by fights, fixes a crash during finishing moves, and adds an iOS quality gate to GitHub Actions**.

**Merge order (owner's decision, 2026-12-30):** build 4 is uploaded and submitted to Apple from this branch first; this PR is merged once 1.0.2 is in review. Keep the `manual-play-upload` label.

## Changes

### Stability and memory (iOS)

- **Fixed a crash during finishing moves** (`SfSceneRenderer.kt`). The victim's tint fades in, and for a few milliseconds its alpha rounds to 0; Skia then returns a null colour filter, Skiko throws `Can't wrap nullptr` while drawing, and iOS closes the app. Reproduced by a test that fails without the fix.
- **One image per frame instead of whole atlases** (`SfRecortes.kt`, `SfHojasDePelea.kt`). Each fighter atlas is cut into trimmed frames and freed, so Skia uploads only the visible frame. Android keeps its current path. Same 3 vs 3 fight on an iPhone SE simulator, Debug:

  | | Before | After |
  |---|---|---|
  | App + GPU memory, median | 1382 MB | 436 MB |
  | App + GPU memory, peak | 2068 MB | 507 MB |
  | CPU | 109 % | 31 % |

- iPhones with 2-3 GB of RAM load the eight double-density fighters at half resolution.
- Fight images are released when leaving a fight and on system memory warnings.

### CI

- New **iOS Quality Gate** (`ios-quality-gate.yml`): shared tests on an iOS 18.5 simulator, a Debug build of `POW.app`, and a smoke run where the app fights by itself on an iPhone 8 (iOS 16.4) and an iPhone XR (iOS 18.5). It fails if the app closes, logs a crash, hangs or goes over the memory limit (`tools/ios_humo.sh`).
- The PR Quality Gate now guards the Gradle property that prevents the Kotlin/Native and Metal deadlock fixed in 1.0.1.

### Gameplay and UI

- **Titulación por Combate opens on "3 golpes y a dormir"** (owner's decision, 2026-12-19; `StreetFighterScreen.kt`). The 3 vs 3 team selector replaces the Arcade fighter select as the entry screen on iOS and Android. Its bottom-left button now reads **"Other modes"** (was "← Back") and opens the mode menu, where Arcade, Practice, Multiplayer and the rest remain. After a team fight, leaving returns to the team selector as before.
- **Team selector respects the horizontal safe area** (`SfTeamSelectOverlay.kt`): the Dynamic Island covered the P1 panel and the first roster card. The exit dialog of a team fight now offers "Change teams" instead of "Change character".
- **Pause menu always scrolls** (`StreetFighterScreen.kt`). It only scrolled in team battles, so in a 1v1 fight in landscape "Salir al menú / Exit to menu" was off-screen. It also respects the safe-drawing insets now.
- **Multiplayer dialog and the Wi-Fi error screen respect the safe area** (`SfOnlineOverlays.kt`). Horizontal safe-drawing insets + 16 dp, so the "Code" field and the RETRY button no longer sit under the Dynamic Island in landscape. Both backgrounds are opaque, so the mode list no longer shows through.
- **Host IP field opens the decimal keyboard** instead of the letters keyboard; `SfLanIp.filtrarEntrada` turns a comma into a dot for locales whose decimal key is a comma.
- **Network messages follow the game language** (new `SfAvisoDeRed.kt`). Errors from the Render server (`Sala no encontrada o llena`, `El anfitrión rechazó tu solicitud`…), `SfMatchClient` and `IosSfLanClient` were shown in Spanish with the app in English. The ViewModel now translates them when it shows them; unknown/system messages are shown as-is. **The server and the wire protocol are unchanged**, so published clients keep working.
- **Every button is visible again** in the end-of-fight, Arcade result, tutorial, join-request and Bluetooth rows. `PowButton` fills the row, so only the first one showed.
- **The team selector fits on an iPhone SE and on Android**: "FIGHT!" and the difficulty labels were clipped. The "WAITING" banner is now translated.
- Two strings that read like internal notes: "(for recording)" in AI vs AI and "(Render free plan)" while connecting (ES/EN, shared resources only).
- iOS version **1.0.2 (4)** in `project.pbxproj`. Android `versionName` untouched.
- Docs: `README for IAS` brought up to date. `09` §14 explains why the app closed on iPhone and how to check it; `TRASPASO_CHATGPT_APPSTORE.md` has the upload steps; `APPSTORE_FICHA.md` has the 1.0.2 texts.

## QA

- `bash tools/check_kmp_test_names.sh && ./gradlew :shared:iosSimulatorArm64Test :shared:testAndroidHostTest :app:testDebugUnitTest`: **578 iOS + 564 shared Android + 167 app, 0 failures**. The iOS tests draw every fighter, pose and finisher with the real Skia.
- Self-playing smoke runs on the iPhone SE simulator: 15 min / 7 fights and, on the final build, 8 min / 3 fights, with trips to the background. Same process throughout, 232 MB peak in the low-memory profile. The 15-minute run also received simulated memory warnings.
- GitHub Actions green on `070116c`, including both smoke runs.
- Unsigned Release build 1.0.2 (4): privacy manifest complete, no API newer than iOS 16 without a guard.
- Android emulator (Pixel 9, API 36): team selector, a full 3 vs 3 fight, the end-of-fight buttons and the Bluetooth buttons.
- iPhone 17 simulator (iOS 27.0), Debug build of `e7bc400`:
  - 1v1 Practice pause menu scrolls down to "Salir al menú", which exits to the main menu.
  - Multiplayer dialog (ES and EN) keeps the "Code" field inside the margins; opaque background.
  - Joining room `ZZZZ` in English shows **"Room not found or full"** (was "Sala no encontrada o llena").
  - Joining `10.255.255.1` shows the Wi-Fi error screen inside the margins with an opaque background; the Host IP field opens the decimal keyboard.
  - AI vs AI description reads "Watch two CPU fighters battle at NIGHTMARE difficulty".
  - Home → TITULACIÓN POR COMBATE opens the team selector (ES and EN); "Other modes" → ARCADE still works and comes back; a team fight → pause → "Exit to menu" → re-entering opens the team selector again; the exit dialog says "Change teams".
  - No `POW-CRASH` and no relaunch in the simulator log.

## Screenshots

| | |
|---|---|
| Entry screen: 3 golpes y a dormir, ES<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/e7bc4006b3205d36167411261b69d40bde7bf43a/pr-screenshots/ios-1.0.2/team-default-es.png" width="420"> | Entry screen, EN ("Other modes")<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/e7bc4006b3205d36167411261b69d40bde7bf43a/pr-screenshots/ios-1.0.2/team-default-en.png" width="420"> |
| Pause menu, 1v1 (before: 1.0.1)<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/before-pause-es.png" width="420"> | Pause menu scrolled (after)<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/pause-scroll-es.png" width="420"> |
| Multiplayer dialog EN (before: 1.0.1)<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/before-multiplayer-en.png" width="420"> | Multiplayer dialog EN (after)<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/multiplayer-en.png" width="420"> |
| Multiplayer dialog ES<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/multiplayer-es.png" width="420"> | Room not found, EN<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/room-not-found-en.png" width="420"> |
| Wi-Fi error screen, EN<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/lan-error-en.png" width="420"> | Host IP decimal keyboard<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/host-ip-keyboard-en.png" width="420"> |
| AI vs AI description, EN<br><img src="https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/18824cb739d8d413dc059e079e08e1f9a2dfdc18/pr-screenshots/ios-1.0.2/ai-vs-ai-en.png" width="420"> | |

## Notes

- Not yet verified on a physical iPhone: an old, low-memory device (the simulator does not close apps for memory), joining as **guest over Wi-Fi** from a clean install (local network prompt), and the Dynamic Island clearance.
- Two causes are proven: the 1.0.1 deadlock and the finishing-move crash. For the other closures there is no device crash report, so memory is the most likely cause, not a confirmed one.
- Build 4 is uploaded and submitted only with the owner's OK, before merging this PR.

🤖 Generated with [Claude Code](https://claude.com/claude-code)
