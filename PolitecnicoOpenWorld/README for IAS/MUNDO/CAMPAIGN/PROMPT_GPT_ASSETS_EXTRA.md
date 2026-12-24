# PROMPT · Las 7 imágenes que faltaban (para GPT) — 2026-12-23

> **Estado: generadas e integradas el 2026-12-23.** Sale de comparar todo lo que el código dibuja con `assets/`: solo se pide lo que
> un jugador normal ve hoy como un emoji, un círculo de color o el personaje equivocado. Las medidas
> salen de `15_ESTANDAR_ARTE.md`. Solo ARTE: el corte y el código los pone otra sesión (§2).

| # | Qué | Qué se veía |
|---|---|---|
| 1 | Prankedy convertido, isométrico | En la M3 sale como un infectado cualquiera (D-17) |
| 2 | Prankedy convertido, 2D | Existe, con otro sombrero y otra cara, y casi no mueve las piernas |
| 3 a 5 | 18 objetos: comida, materiales y campamento | Emojis en la tienda; círculos de color en el mapa isométrico; el botiquín de la secundaria 1 no se dibuja |
| 6 y 7 | 11 muebles isométricos | Cajas lisas con un emoji encima, en los interiores generados |

**No se pide, porque depende de una decisión del dueño:** policías y paramédicos infectados (Q-23), Rey
Grupero isométrico (Q-31, P-6) y viñetas nuevas (Q-02, P-8). **Riesgo aceptado:** Q-15 aún puede cambiar que
Prankedy se convierta; entonces sobrarían las imágenes 1 y 2.

**No hace falta arte, sino código:** los granaderos del cordón y el paramédico de la secundaria 1 ya tienen
hoja isométrica (se usa desde el 2026-12-24), y el superviviente de los interiores (🧍) puede usar una de peatón.

## 1. Mensaje

