# PROMPT · Assets de campaña hasta la Misión 2 (para GPT) — 2026-12-19

> **Uso.** Una CONVERSACIÓN NUEVA de ChatGPT **por tanda** (A, B y C van separadas: cada una
> fija su propia identidad visual). Adjunta las referencias que pide la tanda y pega su bloque
> `text` completo. Si el GPT trabaja como agente con el repo abierto no hace falta adjuntar nada:
> todas las rutas de los prompts son relativas a la **raíz del repo** (la app vive en
> `PolitecnicoOpenWorld/`).
>
> **Alcance.** Solo ARTE. El GPT no toca Kotlin, ni `waypoints.json`, ni matrices de colisión,
> ni hace commit. El código que consume cada asset está en §4 y va en otra tanda.
>
> **Base.** Inventario medido sobre `main` @ `91db59e4` (v1.0.0.28) el 2026-12-19, abriendo
> cada archivo. El diagnóstico completo de la campaña está en
> `05_DIAGNOSTICO_Y_PROPUESTA_CAMPANA.md` (misma carpeta); los identificadores `D-xx` y `Q-xx` son
> de ese documento.
>
> **Estado.** Sin ejecutar: ningún asset de este documento se ha generado todavía.

## 0. Lo que el arte NO arregla (léelo antes de gastar generaciones)

Hoy la campaña **no se puede terminar hasta la Misión 2 en una instalación limpia, y la causa
es código, no arte**. Con todo el arte de este documento ya generado, el jugador seguiría
atorado en estos puntos. D-01, D-02 y D-03 están reproducidos en emulador el 2026-12-19 con el
Modo Desarrollador apagado; D-04, con el modo encendido (el dibujo del texto no depende de él);
D-06 está verificado en código:

| ID | Qué ve el jugador | Dónde está la causa | Tamaño |
|---|---|---|---|
| **D-01** | M2, «recupera la mochila»: en el Edificio Principal no hay puerta al Salón 2009. No se puede terminar la M2 | `app/src/main/assets/waypoints.json` (sala `za_edificio`: 3 puertas; la cuarta solo existe en `ZombieRoomCatalog.kt:100-102` y el JSON la pisa) | S |
| **D-02** | M1, escolta: «MISIÓN FALLIDA» a los ~20 s de aparecer en el mapa si no te mueves | `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/domain/models/ai/CampaignEscortPolice.kt:162` y `:243` (se restan dos relojes distintos) | S |
| **D-03** | En la vista isométrica (la que sale por defecto) Prankedy no se dibuja: lo escoltas y platicas con él sin verlo | `WorldMapScreen.kt:584-617` no le pasa a `IsoWorldView` ningún dato de Prankedy | M |
| **D-04** | El texto de los cómics se pinta sin recuadro sobre el dibujo y casi no se lee | `app/src/main/java/ovh/gabrielhuav/pow/features/campaign/ui/StoryIntroScreen.kt:309-312` | S |
| **D-06** | En la vista isométrica el jugador es siempre el mismo muñeco, elijas al personaje que elijas | `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/ui/iso/IsoWorldView.kt:130` (ruta fija; la skin elegida hay que pasarla desde `WorldMapScreen.kt:590` y `ZombieGameScreen.kt:432`) | M + tanda C |

Orden que propongo: **D-01 y D-02 primero** (sin ellos no existe «hasta la M2»); las tandas A y
B de arte pueden generarse en paralelo porque no dependen de ese código.

## 1. Inventario medido: qué hay y qué falta hasta la M2

Rutas relativas a `PolitecnicoOpenWorld/app/src/main/assets/`.

