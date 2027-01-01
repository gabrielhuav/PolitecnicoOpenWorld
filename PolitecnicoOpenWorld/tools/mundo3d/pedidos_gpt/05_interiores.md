# Pedido 05 · Interiores de ESCOM y de la UAM Azcapotzalco

Todos los cuartos de los dos campus van a poder visitarse. Las mallas ya existen: salones, laboratorios, biblioteca, cafetería, auditorios, gimnasio y pasillos,
con sus medidas reales. Les falta piel, porque hoy son cajas de color liso. Este pedido es esa piel: **texturas y láminas planas que se pegan sobre las mallas, no modelos**.

Son **120 piezas**: 114 ocupan 61 celdas de la textura nueva y 6 placas van en una que ya existe. Otras 59 de tus entregas 02 entran tal cual. Las tandas van en orden de lo que más cambia la pantalla:
con I1 a I4 (57 piezas) ya se puede abrir cualquier cuarto; las demás le dan cara a cada lugar. La lista está también en `05_lista.csv` (tanda, archivo, tipo, referencia, descripción).
Para ver los lugares como están hoy, mira `salida/interiores/censo/escom_1_persona.jpg`, `escom_LAB_persona.jpg` y `escom_AUD_persona.jpg`, y los
de la UAM en `salida/interiores/pedido/uam0.jpg` a `uam4.jpg`, dentro de `tools/mundo3d/`.

## Reglas de trabajo
- **Escribe solo dentro de `tools/mundo3d/fuentes_gpt/05/`**: `<tanda>/<archivo>.png`, con el nombre exacto de la lista. No cambies código, ramas
  ni commits. No borres ni reemplaces nada de `02/`, `03/`, `04/` ni `extra/`.
- **Cada imagen sale de la herramienta integrada de generación de imágenes, una llamada por pieza.** Nada dibujado con código; el código solo
  reduce, iguala las orillas que se repiten, limpia la transparencia, corta y hace `_luz.png`. Dale como entrada la imagen de la columna `referencia` (ruta
  desde `tools/mundo3d/`): es para el estilo, no para copiarla. Si la referencia está en `05/`, esa pieza va antes en la lista y la nueva debe ser **el mismo objeto**.
- **Se puede cortar en cualquier momento.** Guarda cada pieza al terminarla; al continuar, salta las que ya existan.
- **Orden:** I1, I2, I3, I4, I5, I6, I7, I8, I9, I10. Dentro de cada tanda, de arriba abajo. Si el límite no alcanza, lo primero es lo que más importa.
- Máximo 6 subagentes a la vez. No bajes de 70 GB libres en C:.
- Avance en `avance/<tanda>_<número>.csv` (archivo, estado: lista, dudosa o no_salio, nota). Al cerrar cada tanda, su hoja `hojas/<tanda>.jpg`: mírala
  completa y repite lo que desentone. Al terminar, `ENTREGA_05.md` con lo que falta o quedó dudoso y por qué.
- Nada de internet, marcas, logotipos, escudos oficiales ni personas reales. Tampoco obras de arte, portadas o murales que existan: todo inventado.
- El texto es exactamente el que dice la descripción, con sus acentos. Donde dice «sin letras», rayas o manchas de color que no se lean.

## Estilo
El de tus puestos y fachadas, que ya están en el juego: mundo abierto de PlayStation 2, materiales creíbles con desgaste y luz pintada suave. Totalmente de
frente, sin perspectiva, con luz pareja. **Sin sombras arrojadas**: el juego las pone. El juego dibuja a 400 líneas de alto, así que una celda entera se ve a 256 px,
media a 128 × 256 y un cuarto a 128. Formas grandes y claras, sin ruido fino. Antes de dar por buena una pieza, mírala reducida a ese tamaño.

**Una sola paleta.** Que ninguna pieza brille más que otra al poner la hoja completa junto a la de T09:
- Muros entre 120 y 225 de claridad (0 a 255); nada blanco puro ni negro puro. Vidrio apagado, cerca de RGB 70, 95, 98. Saturación media.
- Escuela pública cuidada pero usada: roce a la altura de mochilas y respaldos, polvo en juntas, pintura levantada junto al zoclo. **Menos descarapelado que en T09** y nada de turquesa.
- Los colores salen de los modelos de cada campus. Cuando la descripción da un hexadecimal, es el color promedio de esa parte, no un acento.

| Campus | Muros y techos | Pisos | Puertas y metal | Muebles y acentos |
|---|---|---|---|---|
| ESCOM | salón #DDD8CB, pasillo #A98AA6, corredor #8A638C y #825C84, Edificio 5 #76505C, losa #CFCCC3, plafón #ECEBE6 | salón #C3BEB3, corredor #B9AB9B, zoclo #6F6368, auditorio #8D6F5A | puerta #D89A20, puerta de baño #8B8F92, aluminio #B9C0BD, vidrio #2F434B y #7F979D | mesa #B98D5B, faldón #5B6367, banca #3F5B7A, tablero #8F6A43, butaca #8B2A3A, azul de placa #1F5F86 |
| UAM | muros #E4E3D9, #EEEAE1 y #D0C6B9, gimnasio #C99C47, concreto #BCB7AA | #D9D1C5, #CBC6B8, rojo #AE4940, negro #323538, duela #BD9255 | rojo #A63D42, pasamanos #9A2240, verde oscuro #3D4B47, estante #727779 | silla azul #223B84, roja #964047 y naranja #D85626, mesa #794231, madera #875642, casillero #277463 |

## Tipos (columna `tipo`)
**Todo archivo con `_n` es neutro**: el juego lo multiplica por el color del campus, y así una pieza sirve en los dos. Va en blanco hueso, cerca de RGB 224, 216, 201 en promedio, sin ningún color
vivo; zoclo y detalles en la misma tinta más oscura (cerca de 165, 158, 146). Las partes que se describen con color propio (tubo, madera, vidrio) sí lo llevan. Pruébalo multiplicado por #8A638C, #A63D42 y #277463 antes de darlo por bueno.

