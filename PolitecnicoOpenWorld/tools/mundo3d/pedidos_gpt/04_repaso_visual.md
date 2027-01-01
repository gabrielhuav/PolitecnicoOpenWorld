# Pedido 04 · Repaso visual de la calle

El mundo 3D ya usa más de 470 piezas tuyas y lo que se ve bien es tuyo: puestos, fachadas, murales, árboles y gente. Lo que lo echa a perder son los
huecos entre ellas: objetos viejos de color plano, paredes ciegas, la misma casa o el mismo mural pegado dos, tres y cuatro veces, y nada que una
los muros con el piso. Este pedido tapa esos huecos. Son **78 piezas** (81 celdas del juego), en orden de lo que más cambia la pantalla. La lista está también en
`04_lista.csv` (tanda, archivo, tipo, referencia, descripción). Mira antes `salida/antes/hoja1.jpg`, `salida/antes/hoja2.jpg` y
`salida/critica/inventario/objetos_planos_y_su_reemplazo.jpg`, dentro de `tools/mundo3d/`.

## Reglas de trabajo
- **Escribe solo dentro de `tools/mundo3d/fuentes_gpt/04/`**: `<tanda>/<archivo>.png`, con el nombre exacto de la lista. No cambies código, ramas
  ni commits. No borres ni reemplaces nada de `02/`, `03/` ni `extra/`.
- **Cada imagen sale de la herramienta integrada de generación de imágenes, una llamada por pieza.** Nada dibujado con código; el código solo
  reduce, iguala las orillas que se repiten, limpia la transparencia, corta y hace `_luz.png`. Dale como entrada la imagen de la columna `referencia` (ruta
  desde `tools/mundo3d/`): es para el estilo, no para copiarla.
- **Se puede cortar en cualquier momento.** Guarda cada pieza al terminarla; al continuar, salta las que ya existan.
- **Orden:** V1, V2, V3, V4, V5, V6, V7, V8, V9. Si el límite no alcanza, lo primero es lo que más importa.
- Máximo 6 subagentes a la vez. No bajes de 70 GB libres en C:.
- Avance en `avance/<tanda>_<número>.csv` (archivo, estado: lista, dudosa o no_salio, nota). Al cerrar cada tanda, su hoja `hojas/<tanda>.jpg`: mírala
  completa y repite lo que desentone. Al terminar, `ENTREGA_04.md` con lo que falta o quedó dudoso y por qué.
- Nada de internet, marcas, logotipos, escudos oficiales ni personas reales. **No hagas coches**: ni modelos ni pinturas de coche.
- El texto es exactamente el que dice la descripción, con sus acentos. Sin teléfonos, direcciones ni otras palabras.

## Estilo
El de tus entregas 01 y 02: mundo abierto de PlayStation 2, materiales creíbles con desgaste y luz pintada suave, Ciudad de México. Totalmente de
frente, sin perspectiva, con luz pareja de día nublado. **Sin sombras arrojadas**, tampoco la que una ventana o un toldo echaría sobre el muro: el juego
las pone. Se ve a 256 px y a veces a 100: formas grandes y claras, sin ruido fino.

**Una sola paleta.** Que al poner la hoja completa junto a las hojas de T03 y T06 ninguna pieza brille más que otra:
- Muros entre 120 y 225 de claridad (0 a 255); nada blanco puro ni negro puro. Vidrio apagado: azul verdoso oscuro, cerca de RGB 70, 95, 98.
- Saturación media. Azcapotzalco es gris concreto, crema, block y tabique; el color fuerte va en puertas, toldos, letreros y una casa de cada tres.
- Suciedad creíble en el lugar correcto: al pie, bajo ventanas y en juntas. No repartida pareja como manchas de camuflaje.

