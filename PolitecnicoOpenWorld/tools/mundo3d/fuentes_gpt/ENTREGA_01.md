# Entrega 01 · Muestra para el mundo 3D de POW

Seis texturas y seis efectos originales. La muestra está completa. Todos los enlaces apuntan a archivos de esta carpeta.

## Texturas

| PNG de 1024 × 1024 px | Contenido | Repetición |
| --- | --- | --- |
| [adoquin_rojo.png](adoquin_rojo.png) | 4 × 4 losetas de barro rojo con juntas claras y esquinas gastadas | Horizontal y vertical |
| [asfalto.png](asfalto.png) | Pavimento gris con grietas ramificadas y parches discretos, sin rayas | Horizontal y vertical |
| [pasto.png](pasto.png) | Pasto de camellón con mechones verdes y zonas secas | Horizontal y vertical |
| [uam_ventana_corrida.png](uam_ventana_corrida.png) | Concreto aparente, aluminio oscuro y reflejos de cielo y árboles | Horizontal |
| [casa_ventana.png](casa_ventana.png) | Muro turquesa, guardapolvo oscuro, herrería blanca y pintura descarapelada | Horizontal |
| [fresno.png](fresno.png) | Copa completa sin tronco, con huecos entre los racimos de hojas | Pieza aislada con canal alfa |

Generé cada textura por separado con la herramienta integrada de imágenes. Los originales salieron de 1254 × 1254 px. Reduje cada cuadro completo a 1024 × 1024 px conservando las proporciones, sin recortar ni estirar. Al exportar igualé los bordes de repetición y eliminé residuos de alfa de hasta 2 sobre 255 en el fresno.

**Qué salió bien.** Comprobé que los bordes opuestos coinciden píxel por píxel en los ejes indicados. En mosaicos a 256 px por pieza, las juntas del piso mantienen su ancho y la ventana corrida conserva la separación entre marcos. Elegí la segunda versión del asfalto porque sus grietas se siguen viendo a esa escala. Revisé el fresno sobre fondos claro y oscuro. Tiene al menos 43 px completamente transparentes entre el follaje y cualquier borde.

**Qué no me convence.** En calles largas, la forma del parche del asfalto y las desconchaduras de la casa pueden delatar la repetición aunque las uniones sean continuas.

## Audios

Sinteticé los seis efectos localmente con código, sin grabaciones descargadas, música ni voces. Todos son WAV PCM mono de 16 bits a 44 100 Hz. El pico medido en los seis es de −3,00 dBFS. Cada archivo tiene señal desde la primera muestra.

| WAV | Duración | Muestras | Qué se escucha |
| --- | ---: | ---: | --- |
| [motor_ralenti.wav](motor_ralenti.wav) | 2 s | 88 200 | Bucle de sedán viejo de cuatro cilindros a 780 rpm, con traqueteo irregular |
| [motor_marcha.wav](motor_marcha.wav) | 2 s | 88 200 | Bucle del mismo motor a 2880 rpm constantes, para variar el tono en el juego |
| [derrape.wav](derrape.wav) | 1 s | 44 100 | Fricción de llantas sobre asfalto y chirrido que cae al recuperar agarre |
| [choque.wav](choque.wav) | 0,8 s | 35 280 | Golpe de lámina seguido de rotura y pequeños rebotes de vidrio |
| [puerta_coche.wav](puerta_coche.wav) | 0,9 s | 39 690 | Manija, pestillo, giro y portazo |
| [ambiente_calle.wav](ambiente_calle.wav) | 12 s | 529 200 | Bucle de avenida lejana, ráfagas entre las hojas y trinos |

**Qué salió bien.** Escuché los seis WAV y repetí los tres bucles. No oí clics al empalmar. Entre la última muestra y la primera medí diferencias de 12 unidades en ralentí, 10 en marcha y 1 en el ambiente, en la escala de 16 bits. En el choque se distinguen el golpe de la lámina y la caída del vidrio.

**Qué no me convence.** El motor en marcha es el menos natural de los seis. A tono fijo se oye un zumbido sintético. La puerta se reconoce, pero la apertura y el cierre suenan apresurados en 0,9 s. El vidrio suena algo brillante y el trino más marcado puede hacer reconocible el ciclo de 12 s.

## Alcance de las pruebas

Pude generar y verificar todos los archivos pedidos. No comprobé dentro del juego ni en un teléfono el aspecto de las texturas con el filtrado del motor, la mezcla de volúmenes o el sonido al cambiar de velocidad. La entrega se limita a los archivos fuente y este informe.

<details>
<summary>Instrucciones de generación de las seis texturas</summary>

Cada imagen se generó con el bloque común seguido de su indicación individual. Se activó el fondo transparente únicamente para el fresno.

**Bloque común**

