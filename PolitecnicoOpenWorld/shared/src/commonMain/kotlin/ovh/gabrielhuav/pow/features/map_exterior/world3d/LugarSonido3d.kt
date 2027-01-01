package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.sqrt

enum class TipoLugar { AVENIDA, CALLE, VERDE, CAMPUS }

/**
 * Lo que hay alrededor de quien escucha: qué pisa, qué clase de lugar es y a cuántos metros queda lo que hace ruido. Recorre el
 * plano de la ciudad, así que se llena una vez por segundo y fuera del hilo de dibujo.
 */
class LugarSonido3d {
    var tipo = TipoLugar.CALLE
    var piso = Piso3d.CONCRETO
    /** Metros al puesto de comida, a la obra, al carrito de camotes y a la plaza más cercanos; [LEJOS] = no hay. */
    var comida = LEJOS
    var obra = LEJOS
    var camotes = LEJOS
    var plaza = LEJOS

    /** Se acaba de aparecer aquí (se abrió el mundo, se revivió, se viajó): si el lugar cambió, no fue por haber caminado. */
    var aparecio = true
    private var xAntes = Float.NaN
    private var zAntes = Float.NaN

    fun mirar(m: Mundo3d, x: Float, z: Float) {
        comida = LEJOS; obra = LEJOS; camotes = LEJOS; plaza = LEJOS
        for (p in m.plan.plazas) plaza = minOf(plaza, metros(p[0], p[1], x, z))
        var huella: ClaseHuella? = null
        val ix = CiudadPlan.indice(x); val iz = CiudadPlan.indice(z)
        for (i in ix - 1..ix + 1) for (j in iz - 1..iz + 1) {
            val zona = m.plan.zona(i, j) ?: continue
            for (o in zona.objetos) objeto(o, x, z)
            for (h in zona.huellas) if (h.clase in DE_PISO && dentroPoligono(h.p, x, z)) huella = h.clase
        }
        val calle = m.plan.rejilla.calleEn(x, z)
        val tipoCalle = if (calle >= 0) m.plan.calles[calle].tipo else null
        val campus = m.enCampus(x, z) != null
        tipo = when {
            campus -> TipoLugar.CAMPUS
            huella == ClaseHuella.PARQUE -> TipoLugar.VERDE
            tipoCalle == TipoCalle.AVENIDA -> TipoLugar.AVENIDA
            else -> TipoLugar.CALLE
        }
        piso = when {
            campus || huella == ClaseHuella.PLAZA -> Piso3d.LOSETA
            huella == ClaseHuella.PARQUE -> if (tipoCalle == TipoCalle.PEATONAL) Piso3d.GRAVA else Piso3d.PASTO
            huella != null || m.plan.rejilla.borde(x, z) < BANQUETA -> Piso3d.CONCRETO
            else -> terreno(ix, iz)
        }
        val recorrido = metros(xAntes, zAntes, x, z)
        aparecio = recorrido.isNaN() || recorrido > DE_UN_PASEO
        xAntes = x; zAntes = z
    }

    private fun objeto(o: Objeto3d, x: Float, z: Float) {
        if (o.tirado) return
        val d = metros(o.x, o.z, x, z)
        when {
            o.modelo in DE_OBRA -> obra = minOf(obra, d)
            o.modelo in DE_COMIDA -> {
                comida = minOf(comida, d)
                if (o.modelo == CAMOTES) camotes = minOf(camotes, d)
            }
        }
    }

    /** El suelo de los terrenos baldíos, con la misma cuenta que los dibuja (`CiudadMallas.terreno`). */
    private fun terreno(ix: Int, iz: Int): Piso3d {
        val v = Azar(RejillaCalles.clave(ix shr 1, iz shr 1)).f()
        return if (v < 0.30f) Piso3d.TIERRA else if (v < 0.52f) Piso3d.PASTO else Piso3d.CONCRETO
    }

    private fun metros(ax: Float, az: Float, x: Float, z: Float): Float = sqrt((ax - x) * (ax - x) + (az - z) * (az - z))

    companion object {
        const val LEJOS = 1e6f
        /** Metros entre dos miradas que se pueden hacer a pie. */
        private const val DE_UN_PASEO = 25f
        /** De la orilla del arroyo hacia fuera, hasta aquí es banqueta. */
        private const val BANQUETA = 3f
        private const val CAMOTES = "carrito_camotes"
        private val DE_PISO = setOf(ClaseHuella.PARQUE, ClaseHuella.PLAZA, ClaseHuella.CANCHA, ClaseHuella.ESTACIONAMIENTO, ClaseHuella.TECHO)
        private val DE_OBRA = setOf("barrera_obra", "trafitambo")
        private val DE_COMIDA = setOf(
            "puesto_tacos", "puesto_tacos_rojo", "puesto_tacos_blanco", "puesto_tortas", "puesto_jugos", "puesto_elotes", "puesto_tamales", "puesto_frutas",
            "puesto_tianguis", "carrito_elotes", CAMOTES, "carrito_hot_dogs", "mesa_plastico",
        )
    }
}
