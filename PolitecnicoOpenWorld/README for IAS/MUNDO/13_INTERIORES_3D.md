# 13. Interiores en 3D

> Diseño del 31 de diciembre de 2026. **Nada de esto estaba programado al escribirse**; el avance se anota en el 10 y el 11.
> El dueño pidió que todos los interiores de los campus se puedan visitar. Las decisiones del final son suyas: aquí solo hay recomendaciones.

Abreviaturas: `A/` = `app/src/main/java/ovh/gabrielhuav/pow/`; `S/` = `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/`; `W3S/` = `S/features/map_exterior/world3d/`; `W3A/` = `A/features/map_exterior/world3d/`; `ZI/` = `A/features/interiores/zombies/`; `T/` = `tools/mundo3d/`; `P/` = `app/src/main/assets/WORLD3D/interiores/`.

## Resumen

LA IDEA SE CONSERVA. Lo que tiene puerta es una escena aparte con un fundido corto; lo abierto sigue siendo mundo continuo. Cada edificio es un paquete que se carga al llegar a la puerta. Cada piso es un solo cuarto grande, con pasillo y salones sin cortes. Las escaleras se suben caminando. Es otra vista en 3D del mismo motor de cuartos, con el mismo guardado y la misma red.

LO QUE HABRÍA FALLADO Y YA ESTÁ CORREGIDO
1. P1, P2, P3 y P4 de la UAM no son estacionamientos: son edificios de talleres, laboratorios y aulas. El diseño los dejaba fuera. Entran a la etapa 6, igual que Q y el Gimnasio de Cardio.
2. El campus exterior está por cambiar. El importador nuevo (T/salida/campus/) ya da otras puertas, otros nombres y otro giro. Edificio 4 pasa de (12.3, 53.5) a (-4.3, 50.8); «Biblioteca (Edificio I)» pasa a «I · Biblioteca / COSEI». Los interiores se enlazan por clave corta del edificio, no por nombre.
3. El programa de dibujo elegido (el de personas) no corta muros ni separa lámpara de ventana. Se usa el del mundo.
4. El sellado de carga del mundo estropea la luz horneada. Los interiores llevan su propio lector.
5. La cámara actual atraviesa muros junto a las puertas y puede pasar el techo del sótano. Se hace una cámara propia de interiores, sin tocar Camara3d.kt.
6. Con la espera de 0.3 m en el descanso, el jugador brincaba 3.4 m de altura. El cambio de piso es ahora inmediato.
7. La rejilla de 0.25 m con cuerpo de 0.28 m deja 48 de 244 vanos de ESCOM con una sola celda. Se simuló con los planos reales: celda de 0.125 m y cuerpo de 0.25 m pasan todas menos una, que es un error del plano del Edificio 1.
8. En estilo Mundo 3D la supervivencia siempre está apagada, así que hoy no hay nada que buscar dentro. El botín sale de la etapa 1 y pasa a decisión del dueño.
9. Nadie prende zombis en cuartos abiertos desde puertas 3D. Los interiores nuevos son seguros.
10. Seis etapas editaban los mismos archivos. Cada una tiene ahora los suyos.

El pedido de arte ya existe: T/pedidos_gpt/05_interiores.md, con 120 piezas en 10 tandas.

Primera entrega jugable: UAM Edificio I (biblioteca) y ESCOM Edificio 4 (tres pisos con escalera), con el arte que ya hay.

## Arquitectura

1) QUÉ ES CONTINUO Y QUÉ ES ESCENA APARTE
- Continuo afuera: Paso de Laboratorios, paso bajo Edificio 2, patio y pórticos, canchas y la barra de café vista desde fuera.
- Escena aparte: todo lo que tiene puerta, más de un piso o está bajo tierra. Incluye P1, P2, P3, P4, Q y el Gimnasio de Cardio.
- La Cafetería de ESCOM es un pabellón abierto (techo, muro de 1 m y lonas). Por la misma regla va continua, salvo que el dueño diga otra cosa (decisión 12).
- Por qué no todo continuo: el mundo tiene una sola altura por punto, el guardado y las misiones dependen de currentInteriorRoomId, y la peor zona de ESCOM ya usa 8654 de 9000 triángulos.

2) CUARTOS
- Un cuarto por piso, con id int_<campus>_<edificio>_<nivel> (int_escom_4_0, int_uam_azc_I_0). Se resuelve en indice.json, nunca partiendo el texto.
- Tipo LOBBY: seguro, revive ahí mismo. Comprobado: no salen zombis ni gente ambiental en cuartos que no estén en sus listas.
- Campo nuevo espacio3d en ZombieRoom, nulo por defecto. Con espacio3d, effectiveBgAsset no debe intentar abrir el fondo vacío, porque hoy eso deja la ruedita girando sin fin.
- isWalkable deja pasar si el cuarto no tiene matriz. Por eso el jugador no se mueve hasta que el paquete esté listo.
- Al entrar se registran todos los pisos del edificio y de los unidos por puente, con las medidas del índice. goToRoom no hace nada con un cuarto sin registrar.
- Los ids viejos no cambian: gen_*, za_*, escom_salon_m2, encb_*, lobby_campus.
- Si falta o falla un paquete, se abre el cuarto gen_* de ese edificio, no el lobby de ESCOM.
- El modo diseñador se esconde en int_*: su rejilla llega a 120 columnas y sus ajustes guardados pisarían la matriz.

3) DIBUJO
- RenderSala3d con su propia superficie, montada en ZombieGameScreen en lugar de la capa 2D.
- Muros, pisos y muebles usan Sombreadores3d.mundo sin modificarlo: sol en 0, sombra apagada, texturas neutras de 1×1 en sombra y piso, niebla lejos. El color del vértice trae la luz de lámparas y su canal alfa, multiplicado por u_farol, trae la luz de ventana según la hora. El corte de muros de la vista de arriba ya está ahí (CORTE).
- Sombreadores3d.actor solo para personas.
- Los vértices salen de la herramienta ya terminados, con marca y normal. No pasan por PaqueteP3d.sellarMundo ni por Sello3d, que dividen la luz y sortean ventanas.
- Apagón: baja solo las lámparas. Ventanas esmeriladas con color por hora. Techos de una sola cara, para que no tapen la vista de arriba. Los pisos de más arriba no se dibujan.
- Galerías y puertas de salida ven un fondo 3D sencillo del exterior, de 1500 triángulos como máximo. En BAJA es una lámina plana.
- Letreros con número real por puerta, armados con letras y números. En pantalla: «Edificio 4, PB, Salón 2009».
- Gente adulta en puntos fijos (sentada, con teléfono, atendiendo): 8, 14 o 20 según calidad.

