package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import kotlin.math.abs
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfDirection
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFrameDef
import ovh.gabrielhuav.pow.features.streetfighter.data.SfFrameCatalog
import ovh.gabrielhuav.pow.features.streetfighter.data.SfRecorte
import ovh.gabrielhuav.pow.features.streetfighter.data.SfSharedSheets
import ovh.gabrielhuav.pow.features.streetfighter.data.recortarCuadros
import ovh.gabrielhuav.pow.instalarAssetsDelProyecto
import ovh.gabrielhuav.pow.memoriaEnMb
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.imagen.PowImagen
import ovh.gabrielhuav.pow.platform.imagen.decodificarReducido
import ovh.gabrielhuav.pow.platform.imagen.liberarImagen
import ovh.gabrielhuav.pow.soltarMemoria

/**
 * ✂️ Los dibujos de TODOS los peleadores, con sus archivos de verdad y el Skia de verdad.
 *
 * Es la red contra el cierre por memoria en iPhone (README for IAS/09 §14): si un atlas nuevo pesa de
 * más, o si recortar deja de pintar exactamente lo mismo, falla aquí y no en el teléfono de alguien.
 */
class RecortesRealesIosTest {

    @BeforeTest fun conAssets() = instalarAssetsDelProyecto()
    @AfterTest fun sinAssets() = PowAssets.desinstalar()

    @Test
    fun recortar_no_pierde_ni_un_pixel_de_ningun_peleador() {
        SfFighterId.entries.forEach { id ->
            val data = SfFrameCatalog.load(id)
            val hoja = SfSharedSheets.sheetFor(id)
            val antes = Pixeles(hoja)
            val recortes = assertNotNull(recortarCuadros(hoja, data, escala = 1f), "$id no se pudo recortar")
            data.frames.values.distinctBy { it.src }.forEach { cuadro ->
                val (x0, y0, ancho, alto) = cuadro.src
                val recorte = recortes.getValue(cuadro.src)
                val dx = recorte.dx.toInt()
                val dy = recorte.dy.toInt()
                val ahora = Pixeles(recorte.imagen)
                for (y in 0 until alto) for (x in 0 until ancho) {
                    val dentro = x >= dx && y >= dy && x < dx + ahora.ancho && y < dy + ahora.alto
                    if (antes[x0 + x, y0 + y] != (if (dentro) ahora[x - dx, y - dy] else 0)) {
                        error("$id/${cuadro.src} cambió en el píxel ($x,$y)")
                    }
                }
            }
            comprobarPeso(id, recortes, maximo = 60f)
            recortes.values.forEach { liberarImagen(it.imagen) }
            if (id.sharedSet == null) liberarImagen(hoja)
        }
    }

    @Test
    fun en_un_iphone_de_2_o_3_GB_ningun_peleador_pasa_de_15_MB() {
        // Tienen que caber de sobra los seis de un 3 contra 3 y sus transformaciones.
        SfFighterId.entries.filter { muestraDelAtlas(it, 1, memoriaJusta = true) == 2 }.also {
            assertEquals(8, it.size, "peleadores de doble resolución")
        }.forEach { id ->
            val hoja = cargarHojaDePelea(id, muestra = 2, medirAlturas = false)
            comprobarPeso(id, hoja.recortes, maximo = 15f)
            hoja.recortes.values.forEach { liberarImagen(it.imagen) }
        }
    }

    private fun comprobarPeso(id: SfFighterId, recortes: Map<List<Int>, SfRecorte>, maximo: Float) {
        val mb = recortes.values.sumOf { it.imagen.width * it.imagen.height * 4L } / (1024f * 1024f)
        println("$id: ${recortes.size} recortes, $mb MB")
        // Los de resolución normal son más de la mitad del roster y no necesitan reducirse.
        val tope = if (SfFrameCatalog.load(id).esDobleResolucion()) maximo else 15f
        assertTrue(mb <= tope, "$id ocupa $mb MB (máximo $tope)")
    }

    @Test
    fun el_recorte_se_dibuja_igual_que_la_hoja_entera() {
        // Las escalas de un iPhone SE, un iPhone 15 y un iPad, mirando a los dos lados.
        val escalas = listOf(750f / 224f, 1179f / 224f, 2.37f)
        listOf(SfFighterId.ROBOT, SfFighterId.LA_PRESIDENTA, SfFighterId.TITAN_BIENESTAR).forEach { id ->
            val data = SfFrameCatalog.load(id)
            val atlas = SfSharedSheets.sheetFor(id)
            val entera = SfHojaDePelea(data, 1f, emptyMap(), atlas)
            val partida = SfHojaDePelea(data, 1f, emptyMap(), atlas = null, assertNotNull(recortarCuadros(atlas, data, 1f)))
            data.frames.entries.filterIndexed { i, _ -> i % 40 == 0 }.forEach { (clave, cuadro) ->
                for (escala in escalas) for (lado in SfDirection.entries) for (filtro in listOf(FilterQuality.None, FilterQuality.Low)) {
                    val distintos = pintar(entera, cuadro, escala, lado, filtro).diferencias(pintar(partida, cuadro, escala, lado, filtro))
                    // Suavizando, algún píxel del borde se redondea distinto. Correr el sprite un solo píxel
                    // cambia miles, así que un 0.2 % de su superficie no esconde nada.
                    val tolerancia = cuadro.src[2] * cuadro.src[3] * escala * escala * 0.002f
                    assertTrue(distintos <= tolerancia, "$id/$clave a $escala hacia $lado con $filtro: $distintos píxeles distintos")
                }
            }
            partida.recortes.values.forEach { liberarImagen(it.imagen) }
            liberarImagen(atlas)
        }
    }

