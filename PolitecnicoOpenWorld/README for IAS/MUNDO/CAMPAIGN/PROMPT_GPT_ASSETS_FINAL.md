# PROMPT · Todo el arte que faltaba de la campaña, en un solo encargo (para GPT) — 2026-12-22

> **Uso.** Un solo mensaje para GPT/Codex con el repo abierto: las reglas (§1), las tandas 1 a 3 (§2 a §4),
> la tanda 4 (en `PROMPT_GPT_COMIC_M3_M4.md`: su bloque común §2 y su bloque F §4) y la tanda 5 (§5).
> Son **20 imágenes**. Las medidas salen de `15_ESTANDAR_ARTE.md`.
>
> **Estado (2026-12-23): HECHO.** Las 20 imágenes se aceptaron y están en el proyecto. No hay que volver a
> pedirlas; el documento queda como modelo para el próximo encargo.
>
> **Alcance.** Solo ARTE. El corte y el código los pone otra sesión (§6). La Misión 4 aún no existe en
> código: sus imágenes (tandas 3 y 4) enseñan sano a Prankedy, así que Q-15 y Q-30 podrían obligar a
> repetir las viñetas 27 a 29.

| Tanda | Qué | Imágenes |
|---|---|---|
| 1 | Las 5 llaves de la ENCB y el frasco | 6 |
| 2 | Prankedy 2D: correr con el tanque y lanzarlo | 2 hojas (13 poses) |
| 3 | Isométricos: La Planchada, la paramédica jefa, el evacuado y la ambulancia | 4 hojas |
| 4 | Viñetas 25 a 30 | 6 |
| 5 | Quitar emblemas y marcas reales de lo ya dibujado | 2 |

## 1. Reglas del encargo

```text
Vas a terminar TODO el arte que le falta a la campaña de mi videojuego "Politécnico Open World".
Son 5 tandas y 20 imágenes. Solo generas IMÁGENES: no escribas ni modifiques código, no toques
nada dentro de app/src/main/assets y no hagas commit.

CÓMO TRABAJAR
- Haz las tandas en orden, de la 1 a la 5, y dentro de cada una las imágenes de una en una. No te
  detengas a pedir aprobación entre tandas.
- Abre tú las referencias de cada imagen y pásalas como imagen de referencia al generar.
- Revisa cada imagen junto a sus referencias antes de guardarla. Si no cumple, repítela.
- Si te quedas sin espacio o se corta la conversación, yo escribiré "sigue": mira qué archivos ya
  están en las carpetas de entrega y continúa con el primero que falte. No repitas los hechos.

RUTAS
- Todas parten de la raíz del repositorio.
- ASSETS = PolitecnicoOpenWorld/app/src/main/assets/ (solo lectura, para las referencias).
- Entrega: PolitecnicoOpenWorld/tools/sprite_art_sources/ (tandas 1, 2 y 5),
  PolitecnicoOpenWorld/tools/iso_art_sources/ (tanda 3) y
  PolitecnicoOpenWorld/tools/comic_art_sources/ (tanda 4). Crea la que no exista y no
  sobrescribas ningún archivo que ya esté en ellas.

ESTÁNDAR PARA TODAS LAS TANDAS
- Mismo estilo que ASSETS/STORY/INTRO/IntroPOW1.webp y ASSETS/CAMPAIGN/MISSION2/mochila_prankedy.webp:
  contorno negro grueso y definido, color saturado por bloques, sombreado fino tipo pixel-art. Nada
  pictórico, fotorrealista, anime, render 3D ni icono plano.
- Sin texto, números, firmas ni marcas de agua. Sin marcas, logotipos ni emblemas reales, incluida
  la cruz roja, aunque salgan en una referencia.
- Cada personaje lleva la MISMA ropa en todas sus imágenes. Son personajes del juego: no busques ni
  imites fotos de personas reales.
- TRANSPARENCIA (tandas 1, 2, 3 y 5): PNG con canal alfa real y bordes limpios, sin halo blanco, sin
  damero pintado y sin sombra en el suelo. Solo si tu generador no puede dar transparencia, usa un
  fondo liso magenta #FF00FF, también en los huecos, y dímelo al entregar.
- ENTREGA EL ORIGINAL: guarda el PNG tal como sale del generador. No recortes, muevas, estires ni
  retoques figuras por separado: el corte lo hago yo con mis herramientas.

AL TERMINAR LAS 5 TANDAS
Dame una tabla con cada archivo, su tamaño en píxeles, si tiene transparencia real y cuántas veces lo
repetiste. Di con claridad qué no te convence, aunque lo hayas guardado.
```