| Momento del juego | Asset | Ruta | Estado hoy | Acción |
|---|---|---|---|---|
| Prólogo | Cómic, paneles 1–8 | `STORY/INTRO/IntroPOW1.webp` … `IntroPOW8.webp` | Arte final: es el **estilo canon** | Nada (el texto ilegible es D-04, código) |
| ENCB | Fondos de las 4 salas | `INTERIORS/ENCB/ENCB_lobby.webp`, `ENCB_salon1.webp`, `ENCB_lab1.webp`, `ENCB_lab2.webp` | Finales | Nada |
| ENCB | 5 llaves del acertijo | `CAMPAIGN/KEYS/Llave.webp` (570×1275), `LLave2.webp`, `Llave3.webp`, `LLave4.webp`, `Llave5.webp` (2816×1536 cada una) | Tres estilos distintos; cuatro pesan 2816×1536 para un icono | Tanda D1, opcional (pregunta P-2) |
| Salida de la ENCB | Cómic 9–11 y variantes `Girl`/`Robot` | `STORY/INTRO/IntroPOW9.webp` … `IntroPOW11Robot.webp` | Finales | Nada |
| M1 · persecución | Cómic 12–15 y `IntroPOW15Girl/Robot` | `STORY/INTRO/IntroPOW12.webp` … | Finales; el catálogo les pone texto vacío | Nada (pregunta P-8) |
| M1 y M2 · mapa | Prankedy isométrico | `SPRITES/NPC/Iso/prankedy_sheet.webp` (1552×1250) | Existe y sirve; no lleva la banda de cuadros ni la playera mostaza del cómic | No bloquea (C4 opcional). Lo que falta es dibujarlo: D-03 |
| Mapa | Jugador isométrico | `SPRITES/PLAYER/EstudianteIso/` (40 cuadros 193×249) | Un único muñeco (chamarra azul marino, pantalón caqui) que no es ninguno de los 3 protagonistas | **Tanda C** (C1–C3) + D-06 |
| M2 · mapa | Policía, estudiantes y zombis isométricos | `SPRITES/POLICE/Iso/`, `SPRITES/NPC/Iso/`, `SPRITES/ZOMBIE/Iso/` | Existen | Nada |
| M2 · plática | Cómic «La mochila», paneles 16–18 | `STORY/INTRO/IntroPOW16.webp`, `IntroPOW17.webp`, `IntroPOW18.webp` | Son ilustraciones, pero en **otro estilo** (pictórico, luz dorada); en el 16 el sombrero no lleva la banda de cuadros. `IntroPOW16Girl.webp` e `IntroPOW16Robot.webp` existen, tienen otra composición y **el juego no las usa** | **Tanda A** |
| M2 · salón | Fondo del «Salón 2009» | hoy reutiliza `INTERIORS/ENCB/ENCB_salon1.webp` (`ZombieRoomCatalog.kt:206`) | Es el aula de la ENCB, con sus carteles; la puerta lógica de salida (abajo al centro) cae sobre una ventana; hay mochilas decorativas que pueden confundirse con el objetivo | **Tanda B** |
| M2 · salón | Lata y mochila | `CAMPAIGN/MISSION2/lata_apestosa.webp` (260×275), `CAMPAIGN/MISSION2/mochila_prankedy.webp` (311×414) | Finales | Nada (son referencia de la tanda A) |
| M2 · interiores | Alumnos, profesor, policía CDMX | `SPRITES/NPC/NPCS/`, `SPRITES/NPC/PoliciaCDMX/` | Existen | Nada |

Fuera de este documento (van después de la M2): paneles 19–29 (mismo problema de estilo que
16–18) y `IntroPOW30.webp`, que es la única tarjeta de texto que queda («sustituir por el arte
real»). Ver pregunta P-7.

## 2. Rutas (dónde vive cada cosa)

Desde la raíz del repo.

| Qué | Ruta |
|---|---|
| **Referencias de estilo del cómic** (se adjuntan en la tanda A) | `PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW1.webp`, `IntroPOW13.webp`, `IntroPOW10.webp`, `IntroPOW10Girl.webp`, `IntroPOW10Robot.webp` |
| **Objetos de la M2** (referencia, tanda A) | `PolitecnicoOpenWorld/app/src/main/assets/CAMPAIGN/MISSION2/lata_apestosa.webp`, `mochila_prankedy.webp` |
| **Fondos de referencia** (tanda B) | `PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ENCB/ENCB_salon1.webp` (base que se edita), `PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ESCOM/z_edificio.webp` (paleta) |
| **Hoja isométrica de referencia** (tanda C) | `PolitecnicoOpenWorld/app/src/main/assets/SPRITES/NPC/Iso/paramedico_sheet.webp` (rejilla 8×5, cámara y escala) |
| **Identidad de los protagonistas** (tanda C) | `PolitecnicoOpenWorld/app/src/main/assets/SPRITES/PLAYER/escomgirlIdle/escomgirl_i_1.webp`, `escomboyIdle/escomboy_i_1.webp`, `robotIdle/robot_i_1.webp` |
| **Salida · tanda A** (sobrescribe) | `PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW16.webp`, `IntroPOW16Girl.webp`, `IntroPOW16Robot.webp`, `IntroPOW17.webp`, `IntroPOW18.webp` — 1920×1080 |
| **Salida · tanda B** (archivo nuevo) | `PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ESCOM/z_salon_2009.webp` — 1350×1165 |
| **Salida · tanda C** (hojas fuente) | `PolitecnicoOpenWorld/tools/iso_art_sources/<nombre>_sheet.png`. **No se versionan** (ver `13_ASSETS_Y_TAMANO.md` §«Vista isométrica»); ojo: la carpeta no está en `.gitignore`, así que no las añadas al commit |
| **Salida · tanda C** (lo que usa el juego) | `PolitecnicoOpenWorld/app/src/main/assets/SPRITES/PLAYER/EscomGirlIso/`, `EscomBoyIso/`, `RobotIso/` (40 WebP 193×249 cada una) y `SPRITES/NPC/Iso/prankedy_sheet.webp` |
| Cortador | `PolitecnicoOpenWorld/tools/slice_iso_actor.py`: modo `character` (jugador: detecta cada figura y escribe 40 cuadros sueltos) y modo `sheet` (una hoja WebP por personaje). `slice_iso_player.py` solo sirve si la hoja tiene celdas exactamente iguales, y un generador de imágenes no las da |
| Catálogo de cómics (textos y posición del diálogo) | `PolitecnicoOpenWorld/shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/domain/models/campaign/StoryComicCatalog.kt:98-110` |

