package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.max
import kotlin.math.sqrt

// Los vecinos que recorren su banqueta. Son de adorno, como los [Vecino3d] de los puestos: no existen para el juego ni para los demás
// jugadores. Dónde camina cada quien sale de las calles de [CiudadPlan] y siempre es igual; en qué punto va sale del reloj de la escena.

/**
 * Ida y vuelta por un pedazo de banqueta, de [desde] a [hasta] metros de la calle, a [carril] metros de su centro, del [lado] derecho (1) o
 * izquierdo (-1) de su recorrido. En cada punta espera un poco.
 */
class RutaAcera3d(
    private val calle: Calle3d, val lado: Int, val desde: Float, val hasta: Float, val carril: Float, val paso: Float,
    private val pausaA: Float, private val pausaB: Float, private val desfase: Float,
) {
    var x = 0f; var z = 0f
        private set
    /** Hacia dónde mira: hacia donde va o, al final de una espera, hacia donde va a ir. */
    var dx = 0f; var dz = 1f
        private set
    var andando = false
        private set
    private val p = FloatArray(4)

    /** Pone [x], [z] y lo demás como están en el segundo [t]. */
    fun en(t: Float) {
        val tramo = (hasta - desde) / paso; val ciclo = tramo * 2f + pausaA + pausaB
        var u = (t + desfase) % ciclo
        val s: Float; val va: Float
        if (u < tramo) { s = desde + u * paso; va = 1f; andando = true } else {
            u -= tramo
            if (u < pausaB) { s = hasta; va = if (u > pausaB - GIRO) -1f else 1f; andando = false } else {
                u -= pausaB
                if (u < tramo) { s = hasta - u * paso; va = -1f; andando = true } else { s = desde; va = if (u - tramo > pausaA - GIRO) 1f else -1f; andando = false }
            }
        }
        calle.en(s, p)
        x = p[0] - p[3] * lado * carril; z = p[1] + p[2] * lado * carril
        dx = p[2] * va; dz = p[3] * va
    }

    private companion object { const val GIRO = 0.7f }
}

/** Quienes caminan por la banqueta cerca del jugador. Vive en el hilo que dibuja. */
class Caminantes3d {
    /** Los que se dibujan ahora; los que sobran de una pasada anterior quedan después de [n]. */
    val elegidos = ArrayList<Vecino3d>(32)
    private val lugares = HashMap<Long, List<Vecino3d>>()
    private var mundo: Mundo3d? = null
    private var cajas = FloatArray(0)
    private var vueltas = 0
    private var px = Float.NaN; private var pz = Float.NaN
    private val q = FloatArray(4)
    /** Lugares nuevos que aún se pueden medir en esta pasada, y el mejor candidato cuando ya no cabe nadie. */
    private var nuevos = 0; private var mejor: Vecino3d? = null; private var mejorD2 = 0f

    fun olvidar() { elegidos.clear(); lugares.clear(); mundo = null; px = Float.NaN }

    /**
     * Actualiza quién se dibuja alrededor de (x, z). Nadie aparece ni se borra donde la cámara lo ve ([ve]), salvo al estrenar el lugar.
     * [densidad] = qué parte de la gente anda en la calle a esta hora ([ReglasGente.densidad]); [t] = reloj de la escena.
     */
    fun elegir(m: Mundo3d, x: Float, z: Float, r: Float, tope: Int, densidad: Float, t: Float, ve: (Float, Float, Float) -> Boolean) {
        if (m !== mundo) { lugares.clear(); elegidos.clear(); mundo = m; cajas = cajas(m.plan.calles); px = Float.NaN }
        // Recién llegado (o tras un salto de lugar) se llena de una vez; luego solo de a poco.
        val estreno = !((x - px) * (x - px) + (z - pz) * (z - pz) < SALTO * SALTO)
        px = x; pz = z
        if (estreno) elegidos.clear()
        var i = 0
        while (i < elegidos.size) {
            val d2 = lejos2(elegidos[i], x, z, t); val ruta = elegidos[i].ruta!!
            val sobra = elegidos[i].turno >= densidad || elegidos.size > tope
            if (d2 > (r + 12f) * (r + 12f) || (sobra && !ve(ruta.x, ruta.z, r + 12f))) elegidos.removeAt(i) else i++
        }
        mejor = null; mejorD2 = Float.MAX_VALUE
        // Al estrenar va de dentro hacia fuera: si no caben todos, que falten los de lejos.
        if (estreno) { nuevos = 400; recorrer(m, x, z, r * 0.35f, tope, densidad, t, null); recorrer(m, x, z, r * 0.65f, tope, densidad, t, null) } else nuevos = MEDIR
        recorrer(m, x, z, r, tope, densidad, t, if (estreno) null else ve)
        if (!estreno) cambiar(x, z, t, r, ve)
        if (lugares.size > MEMORIA && ++vueltas % 40 == 0) olvidarLejanos()
    }

