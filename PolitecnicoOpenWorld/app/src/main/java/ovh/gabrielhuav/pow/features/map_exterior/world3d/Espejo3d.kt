package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Lo que se ve en el espejo retrovisor. No vuelve a dibujar el mundo, que costaría casi otro cuadro: es la misma calle
 * simplificada (cielo, casas que se alejan con lo que avanza el coche, rayas del piso) y encima los coches que sí vienen atrás.
 */
internal class Espejo3d(private val rafaga: Rafaga3d) {
    /** Metros recorridos: con ellos se mueven las casas y las rayas. */
    private var recorrido = 0f
    private var antes = 0L
    private var luz = 1f
    // El espejo de este cuadro: centro, medio ancho, medio alto, altura del horizonte y cuánto mide en él algo de un metro a un metro.
    private var x = 0f; private var y = 0f; private var a = 0f; private var h = 0f; private var horizonte = 0f; private var k = 0f
    private val cielo = FloatArray(3)

    fun dibujar(x: Float, y: Float, a: Float, h: Float, motor: Motor3d, luz: Float) {
        this.x = x; this.y = y; this.a = a; this.h = h; this.luz = luz
        horizonte = y + h * 0.10f; k = a / MEDIO_CAMPO
        val coche = motor.escena.coche
        val ahora = System.nanoTime()
        if (antes != 0L) recorrido = (recorrido + coche.velocidad * min(0.1f, (ahora - antes) / 1e9f)).mod(VUELTA)
        antes = ahora
        val amb = motor.ambiente
        for (i in 0..2) cielo[i] = amb.horizonte[i]
        // Tres franjas de cielo, de la claridad del horizonte al azul de arriba.
        for (f in 0..2) {
            val t = 0.10f + 0.28f * f
            rafaga.color(mezcla(amb.horizonte[0], amb.cenit[0], t), mezcla(amb.horizonte[1], amb.cenit[1], t), mezcla(amb.horizonte[2], amb.cenit[2], t), 1f)
            val paso = (y + h - horizonte) / 3f
            caja(x - a, horizonte + paso * f, x + a, horizonte + paso * (f + 1))
        }
        pintar(0.44f, 0.42f, 0.36f, 0f); caja(x - a, y - h, x + a, horizonte)
        // La calle y sus rayas
        pintar(0.27f, 0.27f, 0.30f, 0f); tramo(-CALLE, CALLE, CERCA, LEJOS)
        pintar(0.86f, 0.82f, 0.66f, 0f)
        var d = recorrido.mod(RAYA)
        while (d < HASTA_RAYAS) {
            if (d + RAYA / 2f > CERCA) tramo(-0.14f, 0.14f, max(CERCA, d), d + RAYA / 2f)
            d += RAYA
        }
        casas()
        atras(motor)
        // El brillo del vidrio: una franja inclinada apenas más clara en la orilla.
        rafaga.color(cielo[0] * 0.5f + 0.42f * luz, cielo[1] * 0.5f + 0.42f * luz, cielo[2] * 0.5f + 0.45f * luz, 1f)
        caja(x - a, y + h * 0.90f, x + a, y + h)
    }

    /** Casas a los dos lados; cada una conserva su color y su alto mientras se aleja. */
    private fun casas() {
        val fase = recorrido.mod(FRENTE); val primera = floor(recorrido / FRENTE).toInt()
        for (i in CASAS downTo 0) {
            val d0 = max(CERCA_CASA, i * FRENTE + fase); val d1 = (i + 1) * FRENTE + fase
            if (d1 <= CERCA_CASA) continue
            for (lado in 0..1) {
                val s = if (lado == 0) -1f else 1f
                val n = ((primera - i).mod(TOTAL) * 7 + lado * 5)
                val alto = 4.5f + (n * 13 % 5) * 1.3f - OJO
                val c = (n % PINTURA.size) / 3 * 3
                // De lejos se pierden en la bruma del horizonte.
                val bruma = (d0 / 130f).coerceIn(0f, 0.75f)
                pintar(PINTURA[c], PINTURA[c + 1], PINTURA[c + 2], bruma)
                val x0 = acota(s * ACERA / d0); val x1 = acota(s * ACERA / d1)
                rafaga.cuadro(x + x0, horizonte - limita(OJO / d0), -1f, x + x1, horizonte - limita(OJO / d1), -1f, x + x1, horizonte + sube(alto / d1), -1f, x + x0, horizonte + sube(alto / d0), -1f)
            }
        }
    }