4) CARGA Y MEMORIA
- Interiores3d abre el paquete una sola vez y lo comparte: matriz para las reglas, mallas para MotorSala3d.
- MotorSala3d reutiliza atlas, gente y recursos de Motor3d si ya están en memoria. Volver a leer el atlas duplicaría unos 32 MB en ALTA. Solo los lee él cuando se carga una partida guardada dentro.
- Sigue la calidad de Motor3d, que baja sola cuando el teléfono no puede.
- Precarga a unos 12 m de la puerta. El negro se queda hasta «sala lista»; si pasa de 4 s, abre el cuarto gen_*.
- Dos pantallas 3D vivas a la vez sumarían unos 245 MiB. Hoy world_map entra con fundido y zoom de 1 s, y eso se repite al regresar. Entre world_map e interiores_zombies en 3D van sin transición, y la sala sube texturas cuando el exterior ya soltó las suyas. Al volver, lo mismo al revés.

5) PUERTAS
- indice.json AGREGA puertas, no solo alias. Hoy hay una por edificio y salen del paquete del campus. Segundas puertas, el sótano y la escalera exterior de Gobierno no pueden salir de ahí.
- Cada edificio se reconoce por clave corta (4, LAB, I, P2) con todos sus nombres, los del paquete actual y los del nuevo.
- Cada puerta guarda punto y rumbo de afuera, y punto y rumbo de adentro. Los de afuera se calculan con el paquete de campus que esté instalado y se vuelven a calcular cuando cambie.
- entrarPorPuerta3d, puertas3d() y recordarMarcadores3d leen el índice primero. Si el edificio no está, siguen como hoy.
- Salida: se vuelve por la última puerta de calle usada. exitToWorld también se llama desde el menú y con Atrás, sin decir puerta: se recuerda en el estado. Si cruzó un puente, sale por la puerta del edificio donde está.
- El paquete nuevo pone puerta a «Cafetería», «Barra de café» y «A». Hasta que el dueño decida, el índice marca A y Barra de café como sin entrada.

6) CONTROLES
- Girar según la cámara tanto moveByAngle (antes de la rama isométrica) como moveDirection, el de la cruceta.
- Faltan dos cosas en la pantalla de interiores: arrastrar para girar y el botón de cambiar cámara. Van en una capa de gestos debajo de los botones del HUD. La vista elegida se recuerda con Motor3d.cambiarVista.
- Se conservan HUD, X, diálogos y mochila.

7) CAMPAÑA Y GUARDADO
- INGRESAR_ESCOM sigue saliendo solo de escom_door_*. Entrar a un edificio real no la completa.
- Mientras se está dentro, las misiones del mundo se detienen y el objetivo queda vacío. Dentro de int_* se muestra el objetivo actual, para que no parezca roto.
- En la fase de la mochila de M2, el objetivo se calcula también para int_escom_4_*. Esconderse y el rumor siguen en lobby_campus 2D.
- Salón 2009: en la etapa 1 es un salón normal del Edificio 4 PB. En la etapa 7 el cuarto de misión pasa a 3D con la misma matriz y posiciones.
- Se guarda el id del cuarto. Al cargar se aparece en la entrada de ese piso.
- ENCB, lobbies, Metro, Metrobús, ShineCTO, FES y Neza no se tocan.

8) BOTÍN Y ZOMBIS
- Comprobado en GameStyle.kt: la supervivencia solo existe en estilo Zomboid. En Mundo 3D, entrarPorPuerta3d desconecta el botín siempre.
- La malla marca qué muebles se podrían registrar, pero no se conecta nada hasta la decisión 13. Si se aprueba, searchNearbyFurniture necesita otra fuente para el número de edificio, porque hoy solo entiende gen_*.
- Zombis dentro: nada lo prende hoy desde una puerta 3D. Haría falta un interruptor nuevo (decisión 9).

## Formato y herramienta

CARPETA P/ (app/src/main/assets/WORLD3D/interiores/)
- <campus>_<edificio>.p3d por edificio: escom_4.p3d, uam_azc_I.p3d.
- muebles.p3d: mesas, bancas, libreros y demás, una sola vez.
- interiores.webp: desde la etapa 3.
- indice.json: GENERADO por T/interiores/indexar.mjs. Nadie lo edita a mano.

PAQUETE
- Mismo contenedor P3D2 (encabezado JSON, vértices de 16 bytes, índices de 16 bits), escrito con T/p3d.mjs sin modificarlo.
- Lo lee un archivo nuevo, W3S/interior/PaqueteInterior.kt. PaqueteP3d.kt no se toca: otro agente lo tiene abierto y su camino sella las mallas.
- Máximo 65 535 vértices por parte.
- Encabezado, objeto interior: giro (ejes propios alineados al muro largo), niveles, puertas, puentes, escaleras, lugares (polígono y letrero), lámparas, puntos de gente, muebles (modelo, posición, giro, registrable).
- Cada parte dice su nivel y su celda de visibilidad. Las cajas de escalera llevan los dos niveles que unen.
- Cada escalera dice su tipo: u, recta o tramos.

MAPAS DE CADA NIVEL (bytes en el bloque binario, no texto en el JSON)
- Celda de 0.125 m.
- mapa: un byte por celda con banderas: bloquea al cuerpo (ya engordado), muro real, mueble real.
- suelo: altura del piso. techo: altura libre. alto: altura del mueble.
- La cámara usa el muro y el mueble reales, no los engordados.
- El Edificio 5 da unas 237 mil celdas por piso, cerca de 0.7 MB en memoria por los tres pisos.
- El rectángulo es IGUAL en todos los pisos, con 5 % libre por lado. Comprobado en server.js: recorta posiciones a 0.03–0.97.

CUERPO Y VANOS
- Cuerpo de 0.25 m contra muros y muebles; 0.15 m en las jambas.
- Regla: al menos 0.50 m de paso libre en cada puerta y tramo de escalera, medida en metros.
- Simulación con los 244 vanos de ESCOM: 48 con una sola celda usando 0.25 m de celda y 0.28 m de cuerpo; 3 con la medida nueva. Esos 3 son la misma puerta del Edificio 1 en sus tres pisos, en (-40.01, -10.67) del modelo: la tapa un pedazo de muro de 0.6 m y deja aislados 11.9 m². Se recorta en la ficha del Edificio 1.

HERRAMIENTA T/interiores/ (carpeta nueva)
- leer_escom.mjs: muros, puertas y mesas de plantas-interiores.js (edificios 1 a 5, LAB y Gobierno). OJO: ahí NO vienen las escaleras de los edificios 1 a 4; salen de reparto y muescasDe en interiores-escom.js. El sótano sale de subsuelo-escom.js y el Auditorio de detalle-edificios.js. Escala kx 1.0215, kz 1.0108; entrepiso 3.4 m.
- leer_uam.mjs: los 13 cortes publicados, 1 unidad = 1 m. Quita muros sobrantes y banquetas, cierra cortes abiertos y pone puertas en Incalli, galería, F302 y biblioteca. La matriz sale de los triángulos.
- plantas_modulares.mjs (etapa 6): edificios sin interior publicado. Usa los 77 cuartos con nombre, edificio y piso de rutas.json. No traen posición propia.
- niveles.mjs, malla_interior.mjs, muebles.mjs, hornear_interiores.mjs, revisar.mjs, indexar.mjs.
- fichas/<campus>_<edificio>.json: UNA por edificio, con commit de origen, clave corta, nombres, puertas y arreglos. Así varios agentes trabajan sin pisarse.
- En ESCOM se corrigen los 13 pizarrones y extintores que tapan puertas.
- Fuentes de solo lectura: Salones-IPN en b10bcab171 y navegacion-uam-equipo-00 en d04352d616, siempre con cat-file.