## 3. Garantías de calidad (por qué esta vez no debe salir «otro estilo»)

1. **Identidad por referencia, no por descripción.** Los paneles 16–18 actuales se salieron de
   estilo porque se pidieron solo con texto. Cada tanda adjunta el arte aprobado y lo declara
   regla; la descripción escrita solo desambigua.
2. **Tamaño exacto, comprobado con programa** (§9). Un panel que no mida 1920×1080 se ve con
   bandas, porque `StoryIntroScreen.kt:253-270` lo dibuja con `ContentScale.Fit`.
3. **Franja del diálogo libre.** El juego escribe el diálogo encima de la imagen, en la franja
   inferior que fija `StoryComicCatalog.kt` (para 16–18: `boxTopFrac = 0.79`,
   `boxHeightFrac = 0.18`, `boxWidthFrac = 0.90`). Nada importante ahí.
4. **Sin texto dentro de la imagen.** El juego está en español e inglés: los rótulos pintados no
   se pueden traducir.
5. **Peso.** Los paneles actuales pesan 350–480 KB; el fondo `ENCB_salon1.webp`, 1,26 MB.
   Presupuesto: panel ≤ 500 KB, fondo ≤ 1,5 MB (límites de tienda en `13_ASSETS_Y_TAMANO.md`).
6. **Arte original.** Sin marcas ni logotipos reales, sin escudos oficiales y sin imitar
   franquicias (la vista isométrica **no** copia a Project Zomboid). «Prankedy» se dibuja a
   partir del arte del juego que se adjunta, nunca a partir de fotos de una persona real.

## 4. Código que consume cada asset (otra tanda; no lo hace el GPT)

| Tanda | Cambio | Archivo | Tamaño |
|---|---|---|---|
| A | Añadir `"STORY/INTRO/IntroPOW16.webp"` a `SKIN_VARIANT_PANELS` para que se usen las variantes `Girl`/`Robot` | `app/src/main/java/ovh/gabrielhuav/pow/features/campaign/ui/StoryIntroScreen.kt:453-458` | 1 línea |
| A | Quitar el aviso «PLACEHOLDER» y, si hace falta, reajustar la caja del diálogo con el editor del cómic (pastilla «Edit», solo con Modo Desarrollador) | `StoryComicCatalog.kt:94-110` | S |
| B | Apuntar la sala al fondo nuevo: `backgroundAsset = "INTERIORS/ESCOM/z_salon_2009.webp"` | `app/src/main/java/ovh/gabrielhuav/pow/domain/models/zombie/ZombieRoomCatalog.kt:206` | 1 línea |
| B | Si el GPT movió algún mueble: repintar la matriz `escom_salon_m2` con el editor de interiores del Modo Desarrollador y volcarla a `app/src/main/assets/collision_matrices.json`; revisar la posición de la mochila (`M2_BACKPACK_X_FRAC`/`Y_FRAC`, `ZombieGameConstants.kt:54-55`) | — | S |
| C | Elegir la carpeta del jugador isométrico según la skin (hoy `ISO_PLAYER_PATH` es fija) | `IsoWorldView.kt:130, 141-152, 279` y `IsoInteriorActors.kt:37`; la skin elegida llega desde `WorldMapScreen.kt:590` y `ZombieGameScreen.kt:432` | M |
| C | Dibujar a Prankedy en la vista isométrica (D-03). La hoja nueva entra sola: `prankedy` ya está en `SHEET_SKINS` (`IsoActorArt.kt`) | `WorldMapScreen.kt:584-617`, `IsoWorldView.kt:244-276` | M |

---

## 5. PROMPT A — Cómic de la Misión 2 (5 imágenes)

