# Pedido 02 · Todo el arte y el sonido del mundo 3D de POW

La muestra del pedido 01 funcionó: en el teléfono se ve mucho mejor que lo anterior. Ahora va todo junto. La lista completa está en
`02_lista.csv` (una fila por archivo: tanda, archivo, tipo, referencia, descripción). **Repártela entre subagentes y trabajen en paralelo.**

## Reglas de trabajo
- **Escribe solo dentro de `tools/mundo3d/fuentes_gpt/02/`.** No cambies código ni `ENTREGA_01.md`, no hagas commits, no cambies de rama y
  no toques nada más: otro agente está trabajando en este mismo repositorio al mismo tiempo.
- Nada descargado de internet. Sin marcas, logotipos, escudos oficiales ni personas reales: los nombres de negocios son inventados.
- Ruta de cada archivo: `fuentes_gpt/02/<tanda>/<archivo>.png` (o `.wav`). Usa el nombre exacto de la lista.
- **Se puede cortar en cualquier momento.** Guarda cada pieza en cuanto esté lista. Al continuar, salta lo que ya exista. No borres ni
  reemplaces piezas terminadas, salvo que tú mismo las rechaces al revisarlas.
- Cada subagente toma filas distintas y anota su avance en su propio archivo `fuentes_gpt/02/avance/<tanda>_<número>.csv` con las columnas
  archivo, estado (lista, dudosa, no_salio) y nota. Así no se pisan.
- La computadora está compartida: como máximo 6 subagentes a la vez y nada que ocupe todos los procesadores.
- **Orden:** T01, T08, T02, T03, T06, T07, T04, T05, T09, T12, T11, T10. Si el límite de uso no alcanza, lo primero es lo que más importa.
- Al cerrar cada tanda crea una hoja de contacto `fuentes_gpt/02/hojas/<tanda>.jpg` con todas sus piezas y mírala completa: repite las que
  desentonen, tengan texto mal escrito o no cumplan su tipo.

## Estilo (igual para todo)
El mismo de la muestra: juego de mundo abierto de PlayStation 2, materiales creíbles con desgaste y luz pintada suave, Ciudad de México.
Ni pixel art, ni caricatura, ni fotografía. Luz pareja de día nublado, sin sombras arrojadas sobre el fondo. **En el juego cada pieza se ve a
256 px**: detalle grande y claro, sin ruido fino.

## Cómo se hace cada imagen (corregido a las 14:45)
**Cada imagen sale de la herramienta integrada de generación de imágenes, una llamada por pieza, igual que en la muestra del pedido 01.**
No las dibujes con código (Pillow, SVG, canvas ni filtros sobre la referencia): las primeras de T01 se hicieron así, se ven como recortes de
papel y no sirven. El código solo se usa después, para reducir, igualar las orillas que se repiten, limpiar la transparencia y hacer `_luz.png`.
- En T01 dale a la herramienta la imagen de la columna `referencia` como entrada, para conservar encuadre, posiciones y texto.
- Pasa las piezas actuales de `T01/` hechas con código a `T01_codigo/` (no las borres) y repítelas con la herramienta.
- En la columna nota del avance escribe `imagen` cuando salió de la herramienta. Si la herramienta falla o se acaba su límite, detente y
  dilo en `ENTREGA_02.md`: es mejor que falten piezas a rellenarlas con código.
- Cada subagente revisa a ojo cada pieza al terminarla, junto a `../fuentes_gpt/casa_ventana.png`, que es la calidad esperada.

## Tipos (columna `tipo`)
Imágenes en PNG, generadas una por una y guardadas a 1024×1024 salvo que se diga otra cosa.

- **mosaico**: material visto de frente. Se repite sin costura en los 4 lados. Sin manchas, grietas o parches que llamen la atención: en una
  calle larga delatan la repetición (pasó con el asfalto de la muestra).
- **fachada**: un módulo de fachada de 4 m de ancho, totalmente de frente. La orilla de abajo es la banqueta; la de arriba, el techo del piso.
  Sin cielo, calle ni personas. Se repite sin costura a izquierda y derecha. Una puerta mide dos tercios de la altura. Si es un local, lleva
  letrero con un nombre inventado y bien escrito en español. **Además entrega `<archivo>_luz.png`**: la misma imagen en blanco y negro, con
  blanco solo donde hay vidrio o interior que de noche se encendería. Hazla a partir de la imagen ya terminada para que coincida.
- **frente**: el objeto visto totalmente de frente, llenando el cuadro de orilla a orilla (se pega sobre la cara de una caja 3D). Si su
  forma no es rectangular, el fondo es transparente de verdad.
- **recorte**: planta u objeto completo visto de lado, con fondo transparente de verdad, sin tocar las orillas laterales ni la de arriba. **El
  tronco, tallo o maceta sí se ve y llega a la orilla de abajo, centrado** (al fresno de la muestra le faltaba).
- **letrero**: letrero mexicano rotulado a mano o de lona, de frente, llenando el cuadro. El texto es exactamente el de la descripción, con sus
  acentos, sin agregar teléfonos ni otras palabras.
- **como_senal**: señal de tránsito mexicana, de frente, con su forma real y fondo transparente.
- **como_referencia**: el mismo tipo de pieza que la imagen de la columna `referencia`. Si la referencia es transparente, también lo es.
- **persona**: hoja de 1536×1024 con fondo transparente y la misma persona tres veces, de cuerpo completo y a la misma escala: de frente, de
  perfil mirando a la derecha y de espalda, en ese orden, cada una en su tercio. **Pose idéntica a la de la referencia**: de pie, brazos
  pegados al cuerpo, piernas rectas, pies a la misma altura. Proporciones de la referencia (cabeza algo grande). Cara, manos y ropa
  bien definidas; sin contorno negro; sin objetos en las manos. Tonos de piel y cuerpos variados, como en la ciudad.
- **icono**: el objeto solo, en vista de tres cuartos, centrado, con fondo transparente y margen de 8 %. 512×512.
- **cielo**: panorama de 1536×1024 que se repite sin costura a izquierda y derecha. El horizonte va en la orilla de abajo; sin sol ni luna.
- **audio_corto**: WAV mono, 44.1 kHz, 16 bits, pico en -3 dB, sin silencio al principio, de 0.1 a 2 s según lo que sea.
- **audio_bucle_3s**, **audio_bucle_12s**: igual, con esa duración y empalme sin clic. En los motores cuida que no suenen a zumbido
  sintético; el juego cambia el tono según la velocidad. En los ambientes evita un trino o golpe reconocible que delate el ciclo.
- **audio_musica_40s**: pieza instrumental original de 40 s que se repite, WAV estéreo. Sin melodías existentes.
  Todo el audio lo creas tú con código, sin voces ni palabras.

## Tanda T01, con cuidado especial
Son las piezas que el juego ya usa, con puertas, ventanas y textos colocados en lugares fijos. Conserva de la referencia el encuadre, la
posición y el tamaño de cada elemento, el texto exacto, los colores principales y la claridad general; mejora solo el material y el acabado.
Las que en la referencia se repiten a los lados deben seguir haciéndolo. **En la UAM los marcos, rejas y puertas son color guinda.** Las
que tengan ventanas o pantallas llevan también su `<archivo>_luz.png`.

## Al terminar (o si te quedas sin límite)
Escribe `fuentes_gpt/02/ENTREGA_02.md`: cuántas piezas hay de cada tanda, cuáles quedaron dudosas o faltan y por qué, y qué audios no suenan
creíbles. No des por buena una pieza que no hayas visto o escuchado.