TEXTURAS
- El programa no repite texturas, así que muros y pisos se parten por loseta. Medida: la del pedido 05, entre 2.4 y 3.2 m.
- interiores.webp: 4096×2048, 128 celdas de 256 px, 104 ocupadas. Toma el lugar de fachadas y objetos.
- Cada malla trae su recorte ya calculado. No hace falta tocar celdas.json ni AtlasPs1.kt.

revisar.mjs RECHAZA EL PAQUETE SI: una puerta o escalera deja menos de 0.50 m; un salón no se alcanza desde la entrada; una celda visible pasa del límite; falta o se repite un letrero; la salida de afuera no es suelo caminable del campus instalado; un techo queda a menos de 2 m; un puente no tiene su par. También camina cada puerta y escalera de ida y vuelta con los pasos reales del juego y saca una vista por piso.

## Movimiento, puertas y cámara

MEDIDAS
- El motor sigue en píxeles: x = px/112, z = py/112. Hoy camina 7 px y corre 13 px cada 33 ms: 1.9 y 3.5 m/s. Cada paso mide 12 cm como máximo, menos que una celda.
- La altura sale del mapa de suelo. Solo la usan el dibujo y la cámara.

ESCALERAS
- En U (edificios 1 a 5 y LAB): dos tramos de 10 escalones y un descanso a media altura. Tramo de 1.1 a 1.3 m en edificios 1 a 4 y de 1.5 m en 5 y LAB. El izquierdo sube al descanso (+1.7); el derecho baja al descanso de abajo (-1.7).
- Al cruzar la línea media del descanso se cambia de piso EN ESE INSTANTE, con la misma x y z. No hay zona muerta ni espera: durante esa espera la altura se leía del piso equivocado. Cruzar de regreso deshace el cambio sin brinco.
- Entre los dos tramos hay barandal que bloquea, salvo en el descanso.
- Rectas (escalera del C en la UAM: 15 escalones, 2.70 m, solo de PB a P1): los dos pisos guardan la altura de todo el tramo y se cambia a la mitad.
- De varios tramos o curvas (CyAD y W): una línea de cambio por cada piso, escrita en la ficha.
- Gobierno: su escalera es exterior, va de la explanada al P1, 3.8 m de ancho. Se resuelve con una puerta de calle propia que lleva a int_escom_GOB_1. Adentro no hay escalera entre PB y P1.
- El sótano del Edificio 4 no conecta con el edificio. Se entra por su portón o su rampa, con X.
- PB no tiene tramo de bajada y el último piso no tiene de subida.
- Función nueva cambiarNivel. NO usa loadRoom, que borra gente, objetos, proyectiles y avisos de misión.

PUENTES
- 1 con 3; 2 con 4; LAB con 1, 2 y 5; 3 y 4 con 5; Gobierno con 1; en la UAM, el puente E–H.
- Puerta con X y fundido, porque hay que cargar otro paquete. Cada puente trae su punto exacto de llegada. ZombieDoorSpawn no sirve: toma la primera puerta hacia ese destino y usa 4 % de margen, unos 3 m en un cuarto de 80 m.

PUERTAS
- Salones, baños y oficinas: vanos abiertos, sin botón. Calle y puentes: X.

CHOQUES
- applyMovement ya desliza por cada eje. Se conserva.
- Los muebles bloquean con su figura real más 0.25 m. Entre filas de mesas queda un paso de 0.50 m o la fila se junta.
- Si el punto de llegada cae bloqueado, se busca la celda libre más cercana DEL MISMO LADO del muro.

CÁMARA (CamaraSala3d, clase nueva; usa Vista3d y Obstaculos3d)
- La de afuera no sirve adentro. Ignora lo que mide menos de 2 m de grueso y se rodea en menos de 1.75 m, o sea todo muro junto a una puerta. Además sube hasta 0.42 m después de medir, sin revisar el techo.
- Tercera persona: unos 2.6 m detrás. Ningún muro se ignora. Se acerca rápido y se aleja despacio. Con menos de 1 m pasa por encima del hombro.
- Altura: nunca más arriba que el techo menos 0.20 m. Casos difíciles: sótano (2.3 m libres), Edificio D de la UAM (2.75 m) y debajo de las escaleras.
- Primera persona: igual que afuera.
- Vista de arriba: unos 10 m y casi vertical, con muros cortados y techos sin dibujar.
- Recuerda la vista elegida.

MULTIJUGADOR
- El protocolo no cambia: un piso es un cuarto. Comprobado en server.js: acepta cualquier nombre de cuarto, no valida choques ni crea zombis en los que no conoce.
- El cambio de piso local es inmediato. Solo el aviso JOIN_ROOM espera 400 ms, para no mandar varios si alguien va y viene en el descanso.
- El rumbo de los demás se calcula de su movimiento.
- Gente ambiental: sus puntos son fijos y salen del paquete, así todos ven lo mismo.

## Presupuesto

TRIÁNGULOS POR CUADRO: ALTA 18 000, MEDIA 12 000, BAJA 7 000, con gente y fondo incluidos.

El límite anterior de 9000 por celda visible no cabía en los 7000 de BAJA. Límite nuevo de lo visible, sin gente:
- ALTA 13 000. MEDIA 9000. BAJA 5500.

Cálculo por piso completo de ESCOM con losetas de 3 m y de 2.4 m. Cuenta piso, techo, muros, vanos y mesas de 48 triángulos. NO cuenta ventanas, escaleras, lámparas, pizarrones ni letreros.
- Edificio 1: 3.3 a 3.7 mil.
- Edificio 2: 3.1 a 3.9 mil.
- Edificio 3: 3.1 a 3.5 mil.
- Edificio 4: 2.9 a 3.3 mil.
- LAB: 4.4 a 5.4 mil.
- Gobierno: 4.5 a 6.2 mil.
- Edificio 5: 6.3 a 7.3 mil. Este se pasa en BAJA si se dibuja completo.

Las mesas son cerca de la mitad. Medidas para que quepa:
- Mesa lejana de 12 triángulos a partir de 8 m; en BAJA, a partir de 4 m.
- Dibujar solo las celdas que se ven desde donde está el jugador.
- Loseta de 3 m o más en pisos y techos.

UAM por adelgazar: W de 47.5 mil a 20 mil o menos; cafetería 26.9, biblioteca 24.3, CyAD 23.5 y gimnasio 19.9 mil, partidos en celdas.