Adjunta: `IntroPOW1.webp`, `IntroPOW13.webp`, `IntroPOW10.webp`, `IntroPOW10Girl.webp`,
`IntroPOW10Robot.webp`, `lata_apestosa.webp`, `mochila_prankedy.webp` y el fondo del salón
(`z_salon_2009.webp` si ya hiciste la tanda B; si no, `ENCB_salon1.webp`). Conviene hacer la
tanda B antes, para que el salón del cómic y el del juego sean el mismo.

```text
Este mensaje y las imágenes adjuntas son las referencias permanentes de esta conversación.
Vas a dibujar paneles de cómic para mi videojuego "Politécnico Open World" (campaña de un
brote zombi en el Instituto Politécnico Nacional, Ciudad de México). Solo generas IMÁGENES:
no escribas ni modifiques código, no toques ningún otro archivo y no hagas commit.

REFERENCIAS (rutas dentro del repositorio; si tienes el repo abierto, ábrelas tú mismo):
 R1 PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW1.webp
    -> estilo de línea y color; Prankedy de cuerpo entero.
 R2 PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW13.webp
    -> Prankedy de pie, estudiantes y edificios del campus de día. OJO: en R2 la banda del
       sombrero se ve LISA; la correcta es la de CUADROS de R1.
 R3 PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW10.webp
    -> vista en PRIMERA PERSONA: manos del protagonista HOMBRE.
 R4 PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW10Girl.webp
    -> manos de la protagonista MUJER.
 R5 PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW10Robot.webp
    -> manos del protagonista ROBOT.
 R6 PolitecnicoOpenWorld/app/src/main/assets/CAMPAIGN/MISSION2/lata_apestosa.webp
    -> la lata de pescado fermentado (objeto del juego).
 R7 PolitecnicoOpenWorld/app/src/main/assets/CAMPAIGN/MISSION2/mochila_prankedy.webp
    -> la mochila de Prankedy (objeto del juego).
 R8 PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ESCOM/z_salon_2009.webp
    (si no existe todavía: PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ENCB/ENCB_salon1.webp)
    -> plano cenital del salón: mesas largas, sillas, escritorio del profesor, pizarrón.

REGLA PRINCIPAL — ESTILO BLOQUEADO, IDÉNTICO A R1–R5:
Ilustración digital de cómic con línea negra definida y gruesa, color por bloques saturados,
sombreado con textura fina tipo pixel-art, luz de DÍA neutra y nítida, personajes ligeramente
caricaturizados y fondos detallados. Los paneles nuevos deben poder ponerse junto a R1 y R2 y
parecer de la misma mano.
PROHIBIDO: acabado pictórico o de acuarela, luz dorada o contraluz anaranjado, fotorrealismo,
anime, render 3D, desenfoques de cámara.

PERSONAJE "PRANKEDY" — IDENTIDAD BLOQUEADA (cópialo de R1; de R2, solo complexión y ropa):
Sombrero negro de ala ancha con BANDA DE CUADROS BLANCOS Y NEGROS, cabello negro largo y
rizado, cubrebocas negro que tapa nariz y boca (la expresión va en ojos y cejas), chamarra
negra de piel con cierres, playera amarillo mostaza, pantalón negro, tenis negros de lona con
puntera blanca, anillo de calavera. Piel morena, complexión media.
Es un personaje del juego definido por las imágenes adjuntas: no busques ni imites fotos de
ninguna persona real.

FORMATO:
Horizontal 16:9. Entrega final de 1920x1080 px exactos, WebP calidad 85, RGB sin
transparencia, de 500 KB o menos. Si tu generador no da 16:9 exacto, compón de modo que el
recorte central 16:9 conserve todo lo importante y entrega además el PNG original a la mayor
resolución; si puedes ejecutar código, haz tú el recorte centrado y el reescalado.

FRANJA DEL DIÁLOGO — DÉJALA LIBRE:
El juego escribe el diálogo ENCIMA de la imagen, en el 90 % central del ancho y entre el 79 %
y el 97 % del alto (en 1920x1080: de x=96 a x=1824 y de y=853 a y=1048). En esa franja no
pongas caras, manos con objetos, la lata ni la mochila: solo piso, mesa, antebrazo o fondo,
porque quedará tapada. NO dibujes tú el recuadro ni ningún texto.

PROHIBIDO EN TODAS LAS IMÁGENES:
Texto, globos de diálogo, onomatopeyas, marcos de viñeta, firmas, marcas de agua; letras
legibles en carteles, pizarrón, ropa o etiquetas (los rótulos van como manchas ilegibles);
logotipos o escudos reales; marcas comerciales; sangre, heridas o zombis (esta escena es de
comedia).

GENERA 5 IMÁGENES SEPARADAS. No te detengas a pedir aprobación entre una y otra.

IMAGEN 1 — archivo IntroPOW16.webp (protagonista HOMBRE)
Vista en PRIMERA PERSONA, como R3: la cámara son los ojos del jugador. Lugar: pasillo exterior
techado de una escuela de ingeniería, de día: columnas de concreto, jardín con árboles, un
edificio blanco de aulas al fondo y 4 a 6 estudiantes lejos, platicando o caminando.
Prankedy, al centro-derecha, de frente y de la cadera para arriba, extiende con la mano
derecha hacia la cámara la lata R6 CERRADA (amarilla con óvalo rojo, sin vapores). Desde la
esquina inferior izquierda entra el antebrazo y la mano abierta del jugador, la misma de R3
(piel morena, manga oscura), a punto de recibirla. Mirada cómplice, de travesura.
(Diálogo que pondrá el juego, NO lo dibujes: "Toma, es una lata de surströmming. Apesta a
muerto, wey.")

IMAGEN 2 — archivo IntroPOW16Girl.webp (protagonista MUJER)
EDICIÓN de la imagen 1: mismo encuadre, fondo, pose, lata y luz. Cambia SOLO la mano y el
antebrazo del jugador por los de R4 (mano femenina con uñas rosas, manga como en R4).

IMAGEN 3 — archivo IntroPOW16Robot.webp (protagonista ROBOT)
EDICIÓN de la imagen 1: lo mismo, cambiando SOLO la mano por la mano robótica de R5.

IMAGEN 4 — archivo IntroPOW17.webp
Tercera persona. Prankedy en primer plano a la izquierda, de tres cuartos de espaldas,
entreabre una puerta azul y se asoma al salón de R8 en plena clase: 20 a 25 alumnos sentados
en las mesas largas tomando apuntes, mochilas en el piso, y al fondo un profesor explicando
junto al pizarrón. Nadie lo ha visto. Con la mano libre hace señas hacia atrás, hacia el
jugador (fuera de cuadro). Prankedy NO lleva la lata: ya se la dio al jugador en la imagen 1.
(Diálogo: "El salón está a reventar de alumnos. Con esto sale hasta el maestro.")

IMAGEN 5 — archivo IntroPOW18.webp
Mismo salón y misma puerta que la imagen 4, UN INSTANTE ANTES de actuar: el salón sigue lleno
y en clase, y nadie los ha visto. Prankedy, agachado en el marco de la puerta a la izquierda,
levanta TRES dedos con una mano (cuenta regresiva) y con la otra señala la mochila R7 (morada,
con una etiqueta clara SIN letras legibles), que está en el piso junto a una mesa, bien
visible y fuera de la franja del diálogo. La lata NO aparece abierta ni lanzada: la tiene el
jugador, que no sale en cuadro. Sin nube y sin gente huyendo.
(Diálogo: "A la cuenta de tres la avientas y agarras la mochila. ¡Órale!")

ENTREGA:
Cinco archivos con esos nombres EXACTOS en
PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/ (sobrescriben a los actuales). Al final
lista cada archivo con su tamaño en píxeles y su peso en KB.
```

