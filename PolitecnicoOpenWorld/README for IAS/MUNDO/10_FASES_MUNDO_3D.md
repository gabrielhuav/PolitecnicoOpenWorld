# 10 · Mundo 3D: fases para continuar

> **Para quien siga (otra IA o persona).** Lee primero [`09_MUNDO_3D.md`](09_MUNDO_3D.md). Toma la primera fase sin palomita, termínala,
> márcala aquí y haz commit en la rama del PR #216. No unir a `main`. Actualizado: 2026-12-31.

| Fase | Qué | Estado |
|---|---|---|
| 1 | Guardar lo hecho y arreglar las fallas más graves | ✅ |
| 2 | Probar en el Xiaomi del dueño | ✅ con una falla: la campaña se atora al cargar |
| 3 | **Primero la carga de la campaña (fase 2)**; luego, rearmado de la ciudad sin parpadeos | ⬜ |
| 4 | Cámara y controles | ⬜ |
| 5 | Pantalla: letreros, estaciones y destino | ⬜ |
| 6 | Medir gama baja y peso del paquete | ⬜ |
| 7 | Campus ESCOM en 3D | ⬜ |
| 8 | Pulir arte de la UAM | ⬜ |
| 9 | Vista ligera en Salones UAM | ⬜ |
| 10 | Vista ligera en Salones IPN y cierre | ⬜ |

Las fallas de las fases 3, 4 y 5 salieron de leer el código; **no están confirmadas en teléfono**. Revisa cada una antes de tocarla.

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

**Por arreglar primero: la campaña se atora al cargar.** Mientras se ve la pantalla de carga, los pasos de la misión ya corren: en
la M3 un granadero te detecta a los 2,5 s (`WorldMapMission3.kt`, «SIGILO») y pone `showMissionFailed`. Con eso el ciclo de
`WorldMapViewModel` sale antes de marcar `npcsWarmedUp`, así que la carga nunca termina y el aviso de misión fallida queda tapado.
Arreglo propuesto: no correr los pasos de misión ni la detección hasta que la carga termine, y reiniciar `mission3DetectSinceMs`
al soltar al jugador. Falta saber si también pasa en las otras vistas del mapa.

Sin probar: vertical, manejar con el dedo, campaña jugando, atropellar gente, brincos al llegar calles nuevas, compilación de tienda.

## Fase 3 · Rearmado de la ciudad
- `Render3d.zonas`: conservar las zonas del campus si el paquete y su posición no cambian (hoy el campus parpadea cada 520 m).
- `Motor3d.soltarTodas`: tira la ciudad precargada; el mundo abre vacío y se llena.
- `CiudadPlan`: edificios más grandes que una zona solo se dibujan cerca de su centro; las casas cambian al volver a planear (sembrar
  cada acera por tramos de 64 m).
- `Recursos3d`: usar siempre los datos incluidos por id de calle; origen nuevo a los 6 km (reiniciar `Escena3d` o subir `RADIO_ORIGEN`).
- `WorldMapFootprints`: los edificios descargados obligan a planear cada 220 m.
- `Motor3d`: guardar la calidad que bajó sola.

## Fase 4 · Cámara y controles
- `Sombreadores3d`: en la vista de arriba el personaje se pierde junto a un edificio.
- `WorldMapInteractions`: al subirse, el coche brinca hasta el jugador (debe ser al revés).
- `Camara3d`: con pared a la derecha salta a la nuca; en primera persona se ve a través de la pared en la orilla.

## Fase 5 · Pantalla
- El letrero del lugar conserva la última calle al salir de la zona; en 720p el objetivo se encima con las estrellas.
- Metro y Metrobús no se señalan en 3D; no se puede poner ni quitar destino (cómo ponerlo lo decide el dueño).
- Cambiar a Mundo 3D desde Ajustes abre sin pantalla de carga.

## Fase 6 · Gama baja y peso
- Medir con `calidad=baja` y `media`. Compilar el AAB: el tope es 500 MB y la **estimación** es ~497,5.
- La peor zona tiene 8 986 triángulos de un límite de 9 000.

## Fase 7 · Campus ESCOM
- Las calles ya están (`calles_escom.json`). Falta `escom.p3d`: se detuvo al empezar. Sin él la ESCOM sale con edificios genéricos y su
  prueba se omite.
- Fuente: `Salones-IPN/campus-escom/ESCOM_IPN_sin_marca.glb`. Trae mallas unidas por material: hay que separarlas antes de
  `hornear_campus.mjs`. Meta: ≤ 90 000 triángulos y ≤ 620 KB comprimido. Los puntos de la campaña deben quedar alcanzables a pie.

## Fase 8 · Arte de la UAM
- Los críticos de personajes y coches, y el autor del campus, se detuvieron a medio pulido: revisar que todo se vea bien en el visor.
- `kit_vehiculos.mjs` se editó después del último `kit.p3d`: correr `node kit.mjs`, mirar los coches y repetir las pruebas.
- De noche el campus queda oscuro lejos de sus 33 faroles: falta hornear el resplandor de las ventanas en el piso.
- Hornear exige `--fuente <carpeta del campus de Salones UAM>`.

## Fases 9 y 10 · Salones UAM y Salones IPN
- Trabajo **sin commit, incompleto y sin probar** en la rama local `feature/mundo-ligero` de los clones `navegacion-uam-equipo-00` y
  `Salones-IPN` (carpeta `mundo-ligero/`). Leer el `AGENTS.md` de cada uno; la marca «copyright @gabrielhuav» siempre visible.
- Solo mejoras del mapa, no la jugabilidad. No publicar ni unir sin permiso del dueño.

## Decisiones del dueño pendientes
1. ¿Mundo 3D como estilo de fábrica? (hoy sí) 2. ¿Entrar directo al mundo abierto al abrir la app? (hoy no)
3. ¿Los puestos de comida dan salud? (hoy no) 4. ¿Reaparecer en la UAM al morir en 3D? (hoy sí)