    /** Suelta los lugares que no tienen a nadie a la vista. Los demás se quedan: al trazarlos otra vez saldría la misma gente dos veces. */
    private fun olvidarLejanos() {
        val it = lugares.values.iterator()
        while (it.hasNext()) { val gente = it.next(); if (gente.none { v -> v in elegidos }) it.remove() }
    }

    /** Agrega a quienes caminan a menos de [r] metros; si ya no caben, recuerda al más cercano. [ve] nulo = pueden salir a la vista. */
    private fun recorrer(m: Mundo3d, x: Float, z: Float, r: Float, tope: Int, densidad: Float, t: Float, ve: ((Float, Float, Float) -> Boolean)?) {
        val calles = m.plan.calles; val g = r + 10f
        for (c in calles.indices) {
            val o = c * 4; val calle = calles[c]
            if (calle.acera <= 0f || x < cajas[o] - g || x > cajas[o + 2] + g || z < cajas[o + 1] - g || z > cajas[o + 3] + g) continue
            val cuantos = lugaresDe(calle)
            for (k in 0 until cuantos) {
                calle.en((k + 0.5f) * calle.total / cuantos, q)
                if ((q[0] - x) * (q[0] - x) + (q[1] - z) * (q[1] - z) > (r + 8f) * (r + 8f)) continue
                for (lado in 0..1) {
                    val clave = c * 65536L + k * 2L + lado
                    val gente = lugares[clave] ?: if (nuevos-- <= 0) continue else trazar(m, c, k, cuantos, lado * 2 - 1).also { lugares[clave] = it }
                    for (j in gente.indices) {
                        val v = gente[j]
                        if (v.turno >= densidad || v in elegidos) continue
                        val d2 = lejos2(v, x, z, t)
                        if (d2 > r * r || d2 < CERCA * CERCA || (elegidos.size >= tope && d2 >= mejorD2)) continue
                        if (ve != null && d2 < r * r * 0.56f && ve(v.ruta!!.x, v.ruta!!.z, r)) continue
                        if (elegidos.size < tope) elegidos.add(v) else { mejor = v; mejorD2 = d2 }
                    }
                }
            }
        }
    }

    /** Lleno el cupo, el más lejano que nadie ve le deja su lugar a otro que esté bastante más cerca. */
    private fun cambiar(x: Float, z: Float, t: Float, r: Float, ve: (Float, Float, Float) -> Boolean) {
        val entra = mejor ?: return; var sale = -1; var d = 0f
        for (i in elegidos.indices) { val d2 = lejos2(elegidos[i], x, z, t); val ruta = elegidos[i].ruta!!; if (d2 > d && !ve(ruta.x, ruta.z, r)) { d = d2; sale = i } }
        if (sale >= 0 && sqrt(d) > sqrt(mejorD2) + CONVIENE) elegidos[sale] = entra
    }

    private fun lejos2(v: Vecino3d, x: Float, z: Float, t: Float): Float {
        val ruta = v.ruta!!; ruta.en(t)
        return (ruta.x - x) * (ruta.x - x) + (ruta.z - z) * (ruta.z - z)
    }

    private fun cada(calle: Calle3d) = if (calle.tipo == TipoCalle.AVENIDA) CADA_AVENIDA else CADA_CALLE
    private fun lugaresDe(calle: Calle3d) = max(1, (calle.total / cada(calle)).toInt())