---

## 6. PROMPT B — Fondo del «Salón 2009» de la ESCOM (1 imagen)

Adjunta: `ENCB_salon1.webp` y `z_edificio.webp`. Las líneas marcadas `[AJUSTABLE]` son
dirección de arte mía por defecto: cámbialas antes de pegar si quieres otra paleta (pregunta
P-9).

```text
Vas a EDITAR un fondo de mi videojuego "Politécnico Open World". Solo generas la IMAGEN: no
escribas ni modifiques código, no toques ningún otro archivo y no hagas commit.

REFERENCIAS (rutas dentro del repositorio):
 R1 PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ENCB/ENCB_salon1.webp   (1350x1165)
    -> BASE que se edita: encuadre, cámara y distribución de los muebles.
 R2 PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ESCOM/z_edificio.webp
    -> paleta del edificio de la ESCOM: pisos morados y muros blancos.

TAREA: convierte el salón de R1 (un aula de otra escuela) en el "Salón 2009" de la ESCOM SIN
mover nada de sitio.

SE CONSERVA EXACTAMENTE (el juego tiene una matriz de colisiones pintada encima de R1):
 - el mismo tamaño de imagen, 1350x1165, y el mismo encuadre: las cuatro paredes, su grosor y
   las esquinas en la misma posición;
 - la misma cámara cenital con las paredes abatidas hacia afuera;
 - cada mesa, cada silla y el escritorio del profesor en la MISMA posición, tamaño y
   orientación; los pasillos entre filas, igual de anchos y vacíos;
 - el estilo de dibujo de R1: pixel-art detallado con contorno oscuro.

SE CAMBIA:
 1. Piso: loseta morada/violeta como la de los salones de R2.              [AJUSTABLE]
 2. Paredes: blancas con zoclo gris claro.                                   [AJUSTABLE]
 3. Sillas: azul marino (en R1 son guinda).                                  [AJUSTABLE]
 4. El pizarrón verde pasa a ser un pizarrón blanco.
 5. Quita los dos carteles con escudo de la pared derecha; pon en su lugar un corcho con hojas
    y un cartel abstracto azul, sin letras legibles. Quita también las dos placas con letras
    de la pared de ARRIBA, junto a la puerta superior izquierda (número de aula y aforo).
 6. PUERTA NUEVA: en la pared de ABAJO, centrada (entre el 42 % y el 58 % del ancho de la
    imagen), sustituye la ventana central por una puerta azul de doble hoja. Es la única
    salida que usa el juego. Las otras dos ventanas de abajo se quedan. Las puertas de las
    esquinas superior izquierda e inferior izquierda de R1 pasan a ser pared lisa.
 7. Sobre las mesas solo cuadernos, laptops y estuches. NINGUNA mochila en toda la imagen: el
    juego dibuja encima la mochila de la misión y una mochila pintada confundiría al jugador.
    Deja despejado el pasillo entre la primera y la segunda fila de mesas, sobre todo
    alrededor del punto situado al 50,7 % del ancho y 37,9 % del alto (ahí aparece la mochila
    del juego).
 8. Sin personas: a los alumnos y al profesor los dibuja el juego.

PROHIBIDO: texto legible, logotipos o escudos reales, marcas de agua, personas, sangre.

ENTREGA:
PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ESCOM/z_salon_2009.webp — 1350x1165 px
exactos, WebP calidad 88, de 1,5 MB o menos. Si tu generador devuelve otra proporción, NO
recortes la sala: vuelve a encuadrar o reescala con código hasta que las cuatro esquinas
interiores de la sala coincidan con las de R1 (tolerancia: 1 % del ancho). Di al final el
tamaño en píxeles y el peso en KB.
```