## Tipos (columna `tipo`)
- **fachada**: módulo de pared de frente, **1536×1024**. Se repite sin costura a izquierda y derecha. En el juego mide 4 m de ancho por 3 de alto (2.5 en las
  bardas). En una fachada de 3 m, una puerta mide 23 % del ancho y 70 % de la altura; una ventana normal, 30 % y 40 %, con el pretil a 33 % del piso. El 8 % de cada
  orilla es muro liso. La orilla de abajo es la banqueta. Si tiene vidrio o interior, entrega también `<archivo>_luz.png`: la misma imagen en negro con blanco
  solo donde de noche se prende.
- **fachada_neutra**: igual, pero el juego la **multiplica por el color de cada casa**. Por eso el muro va en blanco hueso, cerca de RGB 224, 216, 201 en promedio; el guardapolvo, en la
  misma tinta más oscura (cerca de 165, 158, 146) y **siempre al 25 % de la altura**; herrería en gris oscuro, vidrio en gris neutro, madera en gris cálido. Ningún color
  vivo. Cualquier pieza de V3 debe pegar junto a cualquier otra. Prueba cada una multiplicada por #E9A64A, #2F5FB0 y #D8397F antes de darla por buena.
- **mosaico**: material de frente, 1024×1024, sin costura en los 4 lados y sin un detalle que delate la repetición.
- **mosaico_neutro**: igual, en blanco hueso para teñir (mismos valores y misma prueba que `fachada_neutra`). Los de ventilas y tubos llevan su detalle siempre en el mismo sitio.
- **neutro**: superficie que llena el cuadro, 1024×1024, en grises claros para teñir. Sin costura solo si lo dice.
- **mural_doble**: un mural de 8 m por 2.5 m que ocupa dos módulos seguidos. Genera una imagen de 1536×1024 con el mural en una franja central de **1536×480** y entrega tres archivos: `<archivo>_completo.png` (la franja) y sus mitades
  `<archivo>_1.png` y `<archivo>_2.png` (768×480). Ningún rostro ni palabra en el corte de en medio. Orillas de muro liso.
- **planta**: visto exactamente desde arriba (o desde abajo, si lo dice), sin perspectiva, centrado, 1024×1024. Si no es cuadrado, fondo transparente de verdad.
- **calca**: pieza suelta de frente que se pega sobre un muro o se para sola, 1024×1024, fondo transparente de verdad, margen de 4 %, orilla limpia y sin halo.
  Si tiene patas, llegan a la orilla de abajo.
- **frente**: llena el cuadro de orilla a orilla, 1024×1024.
- **tira4**: cuatro piezas de pie, una por columna; cada una ocupa exactamente el 25 % del ancho y toda la altura, 1024×1024. Se enrollan en un poste: sus dos orillas empalman.
- **tira4_horizontal**: cuatro piezas acostadas, una por renglón; cada una ocupa exactamente el 25 % de la altura y se repite a los lados, 1024×1024.
- **dos_filas**: dos piezas, mitad de arriba y mitad de abajo, fondo transparente, sin tocarse, 1024×1024.
- **orilla**: franja que se repite a los lados, 1024×1024, opaca en la orilla de arriba y transparente de la mitad hacia abajo. **orilla_alzada**: al revés, opaca junto a la orilla de abajo.
- **como_referencia**: mismo encuadre, reparto y repetición que la imagen de la columna `referencia`.