    /** Donde pinta [costado]: de 0 (junto al coche) a 1 (la orilla de afuera) y de 0 (abajo) a 1 (arriba). */
    fun interface Vidrio { fun cuadro(t0: Float, abajo0: Float, arriba0: Float, t1: Float, abajo1: Float, arriba1: Float) }

    /** El retrovisor de la puerta: el costado del propio coche, la calle y la fila de casas que se queda atrás. Va después de [dibujar]. */
    fun costado(v: Vidrio, motor: Motor3d, luz: Float) {
        val amb = motor.ambiente; this.luz = luz
        for (i in 0..2) cielo[i] = amb.horizonte[i]
        rafaga.color(mezcla(amb.horizonte[0], amb.cenit[0], 0.55f), mezcla(amb.horizonte[1], amb.cenit[1], 0.55f), mezcla(amb.horizonte[2], amb.cenit[2], 0.55f), 1f)
        v.cuadro(0f, 0.72f, 1f, 1f, 0.72f, 1f)
        pintar(0f, 0f, 0f, 1f); v.cuadro(0f, RAS, 0.72f, 1f, RAS, 0.72f)
        pintar(0.27f, 0.27f, 0.30f, 0f); v.cuadro(0f, 0f, RAS, 1f, 0f, RAS)
        val fase = recorrido.mod(FRENTE); val primera = floor(recorrido / FRENTE).toInt()
        for (i in CASAS downTo 0) {
            val d0 = max(CERCA, i * FRENTE + fase); val d1 = (i + 1) * FRENTE + fase
            if (d1 <= CERCA) continue
            val n = (primera - i).mod(TOTAL) * 7; val c = (n % PINTURA.size) / 3 * 3; val alto = 3.6f + (n * 13 % 5)
            pintar(PINTURA[c], PINTURA[c + 1], PINTURA[c + 2], (d0 / 130f).coerceIn(0f, 0.75f))
            v.cuadro(fuga(d1), RAS - 1.1f / d1, min(1f, RAS + alto / d1), fuga(d0), RAS - 1.1f / d0, min(1f, RAS + alto / d0))
        }
        // La puerta del propio coche, que tapa la orilla de adentro.
        val o = motor.escena.coche.color
        pintar(((o shr 16) and 255) / 290f, ((o shr 8) and 255) / 290f, (o and 255) / 290f, 0f); v.cuadro(0f, 0f, 0.80f, 0.11f, 0f, 0.62f)
    }

    /** A qué tanto de la orilla queda la fila de casas a [d] metros: de lejos se junta con el costado del coche. Se ve la mitad de adentro del vidrio. */
    private fun fuga(d: Float): Float = min(1f, 0.10f + 4.6f / d)

    /** Los coches que vienen detrás, del más lejano al más cercano (basta con dejar encima al más cercano). */
    private fun atras(motor: Motor3d) {
        val yo = motor.escena.coche; val sr = sin(yo.rumbo); val cr = cos(yo.rumbo)
        var hasta = ALCANCE
        repeat(MAXIMO) {
            var mejor: Actor3d? = null; var md = 0f
            val l = motor.escena.actores
            for (i in l.indices) {
                val o = l[i]
                if (o.clase != ClaseActor.COCHE) continue
                val dx = o.x - yo.x; val dz = o.z - yo.z
                val d = -(dx * sr - dz * cr); val lado = dx * cr + dz * sr
                if (d > CERCA_COCHE && d < hasta && d > md && lado > -9f && lado < 9f) { mejor = o; md = d }
            }
            val o = mejor ?: return
            hasta = md
            auto(o, (o.x - yo.x) * cr + (o.z - yo.z) * sr, md, motor.ambiente.noche)
        }
    }