---

## 7. PROMPT C — Hojas isométricas (una conversación por personaje)

No bloquea la M2; arregla que en la vista por defecto el jugador no se parezca al personaje
elegido (D-06) y deja a Prankedy igual que en el cómic. Adjunta `paramedico_sheet.webp` y la
imagen de identidad del personaje. Pega el bloque y **deja solo UNO** de los cuatro apartados
`PERSONAJE`.

**C4 espera una decisión tuya.** Dibuja a Prankedy con el diseño del cómic, y que el juego use un
solo diseño de Prankedy es la pregunta Q-32 del documento 05. C1, C2 y C3 no dependen de nada.

```text
Genera UNA hoja de sprites isométrica de UN personaje para mi videojuego "Politécnico Open
World". Solo generas la IMAGEN: no escribas ni modifiques código y no hagas commit.

REFERENCIAS (rutas dentro del repositorio):
 R1 PolitecnicoOpenWorld/app/src/main/assets/SPRITES/NPC/Iso/paramedico_sheet.webp
    -> REJILLA, cámara, escala, proporciones y acabado que debes igualar (8 columnas x 5 filas).
 R2 la imagen de identidad indicada en el apartado PERSONAJE.

REJILLA (crítica: un programa corta la hoja por figuras):
 - 5 FILAS x 8 COLUMNAS = 40 figuras del MISMO personaje. Ninguna figura toca a otra ni al
   borde. Entre una fila y la siguiente deja una franja horizontal COMPLETAMENTE transparente
   a lo ancho de toda la hoja: ninguna parte de una figura (sombrero, brazo, pie) entra en la
   altura de la fila vecina. Entre dos figuras de la misma fila deja una franja vertical
   transparente a todo el alto de la fila. Cada figura es una sola pieza: nada suelto ni
   flotando a su lado.
 - FILAS, de arriba a abajo = hacia dónde mira: 1) SUR, de frente a la cámara; 2) SURESTE;
   3) ESTE, perfil mirando a la DERECHA; 4) NORESTE; 5) NORTE, de espaldas. (Las otras tres
   direcciones las saca el juego espejando.)
 - COLUMNAS, de izquierda a derecha: 1 = quieto; 2, 3 y 4 = caminar (contacto, paso, contacto
   contrario); 5, 6 y 7 = correr; 8 = la acción indicada en PERSONAJE.
 - Cámara alta de tres cuartos, igual que R1. Proporciones realistas (no cabezón), el MISMO
   alto de personaje en las 40 celdas y los pies sobre la misma línea base en cada fila.
 - Fondo TRANSPARENTE de verdad (PNG con canal alfa): el cortador lo necesita. No pintes un
   damero gris y blanco que simule transparencia ni uses un color de fondo.
 - Sin texto, números, líneas de rejilla, sombras en el suelo ni objetos sueltos.
 - Lienzo horizontal, a la mayor resolución que permita tu generador.
 - Diseño propio: no imites el arte de ningún otro videojuego.

PERSONAJE (deja solo uno):

 C1 · PROTAGONISTA MUJER
  R2 PolitecnicoOpenWorld/app/src/main/assets/SPRITES/PLAYER/escomgirlIdle/escomgirl_i_1.webp
  Joven, cabello castaño en cola de caballo, sudadera gris con capucha, pantalón negro, tenis
  negros de suela blanca, mochila gris oscuro. Acción (columna 8): golpe de puño al frente.
  Guarda la hoja en PolitecnicoOpenWorld/tools/iso_art_sources/escomgirl_iso_sheet.png

 C2 · PROTAGONISTA HOMBRE
  R2 PolitecnicoOpenWorld/app/src/main/assets/SPRITES/PLAYER/escomboyIdle/escomboy_i_1.webp
  Joven, cabello negro corto, sudadera verde con capucha y cierre, pantalón de mezclilla azul,
  tenis blancos, mochila gris. Acción: golpe de puño al frente.
  Guarda la hoja en PolitecnicoOpenWorld/tools/iso_art_sources/escomboy_iso_sheet.png

 C3 · PROTAGONISTA ROBOT
  R2 PolitecnicoOpenWorld/app/src/main/assets/SPRITES/PLAYER/robotIdle/robot_i_1.webp
  Robot blanco y guinda que FLOTA (sin piernas), visor negro con ojos azules luminosos y base
  con halo azul. "Caminar" = flotar inclinado hacia adelante; "correr" = más inclinado.
  Acción: golpe con el brazo al frente.
  Guarda la hoja en PolitecnicoOpenWorld/tools/iso_art_sources/robot_iso_sheet.png

 C4 · PRANKEDY (igual que en el cómic)
  R2 PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW13.webp (cuerpo y ropa)
  R3 PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW1.webp (banda de cuadros del
     sombrero y tenis: en R2 no se ven)
  Sombrero negro de ala ancha con banda de cuadros blancos y negros, cabello negro largo y
  rizado, cubrebocas negro, chamarra negra de piel, playera amarillo mostaza, pantalón negro,
  tenis negros de puntera blanca. Sin cámara al hombro. Acción: señalar al frente con el brazo
  extendido. Es un personaje del juego: no imites fotos de ninguna persona real.
  Guarda la hoja en PolitecnicoOpenWorld/tools/iso_art_sources/prankedy_canon_sheet.png

ENTREGA: el PNG en la ruta indicada. No lo cortes ni toques la carpeta assets: el corte se
hace después con las herramientas del proyecto.
```