## V1 · Pieles de la plaza y del mobiliario
Están a menos de 30 m de donde aparece el jugador (capturas 01, 02 y 05) y hoy son color plano junto a tus puestos.

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `piel_sombrilla_roja_crema` | planta | 2.7 × 2.7 m | Sombrilla de ocho gajos vista exactamente desde arriba, centrada, con fondo transparente. Gajos rojo teja y crema, costuras marcadas, remate de metal al centro, tela asoleada con dos remiendos. | Copa de `sombrilla` y de los carritos; 14 en la ciudad, la más cercana a 30 m |
| `piel_sombrilla_azul_crema` | planta | 2.7 × 2.7 m | La misma sombrilla, mismo encuadre y mismos ocho gajos, en azul añil y crema, con otro desgaste. | Para que dos sombrillas juntas no sean iguales |
| `piel_kiosco_techo` | planta | 6.9 × 6.9 m | Techo de kiosco de ocho lados visto exactamente desde arriba, centrado, con fondo transparente. Lámina emballetada pintada de rojo óxido, una costilla en cada unión, remaches, pintura levantada y mancha de óxido en la orilla. El octágono ocupa el 92 % del cuadro, cada lado mide el 38 % y uno queda paralelo a la orilla de abajo. | Techo de `kiosco`: 7 en la ciudad, el primero a 23 m |
| `piel_kiosco_cielo` | planta | 6.2 × 6.2 m | El mismo kiosco visto desde abajo: plafón de duela de madera café claro en ocho triángulos que llegan al centro, vigas en las uniones y una lámpara redonda blanca al centro. Octágono centrado, fondo transparente, un lado paralelo a la orilla de abajo. | Cara de abajo del techo, que hoy es crema lisa |
| `piel_kiosco_lado` | calca | 2.2 × 2.45 m | Un lado de kiosco porfiriano de fierro verde oscuro, de frente: media columna delgada con basa y capitel en cada orilla, arco de herrería con volutas arriba y barandal de herrería abajo, hasta 37 % de la altura. Entre barandal y arco, transparente. | Siete de los ocho lados (el de la escalera usa solo la parte de arriba) |
| `piel_mesa_cubierta` | planta | 0.86 × 0.86 m | Cubierta de mesa de plástico rojo de lonchería vista desde arriba, esquinas redondeadas, hoyo al centro para la sombrilla, rayones, aros de vaso y un salero pequeño. Sin marca ni letras. | `mesa_plastico`: 41 en la ciudad |
| `piel_silla_frente` | calca | 0.45 × 0.88 m | Silla de plástico rojo vista de frente: respaldo de cinco barras, asiento, descansabrazos y dos patas que llegan a la orilla de abajo. Ocupa el 50 % del ancho del cuadro, centrada. | Cada silla queda en dos cartas cruzadas: menos triángulos que hoy |
| `piel_silla_lado` | calca | 0.55 × 0.88 m | La misma silla vista de lado, mirando a la derecha, misma altura y mismo plástico. Ocupa el 60 % del ancho del cuadro, centrada. | La otra carta de la silla |
| `piel_semaforo_espalda` | frente | 0.8 × 1.42 m | Parte de atrás de un semáforo con su placa de contraste: placa negra mate con orilla amarilla gastada, caja vertical de tres cuerpos, bisagras, tornillos, abrazadera al brazo y cable que sale. Llena el cuadro. | Los 126 semáforos vistos por detrás (captura 06: hoy es una losa negra) |
| `piel_senal_espalda` | neutro | 0.6 × 0.6 m | Reverso de una señal de tránsito: lámina galvanizada sin pintar, dos canales horizontales con tornillos, escurrido de óxido y una calcomanía rota sin texto. Llena el cuadro. | Reverso de 36 modelos de señal (captura 03: un cuadro gris al centro de la pantalla) |
| `piel_postes` | tira4 | 0.3 × 7 m cada tira | Cuatro fustes de poste de pie a cabeza, uno por columna: 1) concreto con alambre, grapas y restos de carteles hasta 30 % de la altura; 2) acero pintado verde grisáceo con óxido en la base y una plasta de pintura gris contra el grafiti; 3) acero pintado verde olivo con calcomanías sin texto; 4) tubo galvanizado. Abajo está el piso. | `poste_cables`, `poste_luz`, `semaforo` y señales: 1808 postes de luz y 887 de cables; salen en 7 de cada 10 vistas |
| `piel_lona_coche` | neutro | 2 × 2 m | Lona de coche gris claro, arrugada y con polvo, pliegues suaves que corren de arriba abajo, una mancha de hojas y un remiendo. Se repite en los 4 lados. | `coche_tapado`: 64 en la ciudad |
| `piel_tendedero` | dos_filas | 3.8 × 1.9 m cada fila | Dos lazos de ropa tendida con pinzas, uno en la mitad de arriba y otro en la de abajo, de orilla a orilla y sin tocarse: 1) playeras, pantalón de mezclilla, toalla y calcetines; 2) dos sábanas, una cobija de cuadros y un mandil. | `tendedero`: 923 azoteas |
| `piel_puesto_costado` | neutro | 1.15 × 2.3 m | Costado de puesto callejero de lámina: lona clara amarrada con mecate a dos tubos, mancha de grasa abajo, un gancho con bolsas. Llena el cuadro, sin mercancía. | Costado de tus 11 puestos, que hoy repiten el frente a la vuelta |