- **panel_neutro**: muro de piso a techo, 1024×1024. Se repite sin costura **solo a izquierda y derecha**. La orilla de abajo es el piso y el zoclo mide 5 % de la altura (7 % en `muro_corredor_n`), siempre igual.
  El 10 % de arriba es muro liso, porque el juego lo corta o lo estira según el techo. Cualquiera de los tres `muro_salon` debe pegar junto a cualquier otro.
- **mosaico** y **mosaico_neutro**: material de frente, 1024×1024, sin costura en los 4 lados y sin un detalle que delate la repetición. Las juntas van derechas y del mismo grueso; la orilla del cuadro cae a media junta.
- **tira4_horizontal**: cuatro piezas acostadas, una por renglón; cada una ocupa exactamente el 25 % de la altura y se repite a los lados, 1024×1024. Sin separación entre renglones.
- **hoja**: pieza parada que llena el cuadro de orilla a orilla, **1024×1536**. **hoja_calca**: igual de tamaño, suelta y con fondo transparente de verdad.
- **apaisada**: pieza acostada, **1536×768** (genera a 1536×1024 y recorta). Llena el cuadro, salvo que pida fondo o huecos transparentes.
- **frente**: llena el cuadro de orilla a orilla, 1024×1024. Dibújala con la proporción de la columna «Mide en el juego» y luego estírala al cuadro; el juego se la devuelve.
- **silla**: una vista de un asiento, **1024×1536**, fondo transparente de verdad. El cuadro representa siempre 0.8 m de ancho por 1.2 m de alto, para que las vistas del mismo mueble midan igual. Centrada; las patas llegan
  a la orilla de abajo, y en la vista de arriba el asiento va centrado en el cuadro.
- **planta**: visto exactamente desde arriba (o desde abajo, si lo dice), sin perspectiva, centrado, 1024×1024. Si no llena el cuadro, fondo transparente de verdad.
- **calca**: pieza suelta de frente, 1024×1024, fondo transparente de verdad, margen de 4 %, orilla limpia y sin halo. Si tiene patas o base, llegan a la orilla de abajo.
- **cartel**: llena el cuadro, **1024×1536** si es más alto que ancho y 1536×1024 si no. Título grande: la palabra más larga ocupa al menos el 80 % del ancho.
- **orilla_completa**: franja que llena el cuadro y se repite a los lados, 1024×1024.
- **mural**: 1536×1024. **placa**: llena el cuadro con la proporción indicada, 1536×1024 si es acostada y 1024×1024 si no; **vacía**, porque el juego escribe encima.
- **`_luz`**: si la descripción lo dice (16 piezas), entrega también `<archivo>_luz.png`: la misma imagen en negro, con blanco solo en lo que se prende.

## I1 · Muros, pisos y plafones
Es lo que llena la pantalla dentro de cualquier edificio, y hoy es color liso. Con estas piezas ya cambian todos los cuartos de los dos campus.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `muro_salon_n` | panel_neutro | 1 | 3 × 3 m | Muro de salón pintado con rodillo: aplanado liso, franja rozada por respaldos a 0.8 m del piso, dos resanes de otro tono, un clavo y marcas de cinta. Zoclo liso de 16 cm. | Muro de salón de ESCOM (18 765 m², #DDD8CB) y muros claros de la UAM (#E4E3D9, #EEEAE1) |
| `muro_salon_contactos_n` | panel_neutro | 1 | 3 × 3 m | El mismo muro y el mismo zoclo, con canaleta de plástico horizontal a 0.4 m del piso, dos contactos dobles y un apagador a 1.2 m con su tubo que sube. | Uno de cada cuatro módulos, para que el muro no se repita |
| `muro_salon_usado_n` | panel_neutro | 1 | 3 × 3 m | El mismo muro y el mismo zoclo, más gastado: pintura levantada junto al zoclo, grieta fina, un rectángulo más claro donde hubo un cartel y restos de cinta. | Otro de cada cuatro módulos y el muro de pasillo interior de ESCOM (7 019 m², #A98AA6) |
| `muro_corredor_n` | panel_neutro | 1 | 2.4 × 2.2 m | Muro de corredor exterior techado: dos tableros de 1.2 m con junta vertical marcada, pintura de esmalte con brillo suave, roce de mochilas a media altura y escurrido tenue. Zoclo de 16 cm. | Corredores de ESCOM: #8A638C y #825C84; Edificio 5: #76505C y #4D3F48 |
| `piso_salon_n` | mosaico_neutro | 1 | 3.2 × 3.2 m | Loseta vinílica de 40 cm vista desde arriba, 8 por 8: veta muy suave, junta fina, rayones de silla y dos losetas de tono apenas distinto. | Piso de salón de ESCOM (8 263 m², #C3BEB3) |
| `piso_corredor_n` | mosaico_neutro | 1 | 2.4 × 2.4 m | Firme de concreto pulido visto desde arriba en cuatro losas de 1.2 m: junta remetida y oscura, brillo gastado al centro y polvo en la junta. | Corredores de ESCOM (#B9AB9B, junta #958B80) y Laboratorios (#D7D6D2) |
| `piso_loseta_grande_n` | mosaico_neutro | 1 | 2.4 × 2.4 m | Loseta cerámica mate de 60 cm vista desde arriba, 4 por 4: junta marcada, orilla apenas despostillada en dos piezas y un reflejo muy suave. | UAM: biblioteca #D9D1C5, CyAD #DCD5C9, redes #CBC6B8 y loseta negra del W #323538 |
| `plafon_losa_n` | mosaico_neutro | 1 | 3 × 3 m | Losa de concreto pintada vista desde abajo: huella suave de cimbra en tableros de 1.5 m, un tubo conduit ahogado que apenas se nota y una mancha de humedad seca. | Techo de salones y corredores de ESCOM: #CFCCC3 y #ECEBE6 |
| `piso_loseta_roja` | mosaico | 1 | 2.4 × 2.4 m | Loseta de barro rojo de 30 cm vista desde arriba, 8 por 8, cerca de #AE4940, junta #89513D, tono variado entre piezas y desgaste en el paso. | Cafetería de la UAM (530 m²), librería #A2604D y descansos del C |
| `escalones_interior` | tira4_horizontal | 1 | 2.4 m de largo; 0.30 o 0.17 m de alto | Cuatro franjas, de arriba abajo: 1) huella de concreto vista desde arriba con franja antiderrapante negra en la orilla de abajo; 2) peralte de concreto de frente, con roce de zapatos; 3) huella de loseta roja #A15349 desde arriba, con nariz metálica en la orilla de abajo; 4) peralte de loseta roja #974B47 de frente. | Las escaleras de ESCOM (2.4 a 3.8 m de ancho) y las rojas del C de la UAM |
| `tira_metales_n` | tira4_horizontal | 1 | 2 m de largo; 0.05 a 0.4 m de alto | Cuatro franjas en grises claros para teñir: 1) aluminio natural de cancelería; 2) lámina pintada con canto doblado y tornillos; 3) tubo redondo con su brillo al centro; 4) ducto galvanizado con bridas. | Marcos de ventana, patas de mesa, pasamanos #9A2240 y el ducto de la cafetería #A1A7A3: todo lo delgado que hoy es color liso |
| `panel_madera` | mosaico | 1 | 3.3 × 3.3 m | Dos tableros de chapa de madera de 1.64 m, cerca de #875642, con veta vertical, entrecalle oscura entre tablero y tablero y cuatro tornillos tapados por tablero. | Auditorio Incalli (254 m²) y estrado de ESCOM #9B6B45 |
| `muro_acustico_n` | mosaico_neutro | 1 | 2.4 × 2.4 m | Panel acústico de frente: ranuras verticales de 4 cm, junta de tablero cada 1.2 m y perforación que solo se insinúa, sin puntos finos. | Muros de Incalli #D0C6B9 y de las aulas audiovisuales de la UAM |
| `bloque_vidrio` | mosaico | 1 | 1.6 × 1.6 m | Muro de bloque de vidrio de 20 cm, 8 por 8, cerca de #C2D9DF apagado, junta gris y fondo borroso. Lleva `_luz`. | Atrio del W y cubos de escalera |

