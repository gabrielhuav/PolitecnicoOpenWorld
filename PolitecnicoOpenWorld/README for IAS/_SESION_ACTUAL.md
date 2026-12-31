# Memoria compartida — estado vivo

Actualizado el **2026-12-31**. En la App Store está POW **1.0.1 (3)** desde el 2026-12-05. La **1.0.2 (4)** ya está en `main`
([PR #214](https://github.com/gabrielhuav/PolitecnicoOpenWorld/pull/214)); su envío a Apple **no está anotado aquí**: confirmarlo con el dueño.
Ventana de dos días, máximo 200 líneas. Lo anterior:
[`_ARCHIVO/SESION_previa_2026-12-17.md`](_ARCHIVO/SESION_previa_2026-12-17.md) (lanzamiento, multijugador en iOS, peleadores v2)
y [`_ARCHIVO/SESION_previa_2026-11-16.md`](_ARCHIVO/SESION_previa_2026-11-16.md).

## Qué toca ahora

1. **ChatGPT / Codex, con el dueño:** si aún no se ha hecho, archivar y subir el build 4 desde `ios/1.0.2` y enviarlo a revisión. Comando por
   comando en [`TRASPASO_CHATGPT_APPSTORE.md`](TRASPASO_CHATGPT_APPSTORE.md); textos en
   [`APPSTORE_FICHA.md`](APPSTORE_FICHA.md). Subir y enviar, solo con el OK del dueño.
2. El PR #214 **ya está en `main`** (lo unió el dueño el 2026-12-31, `901d9851`). Sigue el PR #216 (campaña de Android),
   que ya lo incluye y desde el 2026-12-31 **lleva** la etiqueta `manual-play-upload`.
3. La descripción del PR #214 en GitHub está atrasada; la buena es [`PR_214_DESCRIPCION.md`](PR_214_DESCRIPCION.md).
4. Al terminar: anotar el envío aquí y en [`RESULTADO_MAC_appstore_final.md`](RESULTADO_MAC_appstore_final.md).

## Decisiones del dueño que siguen vigentes

- **iPhone, solo Titulación por Combate** (+ Coleccionables y Ajustes). Android conserva todo. **No se borra código**: lo
  exclusivo de Android solo deja de pintarse en iOS (`PowModos.kt`).
- Titulación abre **"3 golpes y a dormir"** en las dos plataformas (2026-12-19); Arcade y lo demás, en "Otros modos".
- En iOS: todos los peleadores desde el inicio; los dos paramédicos ocultos (Cruz Roja); Modo Desarrollador solo en Debug;
  sin leyenda ALPHA; iPad a pantalla completa. Página de soporte propia, sin alcohol, **no comerciante** en la UE.
- **No tocar lo de Google Play:** `account-deletion.html`, `PLAYSTORE_formulario_seguridad_datos.md`,
  `policy_en_es.html`, la versión de Android ni `distribution/whatsnew/`.
- No unir PRs ni empujar a `main`: lo hace él. No crear clones ni worktrees sin preguntarle.

## iOS 1.0.2 (4) — qué trae

**Estabilidad y memoria (2026-12-30).** Detalle, medidas y reglas en
[`09_CONVENTIONS_GOTCHAS.md`](09_CONVENTIONS_GOTCHAS.md) §14.

- **Cierre en los remates, corregido.** El tinte de la víctima pasaba por alfa 0 y Skiko lanzaba una excepción al dibujar,
  que en iOS cierra la app. Demostrado con un test que falla sin el arreglo.
- **Memoria:** en iOS cada peleador se recorta en una imagen por cuadro y el atlas se suelta. La misma pelea 3 contra 3
  pasa de 1382 a 436 MB (máximo, de 2068 a 507) y el procesador, de 109 a 31 %.
- iPhones de 2-3 GB cargan a media resolución los ocho peleadores grandes (`PowMemoria`, `lowMemoryDevice`).
- Al salir de una pelea se devuelve la memoria; también al recibir un aviso de memoria del sistema.
- Una imagen que falta ya no puede tumbar el dibujo de la pelea, y quien vuelve transformado con «Relevo» se ve al instante.

**Pantallas.**

- Final de pelea, resultados del Arcade, Extraordinario, tutorial y petición para unirse: **solo se veía el primer botón**
  (`PowButton` ocupa todo el ancho desde el PR #156). Ahora salen todos, también en Android, donde además faltaba el
  botón de buscar rival por Bluetooth.
- Selector de equipos: en un iPhone SE "¡A PELEAR!" salía cortado y la dificultad decía "Medi". Corregido.
- Pausa con scroll; multijugador dentro de la zona segura; teclado numérico para la IP; "Cambiar equipos" en el diálogo de
  salida (cambios del 2026-12-17/19).
- Avisos de red y el letrero "ESPERANDO" en el idioma del juego (`SfAvisoDeRed.kt`, `sf_waiting_banner`).

**Pruebas nuevas.**

- `shared/src/iosTest`: `EscenaDePeleaIosTest` (los 31 peleadores en todas sus poses, y todos los remates cuadro a cuadro,
  con el Skia de verdad) y `RecortesRealesIosTest` (los recortes dibujan lo mismo que el atlas; la memoria no crece).
- [`ios-quality-gate.yml`](../../.github/workflows/ios-quality-gate.yml): en cada PR que toca iOS corre los tests, arma la app
  y la deja pelear sola en un iPhone 8 con iOS 16.4 y en un iPhone XR con iOS 18.5 (`tools/ios_humo.sh`).
- `pr-quality-gate.yml` vigila que no se quite la línea contra el bloqueo de Metal.
- Medido el 2026-12-30: **578 iOS + 564 JVM + 167 `:app` = 1309**, 0 fallos. En GitHub, el primer CI de iOS salió en verde
  completo (commit `070116c`), con las peleas solas en los dos iPhone simulados.

## Android: mundo abierto en 3D (PR #216, 2026-12-31)

- **Qué trae:** el mundo abierto se juega en 3D estilo PS1, en tercera persona, primera persona o desde arriba (*Chinatown*),
  y empieza en la UAM Azcapotzalco. Es otra vista del mismo juego: tráfico, policía, campaña y coleccionables son los de siempre.
  Cómo funciona, medidas y cómo regenerar sus archivos: [`MUNDO/09_MUNDO_3D.md`](MUNDO/09_MUNDO_3D.md).
- **Para continuar:** está dividido en 10 fases en [`MUNDO/10_FASES_MUNDO_3D.md`](MUNDO/10_FASES_MUNDO_3D.md); toma la primera sin terminar.
- **Estilo de fábrica:** `MUNDO_3D`. Quien ya había elegido otro estilo lo conserva.
- **Peso:** el paquete queda cerca de 497,5 MB de 500 (doc 13). Casi no cabe nada más sin quitar algo.
- **Va a compartir** motor, formato y texturas con la vista ligera de Salones UAM y Salones IPN (`mundo-ligero/`, sin terminar).

## Android: campaña y mundo abierto (PR #216, 2026-12-31)

- **Qué trae:** campaña jugable hasta la M2 con su arte, cómics de la M3 y la M4, vista isométrica con arte propio y edificios
  de la CDMX como datos estáticos. Detalle en [`MUNDO/CAMPAIGN/`](MUNDO/CAMPAIGN/) y [`15_ESTANDAR_ARTE.md`](15_ESTANDAR_ARTE.md).
- **Pruebas:** 198 `:app` + 612 `:shared` = 810, 0 fallos, con el #214 ya unido.
- **Al unirlo:** conservar `manual-play-upload`. Después, en Actions, ejecutar «Edificios CDMX (datos estáticos)» sobre
  `main`; si no, corre solo el día 5 y hasta entonces se usa Overpass.
- **Sin ver en un teléfono:** los granaderos del cordón de la M3, la entrega al paramédico en su punto nuevo, los zombis
  estudiante volteados y el menú de la tienda del campus.
- **Visto y sin arreglar:** en la M3 los granaderos detectan al jugador durante la pantalla de carga y la misión puede fallar
  al empezar cerca de uno; el texto «100 HP» sale cortado; hay celdas de calles medio vacías en los bordes.
- **La M4** no está en el código; su arte ya está listo, solo para la vista isométrica.
- **Decisiones abiertas del dueño:** Q-13, Q-15, Q-23, Q-30, Q-31 y el resto de Q-32
  ([`05_DIAGNOSTICO_Y_PROPUESTA_CAMPANA.md`](MUNDO/CAMPAIGN/05_DIAGNOSTICO_Y_PROPUESTA_CAMPANA.md)).

## Sin comprobar (decirlo, no darlo por hecho)

- **Un iPhone viejo de verdad.** Todo se midió en simulador, que no cierra apps por memoria. Lo ideal: TestFlight en un
  8, X, XR o SE y una pelea 3 contra 3 completa.
- **Entrar por Wi-Fi como invitado** desde un iPhone con instalación limpia (sale el permiso de red local).
- La ruta Práctica → Pausa → Salir → Cambiar personaje se cerró UNA vez el 2026-11-21, sin causa conocida. El autojuego la
  repite en cada vuelta y no ha vuelto a pasar. Si pasa: buscar `POW-CRASH` en el registro.
- Si Render conserva direcciones IP (influye en la declaración de privacidad; ver la ficha).

## Pendiente del dueño

- Permisos **por escrito** de Prankedy y Rey Grupero (y de Alexis Syntaxis, si es persona real).
- Los cierres que reportó otro jugador siguen sin informe. Si se repite, pedir el archivo: Ajustes → Privacidad y
  seguridad → Análisis y mejoras → Datos de análisis → `POW-…` o `JetsamEvent-…`.
- Contestar en App Store Connect las preguntas nuevas de edad (*Shared Location*, *Dating and Relationships*): las dos, No.

## Para después (no bloquea la 1.0.2)

- Android: el AAB pesaba 495,5 MB el 2026-12-04 contra un tope de 500; no caben más assets sin quitar otros (doc 13).
- Quedan sin traducir "J1" y "(Noche)". "3 golpes y a dormir" es el nombre del modo y se queda en español.
- El README público de la raíz tiene líneas de iOS atrasadas; no se tocaron porque el PR #216 también lo edita.
- Compose 1.13 parece traer los dos arreglos de Skia/Metal; no pasar por la 1.12 (doc 09 §14).