## V2 · Bardas: murales de dos tramos y bardas sin dibujo
Un mismo mural se repite hasta cuatro veces seguidas frente al jugador (captura 03). Van a 706 bardas de 7 m en promedio.

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `mural_hormigas` | mural_doble | 8 × 2.5 m | Azcapotzalco, «en el hormiguero»: fila de hormigas rojas que cargan granos de maíz de un cerro a otro, pirámide pequeña, luna y magueyes. Azul noche, rojo y ocre. | Dos módulos seguidos, una sola vez por barda |
| `mural_industria` | mural_doble | 8 × 2.5 m | Memoria obrera: chimeneas, una locomotora de vapor, dos obreros y una obrera con overol y, a la derecha, las fábricas convertidas en parque con árboles. Sin letras ni logotipos. | Igual |
| `mural_mercado` | mural_doble | 8 × 2.5 m | Mercado: manos que pasan fruta, canastas de chile, flores, un perro dormido y papel picado arriba. Colores cálidos. | Igual |
| `barda_blanca_vieja` | fachada | 4 × 2.5 m | Barda encalada blanca sin dibujo: cal escurrida, parches de aplanado caído, pie manchado de tierra y remate de tabique. | Resto de los módulos junto a un mural |
| `barda_guardapolvo_rojo` | fachada | 4 × 2.5 m | Barda crema con guardapolvo rojo óxido de 25 % de alto, una grieta fina y una placa de pintura más nueva que tapó un grafiti. | Igual |
| `barda_block_encalada` | fachada | 4 × 2.5 m | Barda de block pintada de azul claro deslavado, hiladas visibles, castillo de concreto al centro y botellas rotas en el remate. | Igual |
| `barda_firmas` | fachada | 4 × 2.5 m | Barda gris con firmas de aerosol sencillas e ilegibles en negro y azul, y dos rectángulos de pintura que las tapan a medias. | Igual |
| `barda_porton` | fachada | 4 × 2.5 m | Barda de block con portón de lámina verde de dos hojas, 70 % del ancho, candado, óxido abajo y una franja de piso manchada de aceite. | Un módulo por barda: le da entrada al terreno |
| `barda_se_vende` | fachada | 4 × 2.5 m | Barda blanca rotulada a mano en rojo y negro. Texto exacto: SE VENDE TERRENO. Debajo, una flecha. Nada más. | Una de cada diez bardas |