MEMORIA GRÁFICA DENTRO: ALTA unos 100 MiB (atlas 42.7, interiores 42.7, gente 10.7 y personajes). Afuera son unos 145. MEDIA cerca de un cuarto y BAJA cerca de un dieciseisavo.
MEMORIA NORMAL: no duplicar el atlas (32 MB en ALTA). interiores.webp pide otros 32 MB mientras se abre en ALTA; en MEDIA y BAJA se abre ya reducida.
Mallas: 1 a 1.5 MB por edificio. Mapas: hasta 1 MB por edificio.

PESO EN LA APP, calculado: textura 2.3 MB, ESCOM 0.4–0.6, UAM publicada 0.6–0.9, edificios modulares 0.3–0.5, muebles 0.1, mapas 0.2. Total 4 a 5 MB; tope 6.
La app va en unos 458 de 500 MB. Ese margen también lo usan el campus nuevo (comprimido, 2.9 MB ESCOM y 2.8 MB UAM) y los audios que se están agregando. Hay que volver a medir antes de publicar.

META: 30 cuadros por segundo en BAJA y MEDIA, 60 en ALTA. Entrar a un edificio: 1.5 s en MEDIA y 2.5 s en BAJA. Son metas; falta medirlas en teléfono.

## Etapas

### 0. Contrato (un solo agente, antes que todo)

**Depende de:** Nada

**Hecho cuando:** El lector abre un paquete de prueba de dos cuartos y una escalera en U. El esquema queda fijo: 1A, 1B, 1C y 1D trabajan contra él. Ningún archivo existente cambia.

**Archivos:**

- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/PaqueteInterior.kt (nuevo: datos y lector)`
- `tools/mundo3d/interiores/esquema.json (nuevo: encabezado del paquete, ficha e índice)`
- `shared/src/commonTest/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/PaqueteInteriorTest.kt (nuevo)`

### 1A. Herramienta y datos de las dos primeras puertas

**Depende de:** 0

**Hecho cuando:** revisar.mjs aprueba los dos paquetes. Toda puerta deja 0.50 m o más y se camina en los dos sentidos. Las escaleras del Edificio 4 salen de reparto y muescasDe. Hay una vista por piso. Los puntos de afuera se calculan con el campus instalado y se pueden volver a calcular con un comando. No modifica tools/mundo3d/p3d.mjs, puertas.mjs ni la carpeta campus/.

**Archivos:**

- `tools/mundo3d/interiores/leer_escom.mjs`
- `tools/mundo3d/interiores/leer_uam.mjs`
- `tools/mundo3d/interiores/niveles.mjs`
- `tools/mundo3d/interiores/malla_interior.mjs`
- `tools/mundo3d/interiores/muebles.mjs`
- `tools/mundo3d/interiores/hornear_interiores.mjs`
- `tools/mundo3d/interiores/revisar.mjs`
- `tools/mundo3d/interiores/indexar.mjs`
- `tools/mundo3d/interiores/materiales.json`
- `tools/mundo3d/interiores/fichas/escom_4.json`
- `tools/mundo3d/interiores/fichas/uam_azc_I.json`
- `app/src/main/assets/WORLD3D/interiores/escom_4.p3d`
- `app/src/main/assets/WORLD3D/interiores/uam_azc_I.p3d`
- `app/src/main/assets/WORLD3D/interiores/muebles.p3d`
- `app/src/main/assets/WORLD3D/interiores/indice.json`

### 1B. Reglas compartidas: escena, cámara y mallas

**Depende de:** 0. Puede ir a la vez que 1A y 1C.

**Hecho cuando:** Todo es archivo nuevo; Camara3d.kt y Escena3d.kt no se tocan. Pruebas: la cámara nunca queda del otro lado de un muro ni arriba del techo, girando 360° junto a una puerta, en un cuarto de 2.3 m de alto y bajo una escalera. Subir y bajar los tres pisos da una altura continua, sin brincos mayores a un escalón. Ir y venir sobre la línea del descanso no mueve la altura.

**Archivos:**

- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/Nivel3d.kt`
- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/ObstaculosSala.kt`
- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/CamaraSala3d.kt`
- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/EscenaSala3d.kt`
- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/MallaSala3d.kt`
- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/LuzSala3d.kt`
- `shared/src/commonTest/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/ (pruebas nuevas)`

### 1C. Dibujo de la sala

**Depende de:** 0. Para verse completa, 1A y 1B.

**Hecho cuando:** Todo es archivo nuevo. Usa Sombreadores3d.mundo para la sala y actor para la gente, sin modificarlos. Dibuja las tres vistas, con muros cortados en la de arriba. Arrastrar gira la cámara sin tapar los botones. Reutiliza el atlas de Motor3d. Al salir suelta todas sus texturas.

**Archivos:**

- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/sala3d/MotorSala3d.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/sala3d/RenderSala3d.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/sala3d/SuperficieSala3d.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/sala3d/SalaVista3d.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/sala3d/AdaptadorSala3d.kt`

### 1D. Conexión con el juego

**Depende de:** 1A, 1B, 1C y que los otros agentes ya hayan hecho commit de ZombieGameScreen.kt, WorldMap3d.kt y AppNavGraph.kt (hoy tienen cambios sin guardar). Es la única etapa que toca esos archivos.

**Hecho cuando:** De principio a fin en los dos edificios: X para entrar, caminar, subir tres pisos, tres cámaras, salir por la puerta usada, guardar y cargar dentro, morir y revivir dentro. Muestra el objetivo de la campaña. Joystick y cruceta siguen a la cámara. Sin transición de pantallas en 3D. Con INGRESAR_ESCOM, la escolta y la mochila de M2 activas, entrar y salir no rompe nada. Los demás interiores se ven igual que hoy.

**Archivos:**

- `app/src/main/java/ovh/gabrielhuav/pow/domain/models/zombie/Interiores3d.kt (nuevo)`
- `app/src/main/java/ovh/gabrielhuav/pow/domain/models/zombie/ZombieModels.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/domain/models/zombie/ZombieRoomCatalog.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/zombies/viewmodel/ZombieInteriorViewModel.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/zombies/viewmodel/ZombieGameState.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/zombies/ui/ZombieGameScreen.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/map_exterior/viewmodel/WorldMap3d.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/AppNavGraph.kt`

### 2. Ninguna puerta 3D abre ya un cuarto 2D

**Depende de:** 1D. No corre a la vez que la 7: comparten archivos.

**Hecho cuando:** Todo edificio sin interior real muestra su cuarto gen_* en 3D, con los mismos muros y muebles de hoy. Morir en un cuarto gen_* revive ahí mismo; hoy manda al lobby de ESCOM, aun en la UAM. En los mapas planos nada cambia: los gen_* siguen en 2D fuera del estilo Mundo 3D.

**Archivos:**

- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/MallaGenerada.kt (nuevo)`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/sala3d/AdaptadorSala3d.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/zombies/viewmodel/ZombieInteriorViewModel.kt`

### 3. Arte de GPT (en paralelo desde hoy)

**Depende de:** El pedido, nada. Meter el arte al juego: 1A.

**Hecho cuando:** Con las tandas I1 a I4 (57 piezas) cualquier cuarto ya tiene muros, pisos, salón, luz, escaleras y señales. El pedido ya está escrito en tools/mundo3d/pedidos_gpt/05_interiores.md y 05_lista.csv: aquí no se reescribe. Hoja de todas las piezas con una sola paleta y capturas de antes y después. No toca celdas.json ni AtlasPs1.kt.

**Archivos:**

- `tools/mundo3d/fuentes_gpt/05/ (lo que entrega GPT)`
- `tools/mundo3d/atlas_interiores.py (nuevo)`
- `tools/mundo3d/interiores/celdas_interiores.json (nuevo)`
- `app/src/main/assets/WORLD3D/interiores/interiores.webp`
- `tools/mundo3d/interiores/materiales.json (solo después de 1A)`
- `app/src/main/assets/WORLD3D/interiores/muebles.p3d (solo después de 1A)`

### 4. ESCOM completa

**Depende de:** 1D. Puede ir a la vez que 5 y 6: cada quien tiene su lector y sus fichas. Solo al final, un agente corre indexar.mjs.

**Hecho cuando:** Los 220 cuartos del censo son alcanzables, menos el salón 2001 de PB, que el paso corta en el modelo. Los puentes van y vienen. Gobierno tiene puerta de calle a PB y otra a P1. El sótano se abre por portón y rampa. La puerta tapada del Edificio 1 queda libre y los 13 pizarrones y extintores ya no tapan puertas. La biblioteca es el ala oriente de Gobierno PB, no un edificio aparte.

**Archivos:**

- `tools/mundo3d/interiores/leer_escom.mjs`
- `tools/mundo3d/interiores/fichas/escom_1.json, escom_2.json, escom_3.json, escom_5.json, escom_LAB.json, escom_GOB.json, escom_AUD.json, escom_SOTANO.json (y escom_CAF.json según la decisión 12)`
- `app/src/main/assets/WORLD3D/interiores/escom_<clave>.p3d de cada ficha`

### 5. UAM con interior publicado

**Depende de:** 1D

**Hecho cuando:** Los 13 cortes publicados se visitan completos. C reúne escaleras, Incalli, librería y galería. El W baja a 20 mil triángulos o menos. Las escaleras de C, CyAD y W funcionan con su tipo propio. El puente E–H funciona si la etapa 6 ya entregó H; mientras tanto queda cerrado.

**Archivos:**

- `tools/mundo3d/interiores/leer_uam.mjs`
- `tools/mundo3d/interiores/fichas/uam_azc_C.json, D, E, F, G, J, L, R, W (una por edificio)`
- `app/src/main/assets/WORLD3D/interiores/uam_azc_<clave>.p3d de cada ficha`

### 6. UAM sin interior publicado

**Depende de:** 2 y decisión 2. Los pisos que faltan en C, D, E, F, G y W los agrega el agente de esta etapa después de que cierre la 5, porque son las mismas fichas.

**Hecho cuando:** Cada edificio tiene pisos, pasillo y cuartos del tamaño de su huella real. Los 77 cuartos con nombre de rutas.json aparecen en su edificio y piso: K 8, P 7, P2 11, P3 3, O 4, T 3 y los demás en edificios de la etapa 5. El resto lleva numeración inventada y marcada así en la ficha. Mientras un edificio no esté listo, usa la etapa 2.

**Archivos:**

- `tools/mundo3d/interiores/plantas_modulares.mjs (nuevo)`
- `tools/mundo3d/interiores/fichas/uam_azc_B.json, H, HO, HP, K, M, O, P, P1, P2, P3, P4, Q, S, T, CARDIO (una por edificio; A según la decisión 11)`
- `app/src/main/assets/WORLD3D/interiores/uam_azc_<clave>.p3d de cada ficha`

### 7. Cuartos de misión en 3D

**Depende de:** 2 y 4, una después de otra

**Hecho cuando:** escom_salon_m2 se ve en 3D con la misma matriz, posiciones y pasos de la misión. Se entra como hoy y también por la puerta real del Edificio 4 PB, según la decisión 6. M2 se termina completa y una partida guardada a media misión carga bien.

**Archivos:**

- `tools/mundo3d/interiores/fichas/escom_salon_2009.json`
- `app/src/main/assets/WORLD3D/interiores/salon_2009.p3d`
- `app/src/main/java/ovh/gabrielhuav/pow/domain/models/zombie/ZombieRoomCatalog.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/sala3d/AdaptadorSala3d.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/interiores/zombies/viewmodel/ZombieInteriorViewModel.kt`

### 8. Vida, sonido, medición y guías

**Depende de:** 4 y 5

**Hecho cuando:** Gente en sus puntos con sus límites por calidad. Cada tipo de lugar tiene su sonido. Dos teléfonos se ven en el mismo piso y dejan de verse al cambiar. Medidos en teléfono: cuadros por segundo, memoria y segundos de carga en ALTA, MEDIA y BAJA, entrando y saliendo 20 veces sin que suba la memoria. Peso final de la app revisado.

**Archivos:**

- `shared/src/commonMain/kotlin/ovh/gabrielhuav/pow/features/map_exterior/world3d/interior/EscenaSala3d.kt`
- `app/src/main/java/ovh/gabrielhuav/pow/features/audio/SonidoDeLugar.kt (cuando el agente de audio termine)`
- `MultiplayerInteriores/server.js (fuera de la carpeta base, un nivel arriba; opcional)`
- `Guías 09, 10 y 11`

## Reglas del motor de cuartos que no se rompen