## 2. Tanda 1 — Objetos

```text
TANDA 1 — OBJETOS QUE SE RECOGEN. 6 IMÁGENES SEPARADAS, un solo objeto en cada una.
En el juego se ven muy pequeños (unos 50 píxeles): silueta clara, contorno negro grueso y pocos
detalles, grandes. Lienzo CUADRADO y transparente. El objeto va centrado, de frente, en vertical, y
ocupa el 90 % del alto. Los 6 deben parecer de la misma mano que estas referencias:
 ASSETS/CAMPAIGN/MISSION2/mochila_prankedy.webp y ASSETS/CAMPAIGN/MISSION2/lata_apestosa.webp

LAS 5 LLAVES forman un juego: mismo tamaño, mismo grosor de vástago, cabeza arriba, dientes abajo a
la derecha y la misma luz desde arriba a la izquierda. Se distinguen por la cabeza y el color. Haz la
cabeza ancha (un 45 % del ancho del lienzo) y el vástago grueso, para que no se pierda en pequeño.
Abre la llave actual del mismo nombre en ASSETS/CAMPAIGN/KEYS/ y conserva su idea:
 1. Llave.png  -> dorada, cabeza de rueda con cuatro radios.
 2. LLave2.png -> dorada, cabeza de adorno calado con una gema azul.
 3. Llave3.png -> plata oscura, cabeza de ramas retorcidas con una gema morada.
 4. LLave4.png -> hierro negro, sencilla, cabeza de aro liso. Dale un filo de luz gris para que se
    vea sobre un piso oscuro.
 5. Llave5.png -> bronce claro, cabeza de volutas con una perla blanca.
Respeta las mayúsculas de los nombres.

EL FRASCO
 6. evidencia_frasco.png -> matraz cónico de vidrio con tapón de corcho y líquido verde brillante con
    burbujas. Parte de ASSETS/CAMPAIGN/MISSION3/evidencia_frasco.webp (forma y colores) y dibújalo
    como el de PolitecnicoOpenWorld/tools/comic_art_sources/IntroPOW23.webp: contorno negro, vidrio
    con brillo y sombreado. Sin mano y sin resplandor en el piso.

Guarda los 6 PNG en PolitecnicoOpenWorld/tools/sprite_art_sources/
```

## 3. Tanda 2 — Prankedy 2D con el tanque

```text
TANDA 2 — PRANKEDY EN 2D, VISTA LATERAL. 2 HOJAS.
REFERENCIAS
 P1 ASSETS/SPRITES/NPC/PrankedyPlayable/Run/pk_r_1.webp, pk_r_3.webp y pk_r_5.webp -> EL PERSONAJE:
    cara, ropa, proporciones, tamaño y acabado. Tiene que ser exactamente este.
 P2 ASSETS/SPRITES/NPC/Prankedy/p_run_tanque/p_run_tanque_1.webp a p_run_tanque_9.webp -> cómo corre
    cargando el tanque. Copia SOLO las poses: la ropa es vieja.
 P3 ASSETS/SPRITES/NPC/Prankedy/p_attack/p_attack_1.webp a p_attack_5.webp -> cómo lo lanza. Copia
    SOLO las poses.
 P4 ASSETS/SPRITES/NPC/Prankedy/p_objeto/p_obj_1.webp -> EL TANQUE de gas: gris, liso, con válvula
    roja. Sin letras ni rombos.
Prankedy: sombrero negro con BANDA DE CUADROS BLANCOS Y NEGROS, cabello negro largo y rizado,
cubrebocas negro, chamarra negra, cuello de la playera mostaza, pantalón negro, tenis negros de
puntera blanca. Sin cámara.

REGLAS DE LAS DOS HOJAS
- Siempre de perfil, mirando a la DERECHA.
- UNA SOLA ESCALA en las dos hojas: la cabeza mide lo mismo en las 13 poses. Al agacharse, la figura
  queda más baja. NO la estires para igualar alturas.
- Celdas iguales, una figura por celda, sin líneas de rejilla. Entre figuras deja al menos 12 px
  transparentes, en horizontal y en vertical: ninguna toca a otra ni al borde.
- Los pies de cada fila, sobre la misma línea. El tanque va pegado a sus manos, nunca suelto.
- La mayor resolución que permita tu generador.

 1. prankedy_run_tanque_sheet.png -> 2 filas x 4 columnas = 8 poses. Ciclo completo de carrera con el
    tanque agarrado con las dos manos delante del cuerpo. Se lee de izquierda a derecha y de arriba a
    abajo, y la pose 8 enlaza con la 1. Las piernas cambian en cada pose.
 2. prankedy_lanzar_sheet.png -> 2 filas: 3 poses arriba y 2 abajo (la sexta celda, vacía). 1) firme,
    tanque contra el cuerpo; 2) toma impulso y lo baja hacia atrás; 3) brazos al frente y arriba, con
    el tanque aún en las manos; 4) acaba de soltarlo: brazos extendidos y manos vacías; 5) recupera
    la postura, manos vacías.

Guarda los 2 PNG en PolitecnicoOpenWorld/tools/sprite_art_sources/
```

