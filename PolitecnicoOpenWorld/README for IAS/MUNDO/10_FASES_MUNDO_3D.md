# 10 · Mundo 3D: fases para continuar

> **Para quien siga (otra IA o persona).** Lee primero [`09_MUNDO_3D.md`](09_MUNDO_3D.md). Toma la primera fase sin palomita, termínala,
> márcala aquí y haz commit en la rama del PR #216. No unir a `main`. Actualizado: 2026-12-31.

| Fase | Qué | Estado |
|---|---|---|
| 1 | Guardar lo hecho y arreglar las fallas más graves | ✅ |
| 2 | Probar en el Xiaomi del dueño | ✅ |
| 3 | Carga de la campaña y rearmado de la ciudad sin parpadeos | ✅ |
| 4 | Cámara y controles | ✅ |
| 5 | Pantalla: letreros, estaciones y destino | ✅ salvo poner destino (lo decide el dueño) |
| 6 | Medir gama baja y peso del paquete | ✅ |
| 7 | Campus ESCOM en 3D | ✅ visto en el Xiaomi |
| 8 | Pulir arte de la UAM | ✅ |
| 9 | Vista ligera en Salones UAM | ✅ commit local, sin subir |
| 10 | Vista ligera en Salones IPN y cierre | ✅ commit local, sin subir |

## Fase 1 · Guardar y fallas graves
Arreglado en código (qué se vio en teléfono, en la fase 2): cierre al volver a la UAM (mundo y versión desfasados), reaparecer en un llano al morir
(en 3D ahora se reaparece en la UAM), calles que tardaban 5 min en pedirse, patrullas invisibles cuando el cupo estaba lleno, brinco al
centro de la calle al llegar calles nuevas, cámara que giraba en círculo al caminar de lado, palanca del coche que se quedaba apretada.
Pruebas: 208 `:app` (1 omitida: falta la ESCOM) + 633 `:shared`, 0 fallos; detekt limpio.

## Fase 2 · Probar en el Xiaomi
- Instalar solo la copia `ovh.gabrielhuav.pow.prueba`; **nunca** tocar `ovh.gabrielhuav.pow` (partidas guardadas). El dueño toca «Instalar».
- Atajo: escenario `mundo3d` de `WorldMapDebugScenarios.kt`.

**Resultado (2026-12-31, compilación de depuración del commit `7af3dc19`, Mali-G52, sin cierres de la app):**

| Prueba | Resultado |
|---|---|
| Carga de mundo libre | Menos de 18 s desde el menú; el motor 3D tarda unos 7 s |
| Fluidez | ALTA 41–45 fps (tope 45); BAJA y MEDIA en su tope de 30 |
| Memoria | 400 MB (PSS) en ALTA |
| Tres cámaras, interior del coche, noche, plaza con kiosco | Bien |
| Palanca a pie | Camina; no se probó de lado ni manejar con el dedo |
| Tumbar un puesto con el coche | Bien |
| Persecución | Bien: llegan patrullas, te bajan del coche y quitan vida. A pie tardaron más de 35 s en llegar |
| Morir | Bien: reaparece en la UAM con la vida llena |
| Irse 2,2 km de un salto y volver a la UAM | No se cierra. Al llegar lejos hubo un llano vacío unos 10 s |
| Alejarse por tramos de 300 m hasta 1,6 km | Siempre hubo ciudad |
| **Campaña (M3, slot 3)** | **Falla: se atora cargando en 92 %** |

La falla de la campaña se arregló en la fase 3.

## Fase 3 · Campaña y rearmado de la ciudad
- La misión y la policía no corren hasta que el mundo está listo (`mundoListo`), y al soltar al jugador hay 6 s de gracia en el sigilo.
  **Visto en teléfono:** la M3 carga, avisa y se puede reintentar.
- Las casas a la vista son idénticas al volver a planear (`CiudadPlan` siembra por tramos de 64 m; lo cuida una prueba). El campus y la
  ciudad cargada se conservan. La calidad que baja sola vale para esa partida; si en otra partida vuelve a bajar, se recuerda 7 días.

