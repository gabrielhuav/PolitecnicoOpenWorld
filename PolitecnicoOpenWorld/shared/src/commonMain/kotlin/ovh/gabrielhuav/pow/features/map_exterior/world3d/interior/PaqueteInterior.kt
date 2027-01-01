package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Actor3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.BYTES_VERTICE
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Capa
import ovh.gabrielhuav.pow.features.map_exterior.world3d.MallaLista
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ParteP3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Vista3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.dentroPoligono
import ovh.gabrielhuav.pow.features.map_exterior.world3d.descifrar
import kotlin.math.max
import kotlin.math.sqrt

// El interior de un edificio. Mismo contenedor P3D2 del mundo (tools/mundo3d/p3d.mjs) con tres cosas más: el objeto `interior` del
// encabezado, los mapas de cada piso detrás de las mallas y un cierre con la suma de todo. Campo por campo, con un ejemplo y la
// receta para escribirlo: tools/mundo3d/interiores/esquema.json.
//
// Ejes propios del edificio, en metros: x = a lo largo del muro largo, y = arriba, z = a lo ancho. El (0, 0) es la esquina del
// rectángulo, que es el mismo en todos los pisos. En píxeles del motor de cuartos: px = x · 112, py = z · 112.
// Rumbos en radianes, como en el resto del juego: 0 = hacia -z, + hacia +x; por eso dirección = (sin r, -cos r).
// `nivel` siempre es la POSICIÓN en la lista de pisos, de abajo hacia arriba; el número que se lee en el letrero es [NivelInterior.piso].
// Las mallas ya traen su marca, su normal y su luz: no pasan por Sello3d.

// ── Lo que usan las reglas y el dibujo ───────────────────────────────────────────────────────────────────────────────────────

/**
 * Lo que las reglas preguntan de un interior: cámara, choques y altura. Ninguna función crea objetos y todas aceptan cualquier
 * punto; fuera del rectángulo todo es muro. Las alturas son absolutas: la misma escalera mide lo mismo vista desde los dos pisos.
 */
interface TerrenoInterior {
    /** Tamaño del rectángulo en x y en z. */
    val ancho: Float
    val fondo: Float
    val nNiveles: Int
    val escaleras: List<EscaleraInterior>

    /** Altura de lo que se pisa. */
    fun suelo(nivel: Int, x: Float, z: Float): Float

    /** Cara de abajo de lo primero que hay encima: el techo, el dintel de una puerta o el tramo de escalera que sube. */
    fun techo(nivel: Int, x: Float, z: Float): Float

    /** ¿Hay muro de piso a techo? Es el muro real, sin engordar. Afuera del edificio también es muro. */
    fun muro(nivel: Int, x: Float, z: Float): Boolean

    /** Metros que se levanta del piso el mueble, barandal o muro bajo que hay ahí; 0 = no hay. Figura real, sin engordar. */
    fun mueble(nivel: Int, x: Float, z: Float): Float

    /** ¿Aquí no cabe el CENTRO de una persona? Muros y muebles ya vienen engordados con el cuerpo: se pregunta un solo punto. */
    fun bloquea(nivel: Int, x: Float, z: Float): Boolean
}

/** Lo que el dibujo pregunta de un interior: qué mallas hay y cuáles se ven desde donde se está. */
interface VistaInterior {
    val piezas: List<PiezaInterior>

    /**
     * Celda de visibilidad de un punto. [antes] = la que tenía en el cuadro anterior: se conserva en el grueso de un muro o en un
     * vano. Después de una puerta o de un cambio de piso se pasa -1.
     */
    fun celdaEn(nivel: Int, x: Float, z: Float, antes: Int = -1): Int

    /** ¿Desde la celda [desde] se alcanza a ver la celda [celda]? */
    fun seVe(desde: Int, celda: Int): Boolean

    /**
     * ¿Toca dibujar esta pieza? Sirve igual para las del paquete y para las de muebles. No revisa el encuadre de la cámara. Desde
     * arriba se dibuja el piso completo y nunca los de más arriba; en las otras dos vistas manda lo que se ve desde el jugador o
     * desde la cámara, que puede estar todavía en el cuarto de al lado.
     */
    fun seDibuja(m: MiradaInterior, p: PiezaInterior): Boolean {
        if (p.distMin > 0f || p.distMax < Float.MAX_VALUE) {
            val d = p.distancia(m.x, m.y, m.z)
            if (d < p.distMin || d >= p.distMax) return false
        }
        if (m.vista == Vista3d.CHINATOWN) return m.nivel >= p.nivel && m.nivel <= p.hasta
        return seVe(m.celda, p.celda) || seVe(m.celdaCamara, p.celda)
    }
}

