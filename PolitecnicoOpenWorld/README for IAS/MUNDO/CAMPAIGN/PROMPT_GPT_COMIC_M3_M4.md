# PROMPT · Cómic de las Misiones 3 y 4, viñetas 19 a 30 (para GPT) — 2026-12-22

> **Uso.** Dos tandas, cada una en una conversación nueva: **E** (Misión 3, viñetas 19 a 24) y **F**
> (Misión 4, viñetas 25 a 30). El mensaje completo de cada tanda es el bloque común (§2) seguido de su
> bloque (§3 o §4). GPT trabaja con el repo abierto y abre él las referencias; si no lo tiene, hay
> que adjuntárselas.
>
> **Alcance.** Solo ARTE. El código que lo consume está en §5 y lo pone otra sesión. Continúa a
> `PROMPT_GPT_ASSETS_CAMPANA_M2.md`: de ahí vienen el estilo, el formato y la franja del diálogo.
>
> **Estado (2026-12-22).** La tanda E está generada y puesta en el juego (PR #216). Falta la F, que va dentro del encargo único `PROMPT_GPT_ASSETS_FINAL.md` (tanda 4). La §1
> describe el juego antes de la tanda E.

## 1. Qué hay hoy y qué cambia

- **19 a 29** están en otro estilo (pictórico, luz dorada o nocturna) y sin la banda de cuadros del
  sombrero, salvo el 29. **30** es una tarjeta de texto. Es D-13 del documento 05.
- **19 a 24 ya se ven jugando** (rutas `story_mission3_intro` y `story_mission3_outro` de
  `AppNavGraph.kt`). **25 a 30 no**: la Misión 4 no existe en código. Por eso la tanda E va primero.
- **Se conservan los textos** de `StoryComicCatalog.kt`; cambian los dibujos.
- **Contradicciones que se corrigen en el dibujo:**
  - En el 23 actual, Prankedy sostiene el frasco dentro del laboratorio. En el juego no entra a la ENCB
    (`stopM3PrankedyEscort`, `WorldMapMission3.kt`): el frasco lo recoge el jugador.
  - El frasco era un tarro. El del juego es un matraz con corcho (`evidencia_frasco.webp`).
  - De la 19 a la 22 se pasaba de la tarde al mediodía y a la noche en una sola plática.
  - La ropa de la paramédica cambiaba de azul (26 y 28) a vino (29).

### Elecciones por confirmar

El prompt trae puesta la recomendación en las líneas `[AJUSTABLE]`. Cambiar una es cambiar esa línea.

| Pregunta | Recomendación puesta | Alternativa |
|---|---|---|
| **P-12** ¿A qué hora pasan las Misiones 3 y 4? | De día, como el resto del cómic: se lee el texto oscuro y no se rompe el estilo | De noche: pide antes el recuadro del diálogo por código (P-1, C-04) |
| **P-13** ¿Cómo es la entrada de la ENCB? | La reja roja con torniquetes de la viñeta 5, que es por donde entra Prankedy en el prólogo | La marquesina redonda de concreto de las viñetas 20, 21, 22 y 24 actuales |
| **P-14** ¿Cómo viste la paramédica jefa? | Rojo con chaleco blanco, como el paramédico del juego | Azul marino, como en las viñetas 26 y 28 actuales |
| **P-15** ¿El 23 va en primera persona? | Sí: se ve la mano del jugador con el frasco. Son 3 imágenes (chico, chica y robot) | Una sola imagen, sin manos: el frasco sobre un murete |

**Antes de la tanda F** conviene decidir Q-15 y Q-30 (qué le pasa a Prankedy). Las viñetas 27 a 29 lo
enseñan sano, y en el arco B el mordido de la 30 podría ser él. Con otro arco habría que repetirlas.

## 2. Bloque común (va al principio de las dos tandas)

```text
Este mensaje fija las reglas permanentes de esta conversación. Vas a dibujar paneles de cómic
para mi videojuego "Politécnico Open World" (campaña de un brote zombi en el Instituto
Politécnico Nacional, Ciudad de México). Solo generas IMÁGENES: no escribas ni modifiques
código, no toques ningún otro archivo del repositorio y no hagas commit.

REFERENCIAS DE ESTILO E IDENTIDAD. Ábrelas tú mismo antes de dibujar y pásalas como imagen de
referencia al generar. Todas están en PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/ :
 R1 IntroPOW1.webp  -> línea, color y luz. Prankedy de cuerpo entero.
 R2 IntroPOW5.webp  -> entrada de la ENCB: reja roja, techo de concreto y torniquetes.
 R3 IntroPOW6.webp  -> patio de la ENCB: edificio de dos pisos con pasillos y barandales.
 R4 IntroPOW14.webp -> multitud de estudiantes y policías de día.
 R5 IntroPOW16.webp, IntroPOW16Girl.webp, IntroPOW16Robot.webp -> pasillo de la escuela, mano
    del jugador en primera persona (hombre, mujer y robot) y franja lisa inferior para el texto.
Comprobación: R5 debe enseñar a Prankedy ofreciendo una lata amarilla, de día y con cielo azul.
Si ves otra cosa, tienes una versión vieja: detente y dímelo.
NO uses como referencia de estilo las viñetas IntroPOW19 a IntroPOW30: son las que se sustituyen.

REGLA PRINCIPAL — ESTILO BLOQUEADO: LÍNEA Y COLOR IDÉNTICOS A R1–R5:
Ilustración digital de cómic con línea negra definida y gruesa, color por bloques saturados,
sombreado con textura fina tipo pixel-art, personajes ligeramente caricaturizados y fondos
detallados. Los paneles nuevos deben poder ponerse junto a R1 y R5 y parecer de la misma mano.
[AJUSTABLE] HORA Y LUZ: de DÍA en todos los paneles, cielo azul con nubes, luz neutra y nítida.
La tensión sale de las poses, las miradas y las sirenas, no de oscurecer la escena.
PROHIBIDO: acabado pictórico o de acuarela, luz dorada, atardecer o contraluz anaranjado, piso
mojado con reflejos, fotorrealismo, anime, render 3D, desenfoques de cámara.

PERSONAJE "PRANKEDY" — IDENTIDAD BLOQUEADA (cópialo de R1 y R5):
Sombrero negro de ala ancha con BANDA DE CUADROS BLANCOS Y NEGROS, cabello negro largo y
rizado, cubrebocas negro que tapa nariz y boca (la expresión va en ojos y cejas), chamarra
negra de piel con cierres, playera amarillo mostaza, pantalón negro, tenis negros de lona con
puntera blanca, anillo de calavera. Piel morena, complexión media. No lleva cámara, mochila ni
guantes. Es un personaje del juego definido por las imágenes: no busques ni imites fotos de
ninguna persona real.

EL JUGADOR: nunca se le ve la cara ni el cuerpo. La cámara son sus ojos cuando un personaje
mira de frente. Sus manos solo salen donde la escena lo pide.

FORMATO:
Horizontal 16:9. Entrega final de 1920x1080 px exactos, WebP calidad 85, RGB sin
transparencia, de 500 KB o menos. Si tu generador no da 16:9 exacto, compón de modo que el
recorte central 16:9 conserve todo lo importante; después haz tú el recorte centrado y un solo
reescalado de la imagen completa. No estires, no deformes y no recortes figuras por separado.
Deja sin nada importante las dos esquinas superiores (un 20 % del ancho por un 10 % del alto
cada una): en algunas pantallas el juego pone ahí sus botones.
Todos los porcentajes y píxeles son de la imagen FINAL, ya recortada a 16:9. Si tu lienzo es de
1536x1024, el recorte quita 80 px arriba y 80 px abajo: en TU lienzo, la franja del diálogo va
de x=77 a x=1459 y de y=763 a y=918, cada esquina libre mide 307 px de ancho por 166 px de alto
desde el borde superior, y lo que quede por encima de y=80 o por debajo de y=944 se pierde.

FRANJA DEL DIÁLOGO — DÉJALA LIBRE:
El juego escribe el diálogo ENCIMA de la imagen, en el 90 % central del ancho y entre el 79 % y
el 97 % del alto (en 1920x1080: de x=96 a x=1824 y de y=853 a y=1048), en letra oscura y sin
recuadro. Resuélvela como en R5: una superficie lisa y CLARA en primer plano que cruza todo el
ancho por debajo del 78 % del alto (murete de concreto, banqueta o mesa, según la escena). Ahí
no pongas caras, manos ni objetos. Solo un antebrazo del jugador puede entrar por la esquina
inferior izquierda. NO dibujes tú el recuadro ni ningún texto.

PROHIBIDO EN TODAS LAS IMÁGENES:
Texto, números, globos de diálogo, onomatopeyas, marcos de viñeta, firmas y marcas de agua;
letras legibles en carteles, uniformes, vehículos, pantallas o papeles (van como manchas
ilegibles); logotipos, escudos y emblemas reales, incluidas la cruz roja, la estrella de la
vida y las insignias de policía (pon un parche liso); marcas comerciales; armas de fuego;
sangre, heridas abiertas, huesos o mutilaciones.

FORMA DE TRABAJO:
Dibuja las imágenes de una en una, en el orden dado, y no te detengas a pedir aprobación. Antes
de guardar cada una, ponla junto a R1 y R5 y revisa: banda de cuadros en el sombrero, luz de
día, franja inferior lisa y clara, ningún texto. Si algo falla, vuelve a generarla.

ENTREGA:
Guarda los archivos, con los nombres EXACTOS que pide cada imagen, en la carpeta nueva
PolitecnicoOpenWorld/tools/comic_art_sources/ (créala si no existe). NO sobrescribas nada en
app/src/main/assets. Guarda también ahí el PNG original de cada una, sin recortar ni
reescalar, con el mismo nombre. Al final lista cada archivo con su tamaño en píxeles y su peso
en KB, y di qué imágenes tuviste que repetir y por qué.
```

## 3. Bloque E — Misión 3 (8 imágenes)

```text
TANDA E — MISIÓN 3 "REGRESO A LA ENCB". 8 IMÁGENES SEPARADAS.
La ENCB es la escuela del prólogo, donde se derramó un compuesto verde en un laboratorio. Ahora
hay un brote y la tienen acordonada. Prankedy y el jugador van a colarse por una prueba.

REFERENCIAS DE ESTA TANDA (dentro de PolitecnicoOpenWorld/app/src/main/assets/):
 E1 CAMPAIGN/MISSION3/evidencia_frasco.webp -> EL FRASCO: matraz cónico de vidrio con tapón de
    corcho y líquido verde brillante con burbujas. Copia forma y colores; dibújalo con la línea
    y el sombreado de R1, no como icono plano.
 E2 SPRITES/POLICE/Iso/granadero_hombre_sheet.webp -> granaderos: uniforme azul oscuro, casco
    con visera, escudo transparente. Sus escudos y brazos van SIN letras ni insignias.
 E3 SPRITES/ZOMBIE/Iso/zombie_01_chamarra_roja/Idle/iso_s_i_1.webp y
    SPRITES/ZOMBIE/Iso/zombie_04_bata_lila/Idle/iso_s_i_1.webp -> infectados: piel verde
    grisácea, hombros caídos, ropa rota y sucia. Sin sangre.
[AJUSTABLE] LUGAR: la entrada de la ENCB es SIEMPRE la de R2 (reja roja, techo plano de
concreto sobre columnas, torniquetes) y su interior es el patio de R3. Es el mismo sitio en las
imágenes 2 a 8.

IMAGEN 1 — archivo IntroPOW19.webp
Pasillo techado de R5, de día. Prankedy, de la cintura para arriba, al centro-derecha y de
frente a la cámara, con las cejas levantadas de preocupación, enseña un teléfono con la mano
derecha. En la pantalla, grande y clara, se ve la reja roja de R2 con dos ambulancias y luces de
sirena, sin texto ni botones. Al fondo, 4 a 6 estudiantes miran sus teléfonos, inquietos.
(Diálogo que pondrá el juego, NO lo dibujes: "La broma se salió de control… y todo apunta a la
ENCB.")

IMAGEN 2 — archivo IntroPOW20.webp
Calle frente a la entrada de R2, con la reja cerrada. Delante, vallas metálicas y una fila de 6 a
8 granaderos de E2 con escudos; detrás, dos ambulancias blancas lisas y una patrulla con las
sirenas encendidas. A la derecha, tres fotógrafos de prensa con cámaras. Prankedy, en primer
plano a la izquierda, de tres cuartos de espaldas, espía escondido tras el tronco de un árbol.
Nadie lo ha visto.
(Diálogo: "La tienen acordonada con granaderos. Hay que colarse sin que nos vean.")

IMAGEN 3 — archivo IntroPOW21.webp
Junto a un tramo lateral de la reja roja, entre arbustos. Prankedy, agachado a la izquierda, mira
de frente a la cámara con ojos de susto y señala con el pulgar hacia atrás. Al otro lado de la
reja, en el patio de R3 y a media distancia, 4 infectados de E3 caminan encorvados. Se ven
completos y con claridad, y ninguno mira hacia aquí.
(Diálogo: "Yo te acompaño… pero esos infectados me dan mala espina.")

IMAGEN 4 — archivo IntroPOW22.webp
El mismo tramo de reja, con una puerta lateral roja entreabierta. Prankedy, de pie junto a ella,
a la izquierda, mira a la cámara con decisión: con una mano sostiene la puerta y con la otra
señala el patio y el edificio de R3. Lejos, a la derecha, dos granaderos de espaldas vigilan la
calle. No hay infectados cerca.
(Diálogo: "Si nos alcanza uno… ni modo, corremos. Vamos por esa evidencia.")

[AJUSTABLE] Las imágenes 5 a 7 van en PRIMERA PERSONA y son la misma escena.
IMAGEN 5 — archivo IntroPOW23.webp (protagonista HOMBRE)
Fuera de la ENCB, de día, con la reja roja al fondo. Desde la esquina inferior izquierda entra el
antebrazo del jugador, el de R5 hombre, y su mano levanta el frasco E1, cerrado con su corcho,
en el centro de la imagen y por encima de la franja del diálogo. Prankedy, a la derecha, de la
cintura para arriba, se inclina hacia el frasco con los ojos muy abiertos, sin tocarlo; el
verde le ilumina apenas el cubrebocas. La otra mano del jugador no sale.
(Diálogo: "Esto lo prueba todo.")

IMAGEN 6 — archivo IntroPOW23Girl.webp (protagonista MUJER)
EDICIÓN de la imagen 5: mismo encuadre, fondo, pose, frasco y luz. Cambia SOLO la mano y el
antebrazo del jugador por los de R5 mujer.

IMAGEN 7 — archivo IntroPOW23Robot.webp (protagonista ROBOT)
EDICIÓN de la imagen 5: lo mismo, cambiando SOLO la mano y el antebrazo por los de R5 robot.

IMAGEN 8 — archivo IntroPOW24.webp
Banqueta cerca de la ENCB, con la reja roja lejos a la izquierda. Prankedy, al centro, casi de
cuerpo entero y de frente a la cámara, abre los brazos con las palmas hacia arriba, vacías, sin
saber qué hacer. Detrás se ven las opciones, ninguna convincente: a la izquierda, granaderos
de espaldas; a la derecha, los fotógrafos corriendo hacia otro lado y una ambulancia que se
aleja. El frasco NO sale: lo lleva el jugador.
(Diálogo: "¿Y ahora a QUIÉN se lo llevamos?")
```

## 4. Bloque F — Misión 4 (6 imágenes)

```text
TANDA F — MISIÓN 4 "CÓDIGO ROJO EN ZACATENCO". 6 IMÁGENES SEPARADAS.
Prankedy y el jugador llevan la prueba del brote y nadie les cree, hasta que llega la primera
horda. Una paramédica jefa los recluta para evacuar a la gente.

REFERENCIAS DE ESTA TANDA (dentro de PolitecnicoOpenWorld/app/src/main/assets/):
 F1 CAMPAIGN/MISSION3/evidencia_frasco.webp -> EL FRASCO: matraz cónico de vidrio con tapón de
    corcho y líquido verde brillante con burbujas. Copia forma y colores; dibújalo con la línea
    y el sombreado de R1, no como icono plano.
 F2 SPRITES/NPC/Iso/paramedico_sheet.webp -> uniforme de los paramédicos. La cruz que se ve ahí
    NO se copia: el chaleco va blanco y liso.
 F3 SPRITES/ZOMBIE/Iso/zombie_01_chamarra_roja/Idle/iso_s_i_1.webp,
    SPRITES/ZOMBIE/Iso/zombie_04_bata_lila/Idle/iso_s_i_1.webp y
    SPRITES/ZOMBIE/Iso/zombie_05_profesor/Idle/iso_s_i_1.webp -> infectados: piel verde
    grisácea, hombros caídos, ropa rota y sucia. Sin sangre.

PERSONAJES NUEVOS — IDÉNTICOS EN TODAS LAS IMÁGENES EN QUE SALEN:
 LA JEFA [AJUSTABLE]: paramédica de unos 45 años, piel morena, cabello negro con un mechón gris
 recogido en chongo bajo, mirada firme; uniforme rojo con bandas reflejantes, chaleco blanco
 liso, guantes blancos, radio en el hombro.
 EL EVACUADO: joven de sudadera gris con capucha, pantalón de mezclilla, pálido y sudoroso.
 AMBULANCIA: blanca con una franja roja lisa, sin letras ni emblemas.

IMAGEN 1 — archivo IntroPOW25.webp
Puesto de mando bajo una carpa abierta por los lados, de día. Sentado tras una mesa clara, al
centro, un funcionario de unos 55 años, bigote y camisa azul lisa, mira a la cámara aburrido, con
la mejilla apoyada en la mano, y con la otra hace seña de que pase el siguiente. Sobre la mesa,
hacia el centro y por encima de la franja del diálogo, el frasco F1 cerrado. Prankedy, de pie a
la izquierda, señala el frasco con las dos manos, desesperado. A la derecha espera una fila de
3 o 4 personas.
(Diálogo que pondrá el juego, NO lo dibujes: "Trai un frasco con moco verde y dice que hay
zombis… Ajá. Siguiente.")

IMAGEN 2 — archivo IntroPOW26.webp
Avenida ancha con árboles y edificios escolares blancos, de día. LA JEFA, en primer plano a la
izquierda, de la cintura para arriba, habla por el radio con gesto de alarma. Detrás, la
ambulancia con las puertas abiertas y dos paramédicos que ayudan a gente sentada en la banqueta
con el brazo vendado, con vendas limpias. Prankedy, más atrás y a la derecha, la escucha con los
ojos muy abiertos.
(Diálogo: "…múltiples heridos por MORDEDURA en Av. IPN. Solicito apoyo, ¡el que sea!")

IMAGEN 3 — archivo IntroPOW27.webp
La misma avenida. Prankedy, al centro, corre hacia la cámara con el cuerpo inclinado y un brazo
extendido que pide avanzar; a sus lados corren 5 o 6 estudiantes asustados, con mochilas. Detrás,
a media distancia y ocupando todo el ancho de la calle, una horda de 20 a 30 infectados de F3
avanza entre autos detenidos. Nadie está siendo mordido ni alcanzado.
(Diálogo: "¡¡CORRAN!!")

IMAGEN 4 — archivo IntroPOW28.webp
Junto a la ambulancia, de día. LA JEFA, a la derecha, de la cintura para arriba, mira de frente a
la cámara y tiende la mano abierta para cerrar un trato; con la otra señala a un grupo de 5 o 6
personas que esperan detrás. Prankedy, a la izquierda, la mira de reojo y asiente. No hay armas a
la vista ni sale el frasco.
(Diálogo: "¿Traes pruebas y un fierro? Perfecto. Ayúdame a evacuar y te consigo a alguien que SÍ
te escuche.")

IMAGEN 5 — archivo IntroPOW29.webp
Lugar seguro: explanada con árboles, de día y en calma. A la izquierda, la ambulancia abierta con
4 o 5 evacuados sentados, aliviados; entre ellos EL EVACUADO, que se aprieta el antebrazo
izquierdo con la mano y mira al piso. Es un detalle discreto: no lo resaltes. Al centro,
Prankedy mira a la cámara y levanta el pulgar. A la derecha, LA JEFA sonríe cansada.
(Diálogo: "Salimos todos. Buen trabajo, wey.")

IMAGEN 6 — archivo IntroPOW30.webp
Interior claro de la ambulancia. EL EVACUADO, sentado en la camilla, aparta la cara. Un
paramédico joven, a la izquierda, le ha subido la manga gris y le sostiene el antebrazo: se ve
una marca de dientes en forma de media luna, morada y verdosa, sin sangre ni piel abierta. LA
JEFA, a la derecha, la mira con los ojos muy abiertos. Por la puerta trasera se ve la explanada
de la imagen 5. Prankedy no sale. La franja inferior es una sábana blanca lisa en primer plano.
(Diálogo: "Doctora… este viene MORDIDO.")
```

## 5. Integración (otra sesión, no GPT)

- Comparar cada WebP con su PNG original y copiar los aceptados a `app/src/main/assets/STORY/INTRO/`.
  La carpeta `tools/comic_art_sources/` no se sube al repo.
- Toda viñeta con versiones `Girl` y `Robot` va en `SKIN_VARIANT_PANELS` (`StoryIntroScreen.kt`); lo
  vigila `ComicSkinVariantsTest`. La 23 ya está.
- Con la tanda F, quitar el aviso «PLACEHOLDER» de `StoryComicCatalog.kt` y actualizar D-13 y P-7. Para convertir y medir sirve el programa de §9 de `PROMPT_GPT_ASSETS_CAMPANA_M2.md`.

## 6. Lista de aceptación

- [ ] **E:** 8 archivos. **F:** 6 archivos. Todos de 1920×1080, 500 KB o menos y sin texto dentro.
- [ ] Puestos junto a `IntroPOW1.webp` e `IntroPOW16.webp`, parecen de la misma mano y son de día.
- [ ] Prankedy lleva la banda de cuadros, el cubrebocas y la playera mostaza siempre que sale.
- [ ] La franja del 79 % al 97 % del alto es lisa y clara; las esquinas superiores no tienen nada importante.
- [ ] Las tres versiones del 23 solo se diferencian en la mano y el antebrazo.
- [ ] El frasco es el matraz con corcho en la 23 y la 25, y no sale en la 24 ni en la 28.
- [ ] La entrada de la ENCB es la misma en 19 (pantalla del teléfono) y en 20 a 24.
- [ ] La jefa es la misma persona, con la misma ropa, en 26, 28, 29 y 30; el evacuado, en 29 y 30.
- [ ] Sin sangre, armas de fuego, emblemas reales ni letras legibles.