Corte de cada hoja (desde `PolitecnicoOpenWorld/`; necesita `pip install pillow numpy scipy`):

```powershell
python tools/slice_iso_actor.py character tools/iso_art_sources/escomgirl_iso_sheet.png app/src/main/assets/SPRITES/PLAYER/EscomGirlIso
```

```powershell
python tools/slice_iso_actor.py character tools/iso_art_sources/escomboy_iso_sheet.png app/src/main/assets/SPRITES/PLAYER/EscomBoyIso
```

```powershell
python tools/slice_iso_actor.py character tools/iso_art_sources/robot_iso_sheet.png app/src/main/assets/SPRITES/PLAYER/RobotIso
```

```powershell
python tools/slice_iso_actor.py sheet tools/iso_art_sources/prankedy_canon_sheet.png app/src/main/assets/SPRITES/NPC/Iso/prankedy_sheet.webp
```

El último comando **sobrescribe** la hoja actual de Prankedy: revisa el resultado antes de
hacer commit (la actual se recupera con `git checkout`).

---

## 8. Tandas que dependen de decisiones tuyas (no generar todavía)

No las convierto en prompt porque cada una cuelga de una decisión de diseño que es tuya.

| Pregunta | De qué depende | Qué arte saldría |
|---|---|---|
| **P-1** ¿El recuadro del diálogo lo pinta el código o va dibujado en cada panel? | Si es por código (lo que propongo en D-04: un solo cambio vale para las 40 imágenes, que son 30 paneles más 10 variantes por personaje), el arte sigue sin recuadro, como 1–15. Si va en el dibujo, habría que rehacer también los 15 paneles finales | Nada, o las 40 imágenes |
| **P-2** ¿Se queda el acertijo de las 5 llaves de la ENCB? | Si se queda | D1: 5 iconos de llave coherentes entre sí, 256×256, que sustituyen a `CAMPAIGN/KEYS/*` (hoy 2816×1536) |
| **P-3** ¿Qué hay dentro de la mochila y cómo cierra la M2? | La plática dice que es «la evidencia de la broma» (`Mission2.kt:191`), pero el juego no enseña qué es ni vuelve a usarla (Q-12 del documento 05) | Uno o dos paneles de cierre de la M2 |
| **P-4** ¿Quién es el hombre del polo azul del prólogo? ¿Vuelve a salir? | Está en los paneles 1–8 y nunca en el juego | Sprites de interior y hoja isométrica |
| **P-5** ¿La investigadora del laboratorio (panel 8) es la paciente cero y aparece en la M2? | Regla de contagio de la campaña | Sprites de civil y de zombi |
| **P-6** ¿El Rey Grupero aparece en pantalla antes de la M3? | Hoy solo se le nombra en la plática de la M2 | Sprites o un panel |
| **P-7** ¿Se rehacen los paneles 19–29 en el estilo canon y se dibuja el 30? | Mismo problema que 16–18; el 30 es una tarjeta de texto | 12 paneles (tanda siguiente, mismo prompt A con otras escenas) |
| **P-8** ¿Los paneles 12–15 de la persecución llevan texto? | Hoy el catálogo les pone texto vacío | Nada de arte; solo cadenas |
| **P-9** ¿Paleta del Salón 2009? | Líneas `[AJUSTABLE]` del prompt B | — |