- IDS DE SALA: el guardado, la reentrada al cargar (AppNavGraph.kt:400-406), la red y la campaña usan el id como texto. No renombrar lobby_campus, za_*, escom_salon_m2, encb_*, fes_* ni neza_interior; los gen_* viejos deben seguir abriendo. Un id desconocido cae hoy al lobby de la ESCOM.
- NOMBRES DE PUERTAS 3D: el número del edificio sale de campus + nombre. Cambiar el nombre en el .p3d cambia la sala y deja huérfanas ventanas, rescatados y luz guardados.
- currentInteriorRoomId debe ponerse al entrar (onRoomChanged) y quedar en null al salir. De eso dependen la pausa de vida de campus, eventos, misiones exteriores y supervivencia, y los cómics de la M3, que esperan a que sea null.
- CALLBACKS DE ZombieGameScreen: la vista 3D debe convivir con ellos sin duplicarlos. Mochila, evidencia, esconderse cumplido o fallido, rumor, salida al cómic, progreso de llaves, guardar y misiones se disparan una sola vez desde el estado.
- INGRESAR_ESCOM solo se cumple al entrar por escom_door_* (WorldMapInteractions.kt:186-236). Si una puerta 3D llega a servir de entrada, debe pasar por esa misma rama, que además encadena la M2 y retira a Prankedy. En la M3 Prankedy tampoco entra (stopM3PrankedyEscort).
- M2 ESCONDERSE Y RUMOR exigen room.id == lobby_campus, sin multijugador, y miden en píxeles de esa foto (120 px y 180 px). Cambiar escala o sala cambia la dificultad.
- SALÓN 2009: conservar tipo LOBBY, puerta de vuelta, matriz 70×70 y fracciones de la mochila. Lo vigilan SalonM2MatrizTest, ZombieDoorSpawnTest y ZombieWaypointsFabricaTest.
- ENCB: en la M1 no hay salida al mapa y Atrás lleva al menú; en la M3 hay salida por el lobby y se revive ahí; la puerta final no abre sin la llave ni durante el asalto (AsaltoEncbTest).
- CHOQUES: la verdad es CollisionMatrix (# y ^ bloquean) más el radio de 28 px; los muebles 3D deben coincidir con la matriz, no al revés. Al cruzar una puerta se aparece fuera de su zona (ZombieDoorSpawn) para que la siguiente X no rebote.
- TIPO DE SALA: BUILDING trae zombis en modo zombi, confirmación al volver al lobby y muerte → lobby de ESCOM. LOBBY es zona segura y revive en el sitio. Para interiores reales del campus conviene LOBBY, como el Salón 2009, para no heredar el fallo de la muerte en la UAM.
- generatedLayout NO es un dato neutro: si no es null activa isométrico, botín de muebles, ventanas y presión de zombis. Un interior real debe dejarlo en null y traer su propio campo de medidas 3D.
- RED: por el cable viajan fracciones [0,1] de la sala: x, y, acción, hacia la derecha o izquierda, y vida, cada 100 ms; no viaja el rumbo, hay que estimarlo del movimiento como hace Actor3d. El servidor recorta a 0,03-0,97, que en una sala de 139 m son 4 m por lado: preferir salas chicas por aula o pasillo. Salas desconocidas: retransmite sin validar choques ni crear zombis.
- SUPERVIVENCIA no existe en estilo 3D: entrarPorPuerta3d llama InteriorLootBridge.detach(). Apagón, generador, camas y ventanas se guardan por edificio y deben seguir igual en los mapas planos.
- MEMORIA Y CARGA: nada de 3D se carga hasta abrir el mundo. La textura de interiores debe reemplazar a fachadas y objetos mientras se está dentro, no sumarse (~42,7 MiB cada una en ALTA, 10,7 en MEDIA, 2,7 en BAJA). Tope de 9 000 triángulos por zona y cuidado con el límite de tamaño del paquete.
- El juego debe respetar Calidad3d (240/300/400 líneas; 30/30/60 fps) y el aspecto de baja resolución. Si cambian Sombreadores3d.kt o Ambiente3d.kt, regenerar el visor con node tools/mundo3d/visor/generar.mjs.
- GENTE: el dueño dijo 'Sin niños'. gente.p3d todavía trae modelos de niños y ReglasGente.CON_NINOS está en false: al poblar interiores 3D pasar por esas reglas y no elegir modelos por nombre a mano.
- puertas.mjs reescribe por completo el campo 'puertas' de la cabecera: lo que se agregue a mano ahí se pierde en la siguiente corrida.
- ORIENTACIÓN: todo el juego corre en horizontal salvo el interior del Metrobús.
- Hilos y multiplataforma: la superficie OpenGL lee el estado en su hilo sin recomponer Compose; en commonMain @Volatile necesita import kotlin.concurrent.Volatile.

## Riesgos

- Cambio de campus. El paquete nuevo no está instalado y su propio informe avisa que falta mover el punto del rumor de la campaña. Si se instala a media etapa, hay que volver a correr indexar.mjs y revisar.mjs, porque cambian puertas, nombres y giro. Lo mejor es instalarlo antes de 1A.
- Archivos con cambios de otros sin guardar. Hoy son 80 modificados, entre ellos AppNavGraph.kt, ZombieGameScreen.kt, WorldMap3d.kt, Motor3d.kt, Render3d.kt, Sombreadores3d.kt, Camara3d.kt y PaqueteP3d.kt. Solo 1D toca los tres primeros, y espera su commit.
- Sombreadores3d.kt sigue cambiando. RenderSala3d depende de los nombres de sus variables. Hace falta una prueba que avise si cambian.
- Pasillo de planta baja por duplicado. Los corredores de PB de ESCOM dan al patio y existen afuera y adentro. Falta ver en el juego dónde poner la puerta para que no se sienta raro entrar a un pasillo que ya se ve.
- Interiores dentro del campus exterior. El GLB de ESCOM trae los interiores (7 a 16 mil triángulos por edificio) y el importador no los quita por nombre; solo quita caras tapadas. No medí cuántos quedan. Puede que se dibujen dos veces y que sobre peso. Lo revisa el agente de campus.
- Memoria al cruzar la puerta en gama baja. Que una pantalla espere a que la otra suelte sus texturas está diseñado, no probado. Es lo primero que se mide en 1D.
- Regreso a la calle. Hay que volver a subir todas las texturas del exterior. Puede tardar más que entrar y no hay medición.
- Triángulos. Las cifras son cálculo y no cuentan ventanas, escaleras, lámparas ni letreros. El Edificio 5, Gobierno y el W de la UAM pueden pasarse en BAJA.
- Simulación de puertas. Se hizo con los planos de los edificios 1 a 5, LAB y Gobierno. No cubre Auditorio, sótano ni los cortes de la UAM, que no traen plano de muros.
- Medidas de ESCOM. El modelo mismo las declara ilustrativas. Hay zonas grandes vacías: cabezas de los edificios 1 y 2 de unos 300 m², 101 y 130 m² en 3 y 4, y unos 520 m² por piso en el 5.
- UAM sin interior publicado. B, H, HO, HP, M, P1, P4, Q y S no tienen ni un cuarto con nombre en los datos. Lo que se haga ahí es inventado.
- Sin modelo ni plano: CIC, CIDETEC, sótano del Edificio 5, camerino del Auditorio y elevadores. Quedan cerrados; el elevador es solo una puerta pintada.
- Campaña. Está comprobado en el código que entrar por una puerta 3D no completa INGRESAR_ESCOM y que el mundo se detiene adentro. Falta jugar las misiones con persecución o escolta activa y entrar a un edificio a la mitad.
- Cámara nueva. Se evita romper la de afuera, pero son dos cámaras por mantener. En baños y cubículos de menos de 3 m la tercera persona queda muy pegada.
- Multijugador. El servidor no revisa choques en los cuartos nuevos: un cliente alterado puede atravesar muros. No hay zombis ni premios ahí, así que el daño es solo visual.
- Partidas guardadas. Si alguien guarda dentro de int_* y vuelve a una versión anterior de la app, aparece en el lobby. En la misma versión no pasa nada.
- Cuartos gen_* con el campus nuevo. Cambian el número del edificio y sus medidas, así que el cuarto generado puede verse distinto al de antes. Las partidas guardadas ahí siguen abriendo.
- Arte. Las 120 piezas son 120 generaciones y pueden toparse con el límite de uso. Si se corta, quedan primero I1 a I4. El tono turquesa de T09 se cambia por código y hay que revisarlo a la vista.
- Peso de la app. Quedan unos 42 MB y también los usan el campus nuevo y los audios. No medí la app completa.
- Sonido. SonidoDeLugar no conoce los ids int_*. Hasta la etapa 8 puede sonar el ambiente de siempre o ninguno.

## Decisiones del dueño

- 1. ¿Qué dos edificios se hacen primero? a) UAM Edificio I (biblioteca) y ESCOM Edificio 4, tres pisos con escalera. b) Dos de ESCOM. c) Dos de la UAM. Recomiendo a: prueba los dos campus y las escaleras.
- 2. UAM sin interior publicado (B, H, HO, HP, K, M, O, P, P1 a P4, Q, S, T y Cardio): a) primero el cuarto de hoy en 3D y después pisos completos con los nombres reales que haya. b) Dejarlos cerrados hasta tener planos o fotos. c) Solo el cuarto de hoy en 3D. Recomiendo a, porque pediste que todos se puedan visitar.
- 3. ¿Qué hay en las zonas grandes vacías de ESCOM? Son unos 300 m² en las cabezas de los edificios 1 y 2, 101 y 130 m² en 3 y 4, y unos 520 m² por piso en el 5. a) Tú nos dices. b) Las llenamos con salones y oficinas inventados. c) Se quedan como vestíbulos vacíos. Recomiendo a.
- 4. Velocidad adentro: a) la de hoy en interiores, 1.9 caminando y 3.5 corriendo (m/s). b) La de afuera, 2.7 y 6.6. c) Una intermedia. Recomiendo probar c en el teléfono.
- 5. Salir a la calle: a) con el botón X. b) Solo con cruzar la puerta. Recomiendo a, para no salir sin querer.
- 6. Salón 2009 de la misión 2: a) se entra como hoy y también por su puerta real en el Edificio 4. b) Solo por la puerta real. c) Solo como hoy. Recomiendo a.
- 7. Esconderse y el rumor de la misión 2: a) siguen en el lobby 2D por ahora. b) Se pasan a un edificio 3D, lo que obliga a rehacer esa parte de la misión. Recomiendo a.
- 8. Cafeterías: a) en uso, con gente y comida. b) Cerradas, con las sillas arriba. Recomiendo a.
- 9. Peligro adentro: a) lugar seguro. b) Zombis cuando haya brote afuera; hoy nada lo prende desde estas puertas y habría que programarlo. Recomiendo a para empezar.
- 10. Baños, oficinas y cubículos: a) se puede entrar a todos. b) Solo a salones y lugares principales. Recomiendo a.
- 11. Edificio A de la UAM. El mapa de hoy lo marca en obra y sin puerta; el modelo nuevo le pone puerta. a) Abierto con pisos inventados. b) Cerrado por ahora, con letrero de obra. Recomiendo b.
- 12. Cafetería de ESCOM. En el modelo es un techo abierto con muro de 1 m y lonas. a) Se entra caminando, sin fundido, con mesas puestas en el mundo de afuera. b) Escena aparte con puerta. Recomiendo a si cabe en esa zona; si no, b. La barra de café mide 7 × 3.5 m: recomiendo comprar desde fuera y no entrar.
- 13. ¿Se puede buscar cosas en los muebles en el estilo Mundo 3D? Hoy no: eso solo existe en el estilo Zomboid. a) Se queda así. b) Se agrega una búsqueda sencilla en 3D. c) Se prende la supervivencia completa también en 3D. Recomiendo a por ahora y b cuando los edificios ya se vean bien.
- 14. Pedido 05 a GPT, 120 piezas: a) mandar ya I1 a I4 (57 piezas), ver cómo quedan dentro del juego y luego el resto. b) Mandar las 120 de una vez. Recomiendo a: si el tono no gusta, se corrige antes de gastar lo demás.