## I2 · El salón
ESCOM tiene 114 aulas numeradas y, entre todos sus edificios, 994 mesas iguales sin un solo pizarrón. Es el cuarto que más se va a ver.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `tira_mesa_banca` | tira4_horizontal | 1 | 1.9 m de largo; 0.50, 0.68, 0.32 y 0.10 m de alto | Cuatro franjas de un mismo mueble escolar: 1) cubierta de laminado de madera #B98D5B desde arriba, con rayones de pluma y canto gastado; 2) faldón de lámina #5B6367 de frente, con golpes y dos tornillos; 3) asiento de banca azul #3F5B7A desde arriba, pintura gastada al centro; 4) tubo de acero de las patas, acostado. | Las 994 mesas y 994 bancas de ESCOM, con una sola celda |
| `pizarron_verde_borrado` | apaisada | ½ | 3.46 × 1.46 m | Pizarrón verde mal borrado, nubes de gis y marco de aluminio; abajo, charola con dos gises y borrador. Sin palabras ni números. | Frente de aulas de los dos campus; en ESCOM hoy el muro está vacío |
| `pizarron_blanco_flujo` | apaisada | ½ | 3 × 1.5 m | Pizarrón blanco con un diagrama de flujo a plumón azul y rojo: rombos, cajas vacías y flechas. Sin letras. Marco de aluminio y charola con plumones. | Aulas de programación y laboratorios de cómputo |
| `pizarron_blanco_circuito` | apaisada | ½ | 3 × 1.5 m | Pizarrón blanco con un circuito a plumón negro (resistencias, una fuente, tierra) y la gráfica de una onda en azul. Sin letras. Mismo marco que el anterior. | Aulas y laboratorios de electrónica y física |
| `puerta_salon_ocre` | hoja | ½ | 0.94 × 2.06 m | Hoja de puerta de lámina color ocre #D89A20, mirilla angosta de vidrio a la altura de los ojos, chapa de palanca a la derecha, placa de metal al pie y golpes. Sin marco. | Las cerca de 300 puertas de salón de ESCOM |
| `puerta_lamina_n` | hoja | ½ | 0.94 × 2.06 m | Hoja de puerta de lámina lisa en gris claro para teñir: rejilla de ventilación abajo, chapa a la derecha, bisagras a la izquierda y pintura gastada junto a la chapa. Sin mirilla ni marco. | Puertas de la UAM #A63D42, de baño #8B8F92 y de servicio |
| `butaca_n_frente` | silla | ½ | cuadro de 0.8 × 1.2 m | Butaca escolar de paleta, de frente: respaldo y asiento de plástico gris claro para teñir, tubo de acero oscuro, parrilla para libros y paleta a la izquierda del cuadro. | Aulas de la UAM y salones donde se decida cambiar la mesa larga |
| `butaca_n_lado` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma butaca de lado, con el frente hacia la derecha: asiento curvo, paleta de canto y parrilla. | Costados de la butaca |
| `butaca_n_espalda` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma butaca por atrás: respaldo con dos remaches, tubo y paleta del otro lado. | La vista más común: la fila de adelante |
| `butaca_n_arriba` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma butaca vista exactamente desde arriba, con el frente hacia abajo del cuadro: asiento, canto del respaldo y paleta de laminado de madera rayada. | Asiento y paleta |
| `silla_n_frente` | silla | ½ | cuadro de 0.8 × 1.2 m | Silla apilable de concha de plástico, de frente, en gris claro para teñir: hueco de agarre en el respaldo y cuatro patas de tubo oscuro. | Biblioteca #223B84, redes #964047, cafetería #D85626 y edificio D #9B5F58: una silla para todos |
| `silla_n_lado` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma silla de lado, con el frente hacia la derecha. | Costados |
| `silla_n_espalda` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma silla por atrás, con rayones de apilarla. | Respaldos |
| `silla_n_arriba` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma silla vista exactamente desde arriba, con el frente hacia abajo del cuadro: asiento con desgaste al centro y canto del respaldo. | Asientos |
| `ventana_salon_persiana` | frente | 1 | 2.4 × 1.8 m | Ventana corrida de aluminio vista desde adentro: dos hojas corredizas, persiana vertical crema #D9DCD2 recogida a la mitad y, afuera, un verde borroso de árboles. Lleva `_luz`, con blanco solo en el vidrio descubierto. | Aulas de los dos campus. La de T09 tiene reja y queda para planta baja |
| `ventana_corredor` | apaisada | ½ | 1.2 × 0.62 m | Ventana alta de corredor: una sola hoja de aluminio #B9C0BD, vidrio oscuro #2F434B con un reflejo diagonal suave #7F979D y jaladera. Lleva `_luz`. | Franja de ventanas altas de todos los corredores de ESCOM, en módulos de 1.2 m |
| `cancel_rojo` | hoja | ½ | 1.31 × 2.74 m | Módulo de cancel: marco de lámina rojo #A63D42, vidrio apagado en los dos tercios de arriba, panel rojo liso en el tercio de abajo (0.9 m) y un travesaño. Lleva `_luz`. | Edificio C de la UAM. El verde oscuro #3D4B47 y el gris del puente #323532 salen por código |
| `cartel_luz` | cartel | ¼ | 0.5 × 0.7 m | Cartel de papel con un foco y una mano sobre el apagador, amarillo y azul. Texto exacto: APAGA LA LUZ AL SALIR. | Junto a la puerta de cada salón |
| `cartel_alimentos` | cartel | ¼ | 0.5 × 0.7 m | Cartel de papel con un vaso y una torta tachados, rojo y crema. Texto exacto: NO INTRODUCIR ALIMENTOS. | Laboratorios y aulas de cómputo |
| `cartel_elementos` | cartel | ¼ | 0.9 × 0.7 m | Lámina escolar con la forma de la tabla periódica: casillas de seis colores apagados, sin letras ni números. Papel con dos dobleces. | Física, química y aulas |
| `cartel_mapa` | cartel | ¼ | 0.9 × 0.7 m | Mapa de la República Mexicana con un color apagado por estado, mar azul grisáceo, varillas arriba y abajo. Sin letras. | Aulas de los dos campus |