## Fase 4 · Cámara y controles
- Vista de arriba con corte alrededor del jugador, cámara al hombro junto a paredes, plano cercano de 11 cm en primera persona, y al
  subirse el jugador va al coche y no al revés. **Visto en teléfono:** caminar de lado ya no gira la cámara; la vista de arriba muestra al jugador.

## Fase 5 · Pantalla
- El letrero del lugar se limpia al salir, el objetivo ya no se encima con el aviso, letreros de Metro y Metrobús a menos de 400 m,
  «Quitar destino» y pantalla de carga al cambiar de estilo. **Falta** cómo poner un destino en 3D (ver decisiones).

## Fase 6 · Gama baja y peso
- BAJA y MEDIA van en su tope de 30 fps en el Mali-G52. Peor zona de ciudad: 8 641 triángulos de 9 000.
- El paquete de tienda pesaba **499,72 MB** de 500: casi no cabía. Los `.p3d` ahora son **P3D2** (cada malla guardada por diferencias,
  mismo contenido, la mitad de peso ya comprimido) y `personajes.webp` va con pérdida a calidad 92. Además, 50 imágenes de personajes y edificios se
  recomprimieron sin cambiar un píxel. Medido **499,65 MB** con la ESCOM y antes de esas 50; con ellas da ~499,1 sin firma y ~499,5
  firmado (**calculado, no compilado otra vez**; el flujo de GitHub falla arriba de 500).
- **Ojo:** sigue sobrando muy poco. Quitar x86 y x86_64 (solo emuladores) libraría unos 13 MB, pero cambia qué equipos acepta la tienda:
  lo decide el dueño.

## Fase 7 · Campus ESCOM
- `node tools/mundo3d/hornear_escom.mjs --fuente <Salones-IPN/campus-escom>`: 98 959 triángulos en 36 zonas (la peor, 8 394) y 609 KB
  comprimido. La meta era 90 000: se pasa 10 %, y en el visor cuesta lo mismo que la UAM.
- Los puntos de la campaña quedan a menos de 0,5 m de donde se puede andar, salvo «rumor» (M2), que cae dentro del Edificio 5:
  en 3D los dos estudiantes se paran 8 m al oriente (`RUMOR_LON_3D`) y se les oye desde el andador.
- La planta baja de los edificios se puede recorrer, pero está **vacía**: el modelo de origen no trae interiores.
- El modelo no nombra los portones de la reja: los cinco «Acceso vehicular» salen de `Puertas_y_vigilancia`.

## Fase 8 · Arte de la UAM
- Coches regenerados con `node kit.mjs` y revisados ocho en el visor. De noche las ventanas alumbran el piso junto a los edificios:
  lo pone `compactar.mjs` a cualquier campus, sin volver a hornear.
- Hornear la UAM exige `--fuente <carpeta del campus de Salones UAM>`.

## Fases 9 y 10 · Salones UAM y Salones IPN
- Rama local `feature/mundo-ligero` en los clones `navegacion-uam-equipo-00` (Azcapotzalco) y `Salones-IPN` (ESCOM), carpeta
  `mundo-ligero/` con su README. Visor web y vista de la app (apagada de fábrica). 38 y 44 pruebas sin fallos; las dos apps compilan.
- **Falta permiso del dueño** para subir las ramas y publicar. Ojo: `ligero.p3d` no lleva la marca dentro de la geometría (el visor la
  dibuja encima) y la regla de Salones prohíbe publicar variantes sin marca.
- No se pudo correr `verificar-campus-escom.mjs`: pide un Node más nuevo que el 22.12 de esta PC.

## Probado en el Xiaomi con todo lo anterior (2026-12-31, 13:03)
Campus ESCOM en las tres vistas, coche en su estacionamiento y noche con ventanas prendidas: 29–43 fps en ALTA (en la UAM, 41–45), a pie
y con la palanca. Al llegar de un salto desde la UAM la ciudad tarda unos 6 s en armarse.