    /** La gente del lugar [k] de una calle: nadie, uno, una pareja o tres. Ninguno cruza una calle, un predio, una pared ni un campus. */
    internal fun trazar(m: Mundo3d, c: Int, k: Int, cuantos: Int, lado: Int): List<Vecino3d> {
        val calle = m.plan.calles[c]; val azar = Azar(calle.id * 977L + k * 31L + lado)
        // Un pedazo de calle más corto que la separación solo a veces tiene a alguien.
        if (calle.total < cada(calle) && !azar.prob(calle.total / cada(calle))) return emptyList()
        val centro = (k + 0.5f) * calle.total / cuantos; val medio = azar.entre(12.5f, 20f)
        val grupo = azar.f().let { if (it < 0.67f) 1 else if (it < 0.92f || calle.acera < 2.8f) 2 else 3 }
        val carril = calle.mitad + calle.acera * if (grupo == 1) azar.entre(0.50f, 0.66f) else 0.58f
        val ancho = if (grupo == 1) 0f else 0.34f
        if (!cabe(m, calle, c, centro, lado, carril, ancho)) return emptyList()
        var a = centro; var b = centro
        while (a - 1f > 1f && centro - a < medio && cabe(m, calle, c, a - 1f, lado, carril, ancho) && !tapado(m, calle, a, a - 1f, lado, carril)) a -= 1f
        while (b + 1f < calle.total - 1f && b - centro < medio && cabe(m, calle, c, b + 1f, lado, carril, ancho) && !tapado(m, calle, b, b + 1f, lado, carril)) b += 1f
        if (b - a < LARGO_MINIMO) return emptyList()
        val paso = azar.entre(1.1f, 1.5f); val pausaA = azar.entre(2f, 5f); val pausaB = azar.entre(2f, 5f); val desfase = azar.entre(0f, 90f)
        val turno = azar.f()
        return List(grupo) { j ->
            // De dos en fondo; el tercero va detrás.
            val alLado = if (grupo == 1) 0f else if (j == 0) -ancho else if (j == 1) ancho else 0f
            val ruta = RutaAcera3d(calle, lado, a, b, carril + alLado, paso, pausaA, pausaB, desfase - j * if (j == 2) 0.45f else 0.18f)
            ruta.en(0f)
            Vecino3d("senora", ruta.x, CiudadPlan.ALTO_ACERA, ruta.z, rumboDe(ruta.dx, ruta.dz), Pose3d.CAMINAR).also { it.ruta = ruta; it.turno = turno; it.persona = c * 131 + lado; it.orden = k * 3 + j }
        }
    }

    private fun rumboDe(dx: Float, dz: Float) = kotlin.math.atan2(dx, -dz)

    /** ¿Se puede estar de pie ahí? Fuera del arroyo de otra calle, de los campus y de las casas. */
    private fun cabe(m: Mundo3d, calle: Calle3d, c: Int, s: Float, lado: Int, carril: Float, ancho: Float): Boolean {
        calle.en(s, q)
        val x = q[0] - q[3] * lado * carril; val z = q[1] + q[2] * lado * carril
        if (m.plan.rejilla.borde(x, z, c) < ancho + 0.35f || m.plan.excluido(x, z)) return false
        // Ni pegado a una pared: se mide a los dos lados, a la altura de la cintura.
        val g = ancho + 0.3f; val ex = -q[3] * lado * g; val ez = q[2] * lado * g
        if (m.libre(x - ex, 1f, z - ez, x + ex, 1f, z + ez) < 1f) return false
        // Un árbol o un puesto se rodean; lo que llena la banqueta, no.
        return !(m.plan.bultos.cerca(x + ex, z + ez, 0.1f) && m.plan.bultos.cerca(x - ex, z - ez, 0.1f))
    }

    /** ¿Hay una pared entre un metro del camino y el siguiente? */
    private fun tapado(m: Mundo3d, calle: Calle3d, s: Float, hasta: Float, lado: Int, carril: Float): Boolean {
        calle.en(s, q); val x = q[0] - q[3] * lado * carril; val z = q[1] + q[2] * lado * carril
        calle.en(hasta, q); val x2 = q[0] - q[3] * lado * carril; val z2 = q[1] + q[2] * lado * carril
        // En una vuelta cerrada la banqueta brinca: mejor no pasar por ahí.
        return (x2 - x) * (x2 - x) + (z2 - z) * (z2 - z) > 1.7f || m.libre(x, 1f, z, x2, 1f, z2) < 1f
    }

    private fun cajas(l: List<Calle3d>) = FloatArray(l.size * 4).also { r -> l.forEachIndexed { i, c -> CiudadPlan.limites(c.p).copyInto(r, i * 4) } }

    companion object {
        /** Un lugar cada tantos metros de banqueta. */
        const val CADA_AVENIDA = 11f
        const val CADA_CALLE = 15f
        const val LARGO_MINIMO = 10f
        /** Lugares nuevos que se miden por pasada, y cuántos se recuerdan antes de empezar de nuevo. */
        private const val MEDIR = 3
        private const val MEMORIA = 1200
        private const val SALTO = 60f
        /** Nadie aparece encima del jugador; y para cambiar a uno por otro, debe quedar al menos [CONVIENE] metros más cerca. */
        private const val CERCA = 5f
        private const val CONVIENE = 12f

        /** Cuánta gente se dibuja en total entre puestos y banquetas, según la calidad. */
        fun tope(c: Calidad3d): Int = when (c) { Calidad3d.BAJA -> 9; Calidad3d.MEDIA -> 20; Calidad3d.ALTA -> 32 }
    }
}