## I3 · Luz y techo
Una luminaria que se ve encendida le da hora y escala al cuarto. Todas se ven desde abajo.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `luces_lineales` | tira4_horizontal | 1 | de 1.15 a 2.25 m de largo; 0.19 a 0.42 m de ancho | Cuatro luminarias completas vistas desde abajo, una por renglón y de orilla a orilla, con sus tapas: 1) gabinete con acrílico estriado, luz cálida #FFF4CF; 2) charola blanca con dos tubos a la vista; 3) tubo sencillo con base de lámina; 4) gabinete con rejilla y un tubo apagado. Lleva `_luz`. No se repiten a los lados. | Corredores y pasos de ESCOM, redes, biblioteca y F302 |
| `luz_gabinete` | planta | ¼ | 0.6 × 0.6 m | Gabinete de plafón de 60 cm visto desde abajo: difusor de celdas grandes, marco blanco y una esquina amarillenta. Llena el cuadro. Lleva `_luz`. | Oficinas, CyAD y todo cuarto con plafón de retícula |
| `luz_redonda` | planta | ¼ | 0.47 × 0.47 m | Plafón redondo de vidrio opalino visto desde abajo, aro metálico, con fondo transparente. Lleva `_luz`. | Baños, escaleras, librería e Incalli (#FFF2D3) |
| `luz_nave` | planta | ¼ | 0.6 × 0.6 m | Campana industrial vista desde abajo: reflector redondo de aluminio, foco al centro y rejilla de protección, con fondo transparente. Lleva `_luz`. | Gimnasio R, talleres y cafetería |
| `difusor_aire` | planta | ¼ | 0.6 × 0.6 m | Difusor cuadrado de aire visto desde abajo: cuatro marcos concéntricos de lámina blanca y polvo en las aletas. Llena el cuadro. | Plafones de biblioteca, oficinas y cómputo |

## I4 · Pasillos, escaleras y señales
Todo recorrido pasa por aquí. Las placas van en blanco: el juego escribe el número o el nombre. Las que dicen `letreros` en la columna Celda van en una textura que ya existe y no gastan lugar.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `tablero_avisos_escom` | frente | 1 | 1.5 × 0.9 m | Tablero de corcho con marco de madera #8F6A43 visto de frente, lleno de hojas de colores con chinches. Solo tres hojas grandes se leen. Textos exactos: SERVICIO SOCIAL, CONCURSO DE PROGRAMACIÓN, BUSCO EQUIPO. Las demás, con rayas en vez de letras. | Corredores de ESCOM, donde los tableros son rectángulos lisos |
| `tablero_avisos_uam` | frente | 1 | 1.5 × 0.9 m | Tablero de fieltro gris con marco de aluminio visto de frente, avisos mejor ordenados. Solo tres se leen. Textos exactos: BECAS, TALLER DE FOTOGRAFÍA, CINE CLUB. Las demás, con rayas en vez de letras. | Pasillos de la UAM |
| `cartel_feria` | cartel | ¼ | 0.6 × 0.9 m | Cartel serigrafiado: engranes y un cohete de papel, azul y naranja. Texto exacto: FERIA DE PROYECTOS. | Muros de pasillo, con otros tres para que no se repitan |
| `cartel_sangre` | cartel | ¼ | 0.6 × 0.9 m | Cartel con una gota y dos manos, rojo apagado y crema. Texto exacto: DONA SANGRE. | Igual |
| `cartel_cine` | cartel | ¼ | 0.6 × 0.9 m | Cartel de cine hecho por alumnos: proyector, butacas y un haz de luz, morado y amarillo. Textos exactos: CINE CLUB, JUEVES 18:00. | Igual |
| `cartel_ajedrez` | cartel | ¼ | 0.6 × 0.9 m | Cartel con un caballo de ajedrez grande sobre cuadros, negro y verde. Texto exacto: CLUB DE AJEDREZ. | Igual |
| `barandal_n` | apaisada | ½ | 2 × 1 m | Barandal de interior de frente, en gris claro para teñir: pasamanos de tubo, cinco barrotes verticales y solera abajo. Huecos transparentes. Se repite a los lados. | Escaleras y volados de los dos campus: #9A2240 en el C |
| `franja_seguridad` | orilla_completa | ¼ | 1.2 × 0.3 m | Franja antiderrapante de diagonales amarillas #EDB638 y negras, gastada al centro, vista desde arriba. Llena el cuadro y se repite a los lados. | Puente de la UAM, rampas, talleres y orillas de escalera |
| `gabinete_hidrante` | frente | ¼ | 0.7 × 0.9 m | Gabinete rojo #B8252A empotrado, vidrio al frente, manguera enrollada y válvula. Sin letras. Llena el cuadro. | Uno por piso, junto al extintor |
| `tablero_electrico` | frente | ¼ | 0.6 × 0.8 m | Tablero eléctrico gris de pared con chapa, rayo amarillo de advertencia sin letras y dos tubos que salen por arriba. Llena el cuadro. | Pasillos de servicio, laboratorios y talleres |
| `planta_maceta` | hoja_calca | ½ | 0.9 × 1.7 m | Planta de sombra en maceta de barro: hojas anchas de costilla de Adán y una hoja seca. Maceta hasta la orilla de abajo. | Atrio del W, oficinas y vestíbulos |
| `placa_escom_salon` | placa | letreros | 0.62 × 0.26 m | Placa de salón de ESCOM en blanco: acrílico #F1EFE6, franja azul #1F5F86 en la orilla izquierda y dos tornillos. Sin texto. | Una por puerta; el número va en #1D4F70 |
| `placa_escom_laboratorio` | placa | letreros | 1.2 × 0.3 m | Placa larga azul #1F5F86 en blanco, filo claro y cuatro tornillos. Sin texto. | Laboratorios y oficinas: MINIROBÓTICA, CUBÍCULOS, FORMACIÓN BÁSICA |
| `placa_uam_salon` | placa | letreros | 0.5 × 0.25 m | Placa guinda #9D2626 en blanco, orilla blanca fina y esquinas rectas. Sin texto. | Una por salón: G006, F302, K306 |
| `colgante_uam` | placa | letreros | 1.8 × 0.4 m | Letrero colgante guinda #9D2626 en blanco, con canto de aluminio y dos herrajes arriba. Sin texto ni flecha. | Cruces de pasillo; las flechas ya existen |
| `directorio_uam` | placa | letreros | 1.2 × 1.6 m | Directorio de pared en blanco: encabezado guinda y ocho renglones claros separados por líneas. Sin texto. | Entrada de cada edificio de la UAM |
| `numero_piso` | placa | letreros | 0.5 × 0.5 m | Placa cuadrada clara en blanco con una escalera pintada abajo en azul gris. Mitad de arriba lisa para el número. Sin texto. | Descansos de escalera en los dos campus |

## I5 · Laboratorios y talleres
Cómputo, redes, electrónica, física, robótica y los talleres P de la UAM. El edificio Laboratorios de ESCOM tiene 21 espacios con rótulo, y todos llevan hoy las mismas mesas vacías que un salón.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `cubiertas` | tira4_horizontal | 1 | 2 m de largo; 0.8 m de fondo | Cuatro cubiertas de mesa vistas desde arriba, una por renglón: 1) negra mate #2A2E32 con marcas de soldadura; 2) granate #81473D con canto metálico; 3) madera café #794231 con aros de vaso; 4) melamina clara #E4E0D4 con rayones. | Redes, F302, biblioteca y cafetería: todas las mesas de la UAM con una celda |
| `pantalla_codigo` | frente | ¼ | 0.62 × 0.40 m | Monitor plano negro de frente: editor de código con renglones de color que parecen texto pero no se leen. Marco delgado; llena el cuadro. Lleva `_luz`. | Cómputo, redes y cubículos |
| `pantalla_plano` | frente | ¼ | 0.62 × 0.40 m | El mismo monitor con un dibujo técnico de una pieza mecánica en líneas claras sobre azul oscuro. Sin letras. Lleva `_luz`. | Para que dos pantallas juntas no sean iguales; CyAD y CEDAC |
| `monitor_atras` | calca | ¼ | 0.62 × 0.52 m | El mismo monitor por atrás, con su base, ventilas y dos cables que bajan. | Se ve en cada fila de laboratorio |
| `teclado_raton` | planta | ¼ | 0.65 × 0.25 m | Teclado negro y ratón sobre su tapete vistos desde arriba. Teclas sin letras. Fondo transparente. | Uno por computadora |
| `cpu_frente` | calca | ¼ | 0.18 × 0.40 m | Gabinete de computadora negro de frente: botón con luz verde, ranuras y dos puertos. Ocupa el 45 % del ancho, centrado. | Junto a cada monitor |
| `equipo_red` | frente | ¼ | 0.48 × 0.35 m | Pila de conmutadores de red de frente: tres equipos gris oscuro #323538, puertos, luces verdes y cables azules y amarillos. Llena el cuadro. Lleva `_luz`. | Mesas de redes G302 y cuartos de equipo |
| `osciloscopio` | calca | ¼ | 0.38 × 0.22 m | Osciloscopio de frente: pantalla verdosa con una onda, perillas y dos cables de punta. Sin letras. Lleva `_luz`. | Electrónica de ESCOM, G306, G308 y F302 |
| `fuente_poder` | calca | ¼ | 0.28 × 0.18 m | Fuente de poder de banco de frente: dos pantallas con 12.0 y 1.5 en rojo, perillas y bornes rojo y negro. Lleva `_luz`. | Igual |
| `protoboard` | planta | ¼ | 0.35 × 0.25 m | Tablilla de pruebas desde arriba con cables de colores, un circuito integrado, focos LED y un multímetro amarillo junto. Fondo transparente. | Mesas de electrónica y minirobótica |
| `tablero_motores` | apaisada | ½ | 1.6 × 0.9 m | Tablero didáctico de electricidad de frente: lámina gris con bornes rojos, negros y verdes, tres medidores de aguja, perillas y focos piloto. Sin letras. | Laboratorios eléctricos LEL01 a LEL04 y G006 |
| `riel_aire` | calca | ¼ | 1.5 × 0.4 m | Riel de aire de laboratorio de física de frente: barra metálica triangular, dos carritos y regla sin números. Abajo, sus apoyos. | Física de ESCOM y G007 |
| `pendulo` | calca | ¼ | 0.5 × 0.9 m | Soporte universal de laboratorio con un péndulo, un resorte con pesas y pinza. | Igual |
| `brazo_robot` | calca | ¼ | 0.9 × 1.1 m | Brazo robótico didáctico de lado: base negra, tres tramos naranja apagado, pinza y cable. | Minirobótica de ESCOM, G307 y G312 |
| `robot_movil` | planta | ¼ | 0.3 × 0.3 m | Robot chico de dos ruedas visto desde arriba: placa electrónica, pila, sensores y cables. Fondo transparente. | Mesas y pista de minirobótica |
| `torno` | apaisada | ½ | 2 × 1.4 m | Torno de taller de frente, verde grisáceo con óxido y grasa: cabezal, volantes, charola de rebaba. Fondo transparente. | Talleres P2 y G316 |
| `taladro_columna` | hoja_calca | ½ | 0.7 × 1.9 m | Taladro de columna de frente: cabezal, palanca de tres brazos, mesa y base. Verde grisáceo igual que el torno. | Talleres y mecatrónica |
| `tablero_herramientas` | frente | 1 | 2 × 1.5 m | Tablero de herramientas de frente: triplay perforado con llaves, pinzas, martillos, sierras y siluetas pintadas donde falta una pieza. Sin letras. | Talleres P, mecatrónica y utilería de CyAD |
| `banco_alto` | calca | ¼ | 0.4 × 0.7 m | Banco alto redondo de taller de frente: asiento de madera #98684B y patas de tubo con aro. | F302, física y CyAD |