```text
Vas a dibujar las 7 imágenes que le faltan a mi videojuego "Politécnico Open World" (campaña de un
brote zombi en el Politécnico, Ciudad de México). Son 3 tandas. Solo generas IMÁGENES: no escribas ni
modifiques código, no toques nada dentro de app/src/main/assets y no hagas commit.

CÓMO TRABAJAR
- Haz las imágenes en orden y de una en una. No te detengas a pedir aprobación.
- Abre tú las referencias de cada imagen y pásalas como imagen de referencia al generar.
- Revisa cada imagen junto a sus referencias antes de guardarla. Si no cumple, repítela.
- Si se corta la conversación, yo escribiré "sigue": mira qué archivos ya están en las carpetas de
  entrega y continúa con el primero que falte. No repitas los hechos.

RUTAS (desde la raíz del repositorio)
- ASSETS = PolitecnicoOpenWorld/app/src/main/assets/ (solo lectura).
- FUENTES = PolitecnicoOpenWorld/tools/ (tus entregas anteriores; no sobrescribas ninguna).
- Entrega: PolitecnicoOpenWorld/tools/iso_art_sources/ (imágenes 1, 6 y 7) y
  PolitecnicoOpenWorld/tools/sprite_art_sources/ (imágenes 2 a 5).

REGLAS PARA TODAS
- Estilo de ASSETS/STORY/INTRO/IntroPOW1.webp y ASSETS/CAMPAIGN/MISSION2/mochila_prankedy.webp:
  contorno negro definido, color saturado por bloques, sombreado fino tipo pixel-art. Nada pictórico,
  fotorrealista, anime, render 3D ni icono plano.
- Sin texto, números, firmas, marcas, logotipos ni emblemas reales, incluida la cruz roja.
- PNG con transparencia real y bordes limpios: sin halo, sin damero pintado y sin sombra en el suelo.
  Si no puedes dar transparencia, usa fondo liso magenta #FF00FF, también en los huecos, y dímelo.
- Un programa corta cada hoja por siluetas. Cada figura u objeto es UNA sola pieza (nada suelto ni
  flotando) y no toca a otra ni al borde. Sin líneas de rejilla.
- UNA SOLA ESCALA en cada hoja. No estires ni retoques figuras por separado.
- Guarda el PNG tal como sale del generador, a la mayor resolución que permita.

==============================
TANDA 1 — PRANKEDY INFECTADO. 2 HOJAS DEL MISMO PERSONAJE
==============================
IDENTIDAD: es Prankedy, el de FUENTES/iso_art_sources/prankedy_canon_sheet.png y
ASSETS/SPRITES/NPC/PrankedyPlayable/Walk/pk_w_1.webp, ya convertido en zombi. Se le tiene que
reconocer al instante: sombrero negro con BANDA DE CUADROS BLANCOS Y NEGROS, cabello negro largo y
rizado, chamarra negra, cuello de la playera mostaza, pantalón negro, tenis negros de puntera blanca.
Sin cámara.
LO QUE CAMBIA: piel verde grisácea y ojos rojos; el cubrebocas negro, roto y bajado a la barbilla,
deja ver la boca abierta; chamarra y pantalón rasgados y sucios. Sin sangre ni heridas abiertas.
Las dos hojas llevan exactamente la misma ropa y las mismas roturas.

 1. prankedy_zombi_iso_sheet.png -> HOJA ISOMÉTRICA
    REFERENCIAS: la hoja prankedy_canon_sheet.png para rejilla, cámara, escala y proporciones; y los
    infectados de ASSETS/SPRITES/ZOMBIE/Iso/zombie_01_chamarra_roja/ (Idle, Walk, Run y Special) para
    la piel y la forma de moverse.
    - 5 FILAS x 8 COLUMNAS = 40 figuras, una por celda, igualmente espaciadas.
    - FILAS, de arriba a abajo = hacia dónde mira EN LA PANTALLA: 1) de frente; 2) tres cuartos de
      frente, a la DERECHA; 3) perfil a la DERECHA; 4) tres cuartos de espaldas, a la DERECHA; 5) de
      espaldas. Ninguna mira a la izquierda.
    - COLUMNAS: 1 = quieto, encorvado, brazos caídos; 2, 3 y 4 = caminar arrastrando los pies
      (contacto, paso, contacto contrario); 5, 6 y 7 = correr con las manos por delante; 8 = ataque:
      se lanza con los dos brazos estirados.
    - Proporciones realistas, no cabezón. Los pies de cada fila, sobre la misma línea. Al encorvarse
      la figura queda más BAJA, y así debe quedar.

 2. prankedy_zombi_2d_sheet.png -> HOJA 2D, VISTA LATERAL
    REFERENCIAS: PrankedyPlayable/Walk/pk_w_1.webp a pk_w_6.webp para proporciones (cabezón, como
    ahí), tamaño y acabado; ASSETS/SPRITES/ZOMBIE/PRANKEDY/z_walk_1.webp a z_walk_9.webp solo para la
    idea de la pose, porque su sombrero, su cara y su ropa son viejos.
    - 3 FILAS x 3 COLUMNAS = 9 poses de UN ciclo completo de caminar arrastrando los pies, siempre de
      perfil y mirando a la DERECHA. Se lee de izquierda a derecha y de arriba a abajo, y la pose 9
      enlaza con la 1.
    - Un brazo estirado al frente en todas. Las PIERNAS cambian de verdad en cada pose. La cara y las
      roturas NO cambian de una pose a otra.
    - Los pies de cada fila, sobre la misma línea.

==============================
TANDA 2 — OBJETOS. 3 HOJAS DE 6 OBJETOS
==============================
En el juego se ven muy pequeños (unos 50 píxeles): silueta clara, contorno negro grueso, pocos
detalles y grandes. Cada hoja: 2 FILAS x 3 COLUMNAS, un objeto por celda, en el orden que doy, de
izquierda a derecha y de arriba a abajo. Todos centrados en su celda y ocupando lo mismo, un 80 % de
ella. Los 18 deben parecer de la misma mano que FUENTES/sprite_art_sources/evidencia_frasco.png y
ASSETS/CAMPAIGN/MISSION2/lata_apestosa.webp. Envases lisos, sin letras.

 3. objetos_comida_sheet.png -> 1) rebanada de pizza; 2) lata de refresco azul; 3) botella de agua;
    4) jeringa con suero verde claro; 5) rollo de venda; 6) botiquín: maletín blanco con franja verde
    lisa y asa, sin cruz.
 4. objetos_materiales_sheet.png -> 1) tres tablones de madera amarrados; 2) atado de ramas; 3) bidón
    rojo de gasolina; 4) caja de munición abierta con las balas dentro; 5) bate de madera; 6) pistola
    negra, de lado.
 5. objetos_campamento_sheet.png -> 1) caja de madera con tapa y herrajes; 2) fogata encendida, con
    las llamas pegadas a la leña; 3) trampa de estacas de madera; 4) barril metálico para juntar agua
    de lluvia; 5) huerto: cajón de madera con tierra y plantas; 6) tramo corto de valla de madera.

==============================
TANDA 3 — MUEBLES ISOMÉTRICOS. 2 HOJAS
==============================
Van dentro de casas y tiendas, en vista isométrica 2:1 (los bordes horizontales suben o bajan 1 píxel
por cada 2). La cámara mira desde arriba.
ORIENTACIÓN, IGUAL EN LOS 11: el mueble está pegado a una pared que queda DETRÁS, hacia arriba a la
DERECHA. Su FRENTE mira hacia abajo a la IZQUIERDA. Su LARGO va de arriba-izquierda a abajo-derecha.
Se ven la parte de arriba, el frente y el costado de abajo a la derecha. No dibujes pared ni piso.
La base ocupa la figura exacta que doy, medida en BALDOSAS: una baldosa es un rombo el doble de ancho
que de alto. Usa la misma medida de baldosa en las dos hojas. La altura se da comparada con el alto
del rombo de una baldosa.

 6. muebles_dobles_iso_sheet.png -> 2 FILAS x 2 COLUMNAS. Base de 2 baldosas de largo por 1 de fondo.
    1) cama con cobija guinda y almohada, altura 0.5; 2) mesa de comedor de madera con dos platos,
    altura 0.6; 3) mostrador de tienda con caja registradora lisa, altura 0.8; 4) camilla de
    consultorio con sábana clara, altura 0.6.
 7. muebles_sencillos_iso_sheet.png -> 2 FILAS: 4 muebles arriba y 3 abajo (la octava celda, vacía).
    Base de 1 baldosa por 1. 1) estante con cajas y latas lisas, altura 1.4; 2) estufa con una olla,
    altura 0.8; 3) lavabo con llave de agua, altura 0.8; 4) inodoro, altura 0.7; 5) ropero de madera
    de dos puertas, altura 1.5; 6) silla de madera, altura 0.9; 7) generador amarillo de gasolina,
    altura 0.7.

AL TERMINAR
Dame una tabla con cada archivo, su tamaño en píxeles, si tiene transparencia real y cuántas veces lo
repetiste. Di con claridad qué no te convence, aunque lo hayas guardado.
```

## 2. Integración (otra sesión, no GPT)

- **1:** `python tools/slice_iso_actor.py character` a `SPRITES/ZOMBIE/Iso/zombie_prankedy/`. Se elige por el
  id `M3_PRANKEDY_ZOMBIE`, fuera de `ZOMBIE_SKINS` para que no le toque a otro infectado.
- **2:** 9 cuadros de 512×512 en `SPRITES/ZOMBIE/PRANKEDY/`, sin girar: el juego espera la hoja mirando a la
  derecha. Los anteriores miraban a la izquierda y por eso caminaba de espaldas en los mapas 2D.
- **2 a 7:** `python tools/slice_campaign_extras.py <carpeta con las hojas>`.
- **3 a 5:** 256×256 por objeto, en `SPRITES/OBJECTS/`. Se usan en `VendorMenuDialog.kt` y en `IsoLootArt.kt`. `ARMA_BLANCA` y `ARMA_FUEGO` llevan un
  solo icono para todas sus variantes.
- **6 y 7:** `SPRITES/FURNITURE/`, con `drawFurnitureArt` (`GeneratedInteriorRenderer.kt`). Una baldosa mide 80×40 px (`InteriorIso`).