## Qué hay publicado

Revisé los dos modelos publicados y dibujé cada interior en planta y a 1.6 m de altura. En los edificios de aulas de ESCOM vi salones de muestra en cada nivel; los demás repiten el mismo molde.

ESCOM: los interiores ya están en su lugar dentro de cada edificio.
- Abren los Edificios 1 a 5, Laboratorios, Gobierno (con la biblioteca adentro), Auditorio, Cafetería, Barra de café y el sótano bajo el Edificio 4.
- Son unos 220 cuartos y 994 mesas, con unos 92 800 triángulos contando puentes y pasos.
- Los cuartos están cerrados, con techo, piso, muros y puertas dibujadas abiertas. Ninguno es un corte abierto.
- De cerca son pobres: color plano sin texturas, el mismo par de mesa y banca en todos lados, y ni un pizarrón, silla suelta, librero, computadora, lavabo o lámpara dentro de los salones.
- Hay zonas enormes vacías (cabeceras de los edificios 1 y 2, cabezal sur del 5), y tableros y extintores encima de puertas.

UAM Azcapotzalco: son 13 escenas sueltas, unos 202 000 triángulos.
- Están en un archivo aparte, en fila cada 64 unidades, sin puerta ligada al edificio real.
- Tienen mejor mobiliario, pero cada una es un solo cuarto o tramo. Cubren 10 edificios (C, D, E, F, G, I, J, L, R y W) y ninguno completo.
- Trece edificios, los cuatro estacionamientos P1 a P4 y el Gimnasio de Cardio no traen nada.

Para que todo sea accesible: en ESCOM falta sobre todo arte y mobiliario. En la UAM falta casi todo: colocar cada escena en su edificio, abrirle puertas y hacer los pisos que no existen.