## I6 · Biblioteca y librería
Los estantes ya existen como malla; los libros son cajas de un color. Aquí el lomo de los libros lo es todo.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `libros_lomos` | tira4_horizontal | 1 | 1.8 m de largo; 0.30 m de alto | Cuatro hileras de lomos de libro de frente, una por renglón, con distinto orden: gruesos, delgados, uno acostado y un hueco oscuro. Colores apagados #896045, #815553, #A39162, #536A68 y #314B70. Sin letras. | Estantes de la biblioteca I y de la librería, a cualquier largo |
| `estante_biblioteca` | hoja | 1 | 0.88 × 2.06 m | Estante metálico gris #727779 de frente con cinco niveles de libros a la misma separación (0.38 m), etiqueta blanca en algunos lomos y sombra al fondo. Sin letras. | Filas lejanas: una lámina en vez de decenas de cajas |
| `estante_biblioteca_huecos` | hoja | 1 | 0.88 × 2.06 m | El mismo estante, mismos niveles y mismo metal, medio vacío: libros recargados, un nivel solo y dos cajas de revistas. | Uno de cada tres módulos |
| `estante_cabecera` | hoja | ½ | 0.9 × 2.06 m | Costado de estante de biblioteca: tablero de madera #7E5538 con canto claro y un portatarjetas metálico en blanco a 1.5 m del piso. | Cabecera de cada fila; el juego escribe la clasificación, de la A a la Z |
| `mural_biblioteca` | mural | 2 | 8.9 × 6.7 m | Mural geométrico original: planos grandes de ocre #CE9845, verde azulado #267F86, café #996035 y azules #325683 y #4989B9 que sugieren libros abiertos y un cerro con luna. Textura de pintura sobre aplanado. No copia ningún mural existente. Sin letras ni rostros. | Muro alto de la biblioteca I, hoy con rectángulos lisos |
| `revistero` | apaisada | ½ | 1.8 × 1.2 m | Revistero de madera de frente: tres repisas inclinadas con portadas de revista inventadas, formas y color, sin letras. | Hemeroteca, librería y salas de espera |
| `arco_seguridad` | hoja_calca | ½ | 0.6 × 1.6 m | Antena antirrobo de biblioteca de frente: panel angosto de acrílico claro con marco gris y una luz verde arriba. | Salida de biblioteca y librería, en pares |
| `mesa_novedades` | apaisada | ½ | 1.5 × 0.75 m | Mesa de libros vista exactamente desde arriba: doce portadas inventadas en pilas, formas y color, sin letras. Llena el cuadro. | Mesas de la librería UAM |