## 4. Tanda 3 — Isométricos

```text
TANDA 3 — HOJAS ISOMÉTRICAS. 4 HOJAS SEPARADAS.
REFERENCIA DE LAS HOJAS 1 A 3
 R1 ASSETS/SPRITES/NPC/Iso/paramedico_sheet.webp -> REJILLA, cámara, escala, proporciones y acabado.

REJILLA DE LAS HOJAS 1 A 3 (crítica: un programa corta la hoja por figuras)
- 5 FILAS x 8 COLUMNAS = 40 figuras del MISMO personaje, una por celda, igualmente espaciadas. Entre
  filas y entre figuras deja al menos 12 px totalmente transparentes. Cada figura es una sola pieza:
  nada suelto ni flotando.
- FILAS, de arriba a abajo = hacia dónde mira EN LA PANTALLA: 1) de frente; 2) tres cuartos de
  frente, a la DERECHA; 3) perfil a la DERECHA; 4) tres cuartos de espaldas, a la DERECHA; 5) de
  espaldas. Ninguna fila mira a la izquierda.
- COLUMNAS: 1 = quieto; 2, 3 y 4 = caminar (contacto, paso, contacto contrario); 5, 6 y 7 = correr;
  8 = la acción de cada personaje.
- Cámara alta de tres cuartos, como R1. Proporciones realistas, no cabezón. Los pies de cada fila,
  sobre la misma línea.
- UNA SOLA ESCALA en toda la hoja: la cabeza y el torso miden lo mismo en las 40 celdas. Al correr o
  encorvarse, la figura queda más BAJA, y así debe quedar. NO la estires para igualar alturas.
- Lienzo horizontal, a la mayor resolución posible.

 1. la_planchada_iso_sheet.png -> LA PLANCHADA, la enfermera fantasma. Identidad:
    ASSETS/SPRITES/NPC/LaPlanchada/Idle/lpl_i_1.webp. Piel gris pálida, cabello negro recogido, cofia
    blanca, chaleco verde oscuro, uniforme blanco. Su aura verdosa va pegada a los pies y es pequeña.
    La credencial va lisa. Acción: extiende una mano al frente, como si te llamara.
 2. paramedica_jefa_iso_sheet.png -> LA JEFA. Paramédica de unos 45 años, piel morena, cabello negro
    con un mechón gris recogido en chongo bajo; uniforme rojo con bandas reflejantes, chaleco blanco
    LISO, guantes blancos, radio en el hombro. Sin cruz. Acción: brazo en alto para dirigir a la gente.
 3. evacuado_iso_sheet.png -> EL EVACUADO. Joven pálido y sudoroso, sudadera gris con capucha (la
    capucha abajo), pantalón de mezclilla, tenis oscuros. Sin mochila, para no confundirlo con otros.
    Acción: encorvado, se aprieta el antebrazo izquierdo con la mano derecha. Sin sangre.
 La jefa y el evacuado salen también en la tanda 4: deben ser las mismas personas.

 4. ambulancia_iso_sheet.png -> AMBULANCIA tipo van, blanca, con una franja roja lisa a cada lado y
    barra de luces roja y azul en el techo. Sin letras ni cruces ni emblemas.
    REFERENCIAS: ASSETS/SPRITES/VEHICLES/Iso/van/ (n, ne, e, se y s.webp) para cámara, tamaño y
    acabado, y ASSETS/SPRITES/VEHICLES/Iso/police/ para la barra de luces.
    UNA fila con 5 vistas del MISMO vehículo, separadas al menos 12 px, en este orden: 1) por detrás
    (se aleja hacia arriba); 2) tres cuartos por detrás, hacia arriba a la DERECHA; 3) perfil hacia
    la DERECHA; 4) tres cuartos de frente, hacia abajo a la DERECHA; 5) de frente (viene hacia
    abajo). Puertas cerradas y nadie dentro.

Guarda los 4 PNG en PolitecnicoOpenWorld/tools/iso_art_sources/
```

