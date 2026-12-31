# 🎨 Estándar de arte: medidas y reglas de todo lo que se dibuja

> **Para qué.** Que todo asset nuevo, lo haga quien lo haga, encaje con los demás. Aprobado por el
> dueño el 2026-12-22. Aplica a la campaña y al mundo abierto. El modo de peleas tiene sus propias
> guías en `SF/`, y el metro queda fuera.
>
> **Quién lo vigila.** `ArtStandardTest` (`app/src/test/.../assets/`) comprueba medidas, número de
> cuadros y peso. El estilo hay que mirarlo.

## 1. Medidas

| Tipo | Dónde (`app/src/main/assets/`) | Medida | Referencia de estilo |
|---|---|---|---|
| Viñeta de cómic | `STORY/INTRO/` | 1920×1080, 500 KB o menos | `IntroPOW1.webp`, `IntroPOW16.webp` |
| Personaje isométrico, cuadros sueltos | `SPRITES/**/Iso/<skin>/`, `SPRITES/PLAYER/<skin>Iso/` | 40 cuadros de 193×249 (5 direcciones × 8) | `paramedico_sheet.webp` |
| Personaje isométrico, hoja única | `SPRITES/**/Iso/<skin>_sheet.webp` | 1552×1250 (8 columnas × 5 filas) | `paramedico_sheet.webp` |
| Vehículo isométrico | `SPRITES/VEHICLES/Iso/<modelo>/` | 5 vistas (`n`, `ne`, `e`, `se`, `s`) de 384 px de ancho | `van/`, `police/` |
| Personaje 2D | `SPRITES/<...>/Idle`, `Walk`, `Run`, `Special`, `Talk` | 512×512 por cuadro, cuerpo de 360 px y pies en y=456 | `PrankedyPlayable/` |
| Personaje de interior | `SPRITES/NPC/NPCS/` | 193×249 (`MUNDO/NPC_SPRITES_PIPELINE.md`) | `NPCSIPN/` |
| Objeto que se recoge | `CAMPAIGN/` | 256×256, fondo transparente | `mochila_prankedy.webp` |
| Fondo de interior | `INTERIORS/` | Lado largo de 1350 a 1536 px, 1,5 MB o menos | `z_salon_2009.webp` |
| Textura del mundo 3D | `WORLD3D/atlas.webp` | 2048×1024 en celdas de 128 px, sin suavizar; nombres en `tools/mundo3d/celdas.json` | La misma hoja |
| Personaje 3D | `WORLD3D/personajes.p3d` | 300 triángulos o menos, 10 huesos, de 1,60 a 1,80 m, pies en y = 0 | `escomboy`, `prankedy` |
| Coche u objeto 3D | `WORLD3D/kit.p3d` | Coche de 300 a 420 triángulos; objeto de calle, 160 o menos | `tsuru`, `puesto_tacos` |

## 2. Reglas para todos

- **WebP** en `assets/`. El PNG original se guarda fuera, en `tools/*_art_sources/`, y no se sube al repo.
- **Línea y color del cómic:** contorno negro definido, color saturado por bloques y sombreado fino de
  tipo pixel-art. Nada pictórico, fotorrealista, anime ni render 3D. El **mundo 3D** es la excepción que pidió el dueño
  (2026-12-31): estilo PS1, con pocos triángulos y texturas chicas sin suavizar (`MUNDO/09_MUNDO_3D.md`).
- **Sin texto**, salvo que el juego lo pida. Sin marcas, logotipos ni emblemas reales (tampoco la cruz roja). En el mundo 3D
  los negocios llevan nombres inventados («Abarrotes Lupita», «La Esquina 24H»).
- **Cada personaje viste igual** en el cómic, en 2D y en isométrico. Manda el cómic.
- **Una sola escala por personaje.** Nunca se estira ni se retoca un cuadro suelto.
- **Transparencia real**, sin damero pintado ni halos blancos.
- **Cómic:** de día y con la franja del 79 % al 97 % del alto lisa y clara, porque ahí va el diálogo.
- **Fondos:** vistos desde arriba y sin personas pintadas. Si se cambia uno, sus paredes y puertas
  (matriz de colisión) tienen que seguir coincidiendo.

## 3. Ropa fija

| Personaje | Cómo viste |
|---|---|
| Prankedy | Sombrero negro con banda de cuadros blancos y negros, cabello negro largo y rizado, cubrebocas negro, chamarra negra, playera mostaza, pantalón negro, tenis negros de puntera blanca. Sin cámara |
| Chica | Sudadera gris con capucha, pantalón negro, tenis negros, mochila gris oscuro, cola de caballo castaña |
| Chico | Sudadera verde, pantalón de mezclilla, tenis blancos, mochila muy oscura, cabello negro corto |
| Robot | Blanco y guinda, visor negro con ojos azules, flota sobre un halo azul |
| Paramédicos | Uniforme rojo con bandas reflejantes y chaleco blanco liso |

## 4. Lo que ya existía y no cumple

No se rehace solo por la medida: cambiar un fondo obliga a rehacer su colisión. Las excepciones están
en `ArtStandardTest`. **La lista solo puede encoger:** el test falla si un archivo nuevo no cumple y
también si uno de la lista ya cumple y sigue en ella.

## 5. Qué falta dibujar

Nada que un jugador normal vea hoy (2026-12-23); lo que depende de una decisión del dueño está en
`MUNDO/CAMPAIGN/PROMPT_GPT_ASSETS_EXTRA.md`. No hace falta rehacer:

- **Granadero y paramédico 2D pequeños** (`Granaderos/`, `Paramedico/`): ya hay versión de 512×512.
- **Lázaro y los demás personajes del modo desarrollador:** un jugador normal no los puede elegir.
- **`PLACES/plaza_lindavista/Locales/`, `PepeRey/` y `ReyBromas/`:** el juego no los usa y llevan marcas reales.