## I7 · Cafetería
La del edificio J tiene 530 m² de piso y mesas vacías. La de ESCOM es un cascarón.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `barra_caliente_frente` | apaisada | ½ | 1.6 × 0.9 m | Barra de comida caliente de frente: lámina de acero inoxidable, vidrio curvo arriba, riel para charolas y vapor ligero detrás. | Cocina del J y de ESCOM |
| `barra_caliente_arriba` | apaisada | ½ | 1.6 × 0.8 m | La misma barra vista exactamente desde arriba: seis charolas con arroz, frijoles, guisado rojo, guisado verde, verduras y tortillas. Llena el cuadro. | Lo que de verdad ve el jugador al acercarse |
| `menu_del_dia` | apaisada | ½ | 1.8 × 0.9 m | Pizarrón negro con marco de madera escrito con gis de colores. Textos exactos, uno por renglón: MENÚ DEL DÍA; SOPA DE PASTA; MILANESA CON ARROZ; AGUA DE JAMAICA; $45. | Sobre la barra. La de T09, con tortas y tacos, va en el otro campus |
| `charola_servida` | planta | ¼ | 0.45 × 0.35 m | Charola de plástico vista desde arriba con plato de milanesa y arroz, vaso de jamaica, tortillas y servilleta. Fondo transparente. | Una de cada tres mesas: deja de verse abandonada |
| `mesa_sobras` | planta | ¼ | 0.6 × 0.5 m | Plato vacío, vaso de unicel, cuaderno cerrado y un celular vistos desde arriba, sueltos. Fondo transparente, sin marcas. | Otras mesas, también en biblioteca y oficinas |
| `cafetera` | calca | ¼ | 0.5 × 0.6 m | Cafetera de percolador de acero de frente con llave, foco rojo y vasos apilados al lado. | Barra de cafetería y oficinas |
| `despachador_aguas` | calca | ¼ | 0.6 × 0.7 m | Tres vitroleros de agua fresca de frente: jamaica, horchata y limón, con cucharón. | Barra de las dos cafeterías |