## 9. Postproceso y comprobación

Recorte centrado y conversión de un panel a 1920×1080 (guárdalo fuera del repo, por ejemplo
como `panel_a_webp.py`, y llámalo con `python panel_a_webp.py entrada.png salida.webp`):

```python
import sys
from PIL import Image

src, dst = sys.argv[1], sys.argv[2]
W, H = (int(sys.argv[3]), int(sys.argv[4])) if len(sys.argv) > 4 else (1920, 1080)
im = Image.open(src).convert("RGB")
w, h = im.size
if w * H > h * W:                       # sobra ancho: recorte centrado
    nw = h * W // H
    im = im.crop(((w - nw) // 2, 0, (w - nw) // 2 + nw, h))
else:                                   # sobra alto: recorte centrado
    nh = w * H // W
    im = im.crop((0, (h - nh) // 2, w, (h - nh) // 2 + nh))
im.resize((W, H), Image.LANCZOS).save(dst, "WEBP", quality=85, method=6)
print(dst, Image.open(dst).size)
```

Tamaños de la tanda A (desde la raíz del repo; deben salir cinco líneas con `(1920, 1080)`):

```powershell
python -c "from PIL import Image; import glob; [print(f, Image.open(f).size) for f in sorted(glob.glob('PolitecnicoOpenWorld/app/src/main/assets/STORY/INTRO/IntroPOW1[678]*.webp'))]"
```

Alineación de la tanda B con el fondo original (escribe `salon_superpuesto.png` en la carpeta
actual; paredes y mesas deben coincidir):

```powershell
python -c "from PIL import Image; a=Image.open('PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ENCB/ENCB_salon1.webp').convert('RGB'); b=Image.open('PolitecnicoOpenWorld/app/src/main/assets/INTERIORS/ESCOM/z_salon_2009.webp').convert('RGB'); print(a.size, b.size); Image.blend(a, b.resize(a.size), 0.5).save('salon_superpuesto.png')"
```

## 10. Lista de aceptación

- [ ] **A.** Cinco archivos, 1920×1080, ≤ 500 KB cada uno, sin ningún texto dentro.
- [ ] **A.** Puestos junto a `IntroPOW1.webp` e `IntroPOW13.webp`, parecen de la misma mano
      (línea gruesa, luz de día; nada pictórico).
- [ ] **A.** Prankedy lleva la banda de cuadros, el cubrebocas y la playera mostaza en los cinco.
- [ ] **A.** Las tres versiones del 16 solo se diferencian en la mano.
- [ ] **A.** Nada importante entre el 79 % y el 97 % del alto.
- [ ] **B.** 1350×1165; superpuesto con `ENCB_salon1.webp`, paredes y mesas coinciden.
- [ ] **B.** Puerta abajo al centro; ninguna mochila ni persona pintada; sin letras legibles.
- [ ] **C.** 40 figuras por hoja, fondo transparente, sin tocarse; tras cortar, 40 WebP de
      193×249 por protagonista.
- [ ] Después del código de §4: recorrido en emulador de la M1 a la M2 con cada protagonista.