## 5. Tanda 5 — Correcciones

```text
TANDA 5 — CORRECCIONES. 2 EDICIONES de imágenes que ya existen.
Aquí NO se dibuja nada nuevo. Abre el original, cambia SOLO lo que se pide y conserva todo lo demás
igual, píxel por píxel: tamaño, posición, contornos y transparencia. Hazlo con una edición local por
zonas. NO vuelvas a generar la imagen completa. Guarda en PNG, al mismo tamaño que el original.

 1. paramedico_sheet.png -> desde ASSETS/SPRITES/NPC/Iso/paramedico_sheet.webp (1552x1250). Quita
    todas las cruces: las rojas del chaleco, por delante y por detrás, quedan en blanco con el
    sombreado de la tela; las blancas del bolso y la manga quedan en rojo liso. Revisa las 40 figuras.
 2. plaza_lindavista.png -> desde ASSETS/PLACES/plaza_lindavista/plaza_lindavista.webp (175x800). Es
    el techo de una plaza comercial visto desde arriba. Quita los logotipos, los nombres de tiendas y
    los iconos redondos de mapa, y rellena con el mismo techo que los rodea.

Guarda los 2 PNG en PolitecnicoOpenWorld/tools/sprite_art_sources/
```

## 6. Integración (hecha)

Las hojas se cortan por siluetas, así que los 12 px de separación no tienen que ser exactos. En la carrera
con el tanque, la pose 8 casi repetía la 1: el cuadro 8 es una copia del 4 y el ciclo cierra bien.

- **1:** recortar al objeto, encajar en 256×256, WebP con los mismos nombres; sacarlos de las excepciones
  de `ArtStandardTest` y mirar su tamaño en el laboratorio y en el inventario.
- **2:** cortado a 512×512 (cuerpo de 360 px, pies en y=456). `PrankedySpriteManager` y `PrankedyHireDialog`
  usan `PrankedyPlayable/` para quieto, caminar y correr. Lo vigila `PrankedySpritesTest`.
- **3:** `python tools/slice_iso_actor.py character` a `SPRITES/PLAYER/LaPlanchada/Iso/` (la ruta que busca
  `isoPlayerPath`), `sheet` para la jefa y el evacuado, `vehicle` para la ambulancia. La Planchada se
  puede elegir sin modo desarrollador y antes se veía como el estudiante de respaldo. La jefa, el evacuado
  y la ambulancia esperan a la Misión 4: ningún código los carga.
- **4:** ver §5 de `PROMPT_GPT_COMIC_M3_M4.md`.
- **5:** comparar con el original: fuera de los emblemas no debe cambiar nada, tampoco el canal alfa.

## 7. Lista de aceptación

- [ ] Están los 20 archivos, con su nombre exacto, y los 14 de las tandas 1, 2, 3 y 5 tienen alfa real.
- [ ] Las 5 llaves parecen un juego y se distinguen a 50 px. El frasco es el del cómic.
- [ ] Prankedy es el de `PrankedyPlayable/`, con la banda de cuadros, en las 13 poses.
- [ ] Las hojas isométricas se cortan sin errores: 5 filas de 8 figuras, y 5 vistas en la ambulancia.
- [ ] La jefa y el evacuado son los mismos en la tanda 3 y en la 4.
- [ ] Ni una cruz roja, marca o letra legible en ninguna.