/** Desde dónde se mira en este cuadro. La escena la llena y el dibujo la lee, las dos en el hilo del dibujo; se reutiliza siempre la misma. */
class MiradaInterior {
    /** La cámara, en metros del paquete; ángulos y campo de visión como en Camara3d. */
    var x = 0f; var y = 0f; var z = 0f
    var yaw = 0f; var pitch = 0f; var fov = 0.9f
    var vista = Vista3d.TERCERA
    /** Piso del jugador. */
    var nivel = 0
    /** Celda del jugador y celda de la cámara, las dos de [VistaInterior.celdaEn]. */
    var celda = 0; var celdaCamara = 0
    /** ¿Se dibuja el cuerpo del jugador? No en primera persona ni con la cámara pegada a él. */
    var cuerpo = true
}

/**
 * Lo que la escena le entrega al dibujo en cada cuadro. La hace EscenaSala3d y la lee RenderSala3d, que mientras puede avanzar con una
 * de mentiras. Los mismos objetos en todos los cuadros.
 */
interface EscenaInterior {
    val mirada: MiradaInterior
    val jugador: Actor3d
    /** Los demás: gente del paquete y otros jugadores, ya recortados a lo que aguanta la calidad. En metros del paquete. */
    val gente: List<Actor3d>
    /** Segundos desde que se entró; mueve las animaciones. */
    val tiempo: Float
    /** r, g, b de la luz de las lámparas: multiplica el color del vértice. 1 = normal; baja en un apagón. */
    val lamparas: FloatArray
    /** r, g, b de la luz que entra por las ventanas a esta hora: la reparte el alfa del vértice (`u_farol`). */
    val ventanas: FloatArray
}