## I8 · Auditorios y gimnasios
Auditorio de ESCOM, Incalli, D-001, K-001, gimnasio de duela R y pesas Q.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `butaca_cine_n_frente` | silla | ½ | cuadro de 0.8 × 1.2 m | Butaca de auditorio de frente, con el asiento abajo: tela gris claro para teñir, costura al centro, descansabrazos de madera y pata negra. | Auditorio de ESCOM #8B2A3A e Incalli #474247 |
| `butaca_cine_n_lado` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma butaca de lado, con el frente hacia la derecha: costado de lámina negra y canto del asiento. | Cabeceras de fila |
| `butaca_cine_n_espalda` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma butaca por atrás: concha de madera o plástico liso con rayones y una placa chica sin número. | Lo que se ve al entrar por atrás |
| `butaca_cine_n_arriba` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma butaca vista exactamente desde arriba, con el frente hacia abajo del cuadro: asiento de tela hundido, canto del respaldo y descansabrazos. | Filas vistas desde la escalera |
| `telon_n` | mosaico_neutro | 1 | 3 × 3 m | Tela pesada con pliegues verticales anchos, de frente, en gris claro para teñir. Ocho pliegues parejos y uno más abierto. | Telón de los auditorios, cortinas y la lona de la cafetería de ESCOM #7B223A |
| `atril` | hoja_calca | ½ | 0.6 × 1.2 m | Atril de madera de frente con micrófono de cuello de ganso y una carpeta. Sin escudo ni letras. | Un estrado por auditorio |
| `consola_sonido` | planta | ¼ | 0.9 × 0.6 m | Consola de sonido vista desde arriba: hileras de perillas, correderas y luces. Llena el cuadro. Lleva `_luz`. | Cabina de Incalli y aulas audiovisuales |
| `tablero_basquet` | calca | 1 | 1.8 × 1.35 m | Tablero de basquetbol de frente: acrílico claro con cuadro blanco, marco rojo #A3313D, aro naranja y red con huecos transparentes. El aro queda en el cuarto de abajo. | Los tableros del gimnasio R |
| `espaldera` | hoja_calca | ½ | 0.9 × 2.4 m | Espaldera de madera #A59375 de frente: dos largueros y doce barrotes, con huecos transparentes. | Muros del gimnasio R |
| `marcador` | apaisada | ½ | 1.8 × 0.9 m | Marcador electrónico negro de frente con números rojos. Textos exactos: LOCAL, VISITA, 42, 38. Lleva `_luz`. | Gimnasio R |
| `rack_mancuernas` | apaisada | ½ | 2 × 1.1 m | Estante de mancuernas de frente: tres niveles, discos hexagonales negros y mangos cromados. Fondo transparente. | Gimnasio de pesas Q |
| `aparato_poleas` | hoja_calca | ½ | 1.2 × 2.2 m | Aparato de poleas de frente: torre de tubo blanco, pila de pesas negra, cable, barra y asiento tapizado rojo. | Igual |
| `carro_balones` | calca | ¼ | 1.1 × 1 m | Carro de malla metálica con balones de basquetbol, voleibol y futbol, sin marcas. | Gimnasio R |

## I9 · Oficinas y baños
Gobierno de ESCOM, Sistemas Escolares y Rectoría de la UAM, y los sanitarios de cada piso.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `mampara_bano_n` | hoja | ½ | 0.75 × 2 m | Puerta de mampara de baño de frente, en gris claro para teñir: pasador, bisagras, rayones sin palabras y 15 cm de hueco oscuro abajo. | Sanitarios de los dos campus |
| `mingitorio` | calca | ¼ | 0.4 × 0.75 m | Mingitorio blanco de frente con fluxómetro y una mancha de sarro. | Sanitarios de hombres |
| `lavabo_corrido_arriba` | apaisada | ½ | 1.8 × 0.55 m | Cubierta de tres lavabos vista exactamente desde arriba: granito gris, tarjas ovaladas, llaves y agua salpicada. Llena el cuadro. | Cada baño; el frente se resuelve con azulejo |
| `despachador_bano` | calca | ¼ | 0.5 × 0.45 m | Despachador de papel y jabonera de pared, uno junto al otro, de frente. Sin marca. | Junto al lavabo |
| `ventanilla` | apaisada | ½ | 2 × 1.2 m | Ventanilla de atención de frente: dos vidrios con hueco para documentos, marco de aluminio, persiana a medio bajar y cubierta con papeles. Sin letras. Lleva `_luz`. | Caja, servicios escolares y préstamo |
| `mampara_cubiculo_n` | apaisada | ½ | 1.6 × 1.5 m | Mampara de oficina de frente: tela gris claro para teñir, marco de aluminio, vidrio esmerilado en el cuarto de arriba y una nota pegada. | Cubículos de profesores |
| `silla_oficina_frente` | silla | ½ | cuadro de 0.8 × 1.2 m | Silla de oficina negra de frente: respaldo de malla, descansabrazos y base de cinco ruedas. | Oficinas, cubículos y laboratorios de cómputo |
| `silla_oficina_lado` | silla | ½ | cuadro de 0.8 × 1.2 m | La misma silla de lado, con el frente hacia la derecha. | Igual |
| `papeles_escritorio` | planta | ¼ | 0.7 × 0.5 m | Carpetas, hojas con rayas, taza, engrapadora y calculadora vistas desde arriba. Fondo transparente, sin letras. | Escritorios de oficina y de profesor |

## I10 · Galería, CyAD y atrio
Son lugares chicos pero con cara propia. Todas las obras son inventadas.