## V3 · Casas: módulos neutros que continúan la fachada
El 60 % de los módulos de casa pintada repite el de junto: una casa de 8 m enseña dos veces la misma puerta. El juego tiñe estos módulos con el color de cada una de las 16 casas.

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `casa_n_liso` | fachada_neutra | 4 × 3 m | Muro liso con guardapolvo. Solo desgaste: dos descarapeladas chicas y polvo al pie. | Entre dos módulos con puerta |
| `casa_n_medidor` | fachada_neutra | 4 × 3 m | Muro con medidor de luz en su nicho, tubo que sube, llave de agua y una coladera chica al pie. | Igual |
| `casa_n_porton_cochera` | fachada_neutra | 4 × 3 m | Portón de cochera de lámina acanalada de dos hojas, 72 % del ancho y 75 % de la altura, del mismo color que el muro, con puerta chica recortada en una hoja. | Cocheras |
| `casa_n_porton_herreria` | fachada_neutra | 4 × 3 m | Zaguán de herrería con rombos y lámina abajo, 60 % del ancho, vidrio opaco arriba. | Cocheras |
| `casa_n_ventana_reja` | fachada_neutra | 4 × 3 m | Ventana con reja de barrotes recorrida a la izquierda y macetas en el pretil. Sin puerta. | Entre módulos con puerta |
| `casa_n_dos_ventanas` | fachada_neutra | 4 × 3 m | Dos ventanas angostas con cortina y reja sencilla. Sin puerta. | Igual |
| `casa_n_puerta_servicio` | fachada_neutra | 4 × 3 m | Puerta de lámina angosta a la derecha (20 % del ancho), timbre, número oficial sin cifra y foco. | Igual |
| `casa_n_patio_reja` | fachada_neutra | 4 × 3 m | Reja de patio de orilla a orilla sobre un murete de 25 %: detrás, en penumbra, un patio con macetas y una bicicleta. | Casas remetidas |
| `alto_n_dos_ventanas` | fachada_neutra | 4 × 3 m | Piso alto con dos ventanas de aluminio y cortinas distintas. | Pisos altos: hoy todos los módulos y pisos de una casa usan la misma celda |
| `alto_n_ventanal` | fachada_neutra | 4 × 3 m | Piso alto con un ventanal corrido de tres hojas y persiana a medias. | Igual |
| `alto_n_balcon` | fachada_neutra | 4 × 3 m | Piso alto con puerta de balcón, barandal de herrería, una maceta y un tanque chico de gas. | Uno por casa |
| `alto_n_ventana_chica` | fachada_neutra | 4 × 3 m | Piso alto con ventana chica de baño, tubos de bajada y mancha de humedad. | Orillas de la casa |
| `alto_n_liso` | fachada_neutra | 4 × 3 m | Piso alto sin ventana, con un cable que cruza, un gancho y grietas finas. | Igual |
| `alto_obra_negra` | fachada | 4 × 3 m | Piso alto en obra: block sin aplanar, dos castillos, hueco de ventana tapado con plástico azul y varillas que salen arriba. | Último piso de una de cada ocho casas; este no se tiñe |

## V4 · Medianeras: costados y fondos ciegos
Uno de cada cuatro pixeles de pared que se ve desde la banqueta no tiene puerta, ventana ni dibujo; en superficie son cuatro de cada cinco metros.

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `med_n_manchas` | mosaico_neutro | 4 × 3 m | Aplanado con sombras suaves de humedad y escurridos verticales tenues. | Costados y fondos, teñido del color de la casa |
| `med_n_losas` | mosaico_neutro | 4 × 3 m | Aplanado con la línea de la losa en la orilla de arriba, dos castillos apenas marcados y parches de distinto tono. | Igual: marca cada piso |
| `med_n_ventilas` | mosaico_neutro | 4 × 3 m | Aplanado con dos ventilas de baño de block de vidrio, una prendida, y un tubo de bajada. Lleva `_luz`. | Uno de cada tres módulos del costado |
| `med_n_tubos` | mosaico_neutro | 4 × 3 m | Aplanado con bajada de agua de PVC, cable grapado y abrazaderas. El tubo llega de la orilla de arriba a la de abajo en el mismo lugar. | Igual |
| `med_tabique_castillos` | mosaico | 4 × 3 m | Tabique rojo recocido con castillos de concreto en las orillas y cerramiento arriba, junta que sobresale, tonos variados. | Costados sin aplanar. Sustituye al tabique parejo |
| `med_block_castillos` | mosaico | 4 × 3 m | Block gris con castillos y cerramiento de concreto, junta escurrida y dos blocks de otro tono. | Igual |
| `med_block_enjarre` | mosaico | 4 × 3 m | Block con aplanado a medias: la mitad de arriba cubierta y la de abajo a la vista, con orilla irregular. | Bodegas y casas en obra |
| `med_casa_demolida` | fachada | 4 × 3 m | Huella de la casa que estuvo junto: silueta de escalera, restos de azulejo verde de un baño, dos colores de cuarto y ranuras de tubería. | Una por cuadra, hacia terreno baldío |
| `med_anuncio_viejo` | fachada | 4 × 3 m | Anuncio pintado hace décadas sobre tabique, deslavado y medio borrado. Texto exacto: MUEBLES Y COLCHONES A CRÉDITO. Sin dibujo de marca. | Costados de esquina |
| `med_lona` | fachada | 4 × 3 m | Lona impresa amarrada sobre aplanado crudo, una esquina suelta. Texto exacto: ESCUELA DE MÚSICA INSCRIPCIONES ABIERTAS. Una guitarra y una trompeta. | Igual |

