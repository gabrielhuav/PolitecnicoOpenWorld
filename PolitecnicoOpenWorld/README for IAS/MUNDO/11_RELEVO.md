# 11 · Relevo: cómo seguir el mundo 3D sin perder nada

> Para el agente que continúe (ChatGPT u otro). **Empieza solo cuando el dueño te lo diga**: mientras Claude trabaja en el código, dos
> agentes escribiendo a la vez se pisan. Lee antes [`09_MUNDO_3D.md`](09_MUNDO_3D.md) y [`10_FASES_MUNDO_3D.md`](10_FASES_MUNDO_3D.md).

## Dónde
- Carpeta: esta misma copia de trabajo (`.claude/worktrees/fix-campana-hito0-salon2009-escolta-6ee21e/PolitecnicoOpenWorld`).
- Rama `claude/fix-campana-hito0-salon2009-escolta-6ee21e`, **PR #216, el único abierto**. Todo va ahí; no abras otro ni otra rama.

## Lo que no se hace
- No unir ni empujar a `main`. No crear clones ni worktrees. No usar `git stash` a secas.
- No tocar `account-deletion.html`, `PLAYSTORE_formulario_seguridad_datos.md`, `policy_en_es.html`, la versión de Android ni
  `distribution/whatsnew/`. No quitar la etiqueta `manual-play-upload` del PR.
- En el teléfono solo se instala la copia `ovh.gabrielhuav.pow.prueba`. **Nunca** `ovh.gabrielhuav.pow` (partidas del dueño) ni las apps
  de Salones. No sobrescribir las partidas guardadas 1 y 3.
- No subir ni publicar las ramas `feature/mundo-ligero` de Salones: falta permiso del dueño.
- Las decisiones de diseño son del dueño: se le dan opciones con una recomendación.

## Ciclo de trabajo
1. `bash tools/mundo3d/telefono/pow.sh todo` (pruebas + detekt + APK de prueba). Debe terminar en 0 y 0.
2. `… pow.sh instalar` (el dueño toca «Instalar»), `abrir`, `esc …`, `foto <nombre>`, `log`. Mira la foto antes de dar algo por bueno.
   La pantalla del Xiaomi se dejó siempre encendida con el cable (`svc power stayon true`; antes estaba apagado). Si está bloqueado, solo
   el dueño puede desbloquearlo.
3. Documenta aquí o en el 10, commit en la rama y push. Comentarios del código en español.

## Qué sigue, en orden
1. **Meter el arte del pedido 02** (`tools/mundo3d/pedidos_gpt/02_todo.md`; originales en `fuentes_gpt/02/`, fuera de git por peso):
   - `cd tools/mundo3d`; si falta `salida/atlas.png`, `python -B atlas_ps1.py --sin-cielo`; luego
     `python atlas_gpt.py --importar --hoja salida/antes_despues.jpg`. Eso escribe `celdas_gpt/` (va en git) y el atlas del juego.
   - Entran solas las piezas de `T01` que conservan el encuadre de su celda. Las que dice «fuera» se miran en la hoja: `--aceptar nombre`
     si están bien, o se repiten. Las puertas, ventanas y textos deben quedar en el mismo lugar: los mapas ya apuntan ahí.
   - El atlas mide 4096×2048 (celdas de 256 px) pero las coordenadas son proporcionales: **no hay que hornear los mapas otra vez**.
     ALTA lo lee entero, MEDIA a la mitad y BAJA a la cuarta parte (`Calidad3d.reduccion`), así la gama baja no gasta más memoria.
   - Alfa 191 = vidrio: refleja de día y se prende de noche. Lo pone `atlas_gpt.py` con `<pieza>_luz.png` o con el vidrio de la celda vieja.
   - Las tandas T02 a T11 son piezas **nuevas**: no caben en el atlas actual. Hace falta una segunda hoja (o cambiar celdas poco usadas) y
     que `CiudadMallas.kt`, `kit_objetos.mjs` y `personajes.py` las usen. T08 (gente) va a `personajes.py`: hay que marcar cada hoja en `MARCAS`.
2. **Peso.** GitHub falla si el paquete pasa de 500 000 000 bytes y casi no sobra nada. Antes de agregar arte, revisa «Espacio» abajo.
3. **Sonido** (`T12`): los archivos nuevos entran como OGG mono en `assets/AUDIO/MUNDO3D/`; ver «Sonido» en el 09.
4. Lo que dice «Sin probar en teléfono» en el 10.

## Lecciones
- Un material con una mancha o grieta reconocible delata la repetición en una calle larga.
- En la UAM los marcos, rejas y puertas son guinda; en la muestra se pidieron oscuros por error y se repintan en `ventana_uam`.
- Compara siempre con una foto de antes en el mismo punto: `esc --es x 404 --es z 40 --es mirar 0 --es hora 9`, `416 40 180` y `417 70 330`.
- `--es lineas 540` cambia el alto de la imagen interna (0 = la de la calidad). En el Xiaomi, 540 líneas corre igual que 360.