## Entrar a los edificios (2026-12-31)
La UAM no tenía ninguna puerta y la ESCOM solo la de la campaña, sin señal. Ahora hay 33 (25 UAM, 8 ESCOM): flecha junto a la
pared y X para entrar. Las calcula `tools/mundo3d/puertas.mjs` (también al hornear) solo donde se llega a pie, y van en `puertas` de la
cabecera del `.p3d`. El interior es el generado de siempre (planta por tamaño del edificio), **no** los salones reales; los muebles solo
dan cosas en supervivencia. Sin puerta: Edificio A (en obra) y cafetería de la ESCOM (sin paso a pie). Las casas de la ciudad, no.

## Coches estacionados (2026-12-31)
Los `cajones` de los campus no los leía nadie. `NpcAiManagerCajones3d.kt` pone hasta 16 (9 en BAJA) cerca del jugador; el que te llevas
no reaparece hasta alejarte 190 m. Probado en el Xiaomi: subirse con Y, acelerar, girar con la palanca (96 km/h, 41–45 fps), bajarse.
El mundo abierto está fijo en horizontal a propósito (`AppNavGraph.kt`): no hay vertical que probar.

## Arte nuevo y sonido (2026-12-31)
- El arte lo genera ChatGPT por pedidos (`tools/mundo3d/pedidos_gpt/`). La muestra (6 piezas) se comparó en el Xiaomi con lo anterior: mismos
  42–45 fps, también con la imagen interna a 540 líneas. **El dueño elige** si se queda la imagen de siempre (tipo PS1) o la más nítida.
- Sonido del mundo 3D: en el Xiaomi se ven sonar el ambiente y hasta 3 coches por lado, el motor propio al subirse y todo calla en segundo
  plano (medido con `dumpsys media.audio_flinger`). **Falta que alguien lo escuche**: volúmenes, y si choque y derrape suenan cuando deben.
- Segunda textura para la ciudad (`fachadas.webp`, 128 lugares): 56 locales, 48 casas y pisos altos y 24 muros del pedido 02. Las casas ya salen
  con planta baja, pisos y costados del mismo color. Mientras GPT entrega, cada lugar muestra una fachada vieja.
- Peso: ≈45 MB menos sin perder calidad (ver «Espacio» en el 11). Paquete firmado ≈458.2 MB.
- **Rendimiento medido en el Xiaomi (31 dic).** ALTA: 44–45 fps parado y 43–45 caminando; MEDIA: 29–30 (su tope es 30), también de noche.
  Rehacer la pantalla de botones pasó de unos 194 a unos 44 ms de cada segundo del hilo principal, porque en 3D se actualiza 10 veces por
  segundo (`ui/EstadoDePantalla.kt`); lo que cambia qué hay en pantalla (morir, subir a un coche, cruzar una puerta) no espera.
  La caída que se vio recién instalada la copia (21–30 fps y bajada sola a BAJA) no se volvió a ver y su causa **no está demostrada**.
  Para medir: `esc --es calidad ALTA --es x 404 --es z 40 --es mirar 0`, esperar 1 min y leer `fps=` en `log`.
- `tools/mundo3d/telefono/pow.sh` compila, instala la copia `.prueba` y toma fotos. Para seguir: [`11_RELEVO.md`](11_RELEVO.md).

## Sin probar en teléfono
Atropellar rápido a una persona (a 17–32 km/h esquivan; `--es atropellar 7` apunta a la más cercana), Prankedy al lado, letreros de
Metro, cambiar de estilo desde Ajustes, la compilación de tienda y las apps de Salones.
⚠️ `assembleDebug` a secas sale con el id de la Play Store: para el teléfono usar siempre la copia `.prueba`.

## Decisiones del dueño pendientes
0. ¿Cómo se pone un destino en 3D? (sugerencia: tocar el minimapa)
1. ¿Mundo 3D como estilo de fábrica? (hoy sí) 2. ¿Entrar directo al mundo abierto al abrir la app? (hoy no)
3. ¿Los puestos de comida dan salud? (hoy no) 4. ¿Reaparecer en la UAM al morir en 3D? (hoy sí)