| Interior | Edificio | Niveles | Triángulos |
|---|---|---|---|
| ESCOM-1-PB | Edificio 1, centro (-30.2, -36.8) m | Planta baja (1 de 3). Piso 0.32, techo 3.35 | 2300 |
| ESCOM-1-P1 | Edificio 1, centro (-30.2, -36.8) m | Primer piso (2 de 3). Piso 3.65, techo 6.75 | 2568 |
| ESCOM-1-P2 | Edificio 1, centro (-30.2, -36.8) m | Segundo piso (3 de 3). Piso 7.05, techo 10.4 | 2638 |
| ESCOM-2-PB | Edificio 2, centro (28.9, -7.0) m | Planta baja (1 de 3). Piso 0.32 | 1948 |
| ESCOM-2-P1 | Edificio 2, centro (28.9, -7.0) m | Primer piso (2 de 3). Piso 3.65 | 2452 |
| ESCOM-2-P2 | Edificio 2, centro (28.9, -7.0) m | Segundo piso (3 de 3). Piso 7.05 | 2514 |
| ESCOM-3-PB | Edificio 3, centro (-56.3, 20.1) m | Planta baja (1 de 3). Piso 0.32 | 2168 |
| ESCOM-3-P1 | Edificio 3, centro (-56.3, 20.1) m | Primer piso (2 de 3). Piso 3.65 | 2412 |
| ESCOM-3-P2 | Edificio 3, centro (-56.3, 20.1) m | Segundo piso (3 de 3). Piso 7.05 | 2466 |
| ESCOM-4-PB | Edificio 4, centro (3.2, 51.2) m | Planta baja (1 de 3). Piso 0.32 | 1993 |
| ESCOM-4-P1 | Edificio 4, centro (3.2, 51.2) m | Primer piso (2 de 3). Piso 3.65 | 2220 |
| ESCOM-4-P2 | Edificio 4, centro (3.2, 51.2) m | Segundo piso (3 de 3). Piso 7.05 | 2276 |
| ESCOM-4-SOTANO | Estacionamiento bajo el Edificio 4, centro (1.4, 57.2) m | Un nivel bajo tierra. Piso -2.6, techo -0.28 | 5935 |
| ESCOM-5-PB | Edificio 5, centro (-46.3, 78.5) m | Planta baja (1 de 3). Piso 0.32 | 5082 |
| ESCOM-5-P1 | Edificio 5, centro (-46.3, 78.5) m | Primer piso (2 de 3). Piso 3.65 | 5688 |
| ESCOM-5-P2 | Edificio 5, centro (-46.3, 78.5) m | Segundo piso (3 de 3). Piso 7.05 | 5326 |
| ESCOM-LAB-PB | Edificio de Laboratorios, centro (-18.6, 19.8) m | Planta baja (1 de 3). Piso 0.32 | 3491 |
| ESCOM-LAB-P1 | Edificio de Laboratorios, centro (-18.6, 19.8) m | Primer piso (2 de 3). Piso 3.65 | 4222 |
| ESCOM-LAB-P2 | Edificio de Laboratorios, centro (-18.6, 19.8) m | Segundo piso (3 de 3). Piso 7.05 | 3914 |
| ESCOM-LAB-PASO | Paso peatonal por dentro de Laboratorios, entre los edificios 3 y 4 | Solo planta baja | 608 |
| ESCOM-2-PASO | Paso bajo el Edificio 2, centro (40.2, -20.3) m | Solo planta baja | 468 |
| ESCOM-GOB-PB | Gobierno, centro (19.7, -60.7) m | Planta baja (1 de 2). Piso 0.32 | 4608 |
| ESCOM-GOB-BIBLIOTECA | Ala oriente de la planta baja de Gobierno, cerca de (30.7, -42.5) a (41, -60) m. No es un edificio aparte | Un nivel, planta baja | 1100 |
| ESCOM-GOB-P1 | Gobierno, centro (19.7, -60.7) m | Primer piso (2 de 2). Piso 3.65, techo 7.0 | 4398 |
| ESCOM-AUD | Auditorio, centro (33, -88.9) m | Un nivel. Piso 0.32, techo 3.6 | 1637 |
| ESCOM-CAF | Cafetería, comedor en (-121.9, 74.6) m | Un nivel, planta baja | 4673 |
| ESCOM-CAFE | Barra de café frente a Gestión, centro (-35.5, -87.9) m | Un nivel, planta baja | 3626 |
| UAM-C-escalerasC | Edificio C, centro (212.9, 10.5) m | Planta baja a primer piso; faltan los tramos al 2 y al 3 | 16364 |
| UAM-C-incalli | Edificio C, centro (212.9, 10.5) m. Auditorio Incalli Ixcahuicopa | Planta baja con gradas; descanso trasero a 1.76 | 6072 |
| UAM-C-libreria | Edificio C, centro (212.9, 10.5) m. Librería | Planta baja | 8916 |
| UAM-C-galeriaDelTiempo | Edificio C, centro (212.9, 10.5) m. Galería del Tiempo | Planta baja | 1680 |
| UAM-D-docenciaD | Edificio D, Núcleo de Docencia. Puerta (228.3, 84.7) m | Primer piso | 2760 |
| UAM-E-puenteG | Puente del edificio E al H, primer piso (su id dice G, pero no es el G). Puertas exteriores: E (135.3, 25.4), H (33.5, 7.7) m | Primer piso | 12438 |
| UAM-F-microelectronicaF | Edificio F. Puerta (171.3, -63.1) m. Laboratorio F-302 | Tercer piso | 3816 |
| UAM-G-redes | Edificio G. Puerta (132.9, -79.7) m. Laboratorio de redes G302-A | Tercer piso | 7800 |
| UAM-I-biblioteca | Edificio I, centro (42.2, -93.1) m, puerta (32.2, -74.8) | Una sala a doble altura; las rutas del mapa le dan tres niveles al edificio | 24320 |
| UAM-J-cafeteria | Edificio J, centro (-18.4, -38.5) m, puerta (-16, -16) | Planta baja | 26928 |
| UAM-L-cyad | Edificio L (CyAD), centro (-72.6, -65) m, puerta (-52.1, -61.1) | Planta baja con doble altura; galería superior visible | 23480 |
| UAM-R-gimnasioR | Edificio R, centro (-235.3, 25.1) m, puerta (-238, 48.8) | Un nivel de doble altura | 19932 |
| UAM-W-atrioW | Edificio W, centro (-169.8, 27.7) m, puerta (-174.1, 47) | Planta baja y 2 galerías a la vista; solo se camina la planta baja | 47532 |

**Sin interior publicado:** ESCOM: CIC. No viene en el GLB; el visor publicado lo dibuja aparte y es solo cascarón con vestíbulo. El salón CIC del primer piso de Laboratorios es otra cosa; ESCOM: CIDETEC y edificios vecinos. Tampoco vienen en el GLB; ESCOM: sótano del Edificio 5. El proyecto original dice que no se modeló; solo se ve un portón oscuro cerrado en el patio hundido; ESCOM: camerino del Auditorio y elevadores del Edificio 5. Solo son una puerta y unas placas dibujadas; UAM: A, B, H, HO, HP, K, M, O, P, Q, S y T, sin nada adentro. El H solo aparece al fondo del puente que sale del E; UAM: Gimnasio de Cardio y estacionamientos P1, P2, P3 y P4, sin nada adentro; UAM, faltantes dentro de edificios que sí tienen una escena: C sin salones ni pisos 2 y 3; D sin el salón D-102; E sin salones; F y G con un solo laboratorio en el tercer piso; I con una sola sala; J sin cocina; L y W sin salones; R sin vestidores; UAM, lugares que nombra el mapa de rutas y no existen por dentro: K001, Sistemas Escolares (T), E311, F306, G304 a G316, W001 a W004, D-001, D007, D008, CELEX y Rectoría, entre otros
