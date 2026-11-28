# Traspaso para ChatGPT — terminar el envío de POW a la App Store (2026-11-28)

Pega este archivo completo en ChatGPT. Responde en español.

## Contexto

- App: **POW: Titulación por Combate** (iOS: Titulación por Combate + Coleccionables + Ajustes).
  Bundle `ovh.gabrielhuav.POW`, SKU `POW-IOS-01`, ID de Apple **6840441613**.
- Cuenta Apple Developer de persona física (equipo FRNJ5FXYDY), activa.
- Build **1.0 (1)** subido el 2026-11-28 17:11, procesado: "Lista para enviar", ya elegido en la versión 1.0.
- Página de la versión: https://appstoreconnect.apple.com/apps/6840441613/distribution/ios/version/inflight
- Resumen visual (textos, capturas): https://claude.ai/artifact/8E672eBE1DNNPUSwmm5PA6
- Textos completos: `PolitecnicoOpenWorld/README for IAS/APPSTORE_FICHA.md`.

## Ya llenado en App Store Connect (no rehacer)

- Versión 1.0 en Español (México) e Inglés (EE. UU.): texto promocional, descripción, palabras clave,
  URL de soporte, nota para revisión, build 1, "Es necesario iniciar sesión" desmarcado, publicación
  automática al aprobarse.
- Información de la app: subtítulos ES/EN, Juegos → Acción, derechos de contenido de terceros = Sí.
- Edad: **13+** (armas poco frecuente; groserías y terror poco frecuentes; violencia de caricatura frecuente).
- Privacidad: URL `https://gabrielhuav.github.io/PolitecnicoOpenWorld/policy_ios_en_es.html` (ES/EN) y
  "No se recopilan datos", **publicada**.
- Precio gratis; 174 países (todos menos China continental); Mac y Vision Pro desmarcados.
- Estatus de comerciante UE: no comerciante.

## Los 4 pasos que faltan (los hace el dueño, con ayuda de ChatGPT)

1. **Capturas** (pestaña "Vistas previas de la app y capturas de pantalla", idioma Español (México)).
   Archivos en `pr-screenshots/appstore-final-2026-11/tienda/` (PNG sin alfa, tamaño exacto):
   - iPhone 6,9″ (2868×1320): `iphone69-01` … `iphone69-08`. Orden sugerido: 01, 06, 04, 07, 02, 05, 03, 08.
   - iPad 13″ (2752×2064): `ipad13-01` … `ipad13-05`. Orden sugerido: 01, 04, 05, 02, 03.
   - El inglés usa las mismas si no se suben otras. Arrastrar y luego **Guardar**.
2. **Copyright:** `© 2026 <nombre legal del dueño, como en su cuenta de Apple>` → Guardar.
3. **Información para la revisión → Datos de contacto:** nombre, apellidos, teléfono (con lada +52) y
   correo del dueño → Guardar. No hace falta cuenta demo.
4. **Enviar:** botón **"Añadir a revisión"** → revisar el resumen → **Enviar a revisión**. Solo cuando el
   dueño lo decida.

## Si App Store Connect se queja al enviar

- **Corea del Sur pide RCN** (número de clasificación de juegos): lo más rápido es quitar Corea en
  Precio y disponibilidad → Disponibilidad → Gestionar, y volver a intentar.
- **Falta algo:** App Store Connect marca en rojo el campo; casi siempre son capturas, copyright o contacto.
- **Rechazo de App Review:** leer el motivo en "Revisión de apps". Puntos sensibles ya cuidados:
  paramédicos de Cruz Roja ocultos en iOS, personajes parodia (nota al revisor lo explica),
  Prankedy dio permiso (guardar ese permiso por escrito por si lo piden, Guideline 5.2).

## Después de enviar

- La revisión suele tardar 24–48 h; llega correo. Con publicación automática, sale sola al aprobarse.
- Siguiente subida: compilación 2 (`CURRENT_PROJECT_VERSION`), framework Release enlazado con 6 GB.
- Git: rama `ios/appstore-final` con 7 commits locales sin subir; el dueño los sube con GitHub Desktop.
  No unir PRs ni empujar a `main`.
