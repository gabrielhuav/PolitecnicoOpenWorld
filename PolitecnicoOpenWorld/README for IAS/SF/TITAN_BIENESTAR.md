# Titán del Bienestar

El nuevo diseño de Catrina conserva el identificador `TITAN_BIENESTAR` y tiene Mictlán como escenario asociado. En iOS está disponible desde el inicio; en Android se desbloquea al vencerlo en el Arcade (pelea 15).

Desde la raíz del repositorio, ejecutar `python PolitecnicoOpenWorld/tools/import_titan_bienestar.py` para regenerar el atlas WebP y los datos del personaje a partir de las hojas de `newSFAssets/TitanBienestar/`. El importador usa Pillow y NumPy. `combat.json` conserva las cajas y tiempos base del personaje.

El atlas vertical mide 3660 × 6206 píxeles y agrupa las secuencias por hoja de origen y se carga por la ruta de atlas dedicados, con submuestreo en el modo de rendimiento. Android conserva `minSdk = 23`. El personaje mantiene la escala de su sprite en guardia, ataques y reacciones.

Los agarres usan únicamente las poses del Titán. El rival se anima por separado durante el lanzamiento. La hoja de golpes de pie aporta 8 cuadros para el golpe ligero, 9 para el medio, 10 para el fuerte y 10 para el ataque descendente.

Las capas de la magia floral, la danza de velas, el pisotón y el desfile se dibujan a partir de sus propias filas del atlas. Cada cuadro de efecto se asocia con una pose visible. La onda y el humo del pisotón comienzan al tocar el suelo y continúan durante la recuperación.

Con el medidor lleno, R2 activa el Desfile de Alebrijes tanto en guardia como en carrera.

## Alebrije Espiritual

El Titán termina la ronda por KO al llegar a cero de vida.

En la forma espiritual, abajo y adelante seguido de X lanza fuego espiritual de cempasúchil, Y ejecuta el Zarpazo del Inframundo y B ejecuta el Descenso del Alebrije. R2 con barra llena activa el Desfile de Almas Eternas. R2 durante la carrera activa Alas del Más Allá. Los golpes de pie reutilizan poses de zarpazo y el descendente utiliza poses de la hoja de golpes bajos.

El comando `python PolitecnicoOpenWorld/tools/import_alebrije_espiritual.py` regenera el atlas y la hoja de revisión a partir de las 14 hojas originales.
