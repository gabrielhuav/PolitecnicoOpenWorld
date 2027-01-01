# Pedido 03 · Más sonido para el mundo 3D de POW

Los 277 sonidos de T12 ya se midieron y convirtieron. Ahora faltan variedad y más vida en la calle. La lista completa está en `03_lista.csv`
(tanda, archivo, tipo, referencia, descripción). Repártela entre subagentes, con un máximo de 6 a la vez.

## Reglas
- **Escribe solo dentro de `tools/mundo3d/fuentes_gpt/03/`**: `<tanda>/<archivo>.wav`, con el nombre exacto de la lista.
- No cambies código, ramas ni commits. No borres ni reemplaces nada de `fuentes_gpt/02/` ni de `app/`: los originales se quedan como están.
- Se puede cortar en cualquier momento: guarda cada pieza al terminarla y, al continuar, salta las que ya existan.
- **Orden:** A1, A7, A2, A3, A4, A5, A6. Si el límite no alcanza, lo primero es lo que más importa.
- No bajes de 70 GB libres en C:.
- Nada de internet, melodías existentes ni grabaciones ajenas. Sin voces ni palabras, salvo lo que venga de los archivos indicados en A7.

## Tandas
- **A1 · repetir.** Los 14 dudosos de T12 y 10 que en el teléfono se oirían poco. Usa el mismo nombre, pero guárdalos en `03/A1/`. Compara cada uno
  con el anterior: si no quedó claramente mejor, dilo en la nota.
- **A7 · Titulación por Combate.** La columna `referencia` es un archivo de `app/src/main/assets/STREETFIGHTER/SOUNDS/`. Trabaja sobre una copia:
  recorta silencios, quita el eco del ring, iguala el volumen y saca variantes. Las voces conservan a su personaje: no les cambies la
  identidad ni las uses para otro. No uses `hadouken.m4a`, las canciones `prankedy_*` ni voces que no estén en la lista.
- **A2** puestos y oficios, **A3** golpes y objetos, **A4** coches, **A5** ciudad, clima y zombis, **A6** música e interfaz.

## Cómo deben sonar
- **Naturales.** Un sonido real tiene capas: ataque, cuerpo y cola. Combina ruido filtrado, resonancias y pequeñas variaciones de tono y
  tiempo. Evita el tono puro, el zumbido fijo y la repetición exacta.
- **Las variantes son tomas distintas**, no la misma con otro volumen o tono.
- **En un teléfono.** La bocina casi no reproduce lo que está debajo de 250 Hz: truenos, motores, choques y explosiones necesitan energía entre
  300 y 3000 Hz. Escúchalos también con un filtro que quite los graves.
- **Parejos dentro de su familia.** Dos pasos, dos golpes o dos motores no deben saltar de volumen entre sí.

## Formato
- WAV de 16 bits a 44.1 kHz, pico en −3 dB, sin recorte. Mono; la música, estéreo.
- `audio_corto`: 0.1 a 2 s (hasta 4 s en truenos, explosiones, aviones y voces), sin silencio al inicio. Empieza y termina en cero, con una
  entrada de 2 ms y una salida suave, para que no haya clic.
- `audio_bucle_3s`, `audio_bucle_12s` y `audio_musica_40s`: duración exacta y empalme sin clic, hueco ni cambio de volumen. Escucha la unión
  tres vueltas seguidas. En los ambientes, que no se note un golpe que regresa cada 12 s.

## Revisión y entrega
1. Escucha cada pieza y repítela hasta que se reconozca **sin leer su nombre**. Si no lo logras en 4 intentos, márcala `dudosa` y sigue.
2. Anota tu avance en `03/avance/<tanda>_<número>.csv` (archivo, estado, nota).
3. Al cerrar cada tanda, guarda `03/hojas/<tanda>.jpg` con las formas de onda.
4. Escribe `03/ENTREGA_03.md`: piezas por tanda, dudosas y faltantes con su motivo, y las 10 que más conviene que oiga el dueño.