    @Test
    fun a_media_resolucion_el_peleador_no_tiembla() {
        // Los pies tienen que caer a la misma altura que a resolución completa. Redondeando la celda,
        // en estos cuadros bajaban o subían hasta 5 px de pantalla (medio píxel de hoja por la escala).
        val id = SfFighterId.TITAN_BIENESTAR
        val escala = 1179f / 224f
        val completa = cargarHojaDePelea(id, muestra = 1, medirAlturas = false)
        val mitad = cargarHojaDePelea(id, muestra = 2, medirAlturas = false)
        completa.data.animations.getValue("idle").map { it.frameKey }.distinct().forEach { clave ->
            val cuadro = completa.data.frames.getValue(clave)
            val pies = listOf(completa, mitad).map { pintar(it, cuadro, escala, SfDirection.RIGHT, FilterQuality.Low).ultimaFilaOpaca() }
            assertTrue(abs(pies[0] - pies[1]) <= 2, "$clave: los pies están en la fila ${pies[0]} y a la mitad en la ${pies[1]}")
        }
        (completa.recortes.values + mitad.recortes.values).forEach { liberarImagen(it.imagen) }
    }

    @Test
    fun entrar_y_salir_de_peleas_no_acumula_memoria() {
        cargarPeleaYSoltarla() // la primera deja cargadas cosas que se quedan (JSON, códecs)
        val base = memoriaEnMb()
        val medidas = List(5) { cargarPeleaYSoltarla(); memoriaEnMb() }
        println("Memoria tras la 1.ª pelea: $base MB; tras las siguientes: $medidas")
        assertTrue(medidas.last() - base <= 40, "Las peleas dejan memoria sin soltar: $base MB → $medidas")
    }

    // En su propia función: al volver, nada en la pila sigue apuntando a las hojas.
    private fun cargarPeleaYSoltarla() {
        cargarPelea()
        soltarMemoria()
    }

    private fun cargarPelea() {
        val equipos = listOf(
            SfFighterId.REY_GRUPERO, SfFighterId.ALEXIS_SYNTAXIS, SfFighterId.PAPARAZZI_1,
            SfFighterId.TITAN_BIENESTAR, SfFighterId.ESPIA_ASIATICA, SfFighterId.ROBOT,
        )
        val hojas = equipos.map { cargarHojaDePelea(it, muestra = 1, medirAlturas = !it.preserveSpriteScale) }
        assertTrue(hojas.all { it.recortes.isNotEmpty() })
    }

    @Test
    fun decodificar_directo_da_lo_mismo_que_el_decodificador_de_siempre() {
        val bytes = PowAssets.bytes(SfFighterId.PRANKEDY.spriteAsset)
        val directo = decodificarReducido(bytes, 1)
        val siempre = PowImagen.decodificar(bytes)
        assertEquals(siempre.width to siempre.height, directo.width to directo.height)
        assertContentEquals(Pixeles(siempre).todos, Pixeles(directo).todos)

        val mitad = decodificarReducido(bytes, 2)
        assertEquals(siempre.width / 2 to siempre.height / 2, mitad.width to mitad.height)
        assertTrue(Pixeles(mitad).todos.any { it ushr 24 == 255 }, "la versión a la mitad salió vacía")
        listOf(directo, mitad).forEach(::liberarImagen)
    }

    @Test
    fun una_imagen_terminada_queda_fija() {
        // Sin esto Skia copia todos sus píxeles CADA vez que se dibuja.
        assertTrue(PowImagen.lienzo(8, 8) {}.asSkiaBitmap().isImmutable)
        assertTrue(decodificarReducido(PowAssets.bytes("STREETFIGHTER/IMAGES/sf_hud_pow.webp"), 1).asSkiaBitmap().isImmutable)
    }

    private fun pintar(hoja: SfHojaDePelea, cuadro: SfFrameDef, escala: Float, lado: SfDirection, filtro: FilterQuality): Pixeles {
        val ctx = SceneCtx(scale = escala, ox = 0f, oy = 0f, camX = 0f, camY = 0f)
        val lienzo = PowImagen.lienzo((300 * escala).toInt(), (300 * escala).toInt()) {
            drawSpriteAnchored(
                ctx, hoja, cuadro, worldX = 150.3f, worldY = 250.7f, direction = lado,
                spriteScale = 1f / cuadro.pixelDensity, filterQuality = filtro,
            )
        }
        return Pixeles(lienzo).also { liberarImagen(lienzo) }
    }

    private class Pixeles(imagen: ImageBitmap) {
        val ancho = imagen.width
        val alto = imagen.height
        val todos = IntArray(ancho * alto).also { imagen.readPixels(it) }
        operator fun get(x: Int, y: Int) = todos[y * ancho + x]

        fun ultimaFilaOpaca(): Int = (alto - 1 downTo 0).first { y -> (0 until ancho).any { x -> this[x, y] ushr 24 > 127 } }

        /**
         * Píxeles que de verdad son otro dibujo. Donde un punto de la pantalla cae justo en la raya
         * entre dos píxeles del sprite, el redondeo puede elegir a uno u otro: eso no cuenta.
         */
        fun diferencias(otra: Pixeles): Int = todos.indices.count { i ->
            todos[i] != otra.todos[i] && (-1..1).none { dy ->
                (-1..1).any { dx ->
                    val x = (i % ancho + dx).coerceIn(0, ancho - 1)
                    val y = (i / ancho + dy).coerceIn(0, alto - 1)
                    casiIguales(this[x, y], otra.todos[i])
                }
            }
        }

        private fun casiIguales(a: Int, b: Int) = (0..24 step 8).all { bit -> abs((a ushr bit and 255) - (b ushr bit and 255)) <= 3 }
    }
}
