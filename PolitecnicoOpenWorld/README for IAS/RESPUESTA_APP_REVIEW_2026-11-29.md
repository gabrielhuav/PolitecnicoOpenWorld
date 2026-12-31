# Respuesta a App Review — Guideline 2.1 "Information Needed" (2026-11-29)

> ✅ **Resuelto:** reenviado el 2026-11-29 a las 11:52 con el build **1.0 (2)**, esta nota y el video;
> Apple lo aprobó y la app está **en la App Store desde el 2026-11-30**.
> ⚠️ **No reutilizar el texto:** es de la 1.0. Desde la 1.0.1 hay multijugador y servidor propio; la nota vigente está en
> `APPSTORE_FICHA.md`.

Envío `b6da07ae-3b59-4fff-8b0b-11e2d31992a8`, versión 1.0 (1). **No era un rechazo por errores ni por
contenido:** Apple pedía información. Al final sí hubo otro build (el 2, con todos los peleadores desde el
inicio, decisión del dueño). Pasos:

1. Grabar un video **en un iPhone real** con el iOS más reciente (sección "Video").
2. Pegar el texto de abajo en **Información para el equipo de revisión de apps → Notas** (reemplaza la
   nota anterior) y adjuntar el video en **Archivo adjunto**. Guardar.
3. En **Revisión de apps**, pulsar **"Volver a enviar a revisión de apps"** (solo cuando el dueño diga).

## Texto para "Notas" (EN)

Confirmado con el dueño (2026-11-29): Prankedy y Rey Grupero dieron permiso; la música de terceros se usa con permiso. Build 2: todos los peleadores disponibles desde el inicio en iOS.

```text
Thank you for the review. Here is the information you requested.

1. Screen recording: attached in the Attachment field of this section. It was recorded on an iPhone 15 running iOS 27.2.1 with build 1.0 (2). It starts on the Home Screen, launches the app and shows the typical flow: the fighter select, an Arcade fight, Collectibles (fighters and stages), Settings and the privacy policy. The app has no account registration or login, no user-generated content and no paid content.

2. Purpose and audience: POW – Titulación por Combate is a free 1v1 arcade fighting game with humor inspired by Mexican folklore (La Llorona, El Charro Negro, La Tzitzimime) and Mexico City student life. It is for teens and adults (rated 13+) who enjoy retro 2D fighting games, especially Spanish-speaking players. It offers a complete fighting game with local culture and humor that is free, has no ads or purchases and works fully offline.

3. How to use it: No setup, login or sample files are needed. On launch, tap "TITULACIÓN POR COMBATE". The Arcade starts at the fighter select: pick a fighter, tap "Confirmar", choose a difficulty and fight with the on-screen joystick and buttons (fights are played in landscape). "Otros modos" opens Práctica (pick fighter, rival, difficulty and stage), IA vs IA, Combos y Tutorial (step-by-step guided lessons), Récords and Examen Extraordinario. From the main menu, "COLECCIONABLES" shows the gallery of fighters and stages, and "AJUSTES" changes the language (Spanish or English) and audio and opens the privacy policy. All fighters and modes are available from the start; winning Arcade fights unlocks more stages and collectibles.

4. External services: None. The app runs entirely on the device and works offline. It uses no third-party SDKs, analytics, advertising, authentication, payment or AI services, and it collects no data. The only links open our privacy policy and support pages (GitHub Pages) in Safari.

5. Regional differences: None. The app works the same in every region where it is available. The interface is in Spanish and English and follows the device language or the in-app setting.

6. Regulated industry and third-party material: The app does not operate in a regulated industry. The artwork was created for this project; music, sound effects and voice lines are original or used with permission from their authors. The characters are original designs: figures from Mexican legends, generic characters (students, police officers, paparazzi, a corner-store owner) and parody caricatures, which are fictional and imply no endorsement by any person or institution. Two internet creators appear as fighters, Prankedy and Rey Grupero, and both gave us permission to use their names and likeness. We can provide the written permissions on request. Stages are original pixel-art illustrations of public places in Mexico City; the app is not affiliated with or endorsed by these institutions.
```

## Video (lo graba el dueño en su iPhone)

> **Así se hizo al final:** build 1.0 (2) Release instalado con `devicectl` (sin TestFlight); grabación
> con el propio iPhone, porque QuickTime por cable se corta al girar a horizontal; video pasado a la Mac
> con Captura de Imagen (no con AirDrop) y adjuntado desde el selector de archivos del sistema.

1. **Instalar el build que revisó Apple:** App Store Connect → TestFlight → Pruebas internas → crear un
   grupo, agregarte y activar el build 1. En el iPhone: app **TestFlight** → instalar POW. (El perfil
   gratuito de la instalación de Xcode venció el 2026-11-29 a las 12:49.)
2. **Activar la grabación:** Ajustes → Centro de control → agregar **Grabación de pantalla**.
3. **Grabar de 2 a 3 minutos, empezando con la app cerrada:** iniciar la grabación → abrir POW desde la
   pantalla de inicio → TITULACIÓN POR COMBATE → elegir peleador → Confirmar → dificultad → pelear unos
   30 s → salir → Otros modos → Práctica (un vistazo) → Combos y Tutorial → volver → menú principal →
   COLECCIONABLES → AJUSTES (idioma y pestaña Privacidad, que abre la política) → detener.
4. **Pasar el video a la Mac** (AirDrop) y adjuntarlo en la versión 1.0 → Información para el equipo de
   revisión de apps → **Archivo adjunto**. Si App Store Connect no lo acepta por tamaño, subirlo como
   video no listado (YouTube) o a Drive con enlace público, y poner el enlace en el punto 1 de la nota.