> Use case: stylized-concept. Produce ONE native square 1024x1024 PNG game texture, orthographic camera exactly perpendicular to the surface, no perspective or slant. Authentic Mexico City, lived-in, subtly hand-painted realism of a well art-directed PS2-era open-world game. Believable real materials, softly painted value groups, legible and useful at 256 px, restrained detail, broad shapes before fine texture. Flat even overcast daylight. No cast shadows, gradients of lighting across the tile, shiny highlights, vignette, outlines, cartoon style, pixel art, fine noise, people, lettering, symbols, watermark, logos, border, frame, preview, montage or mockup.

**adoquin_rojo.png**

> Full-bleed seamless, repeating ground albedo. Straight down view of red fired-clay square pavers in a Mexican public plaza. Exactly FOUR equal square tiles across and FOUR equal square tiles down, sixteen total in a perfectly regular aligned 4 by 4 grid, straight horizontal and vertical pale sandy cement joints. Three interior grout lines per axis, HALF a grout line wide at each outer edge of the texture, so two copies fit together perfectly. Subtly uneven edges with softened rubbed corners, slightly varied earthy brick and terracotta reds, toned sun-bleached patches and subtle wear in the clay, occasional pale mineral stains and dirt flecks, never too busy. No loose objects or ground outside grid. Must tile seamlessly on all four edges.

**asfalto.png**

> Full-bleed seamless tileable ASPHALT road material in slightly cool neutral dark gray typical of an old CDMX avenue. Straight down, no perspective. Entire image is dry slightly rough worn asphalt. Two distinct small broken networks of branching dark cracks with weathered sides in the interior, a patch of subtly darker irregular asphalt repair, and diffuse gray stains. Keep the primary cracks clearly visible when reduced to 256 px (a few wider lines). Medium-scale painted wear. About 75 percent of the surface is unbroken asphalt with subdued rough stone texture. Keep edges consistent in color and value for perfect seamless tile wrapping across both axes, no broken edge shapes. No lane markings, no painted lines, no tire tracks, no curbs, no potholes, no debris. Avoid excessive fine gravel grain or tiny noise, avoid dried mud, stone slabs, large holes, unpaved dirt.

**pasto.png**

> One seamless tileable top-down ground surface, directly overhead looking down on an ordinary mown median strip in Mexico City, filled completely by short imperfect mixed grass in natural olive, sage and medium grass greens. Many interlocking clusters of blades in varied directions, some irregular muted straw and ochre green dry areas, smaller swirls and tufts, worn by dry weather. Clear organic painterly groupings, dense grass coverage, natural, matte. No large bare patches, no flowers, no stones, no fall leaves, no curb, no path, no horizon. Even values, blade scale and detail distribution to all four edges for a continuous seamless texture that wraps on both axes.

**uam_ventana_corrida.png**

> Single edge-to-edge seamless HORIZONTALLY tileable university building facade texture, perfectly frontal flat elevation. Exactly one story of a real 1970s Mexican modernist public university building at Azcapotzalco. Warm gray exposed board-formed concrete spandrel below and a similar strip of bare concrete above. Across the middle a continuous full-width horizontal ribbon window in slim dark anodized aluminum frames with four regular large panes, a row of narrow transom lights and subtle desaturated blue-gray overcast sky reflections, slight glass value variations and traces of reflected foliage in the lower glass. Faint tie holes, water runs, patches of age in the warm concrete. Align all horizontal lines exactly level, glazing continues past both sides. Half mullion at each side so the texture tiles seamlessly left to right. No end columns, no building edges, doors, signs, sky outside glass, ground, wires, perspective or environment.

**casa_ventana.png**

> One seamless horizontally repeating facade texture of an everyday modest single-storey Mexican home in Mexico City, orthographic front elevation. The full square is aged vivid deep turquoise painted stucco, with a straight base skirt (guardapolvo) of darker petrol teal painted along the bottom fifth from edge to edge. One centered rectangular domestic window, about 54 percent of tile width, with aged white wrought-iron security grille of slim bars with restrained curved decorative details, a shallow concrete sill and a dim, slightly reflective window with light curtains visible behind the grille. Believably chipped peeling wall paint revealing earlier paint and pale plaster around the window and near the base, natural hard-worn details, well cared for but old. Continue unbroken flat wall to all four sides. Match color, texture and exact base height at left and right edges for seamless horizontal tiling. No building edges, roof, street, door, wires, plants, sidewalk or sky.

**fresno.png**

> A single complete leafy crown only of a mature Mexican ash tree (Fraxinus uhdei), seen from the side as a cutout for a 3D game foliage billboard. Genuine transparent alpha background all around and through natural gaps. No trunk whatsoever, NO exposed wood sticking out below, no ground, no sky, no halo, no opaque backdrop. Broad spreading, loosely domed, organically asymmetrical silhouette with natural lobes and airy edges. Rich rounded masses of feathery compound lanceolate leaves, olive and fresh yellow-green clusters with softly lit tops, deep cool forest-green interior shade pockets. Realistic, dimensional, painterly foliage, lively grouped shapes still readable from afar. Center entire crown comfortably in the square with at least 7 percent empty transparent padding on all four sides, no leaves touching canvas edges.

</details>