## V5 · Banquetas, guarnición y orillas
El piso ocupa más de un tercio de la pantalla. Las banquetas grises que ya hiciste sirven; falta lo que une el muro con el piso y rompe la franja pareja.

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `banqueta_losas` | mosaico | 4 × 4 m | Losas de concreto gris medio de 1 m con junta fina, escobillado suave y polvo en las juntas. Gris, sin amarillo ni rosa. | Banqueta principal, en lugar del adoquín rojo |
| `banqueta_parchada` | mosaico | 4 × 4 m | Las mismas losas, mismo gris y misma junta, con varias losas coladas de nuevo en tonos distintos y grietas finas. | Uno de cada cuatro tramos |
| `banqueta_cochera` | planta | 4 × 4 m | Entrada de cochera vista desde arriba: las mismas losas en las orillas izquierda y derecha y, al centro, rampa de cemento rayado con huellas de llanta y una mancha de aceite. Llena el cuadro. | Frente a cada portón |
| `guarnicion_gris` | como_referencia | 4 m de largo | Igual que la referencia, con la mitad de arriba en concreto gris despostillado en vez de pintura amarilla. Se repite a los lados. | La amarilla queda solo en esquinas |
| `orilla_mugre` | orilla | 4 × 0.6 m | Franja de tierra, hojas secas y papelitos que se junta al pie de un muro, vista desde arriba. Opaca junto a la orilla de arriba y deshecha hacia abajo. | Al pie de casas, bardas y postes: asienta los muros en el piso |
| `orilla_hierba` | orilla_alzada | 4 × 0.5 m | Hierba baja que crece al pie de una barda, vista de frente: matas sueltas, huecos entre ellas y dos florecitas amarillas. Abajo está el piso. | Al pie de bardas y baldíos |
| `mancha_aceite` | calca | 1.5 × 1.5 m | Mancha de aceite y agua vista desde arriba, negra al centro y deshecha a la orilla. | Cajones, talleres y cocheras |
| `parche_asfalto` | calca | 2 × 2 m | Parche de asfalto más negro visto desde arriba, rectangular con orillas irregulares y gravilla suelta. | Rompe el arroyo, que es la superficie más vista de todo el juego |

## V6 · Planta baja de los edificios reales
78 edificios del mapa usan hoy en la calle la celda de un piso alto: ropa tendida y balcón a ras de banqueta (captura 12).

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `bajo_entrada` | fachada | 4 × 3 m | Entrada de edificio de los setenta: dos escalones, puerta doble de herrería y vidrio, marquesina delgada, interfón y buzones. Sin número. | Una por frente |
| `bajo_ventana_reja` | fachada | 4 × 3 m | Departamento en planta baja: ventana ancha con reja, cortina cerrada y murete con plantas. | Módulo normal de vivienda |
| `bajo_cochera` | fachada | 4 × 3 m | Acceso de coches de un condominio: reja corrediza de orilla a orilla y, detrás, dos columnas y piso de concreto en penumbra. Sin coches ni letras. | Uno de cada cuatro módulos |
| `bajo_celosia` | fachada | 4 × 3 m | Cubo de escalera con celosía de barro de piso a techo entre dos franjas de aplanado crema. | Uno por edificio |
| `bajo_oficina` | fachada | 4 × 3 m | Oficina en planta baja: ventanal con película gris, persiana vertical y zoclo de granito. | Edificios de oficinas |
| `bajo_servicio` | fachada | 4 × 3 m | Muro ciego con puerta de lámina gris, rejilla de ventilación, lámpara y extintor. | Costados y fondos |
| `bajo_local_vacio` | fachada | 4 × 3 m | Local desocupado: cristales tapados por dentro con periódico y cortina a medio bajar. Texto exacto en una cartulina: SE RENTA. | Uno de cada seis módulos |