| Archivo | Tipo | Celda | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|---|
| `cuadro_abstracto_1` | frente | ¼ | 1.3 × 1.1 m | Pintura abstracta original con marco #474540 y maría luisa #F7F2E3: formas ocre y óxido sobre crema. Llena el cuadro. | Galería del Tiempo |
| `cuadro_abstracto_2` | frente | ¼ | 1.3 × 1.1 m | Otra obra, mismo marco: líneas azul noche y verde sobre gris claro. | Igual |
| `cuadro_grabado` | frente | ¼ | 1.3 × 1.1 m | Grabado original en blanco y negro, mismo marco: chimeneas, magueyes y una hormiga grande. | Igual |
| `cuadro_foto` | frente | ¼ | 1.3 × 1.1 m | Fotografía en blanco y negro inventada, mismo marco: sombras de una escalera de concreto. Sin personas. | Igual |
| `laminas_cyad` | apaisada | ½ | 3 × 1.5 m | Muro de entrega de diseño de frente: nueve láminas con planos, perspectivas de edificios y muestras de color sujetas con chinches sobre corcho. Sin letras. | Talleres de CyAD |
| `vitrina_maqueta` | apaisada | ½ | 1.4 × 1.1 m | Maqueta de un edificio de cartón y madera balsa dentro de una vitrina con base clara, de frente. Fondo transparente alrededor. | CyAD, galería y vestíbulos |
| `restirador` | apaisada | ½ | 1.2 × 0.8 m | Restirador visto exactamente desde arriba: tablero claro con un plano a medio dibujar, regla paralela, escuadras y lápices. Sin letras. Llena el cuadro. | Mesas de CyAD |

## Lo que ya entregaste y ahora sí entra: no lo repitas
Estas 59 piezas del pedido 02 se toman tal cual. El turquesa de T09 no es de ninguno de los dos campus: Claude lo cambia por código al color entre paréntesis.

- **T04, 12:** `piso_piso_terrazo` (vestíbulos y Gobierno; se pasa a #CBC6B8), `piso_cemento_pulido` (talleres y cuartos de servicio), `piso_loseta_blanca_bano` (piso de baños), `piso_azulejo_blanco_cocina` (baños y cocinas hasta 1.8 m), `piso_duela_gimnasio` (gimnasio R, cerca de #BD9255), `piso_tarima_madera` (librería #946745 y estrados), `piso_alfombra_vino` (Incalli #564F49 y auditorio de ESCOM #8D6F5A), `piso_plafon_oficina` (plafón de retícula), `piso_plafon_manchado` (uno de cada ocho), `piso_techo_lamina_por_dentro` (gimnasio y talleres), `piso_rejilla_metalica` (techo de la cafetería J y pasos), `piso_granito_negro_pulido` (mostradores y cubiertas).
- **T06, 4:** `obj_puerta_emergencia` (salidas de auditorio y gimnasio), `obj_puerta_cristal` (biblioteca, librería y cafetería), `obj_mampara_avisos` (vestíbulos), `obj_maquina_botanas` (pasillos y cafeterías).
- **T09, 43, todas con el prefijo `interior_`:** `pizarron_verde_formulas`, `pizarron_blanco`, `pantalla_proyector`, `escritorio_profesor`, `ventana_salon_por_dentro` (planta baja), `tablero_avisos`, `mesa_laboratorio` (#8B9093), `gabinete_laboratorio` (#8B9093), `estante_reactivos` (#8B9093), `campana_extraccion` (gris claro), `rack_servidores`, `microscopio`, `computadora_escritorio`, `monitor_viejo` (F302), `mostrador_biblioteca`, `librero_lleno`, `librero_medio_vacio` (#7E5538), `locker_gris` (#277463 en CyAD), `banca_pasillo`, `vitrina_trofeos`, `elevador` (solo la puerta de metal), `barra_cafeteria` (#7B223A en ESCOM), `vitrina_comida` (#AE4940), `menu_cafeteria`, `estufa_industrial`, `refrigerador_cocina`, `fregadero_industrial`, `caja_registradora`, `impresora`, `copiadora`, `archivero_metalico` (#8B8F92), `garrafon_despachador`, `reloj_pared`, `botiquin`, `extintor_nicho`, `bote_basura_interior`, `ventilador_techo` (desde abajo), `espejo`, `lavabo` (baños chicos), `excusado`, `muro_bano_escolar_rayado` (baños, uno por cuarto), `regadera` (vestidores del R y del Q), `cuadro_paisaje` (oficinas).
- **Ya están en otras texturas del juego:** `concreto`, `block`, `gradas`, `piso_concreto_aparente_cimbra`, `piso_tabique_pintado_blanco`, las máquinas de refrescos, los botes y los letreros de T05 (BIBLIOTECA, CAFETERÍA, baños, SALIDA, RUTA DE EVACUACIÓN, flechas).

De T09 quedan sin usar `pupitre_paleta`, `puerta_salon_por_dentro`, `mesa_cafeteria` y `lampara_techo` (aquí hay una pieza que las sustituye), `locker_guinda` (sale del gris) y las 32 de metro, cantina, farmacia, cocina y
casa, que son de otros lugares. De T06, `obj_puerta_salon` es casi cuadrada y se deforma en una puerta de 0.94 × 2.06 m.

## Dónde cabe (para Claude)
Una textura nueva de 4096×2048, `interiores.webp`, con el mismo acomodo: 8 hojas de 4×4, 128 celdas de 256 px. Las mallas traen su propio recorte, así que dos piezas de media celda o cuatro de un cuarto comparten una.

| Qué | Piezas | Celdas |
|---|---|---|
| Nuevas de este pedido | 114 | 61 |
| Ya entregadas (T04, T06 y T09) | 59 | 42 |
| Letras y números para placas, hechos con código | 1 | 1 |
| **Total** | **174** | **104 de 128** |
| Reserva para repetir lo que salga mal y para edificios de la UAM que aún no tienen interior modelado | | 24 |

- Las 6 placas en blanco van en `letreros.webp`, que tiene 23 celdas libres (una ya es del pedido 04); quedan 16.
- Las piezas de media celda y de un cuarto llevan 4 px de orilla repetida para que no se mezclen al alejarse. Nada que se repita en las dos direcciones va en menos de una celda.
- Cuesta lo mismo que `barrio.webp`: 42.7 MiB de tarjeta gráfica en ALTA, 10.7 en MEDIA y 2.7 en BAJA. Conviene cargarla solo al entrar a un edificio o al estar junto a él.
- **Si algo no cabe, se quita de abajo hacia arriba:** I10, I9 y las piezas de taller de I5. I1 a I4 no se tocan.
- Quedaron fuera por tener otra pieza que hace lo mismo: loseta negra del W y loseta de cada edificio (salen de `piso_loseta_grande_n`), concreto del W, block pintado, muro de baño completo, lona de la cafetería (sale de `telon_n`), sillas por color y cancel verde.