/** Una malla y cuándo se dibuja. El paquete trae las del edificio; las de muebles se arman al cargar con esta misma ficha. */
class PiezaInterior(
    /** Pisos a los que pertenece, del primero al último: una caja de escalera lleva los dos que une. */
    val nivel: Int, val hasta: Int,
    val celda: Int,
    /** `sala`, `techo`, `fondo` (el exterior que se ve por galerías y puertas) o `lamina` (ese mismo fondo, plano, para BAJA). */
    val tipo: String,
    val malla: MallaLista,
    /** Metros a la cámara entre los que se dibuja: así un mueble tiene versión de cerca y de lejos. */
    val distMin: Float = 0f, val distMax: Float = Float.MAX_VALUE,
) {
    /** Metros de un punto a la caja de la malla; 0 = está adentro. */
    fun distancia(x: Float, y: Float, z: Float): Float {
        val a = malla.min; val b = malla.max
        val dx = max(0f, max(a[0] - x, x - b[0])); val dy = max(0f, max(a[1] - y, y - b[1])); val dz = max(0f, max(a[2] - z, z - b[2]))
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}

// ── Lo que trae el objeto `interior` ─────────────────────────────────────────────────────────────────────────────────────────

/** Banderas de cada cuadro de [NivelInterior.mapa]. */
object CuadroInterior {
    /** No cabe el centro de una persona (muro, mueble o vacío, ya engordado). */
    const val BLOQUEA = 1
    /** Muro real de piso a techo, y todo lo que queda afuera del edificio. */
    const val MURO = 2
    /** Mueble, barandal o muro bajo real; su altura va en [NivelInterior.altos]. */
    const val MUEBLE = 4
}

@Serializable
data class PuntoInterior(val x: Float, val z: Float, val rumbo: Float = 0f)

/**
 * Rejilla de alturas de un pedazo del piso, en el bloque binario: y = y0 + k · byte, por renglones de z. El byte 255 quiere decir que
 * ahí no dice nada. Solo se guarda donde la altura cambia: cuatro mapas completos del Edificio 5 pesarían casi 3 MB.
 */
@Serializable
class MapaInterior(
    val v: Int, val columnas: Int, val filas: Int, val k: Float,
    val x0: Float = 0f, val z0: Float = 0f, val paso: Float = PaqueteInterior.PASO, val y0: Float = 0f,
)

@Serializable
class NivelInterior(
    /** Id del cuarto del juego: int_escom_4_0. */
    val sala: String,
    /** El número de los letreros: -1 = sótano, 0 = planta baja. */
    val piso: Int,
    /** "Planta baja" y "PB". */
    val nombre: String, val corto: String,
    /** Altura del piso terminado y de la cara de abajo del techo, donde ninguna rejilla diga otra cosa. */
    val y: Float, val techo: Float,
    /** Dónde empiezan en el bloque binario los columnas × filas bytes de [CuadroInterior], por renglones de z. */
    val mapa: Int,
    /** Dónde se aparece al cargar una partida guardada en este piso. */
    val entrada: PuntoInterior,
    /** Alturas absolutas del piso y del techo, y altura de los muebles SOBRE el piso. Si dos se enciman gana la primera que diga algo. */
    val suelos: List<MapaInterior> = emptyList(),
    val techos: List<MapaInterior> = emptyList(),
    val altos: List<MapaInterior> = emptyList(),
)

/** Salida a la calle. Se usa con X. Su punto de afuera está en indice.json, porque depende del campus instalado. */
@Serializable
data class PuertaInterior(
    val id: String, val nivel: Int,
    /** Centro del vano y hacia dónde se entra. */
    val x: Float, val z: Float, val rumbo: Float,
    /** Dónde se aparece al entrar por ella, ya lejos del vano para que la siguiente X no regrese. */
    val llegada: PuntoInterior,
    val ancho: Float = 1.2f, val nombre: String = "",
)

/** Paso a otro edificio. Como una puerta, pero carga el paquete [hacia] y aparece en la llegada de su puente [par]. */
@Serializable
data class PuenteInterior(
    val id: String, val nivel: Int, val x: Float, val z: Float, val rumbo: Float, val llegada: PuntoInterior,
    val hacia: String, val par: String, val ancho: Float = 1.2f, val nombre: String = "",
)

@Serializable
enum class TipoEscalera {
    /** Dos tramos y un descanso a media altura. */
    @SerialName("u") U,
    /** Un solo tramo. */
    @SerialName("recta") RECTA,
    /** Varios tramos o curva. */
    @SerialName("tramos") TRAMOS,
}

/**
 * Une el piso [de] con el piso [a]. Una escalera de tres pisos son dos de estas, aunque compartan la línea.
 * [cambio] = ax, az, bx, bz: al cruzar ese segmento se cambia de piso en ese instante, con la misma x y z. Caminando de a hacia b,
 * a la DERECHA está el lado del piso de arriba. Hacia la derecha solo sube quien está en [de]; hacia la izquierda solo baja quien
 * está en [a]. Los dos pisos traen la misma altura junto a la línea.
 */
@Serializable
class EscaleraInterior(
    val id: String, val tipo: TipoEscalera, val de: Int, val a: Int, val cambio: FloatArray,
    /** Rectángulo que ocupa: x0, z0, x1, z1. */
    val caja: FloatArray,
) {
    /** De qué lado de la línea de cambio queda un punto, en metros: más de 0 = lado del piso de arriba. */
    fun lado(x: Float, z: Float): Float {
        val dx = cambio[2] - cambio[0]; val dz = cambio[3] - cambio[1]
        return (dx * (z - cambio[1]) - dz * (x - cambio[0])) / sqrt(dx * dx + dz * dz)
    }
}

/** Un cuarto, pasillo o rincón con nombre. [p] = contorno x, z, x, z… */
@Serializable
class LugarInterior(
    val nivel: Int, val tipo: String, val p: FloatArray,
    /** Lo que dice su puerta: "Salón 2009". Vacío = sin letrero. */
    val letrero: String = "",
    /** El nombre o el número no viene de ningún plano. */
    val inventado: Boolean = false,
)

/** Celda de visibilidad: un cuarto, un pasillo, una escalera o el exterior (sin contorno). [ve] = las otras que se ven desde ella. */
@Serializable
class CeldaInterior(val nivel: Int, val n: String = "", val p: FloatArray = FloatArray(0), val ve: IntArray = IntArray(0)) {
    @Transient private val x0 = lado(0, 1f)
    @Transient private val x1 = -lado(0, -1f)
    @Transient private val z0 = lado(1, 1f)
    @Transient private val z1 = -lado(1, -1f)

    private fun lado(eje: Int, s: Float): Float {
        var m = Float.MAX_VALUE
        for (i in eje until p.size step 2) if (p[i] * s < m) m = p[i] * s
        return m
    }

    /** Metros al cuadrado hasta la caja de su contorno; 0 = adentro de la caja. */
    internal fun lejos(x: Float, z: Float): Float {
        val dx = max(0f, max(x0 - x, x - x1)); val dz = max(0f, max(z0 - z, z - z1))
        return dx * dx + dz * dz
    }
}

/** Ficha de la malla que va en el mismo lugar de `zonas`; ver [PiezaInterior]. */
@Serializable
class ParteInterior(val nivel: Int, val celda: Int, val hasta: Int = nivel, val tipo: String = "sala")

/** Foco de techo. Su luz ya viene pintada en los muros; aquí está para la gente, los apagones y el zumbido. */
@Serializable
data class LamparaInterior(
    val nivel: Int, val x: Float, val y: Float, val z: Float,
    /** Metros que alumbra y fuerza (0..1). */
    val alcance: Float = 5f, val luz: Float = 1f,
    /** `tubo`, `foco` o `emergencia` (la única que sigue prendida en un apagón). */
    val tipo: String = "tubo",
)

/** Lugar fijo para una persona adulta. Van de la más a la menos importante: la calidad corta la lista. */
@Serializable
data class PersonaInterior(
    val nivel: Int, val x: Float, val z: Float, val rumbo: Float,
    /** `de_pie`, `sentado`, `telefono`, `platica` o `atiende`. Una que no se conozca es de pie. */
    val pose: String = "de_pie",
    /** Metros sobre el piso del asiento, si está sentada. */
    val asiento: Float = 0f,
)

/** Un mueble de muebles.p3d. */
@Serializable
data class MuebleInterior(
    /** Nombre del modelo. Si existe otro con `_lejos` al final, es su versión de lejos. */
    val m: String,
    val nivel: Int, val x: Float, val z: Float,
    /** Hacia dónde mira su frente, como en Malla3d.modelo. */
    val rumbo: Float = 0f,
    /** Metros sobre el piso del nivel. */
    val y: Float = 0f,
    /** Se podría buscar adentro. Hoy no está conectado a nada. */
    val registrable: Boolean = false,
)

@Serializable
class DatosInterior(
    val version: Int,
    val campus: String, val clave: String,
    /** Cómo cae el edificio en el campus con el que se hizo: campus = (ox, oz) + giro de (x, z); rumbo del campus = rumbo + giro. */
    val giro: Float, val ox: Float = 0f, val oz: Float = 0f,
    val columnas: Int, val filas: Int, val paso: Float = PaqueteInterior.PASO,
    val niveles: List<NivelInterior>,
    val celdas: List<CeldaInterior>,
    val partes: List<ParteInterior>,
    val puertas: List<PuertaInterior> = emptyList(),
    val puentes: List<PuenteInterior> = emptyList(),
    val escaleras: List<EscaleraInterior> = emptyList(),
    val lugares: List<LugarInterior> = emptyList(),
    val lamparas: List<LamparaInterior> = emptyList(),
    val gente: List<PersonaInterior> = emptyList(),
    val muebles: List<MuebleInterior> = emptyList(),
    /** Textura de cada unidad, en el orden de Capa: 0 = atlas, 1 = FACHADA, 2 = OBJETO y HOJAS, 3 = LETRERO. */
    val texturas: List<String> = listOf("atlas.webp", "fachadas.webp", "objetos.webp", "letreros.webp"),
)

@Serializable
private class CabeceraInterior(
    val id: String = "", val nombre: String = "", val zonas: List<ParteP3d> = emptyList(), val interior: DatosInterior? = null,
)

// ── Lector ───────────────────────────────────────────────────────────────────────────────────────────────────────────────────

/** Resultado de abrir un paquete. Con [Rechazado] se usa el cuarto de siempre y el motivo va a la bitácora. */
sealed interface LecturaInterior {
    class Listo(val paquete: PaqueteInterior) : LecturaInterior
    class Rechazado(val motivo: String) : LecturaInterior
}

/** Un edificio por dentro, ya revisado: después de [leer] ninguna consulta puede salirse de los bytes. */
class PaqueteInterior private constructor(
    /** "escom_4" y "Edificio 4". */
    val id: String, val nombre: String,
    val datos: DatosInterior,
    zonas: List<ParteP3d>, private val b: ByteArray, private val base: Int,
) : TerrenoInterior, VistaInterior {
    private val niveles = datos.niveles
    private val celdas = datos.celdas
    private val palabras = (celdas.size + 63) / 64
    /** Un renglón de bits por celda: las que se ven desde ella. */
    private val ve = LongArray(celdas.size * palabras).also { l ->
        celdas.forEachIndexed { i, c ->
            l[i * palabras + i / 64] = l[i * palabras + i / 64] or (1L shl (i % 64))
            for (o in c.ve) l[i * palabras + o / 64] = l[i * palabras + o / 64] or (1L shl (o % 64))
        }
    }

    override val ancho = datos.columnas * datos.paso
    override val fondo = datos.filas * datos.paso
    override val nNiveles: Int get() = niveles.size
    override val escaleras: List<EscaleraInterior> get() = datos.escaleras
    override val piezas: List<PiezaInterior> = zonas.mapIndexed { i, q ->
        val capas = IntArray(Capa.TOTAL * 2)
        q.capas.forEachIndexed { c, r -> capas[c * 2] = r[0]; capas[c * 2 + 1] = r[1] }
        val p = datos.partes[i]
        PiezaInterior(
            p.nivel, p.hasta, p.celda, p.tipo,
            MallaLista(q.x, q.z, q.escala, b, base + q.v, q.nv, b, base + q.i, q.ni, capas, q.min.toFloatArray(), q.max.toFloatArray()),
        )
    }

    /** Banderas de [CuadroInterior] en un punto. */
    fun cuadro(nivel: Int, x: Float, z: Float): Int {
        if (!(x >= 0f && z >= 0f && x < ancho && z < fondo)) return CuadroInterior.BLOQUEA or CuadroInterior.MURO
        val i = (x / datos.paso).toInt().coerceAtMost(datos.columnas - 1); val j = (z / datos.paso).toInt().coerceAtMost(datos.filas - 1)
        return b[base + piso(nivel).mapa + j * datos.columnas + i].toInt()
    }

    override fun suelo(nivel: Int, x: Float, z: Float): Float = piso(nivel).let { altura(it.suelos, x, z, it.y) }
    override fun techo(nivel: Int, x: Float, z: Float): Float = piso(nivel).let { altura(it.techos, x, z, it.techo) }
    override fun muro(nivel: Int, x: Float, z: Float): Boolean = cuadro(nivel, x, z) and CuadroInterior.MURO != 0
    override fun bloquea(nivel: Int, x: Float, z: Float): Boolean = cuadro(nivel, x, z) and CuadroInterior.BLOQUEA != 0
    override fun mueble(nivel: Int, x: Float, z: Float): Float =
        if (cuadro(nivel, x, z) and CuadroInterior.MUEBLE == 0) 0f else altura(piso(nivel).altos, x, z, ALTO_MUEBLE)

    override fun celdaEn(nivel: Int, x: Float, z: Float, antes: Int): Int {
        val sirve = antes >= 0 && antes < celdas.size && celdas[antes].nivel == nivel
        if (sirve && dentroPoligono(celdas[antes].p, x, z)) return antes
        var cerca = 0; var d = Float.MAX_VALUE
        for (i in celdas.indices) {
            val c = celdas[i]
            if (c.nivel != nivel || c.p.isEmpty()) continue
            val e = c.lejos(x, z)
            if (e == 0f && dentroPoligono(c.p, x, z)) return i
            if (e < d) { d = e; cerca = i }
        }
        return if (sirve) antes else cerca
    }

    override fun seVe(desde: Int, celda: Int): Boolean =
        desde >= 0 && celda >= 0 && desde < celdas.size && celda < celdas.size && (ve[desde * palabras + celda / 64] shr (celda % 64)) and 1L != 0L

    /** Cuarto en el que cae un punto; si dos se enciman, el primero de la lista. */
    fun lugarEn(nivel: Int, x: Float, z: Float): LugarInterior? {
        for (i in datos.lugares.indices) { val l = datos.lugares[i]; if (l.nivel == nivel && dentroPoligono(l.p, x, z)) return l }
        return null
    }

    private fun piso(nivel: Int): NivelInterior = niveles[nivel.coerceIn(0, niveles.size - 1)]

    private fun altura(l: List<MapaInterior>, x: Float, z: Float, siNo: Float): Float {
        for (q in l.indices) {
            val m = l[q]
            if (!(x >= m.x0 && z >= m.z0)) continue
            val i = ((x - m.x0) / m.paso).toInt(); val j = ((z - m.z0) / m.paso).toInt()
            if (i >= m.columnas || j >= m.filas) continue
            val n = b[base + m.v + j * m.columnas + i].toInt() and 255
            if (n != SIN_DATO) return m.y0 + m.k * n
        }
        return siNo
    }

    companion object {
        /** Versión del objeto `interior` que entiende este lector. */
        const val VERSION = 1
        /** Lado de un cuadro del mapa, en metros. */
        const val PASO = 0.125f
        /** Byte de una rejilla de alturas que no dice nada. */
        const val SIN_DATO = 255
        /** Lo que mide un mueble al que nadie le puso altura. */
        const val ALTO_MUEBLE = 0.75f
        /** Últimos bytes del archivo: 'FIN1' y la suma CRC-32 de todo lo anterior. */
        const val BYTES_CIERRE = 8

        /**
         * Abre un paquete y lo revisa completo. Nunca lanza un error: un archivo cortado, dañado o mal hecho sale como
         * [LecturaInterior.Rechazado] con el motivo. Descifra las mallas encima de [b], que se queda en manos del paquete: los mismos
         * bytes no se leen dos veces. Tarda: va en segundo plano.
         */
        fun leer(b: ByteArray): LecturaInterior = try {
            LecturaInterior.Listo(abrir(b))
        } catch (e: IllegalArgumentException) { // SerializationException hereda de esta
            LecturaInterior.Rechazado((e.message ?: "encabezado ilegible").lineSequence().first().take(200))
        }

        private fun abrir(b: ByteArray): PaqueteInterior {
            val marca = if (b.size < 8) "" else b.decodeToString(0, 4)
            require(marca == "P3D2" || marca == "P3D1") { "no es un paquete P3D" }
            val fin = b.size - BYTES_CIERRE; val n = entero(b, 4)
            require(n > 0 && n <= fin - 8) { "archivo cortado: el encabezado pide $n bytes y el archivo mide ${b.size}" }
            require(b.decodeToString(fin, fin + 4) == "FIN1") { "archivo cortado: falta el cierre del final" }
            require(entero(b, fin + 4) == suma(b, fin)) { "archivo dañado: la suma no coincide" }
            val c = PowJson.decodeFromString(CabeceraInterior.serializer(), b.decodeToString(8, 8 + n))
            val d = requireNotNull(c.interior) { "el encabezado no trae el objeto interior" }
            val base = 8 + n
            revisar(d, c.zonas, fin - base)
            c.zonas.forEachIndexed { k, q ->
                if (marca == "P3D2") descifrar(b, base + q.v, q.nv, base + q.i, q.ni)
                for (i in 0 until q.ni) {
                    val o = base + q.i + i * 2
                    require((b[o].toInt() and 255) or ((b[o + 1].toInt() and 255) shl 8) < q.nv) { "zona $k: un triángulo usa un vértice que no existe" }
                }
            }
            return PaqueteInterior(c.id, c.nombre, d, c.zonas, b, base)
        }

        /** Todo lo que después se usa como posición o como índice tiene que caber. [total] = bytes del bloque binario. */
        private fun revisar(d: DatosInterior, zonas: List<ParteP3d>, total: Int) {
            fun cabe(desde: Int, largo: Long) = desde >= 0 && desde + largo <= total
            require(d.version == VERSION) { "es de la versión ${d.version} y este lector entiende la $VERSION" }
            require(d.columnas in 1..MAX_LADO && d.filas in 1..MAX_LADO && d.paso > 0f) { "rectángulo imposible: ${d.columnas} × ${d.filas} cuadros de ${d.paso} m" }
            require(d.niveles.isNotEmpty()) { "no trae ningún piso" }
            val pisos = d.niveles.indices; val cuartos = d.celdas.indices
            d.niveles.forEachIndexed { i, q ->
                require(q.sala.isNotEmpty()) { "piso $i: falta el id del cuarto" }
                require(q.techo > q.y && (i == 0 || q.y > d.niveles[i - 1].y)) { "piso $i: los pisos van de abajo hacia arriba y con su techo encima" }
                require(cabe(q.mapa, d.columnas.toLong() * d.filas)) { "piso $i: el mapa se sale del archivo" }
                for (m in q.suelos + q.techos + q.altos) require(m.columnas in 1..MAX_LADO && m.filas in 1..MAX_LADO && m.paso > 0f && cabe(m.v, m.columnas.toLong() * m.filas)) { "piso $i: una rejilla de alturas se sale del archivo" }
                require(d.celdas.any { it.nivel == i && it.p.isNotEmpty() }) { "piso $i: no tiene celdas de visibilidad" }
            }
            require(zonas.isNotEmpty() && zonas.size == d.partes.size) { "trae ${zonas.size} zonas y ${d.partes.size} partes" }
            zonas.forEachIndexed { i, q ->
                require(q.nv in 1..65_535 && q.ni > 0 && q.ni % 3 == 0 && q.escala > 0f) { "zona $i: malla vacía o imposible" }
                require(cabe(q.v, q.nv.toLong() * BYTES_VERTICE) && cabe(q.i, q.ni * 2L)) { "zona $i: la malla se sale del archivo" }
                require(q.min.size == 3 && q.max.size == 3) { "zona $i: falta su caja" }
                require(q.capas.size <= Capa.TOTAL && q.capas.all { it.size == 2 && it[0] >= 0 && it[1] >= 0 && it[1] % 3 == 0 && it[0].toLong() + it[1] <= q.ni }) { "zona $i: capas imposibles" }
                val p = d.partes[i]
                require(p.nivel in pisos && p.hasta in p.nivel..pisos.last && p.celda in cuartos) { "zona $i: piso o celda que no existe" }
            }
            d.celdas.forEachIndexed { i, q -> require(q.nivel in pisos && contorno(q.p, true) && q.ve.all { it in cuartos }) { "celda $i: piso, contorno o celda vecina que no existe" } }
            d.lugares.forEachIndexed { i, q -> require(q.nivel in pisos && contorno(q.p, false)) { "lugar $i (${q.letrero}): piso o contorno que no existe" } }
            d.escaleras.forEach { q ->
                require(q.de in pisos && q.a in pisos && q.a > q.de) { "escalera ${q.id}: une pisos que no existen" }
                require(q.caja.size == 4 && q.cambio.size == 4 && (q.cambio[0] != q.cambio[2] || q.cambio[1] != q.cambio[3])) { "escalera ${q.id}: falta su caja o su línea de cambio" }
            }
            d.puertas.forEach { require(it.nivel in pisos) { "puerta ${it.id}: piso que no existe" } }
            d.puentes.forEach { require(it.nivel in pisos && it.hacia.isNotEmpty() && it.par.isNotEmpty()) { "puente ${it.id}: no dice a dónde va" } }
            require(d.lamparas.all { it.nivel in pisos } && d.gente.all { it.nivel in pisos } && d.muebles.all { it.nivel in pisos }) { "una lámpara, persona o mueble está en un piso que no existe" }
        }

        /** El rectángulo más grande que se acepta: 512 m de lado. */
        private const val MAX_LADO = 4096

        private fun contorno(p: FloatArray, vacio: Boolean) = if (p.isEmpty()) vacio else p.size >= 6 && p.size % 2 == 0

        private fun entero(b: ByteArray, o: Int): Int =
            (b[o].toInt() and 255) or ((b[o + 1].toInt() and 255) shl 8) or ((b[o + 2].toInt() and 255) shl 16) or ((b[o + 3].toInt() and 255) shl 24)

        /** CRC-32, el mismo de zip y de `zlib.crc32` de node, de los primeros [hasta] bytes. */
        internal fun suma(b: ByteArray, hasta: Int): Int {
            val t = IntArray(256) { n -> var c = n; repeat(8) { c = if (c and 1 != 0) -0x12477ce0 xor (c ushr 1) else c ushr 1 }; c }
            var c = -1
            for (i in 0 until hasta) c = t[(c xor b[i].toInt()) and 255] xor (c ushr 8)
            return c.inv()
        }
    }
}