## V7 · Calcas de muro
Una misma pared con una calca distinta ya no parece la misma: cuestan dos triángulos cada una.

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `calca_ventana_cuarto` | calca | 1.2 × 1.3 m | Ventana sola de cuarto de servicio con marco de fierro, reja y cortina. Lleva `_luz`. | Abre ventanas en los muros ciegos, también de noche |
| `calca_medidores` | calca | 1.2 × 1.4 m | Grupo de cuatro medidores de luz en una tabla, con tubos y cables enredados. | Junto a la entrada de edificios y vecindades |
| `calca_mufa` | calca | 0.8 × 2.8 m | Mufa: tubo que sube, codo arriba, cables y abrazaderas. Ocupa el 30 % del ancho y toda la altura, centrada. | Una en cada tercera casa; ahí termina el cable del poste |
| `calca_aire` | calca | 1 × 0.9 m | Aire acondicionado de ventana sobre ménsula, con escurrido de óxido debajo. | Pisos altos y medianeras |
| `calca_carteles` | calca | 2 × 1.6 m | Seis carteles de papel pegados con engrudo, encimados y rotos. Textos exactos: GRAN BAILE, CLASES DE INGLÉS, EMPLEO, TORNEO DE FUTBOL. | Cortinas y bardas |
| `calca_humedad` | calca | 3 × 2 m | Mancha de humedad gris verdosa que escurre desde la orilla de arriba, sin pared detrás. | Bajo pretiles y tinacos |

## V8 · Naves y lámina
646 módulos de portón de nave iguales van siempre en fila de dos a seis, y los costados son una sola lámina estirada a 8 × 6 m (capturas 13, 14 y 16).

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `nave_lamina_ventanas` | mosaico | 4 × 3 m | Lámina acanalada con una franja de láminas traslúcidas amarillentas arriba, traslapes, tornillos y óxido en la junta. Lleva `_luz`. | Parte alta del frente y costados |
| `nave_block_lamina` | fachada | 4 × 3 m | Costado de nave: murete de block hasta 40 % de la altura y lámina galvanizada encima, con una columna de acero. | Costados, en lugar de pura lámina |
| `nave_muro_ciego` | fachada | 4 × 3 m | Muro de nave de tabique pintado de blanco con castillos, franja azul de 25 % abajo y un ducto. | Módulos entre dos portones |
| `nave_porton_corredizo` | fachada | 4 × 3 m | Portón corredizo de lámina gris sobre riel, entreabierto, interior oscuro con tarimas. | Un portón por nave |
| `nave_anden` | fachada | 4 × 3 m | Andén de carga: cortina metálica sobre piso elevado a 30 % de la altura, topes de hule y cajas. | Naves grandes |

## V9 · Azoteas y patios
Es lo que se ve al saltar una barda, desde arriba (captura 08) y en las capturas 12 a 15, que están dentro de la manzana, a 28–38 m de la calle.

| Archivo | Tipo | Mide en el juego | Qué es | Para qué |
|---|---|---|---|---|
| `azotea_parchada` | mosaico | 6 × 6 m | Impermeabilizante rojo deslavado con traslapes, parches más nuevos y zonas grises donde se levantó. | Azoteas, en lugar del rojo parejo |
| `azotea_gris_charcos` | mosaico | 6 × 6 m | Losa de concreto con grietas selladas de negro, marcas de agua seca y polvo. | Azoteas grises |
| `azotea_pretiles` | tira4_horizontal | 4 × 0.8 m cada tira | Cuatro pretiles de azotea de frente, uno por renglón, de orilla a orilla: 1) tabique con remate de concreto; 2) celosía de block; 3) aplanado descarapelado claro; 4) barandal de herrería sobre murete, con huecos transparentes. | Remate de unas 7300 casas, hoy siempre aplanado liso |
| `patio_cemento` | mosaico | 6 × 6 m | Firme de patio: cemento cuarteado, junta de colado, hierba en una grieta y mancha de agua. | Patios entre casas |
| `patio_tierra` | mosaico | 6 × 6 m | Tierra apisonada café grisáceo con piedritas, pasto ralo y huellas. Sin color naranja. | Interiores de manzana y baldíos |

