# Evidencia visual — Editor de controles

**Issue:** gabrielhuav/PolitecnicoOpenWorld#201 · **PR:** #208
**Dispositivo:** emulador Medium_Phone, Android 17 / API 37, arm64, build `assembleDebug` de `main` (`d4c814ab`), idioma del sistema en inglés.

**Qué muestra:** el acotado de `ControlsLayout` en la app: desplazamiento máximo de 240 dp y tamaño entre 60 % y 140 %.

**Qué no muestra:** un antes y un después: el PR solo agrega pruebas (`ControlsLayoutTest`, 9 casos). Tampoco se probó pegar un diseño con valores fuera de rango (el emulador no permite fijar el portapapeles desde `adb`); eso lo cubre `tryDecode` en las pruebas.

## Capturas

![Editor de controles con la disposición de fábrica.](01-208-1-editor.png)
Editor de controles con la disposición de fábrica.

![Bloque *Movement* arrastrado hasta el borde de la pantalla: se detiene a **240 dp** de su sitio (`CONTROL_OFFSET_MAX_DP`).](02-208-2-arrastre-extremo.png)
Bloque *Movement* arrastrado hasta el borde de la pantalla: se detiene a **240 dp** de su sitio (`CONTROL_OFFSET_MAX_DP`).

![Tamaño del bloque llevado al máximo: **140 %**.](03-208-3-tamano-max.png)
Tamaño del bloque llevado al máximo: **140 %**.

![Tamaño del bloque llevado al mínimo: **60 %**.](04-208-4-tamano-min.png)
Tamaño del bloque llevado al mínimo: **60 %**.