    private fun auto(o: Actor3d, lado: Float, d: Float, noche: Float) {
        val bruma = (d / 160f).coerceIn(0f, 0.5f)
        val r = ((o.color shr 16) and 255) / 255f; val g = ((o.color shr 8) and 255) / 255f; val b = (o.color and 255) / 255f
        pintar(0.07f, 0.07f, 0.08f, bruma); bulto(lado, 0.86f, 0.0f, 0.45f, d)
        pintar(r * 0.85f, g * 0.85f, b * 0.85f, bruma); bulto(lado, 0.90f, 0.30f, 0.86f, d)
        pintar(0.16f, 0.19f, 0.24f, bruma); bulto(lado, 0.72f, 0.86f, 1.28f, d)
        pintar(r, g, b, bruma); bulto(lado, 0.66f, 1.28f, 1.42f, d)
        val f = 0.62f + 0.38f * noche
        rafaga.color(1f * f, 0.96f * f, 0.80f * f, 1f)
        bulto(lado - 0.62f, 0.17f, 0.56f, 0.74f, d); bulto(lado + 0.62f, 0.17f, 0.56f, 0.74f, d)
    }

    /** Un rectángulo parado a [d] metros: [lado] = su centro a la derecha, [medio] ancho y de [y0] a [y1] metros del piso. */
    private fun bulto(lado: Float, medio: Float, y0: Float, y1: Float, d: Float) {
        val x0 = acota((lado - medio) / d); val x1 = acota((lado + medio) / d)
        if (x1 > x0) caja(x + x0, horizonte + sube((y0 - OJO) / d), x + x1, horizonte + sube((y1 - OJO) / d))
    }

    /** Un pedazo de piso entre [x0] y [x1] metros a los lados, de [d0] a [d1] metros atrás. */
    private fun tramo(x0: Float, x1: Float, d0: Float, d1: Float) = rafaga.cuadro(
        x + acota(x0 / d0), horizonte - limita(OJO / d0), -1f, x + acota(x1 / d0), horizonte - limita(OJO / d0), -1f,
        x + acota(x1 / d1), horizonte - limita(OJO / d1), -1f, x + acota(x0 / d1), horizonte - limita(OJO / d1), -1f,
    )

    private fun acota(tan: Float): Float = (tan * k).coerceIn(-a, a)
    private fun limita(tan: Float): Float = min(tan * k, horizonte - (y - h))
    private fun sube(tan: Float): Float = (tan * k).coerceIn(y - h - horizonte, y + h - horizonte)

    private fun caja(x0: Float, y0: Float, x1: Float, y1: Float) = rafaga.cuadro(x0, y0, -1f, x1, y0, -1f, x1, y1, -1f, x0, y1, -1f)
    private fun mezcla(de: Float, hacia: Float, t: Float) = de + (hacia - de) * t
    private fun pintar(r: Float, g: Float, b: Float, bruma: Float) =
        rafaga.color(mezcla(r * luz, cielo[0], bruma), mezcla(g * luz, cielo[1], bruma), mezcla(b * luz, cielo[2], bruma), 1f)

    private companion object {
        /** Tangente de medio ángulo de lo que abarca el espejo. */
        const val MEDIO_CAMPO = 0.36f
        /** Altura de los ojos y mitad de la calle, en metros; las casas empiezan en [ACERA]. */
        const val OJO = 1.2f
        const val CALLE = 4f
        const val ACERA = 7f
        const val CERCA = 9f
        const val LEJOS = 220f
        const val CERCA_CASA = 16f
        const val RAYA = 9f
        const val HASTA_RAYAS = 90f
        const val FRENTE = 11f
        const val CASAS = 11
        /** Cada cuántas casas se repite la cuadra, y lo que miden juntas: ahí el recorrido vuelve a cero sin que se note. */
        const val TOTAL = 18
        const val VUELTA = FRENTE * TOTAL
        const val ALCANCE = 75f
        /** Altura del horizonte en el retrovisor de la puerta. */
        const val RAS = 0.46f
        const val CERCA_COCHE = 4f
        const val MAXIMO = 4
        val PINTURA = floatArrayOf(0.80f, 0.70f, 0.52f, 0.72f, 0.42f, 0.34f, 0.56f, 0.64f, 0.62f, 0.84f, 0.80f, 0.74f, 0.74f, 0.58f, 0.30f)
    }
}