## Lo que ya entregaste y ahora sí entra: no lo repitas
Estas 26 piezas del pedido 02 resuelven huecos de esta lista y se toman tal cual:

- **T06:** `obj_triciclo_tamales`, `obj_triciclo_pan`, `obj_parada_autobus`, `obj_cono`, `obj_valla_metalica`, `obj_poste_anuncios_pegados`, `obj_hidrante`, `obj_rockola`, `obj_banca_concreto`, `obj_tarimas`, `obj_andamio`, `obj_caseta_vigilancia`, `obj_juegos_infantiles`, `obj_puerta_lamina`, `obj_puerta_vecindad`.
- **T07:** `planta_enredadera_muro`, `planta_hiedra_colgante`, `planta_pasto_alto_verde`, `planta_monton_hojas_secas`, `planta_cempasuchil`.
- **T03:** `muro_subestacion_electrica`, `muro_iglesia_barrio_fachada_baja`, `muro_iglesia_barrio_muro_alto`, `muro_patio_vecindad_lavaderos`, `muro_deportivo_reja`, `muro_secundaria_tecnica`.

Los 37 locales de T02 que no están en el juego no hacen falta por ahora: los locales son lo único que hoy no se repite. Los interiores de T09 esperan su turno.

## Dónde cabe (para Claude)
| Textura | Celdas libres | Que nadie dibuja hoy |
|---|---|---|
| `atlas.webp` | 0 de 128 | 7: `piso_noche`, `celosia`, `uam_parteluz`, `gradas`, `letrero_uam`, `letrero_metro`, `letrero_taxi` |
| `fachadas.webp` | 0 de 128 | 2: `muro_edificio_aulas_escaleras`, `muro_biblioteca_vidrio_concreto`. Además `muro_unidad_habitacional_planta_baja` está sin usar, y esa sí sirve |
| `objetos.webp` | 0 de 128 | 1: `piso_teja_barro`. Prescindibles: `piso_adoquin_hexagonal_rojo`, `piso_adoquin_espiga_amarillo`, `piso_tierra_hojas`, `piso_aplanado_amarillo`, `piso_aplanado_descarapelado_azul`, `piso_aplanado_descarapelado_rosa`, `piso_cancha_concreto_verde` |
| `letreros.webp` | 23 de 128 | Celdas de 128 px y sin transparencia: solo sirven para letreros. Ahí va `piel_senal_espalda` |

- **Sin memoria nueva** caben 17 piezas en las celdas que nadie dibuja y las prescindibles: V1 completa y un mural doble. Las pieles que no quepan en el atlas van en `objetos.webp`, y su modelo pasa a ese paquete. Antes de borrar una celda del atlas hay que revisar que no la usen los campus
  nuevos ni los interiores: los mapas ya horneados apuntan a ellas por su posición.
- **Todo el pedido** ocupa 81 celdas y las ya entregadas 26: 107 de las 128 de una textura nueva de 4096×2048 (`barrio.webp`), con 21 de reserva. Cuesta 42.7 MiB de
  tarjeta gráfica en ALTA, 10.7 en MEDIA y 2.7 en BAJA; en 16 bits, como `letreros.webp`, la mitad. Suma una llamada de dibujo por zona visible.
- Las piezas de 1536×1024 se reducen a la celda cuadrada de 256 px; el juego les devuelve su proporción al estirarlas en la pared.
