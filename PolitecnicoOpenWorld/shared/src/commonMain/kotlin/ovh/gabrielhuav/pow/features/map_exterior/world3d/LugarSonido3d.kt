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
    /** Lo que pisan las llantas: encima de una calle es pavimento, aunque cruce un campus o un parque. */
    var rodado = Piso3d.CONCRETO
    /** Calle parchada: el coche brinca de rato en rato. */
    var bacheada = false
    /** Está dentro de una cancha. */
    var cancha = false
    /** Metros al puesto de comida, a la obra, al carrito de camotes y a la plaza más cercanos; [LEJOS] = no hay. */
    var comida = LEJOS
    var obra = LEJOS
    var camotes = LEJOS
    var plaza = LEJOS
    /** Lo que se oye en el puesto que está a [comida] metros. */
    var puesto = SonidoMundo3d.AMBIENTE_FONDA_PLATOS
    /** Metros al carrito de paletas o helados, al globero, al organillo, a los bafles del sonidero, a un techo de lámina o lona y a un negocio. */
    var paletas = LEJOS
    var globero = LEJOS
    var organillo = LEJOS
    var bafles = LEJOS
    var techo = LEJOS
    var negocio = LEJOS
    /** La casa más cercana con el letrero «cuidado con el perro»: metros, dónde está y cuál es. */
    var perro = LEJOS
    var perroX = 0f
    var perroZ = 0f
    var perroCasa = 0L
    /** Topes y coladeras de alrededor, de a dos números (x, z): quien maneja pasa encima entre una mirada y otra. */
    val topes = FloatArray(MARCAS * 2)
    var nTopes = 0
    val coladeras = FloatArray(MARCAS * 2)
    var nColaderas = 0
    private var mejorPuesto = LEJOS
    private var puestoAntes = puesto

    /** Se acaba de aparecer aquí (se abrió el mundo, se revivió, se viajó): si el lugar cambió, no fue por haber caminado. */
    var aparecio = true
    private var xAntes = Float.NaN
    private var zAntes = Float.NaN

    fun mirar(m: Mundo3d, x: Float, z: Float) {
        comida = LEJOS; obra = LEJOS; camotes = LEJOS; plaza = LEJOS; paletas = LEJOS; globero = LEJOS; organillo = LEJOS; bafles = LEJOS
        techo = LEJOS; negocio = LEJOS; perro = LEJOS; nTopes = 0; nColaderas = 0; cancha = false
        mejorPuesto = LEJOS; puestoAntes = puesto
        for (p in m.plan.plazas) plaza = minOf(plaza, metros(p[0], p[1], x, z))
        var huella: ClaseHuella? = null
        val ix = CiudadPlan.indice(x); val iz = CiudadPlan.indice(z)
        for (i in ix - 1..ix + 1) for (j in iz - 1..iz + 1) {
            val zona = m.plan.zona(i, j) ?: continue
            for (o in zona.objetos) objeto(o, x, z)
            for (l in zona.lotes) lote(l, x, z)
            for (p in zona.pintas) if (p.celda == Celda.coladera && metros(p.x, p.z, x, z) < AL_PASO && nColaderas < MARCAS) {
                coladeras[nColaderas * 2] = p.x; coladeras[nColaderas++ * 2 + 1] = p.z
            }
            for (h in zona.huellas) if (h.clase in DE_PISO && dentroPoligono(h.p, x, z)) { huella = h.clase; cancha = cancha || h.clase == ClaseHuella.CANCHA }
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
            else -> when (m.plan.terreno(x, z)) {
                ArteCiudad.Terreno.PATIO -> Piso3d.CONCRETO
                ArteCiudad.Terreno.TIERRA -> Piso3d.TIERRA
                ArteCiudad.Terreno.PASTO -> Piso3d.PASTO
            }
        }
        rodado = if (m.plan.rejilla.enArroyo(x, z)) Piso3d.CONCRETO else piso
        bacheada = !campus && calle >= 0 && tipoCalle != TipoCalle.PEATONAL && ArteCiudad.arroyo(m.plan.calles[calle]).celda == Celda.piso_asfalto_bacheo
        val recorrido = metros(xAntes, zAntes, x, z)
        aparecio = recorrido.isNaN() || recorrido > DE_UN_PASEO
        xAntes = x; zAntes = z
    }

    private fun objeto(o: Objeto3d, x: Float, z: Float) {
        if (o.tirado) return
        val d = metros(o.x, o.z, x, z)
        if (o.modelo == TOPE) {
            if (d < AL_PASO && nTopes < MARCAS) { topes[nTopes * 2] = o.x; topes[nTopes++ * 2 + 1] = o.z }
            return
        }
        if (o.modelo == PARABUS || o.modelo.startsWith("puesto_")) techo = minOf(techo, d)
        val suena = DE_COMIDA[o.modelo]
        if (suena != null) {
            // El que ya suena lleva ventaja: entre dos puestos parejos el sonido no va y viene.
            val pesa = if (suena === puestoAntes) d * VENTAJA else d
            if (pesa < mejorPuesto) { mejorPuesto = pesa; comida = d; puesto = suena }
        }
        when (o.modelo) {
            CAMOTES -> camotes = minOf(camotes, d)
            in DE_OBRA -> obra = minOf(obra, d)
            in DE_PALETAS -> paletas = minOf(paletas, d)
            in BAFLES -> bafles = minOf(bafles, d)
            "globero" -> globero = minOf(globero, d)
            "organillo" -> organillo = minOf(organillo, d)
        }
    }

    private fun lote(l: Lote, x: Float, z: Float) {
        if (l.uso != UsoLote.NEGOCIO && !l.conPerro) return
        val d = metros(l.cx, l.cz, x, z)
        if (l.uso == UsoLote.NEGOCIO) negocio = minOf(negocio, d)
        if (l.conPerro && d < perro) { perro = d; perroX = l.cx; perroZ = l.cz; perroCasa = l.semilla }
    }

    private fun metros(ax: Float, az: Float, x: Float, z: Float): Float = sqrt((ax - x) * (ax - x) + (az - z) * (az - z))

    companion object {
        const val LEJOS = 1e6f
        /** Metros entre dos miradas que se pueden hacer a pie. */
        private const val DE_UN_PASEO = 25f
        /** De la orilla del arroyo hacia fuera, hasta aquí es banqueta. */
        private const val BANQUETA = 3f
        private const val CAMOTES = "carrito_camotes"
        private const val TOPE = "tope"
        private const val PARABUS = "parabus"
        private const val VENTAJA = 0.75f
        /** Lo más que avanza un coche de una mirada a la otra, con margen, y cuántos topes o coladeras se apuntan. */
        private const val AL_PASO = 42f
        private const val MARCAS = 32
        private val DE_PISO = setOf(ClaseHuella.PARQUE, ClaseHuella.PLAZA, ClaseHuella.CANCHA, ClaseHuella.ESTACIONAMIENTO, ClaseHuella.TECHO)
        private val DE_OBRA = setOf("barrera_obra", "trafitambo")
        private val DE_PALETAS = setOf("carrito_paletas", "carrito_helados")
        private val BAFLES = setOf("bafles", "bafles_grandes")
        /** Ropa, juguetes, máscaras, fundas y frutas solo salen en las hileras de tianguis (`ArteCiudad.FAMILIAS`). */
        private val DE_COMIDA: Map<String, SonidoMundo3d> = HashMap<String, SonidoMundo3d>().apply {
            for (p in listOf("puesto_tacos", "puesto_tortas", "carrito_hot_dogs")) put(p, SonidoMundo3d.PUESTO_TACOS_PLANCHA)
            for (p in listOf("puesto_tacos_rojo", "puesto_tacos_blanco")) put(p, SonidoMundo3d.PUESTO_TROMPO_PASTOR)
            for (p in listOf("puesto_tamales", CAMOTES)) put(p, SonidoMundo3d.PUESTO_TAMALES_VAPOR)
            for (p in listOf("puesto_elotes", "carrito_elotes")) put(p, SonidoMundo3d.PUESTO_ELOTES)
            for (p in listOf("puesto_tianguis", "puesto_frutas", "puesto_ropa", "puesto_juguetes", "puesto_mascaras", "puesto_fundas")) put(p, SonidoMundo3d.AMBIENTE_MERCADO)
            put("puesto_jugos", SonidoMundo3d.PUESTO_JUGOS); put("mesa_plastico", SonidoMundo3d.AMBIENTE_FONDA_PLATOS)
        }
    }
}
