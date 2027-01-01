package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

// Lo que hace que la calle se sienta viva y sólida: quién atiende cada puesto, quién baila frente al sonidero, y los
// bultos (postes, árboles, puestos) que el jugador no atraviesa y la gente rodea.

/**
 * Persona de adorno: atiende un puesto, baila o pasea. No es un NPC del juego: solo se dibuja cuando el jugador anda cerca.
 * Con [vuelta] mayor a 0 camina en círculo de ese radio alrededor de (x, z), a [paso] m/s (negativo = al revés).
 */
class Vecino3d(
    val modelo: String, val x: Float, val y: Float, val z: Float, val rumbo: Float, val pose: Pose3d,
    val vuelta: Float = 0f, val paso: Float = 0f,
) {
    /** Le tumbaron el puesto: corre y no vuelve hasta que se lo levanten. */
    @Volatile var sinPuesto = false
    /** Por dónde camina quien recorre su banqueta; `null` = se queda en su lugar. Ver [Caminantes3d]. */
    internal var ruta: RutaAcera3d? = null
    /** Sale a la calle cuando la densidad de la hora pasa de este número (0..1). */
    internal var turno = 0f
    /** Con qué se escoge cómo viste: los de una misma calle llevan [orden] distinto. */
    internal var persona = 0; internal var orden = 0
}

/**
 * Quien atiende o compra en un puesto: posición respecto al puesto ([lx] a su izquierda, [lz] hacia su frente, en metros)
 * y hacia dónde mira ([giro] en grados desde el frente del puesto).
 */
internal class Oficio(val lx: Float, val lz: Float, val giro: Float, val pose: Pose3d, val quienes: List<String>, val seguido: Float = 1f, val dy: Float = 0f)

/**
 * Círculo sólido en el suelo. ([px], [pz]) = hacia dónde conviene rodearlo; 0, 0 = por donde quede más cerca.
 * [blando] = detiene a quien va a pie, pero un coche se lo lleva por delante. [tapa] = es alto y ancho: detrás de él no se ve a nadie.
 */
class Bulto3d(val x: Float, val z: Float, val r: Float, val px: Float = 0f, val pz: Float = 0f, val blando: Boolean = false, val tapa: Boolean = false) {
    /** Lo tumbaron: ya no estorba. */
    @Volatile var quitado = false
}

/**
 * Índice de bultos por celdas. Estorban solo al jugador y a su coche: los NPC siguen la línea de su banqueta y, al
 * dibujarse, se hacen a un lado ([rodeo]). Así nadie se queda atorado en un puesto de tacos.
 */
class Bultos3d {
    private val celdas = MapaCeldas<ArrayList<Bulto3d>>(2048)
    var n = 0
        private set

    fun agregar(b: Bulto3d) {
        n++
        val m = b.r + MARGEN
        for (i in celda(b.x - m)..celda(b.x + m)) for (j in celda(b.z - m)..celda(b.z + m)) {
            celdas.obtener(RejillaCalles.clave(i, j)) { ArrayList(4) }.add(b)
        }
    }

    /** Registra los círculos del modelo puesto en (x, z); lo que no está en la tabla se puede atravesar. */
    fun deModelo(modelo: String, x: Float, z: Float, rumbo: Float, k: Float = 1f, px: Float = 0f, pz: Float = 0f): Array<Bulto3d> {
        val f = FORMAS[modelo] ?: if (modelo.startsWith("arbol")) TRONCO else return NINGUNO
        val c = -cos(rumbo); val s = sin(rumbo); val blando = modelo in DERRIBABLES
        return Array(f.size / 3) { i ->
            val lx = f[i * 3] * k; val lz = f[i * 3 + 1] * k
            Bulto3d(x + lx * c + lz * s, z - lx * s + lz * c, f[i * 3 + 2] * k, px, pz, blando, tapa(modelo, f[i * 3 + 2] * k)).also(::agregar)
        }
    }

    private fun tapa(modelo: String, r: Float) = modelo.startsWith("puesto_") || modelo == "parabus" || modelo.startsWith("bafles") || (r >= 0.45f && modelo.startsWith("arbol"))

    /** Fracción libre (0..1) del segmento a-b antes de un puesto o un tronco grueso. Para tramos cortos: solo mira las celdas de las puntas. */
    fun vista(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val m = vista(ax, az, bx, bz, ax, az, 1f)
        return if (celda(ax) == celda(bx) && celda(az) == celda(bz)) m else vista(ax, az, bx, bz, bx, bz, m)
    }

    private fun vista(ax: Float, az: Float, bx: Float, bz: Float, cx: Float, cz: Float, hasta: Float): Float {
        val l = celdas[RejillaCalles.clave(celda(cx), celda(cz))] ?: return hasta
        val dx = bx - ax; val dz = bz - az; val d2 = dx * dx + dz * dz; var m = hasta
        if (d2 < 1e-6f) return m
        for (k in l.indices) {
            val b = l[k]
            if (!b.tapa || b.quitado) continue
            val qx = ax - b.x; val qz = az - b.z; val p = (qx * dx + qz * dz) / d2
            val raiz = p * p - (qx * qx + qz * qz - b.r * b.r) / d2
            if (raiz < 0f) continue
            val t = -p - sqrt(raiz)
            if (t in 0f..m) m = t
        }
        return m
    }

    /** ¿Hay algún bulto a menos de [r] metros de su orilla? */
    fun cerca(x: Float, z: Float, r: Float): Boolean {
        val l = celdas[RejillaCalles.clave(celda(x), celda(z))] ?: return false
        for (k in l.indices) { val b = l[k]; val t = b.r + r; if (!b.quitado && (x - b.x) * (x - b.x) + (z - b.z) * (z - b.z) < t * t) return true }
        return false
    }

    /** ¿Ir de a a b mete un círculo de radio [r] en un bulto? Quien ya estaba encimado siempre puede alejarse. */
    fun topa(ax: Float, az: Float, bx: Float, bz: Float, r: Float): Boolean {
        val l = celdas[RejillaCalles.clave(celda(bx), celda(bz))] ?: return false
        for (k in l.indices) { val b = l[k]; if (!b.quitado && d2(b, bx, bz) < (b.r + r) * (b.r + r) && seAcerca(b, ax, az, bx, bz)) return true }
        return false
    }

    /** Lo mismo para un coche: caja centrada en b, con medio ancho [ma] y medio largo [ml]. */
    fun topaCoche(ax: Float, az: Float, bx: Float, bz: Float, rumbo: Float, ma: Float, ml: Float): Boolean {
        val s = sin(rumbo); val c = -cos(rumbo)
        for (i in celda(bx - ml)..celda(bx + ml)) for (j in celda(bz - ml)..celda(bz + ml)) {
            val l = celdas[RejillaCalles.clave(i, j)] ?: continue
            for (k in l.indices) {
                val b = l[k]
                if (b.blando) continue
                val dx = b.x - bx; val dz = b.z - bz
                val fuera = abs(dx * s + dz * c) - ml; val lado = abs(dx * c - dz * s) - ma
                if (fuera >= b.r || lado >= b.r) continue
                if (fuera > 0f && lado > 0f && fuera * fuera + lado * lado >= b.r * b.r) continue
                if (seAcerca(b, ax, az, bx, bz)) return true
            }
        }
        return false
    }

    private fun d2(b: Bulto3d, x: Float, z: Float): Float = (x - b.x) * (x - b.x) + (z - b.z) * (z - b.z)
    private fun seAcerca(b: Bulto3d, ax: Float, az: Float, bx: Float, bz: Float): Boolean = d2(b, bx, bz) < d2(b, ax, az)

    /**
     * Metros que se hace a un lado quien camina por (x, z) hacia (dx, dz) para no atravesar un bulto; positivo = hacia
     * (-dz, dx). Sube y baja suave a lo largo del camino, así que se ve como alguien que rodea el puesto.
     */
    fun rodeo(x: Float, z: Float, dx: Float, dz: Float): Float {
        val l = celdas[RejillaCalles.clave(celda(x), celda(z))] ?: return 0f
        var corre = 0f
        for (k in l.indices) {
            val b = l[k]
            if (b.quitado) continue
            val rx = x - b.x; val rz = z - b.z
            val radio = b.r + CUERPO; val largo = radio + 0.9f
            val t = rx * dx + rz * dz
            if (abs(t) >= largo) continue
            val s = rz * dx - rx * dz + corre
            val pide = radio * (0.5f + 0.5f * cos(PI.toFloat() * t / largo))
            if (abs(s) >= pide) continue
            val prefiere = b.pz * dx - b.px * dz
            val lado = if (abs(s) > radio * 0.35f || prefiere == 0f) s else prefiere
            corre += (if (lado < 0f) -pide else pide) - s
        }
        return corre
    }

    companion object {
        private const val CELDA = 16f
        /** Lo que mide de radio una persona al rodear, y hasta dónde se nota un bulto fuera de su orilla. */
        private const val CUERPO = 0.28f
        private const val MARGEN = 1.3f
        private fun celda(v: Float): Int = floor(v / CELDA).toInt()

        private val TRONCO = floatArrayOf(0f, 0f, 0.24f)
        private val PUESTO = floatArrayOf(-0.54f, 0f, 0.6f, 0.54f, 0f, 0.6f)
        private val CARRITO = floatArrayOf(-0.42f, 0f, 0.46f, 0.42f, 0f, 0.46f)
        private val NINGUNO = emptyArray<Bulto3d>()
        /** Lo que un coche tumba al pasar, con cuánto lo frena (fracción de velocidad que conserva). Lo demás lo detiene. */
        val DERRIBABLES: Map<String, Float> = mapOf(
            "bote_basura" to 0.96f, "tambo" to 0.95f, "telefono" to 0.90f, "mesa_plastico" to 0.95f, "sombrilla" to 0.98f, "huacales" to 0.95f,
            "bulto_basura" to 0.98f, "senal_alto" to 0.96f, "senal_no_estacionar" to 0.96f, "senal_flecha" to 0.96f, "placa_calle" to 0.96f,
            "cono" to 0.99f, "globero" to 0.98f, "organillo" to 0.95f, "bici" to 0.95f, "moto" to 0.90f, "triciclo" to 0.90f,
            "puesto_tacos" to 0.72f, "puesto_elotes" to 0.80f, "puesto_tamales" to 0.80f, "carrito_helados" to 0.82f, "puesto_tianguis" to 0.80f,
            "puesto_tacos_rojo" to 0.72f, "puesto_tacos_blanco" to 0.72f, "puesto_tortas" to 0.72f, "puesto_jugos" to 0.76f, "puesto_dulces" to 0.80f,
            "puesto_flores" to 0.80f, "puesto_frutas" to 0.76f, "puesto_ropa" to 0.84f, "puesto_juguetes" to 0.80f, "puesto_mascaras" to 0.84f, "puesto_fundas" to 0.80f,
            "carrito_elotes" to 0.82f, "carrito_camotes" to 0.76f, "carrito_hot_dogs" to 0.80f, "carrito_paletas" to 0.84f,
            "bote_gris" to 0.97f, "bote_naranja" to 0.95f, "contenedor_reciclaje" to 0.94f, "bolsas_basura" to 0.98f, "cajas_carton" to 0.98f, "costales" to 0.88f,
            "tambo_azul" to 0.95f, "trafitambo" to 0.98f, "barrera_obra" to 0.96f, "telefono_verde" to 0.92f, "buzon" to 0.90f, "parquimetro" to 0.92f, "macetas_geranio" to 0.95f,
        )
        /** Círculos de cada modelo: izquierda, frente, radio. */
        private val FORMAS: Map<String, FloatArray> = mapOf(
            "poste_luz" to floatArrayOf(0f, 0f, 0.13f), "poste_cables" to floatArrayOf(0f, 0f, 0.17f), "semaforo" to floatArrayOf(0f, 0f, 0.13f),
            "puesto_tacos" to floatArrayOf(-0.55f, 0.08f, 0.6f, 0.55f, 0.08f, 0.6f),
            "puesto_elotes" to floatArrayOf(0f, 0f, 0.66f), "carrito_helados" to floatArrayOf(-0.1f, 0f, 0.66f),
            "puesto_tamales" to floatArrayOf(0.6f, 0f, 0.6f, -0.55f, 0f, 0.36f),
            "puesto_periodicos" to floatArrayOf(-0.62f, -0.1f, 0.62f, 0.62f, -0.1f, 0.62f),
            "puesto_tianguis" to floatArrayOf(-0.85f, 0.5f, 0.7f, 0.85f, 0.5f, 0.7f),
            "parabus" to floatArrayOf(-1.45f, -0.45f, 0.4f, -0.5f, -0.45f, 0.4f, 0.5f, -0.45f, 0.4f, 1.45f, -0.45f, 0.4f),
            "globero" to floatArrayOf(0f, 0f, 0.2f), "organillo" to floatArrayOf(0f, 0f, 0.3f), "altar" to floatArrayOf(0f, 0f, 0.62f),
            "telefono" to floatArrayOf(0f, 0f, 0.32f), "bote_basura" to floatArrayOf(0f, 0f, 0.42f), "tambo" to floatArrayOf(0f, 0f, 0.3f),
            "jardinera" to floatArrayOf(-0.55f, 0f, 0.5f, 0.55f, 0f, 0.5f), "banca" to floatArrayOf(-0.45f, 0f, 0.36f, 0.45f, 0f, 0.36f),
            "kiosco" to floatArrayOf(0f, 0f, 3.1f), "fuente" to floatArrayOf(0f, 0f, 1.95f),
            "bafles" to floatArrayOf(-1.25f, 0f, 0.6f, 0f, 0f, 0.6f, 1.25f, 0f, 0.6f),
            "porteria" to floatArrayOf(-3.66f, 0f, 0.14f, 3.66f, 0f, 0.14f), "canasta" to floatArrayOf(0f, -1.2f, 0.22f),
            "mesa_plastico" to floatArrayOf(0f, 0f, 0.8f), "moto" to floatArrayOf(0f, 0f, 0.4f), "huacales" to floatArrayOf(0f, 0f, 0.45f),
            "bandera_asta" to floatArrayOf(0f, 0f, 0.6f),
            "bulto_basura" to floatArrayOf(0f, 0f, 0.4f), "bici" to floatArrayOf(0f, 0f, 0.35f), "cono" to floatArrayOf(0f, 0f, 0.15f),
            "senal_alto" to floatArrayOf(0f, 0f, 0.07f), "senal_no_estacionar" to floatArrayOf(0f, 0f, 0.07f),
            "senal_flecha" to floatArrayOf(0f, 0f, 0.07f), "placa_calle" to floatArrayOf(0f, 0f, 0.07f),
            "coche_tapado" to floatArrayOf(0f, -1.25f, 0.85f, 0f, 0f, 0.85f, 0f, 1.25f, 0.85f),
            "mototaxi" to floatArrayOf(0f, -0.65f, 0.62f, 0f, 0.6f, 0.62f), "triciclo" to floatArrayOf(0f, 0f, 0.6f),
            // Los de objetos.p3d: CiudadRealTest los compara contra lo que se dibuja a la altura de una persona.
            "puesto_tacos_rojo" to PUESTO, "puesto_tacos_blanco" to PUESTO, "puesto_tortas" to PUESTO, "puesto_jugos" to PUESTO, "puesto_dulces" to PUESTO,
            "puesto_flores" to PUESTO, "puesto_fundas" to PUESTO, "puesto_juguetes" to PUESTO, "puesto_mascaras" to PUESTO, "puesto_periodicos_cerrado" to PUESTO,
            "puesto_frutas" to floatArrayOf(-0.62f, 0f, 0.63f, 0.62f, 0f, 0.63f), "puesto_ropa" to floatArrayOf(-0.76f, 0f, 0.6f, 0.76f, 0f, 0.6f),
            "carrito_elotes" to CARRITO, "carrito_camotes" to CARRITO, "carrito_hot_dogs" to CARRITO, "carrito_paletas" to floatArrayOf(-0.28f, 0f, 0.42f, 0.28f, 0f, 0.42f),
            "bote_gris" to floatArrayOf(0f, 0f, 0.29f), "bote_naranja" to floatArrayOf(0f, 0f, 0.36f), "contenedor_reciclaje" to floatArrayOf(-0.12f, 0f, 0.37f, 0.12f, 0f, 0.37f),
            "contenedor_verde" to floatArrayOf(-0.34f, 0f, 0.48f, 0.34f, 0f, 0.48f), "bolsas_basura" to floatArrayOf(0f, 0f, 0.48f),
            "cajas_carton" to floatArrayOf(-0.22f, 0f, 0.26f, 0.22f, 0f, 0.26f), "costales" to floatArrayOf(-0.22f, 0f, 0.26f, 0.22f, 0f, 0.26f),
            "tambo_azul" to floatArrayOf(0f, 0f, 0.3f), "trafitambo" to floatArrayOf(0f, 0f, 0.3f), "barrera_obra" to floatArrayOf(-0.36f, 0f, 0.27f, 0f, 0f, 0.27f, 0.36f, 0f, 0.27f),
            "ladrillos" to floatArrayOf(-0.22f, 0f, 0.3f, 0.22f, 0f, 0.3f), "telefono_verde" to floatArrayOf(0f, 0f, 0.28f), "buzon" to floatArrayOf(0f, 0f, 0.28f), "parquimetro" to floatArrayOf(0f, 0f, 0.25f),
            "maceton" to floatArrayOf(-0.12f, 0f, 0.42f, 0.12f, 0f, 0.42f), "macetas_geranio" to floatArrayOf(-0.58f, 0.02f, 0.3f, 0.02f, -0.04f, 0.33f, 0.62f, 0.03f, 0.27f), "tocon" to floatArrayOf(0f, 0f, 0.44f),
            "banca_herreria" to floatArrayOf(-0.48f, 0f, 0.34f, 0.48f, 0f, 0.34f), "bafles_grandes" to floatArrayOf(-1.12f, 0f, 0.5f, -0.37f, 0f, 0.5f, 0.37f, 0f, 0.5f, 1.12f, 0f, 0.5f),
            "organo" to floatArrayOf(0f, 0f, 0.35f),
            "arbol_ahuehuete" to floatArrayOf(0f, 0f, 1.63f), "arbol_laurel" to floatArrayOf(0f, 0f, 1.03f), "arbol_hule" to floatArrayOf(0f, 0f, 0.94f), "arbol_palma_canaria" to floatArrayOf(0f, 0f, 0.53f),
            "arbol_cedro" to floatArrayOf(0f, 0f, 0.52f), "arbol_sauce" to floatArrayOf(0f, 0f, 0.52f), "arbol_jacaranda_flor" to floatArrayOf(0f, 0f, 0.49f), "arbol_pino" to floatArrayOf(0f, 0f, 0.49f),
            "arbol_eucalipto_alto" to floatArrayOf(0f, 0f, 0.41f), "arbol_jacaranda_verde" to floatArrayOf(0f, 0f, 0.39f), "arbol_pirul_grande" to floatArrayOf(0f, 0f, 0.37f), "arbol_washingtonia" to floatArrayOf(0f, 0f, 0.34f),
            "arbol_colorin_flor" to floatArrayOf(0f, 0f, 0.31f), "arbol_yuca" to floatArrayOf(0f, 0f, 0.3f),
        )

        private val MARCHANTES = listOf("senora", "vendedor", "abuelo", "senora", "vendedor")
        private val CLIENTES = listOf("obrero", "estudiante", "senora", "lentes", "alumno_rojo", "trenzas", "atleta", "abuelo", "profesor")
        private val SENTADOS = listOf("abuelo", "senora", "lentes", "trenzas", "obrero", "darketa", "profesora")
        /** El taquero va junto al trompo; detrás del mostrador no cabe. */
        private val TAQUERIA = listOf(Oficio(-1.45f, 0.05f, -90f, Pose3d.ATENDER, listOf("taquero")), Oficio(0.35f, 1.12f, 180f, Pose3d.ATENDER, CLIENTES, 0.6f))
        private val PUESTERO = listOf(Oficio(-1.45f, 0.05f, -90f, Pose3d.ATENDER, MARCHANTES), Oficio(0.35f, 1.15f, 180f, Pose3d.QUIETO, CLIENTES, 0.35f))
        private val CARRITERO = listOf(Oficio(1.32f, 0f, 90f, Pose3d.ATENDER, MARCHANTES))
        private val LLAMADA = listOf(Oficio(0f, 0.55f, 180f, Pose3d.TELEFONO, CLIENTES, 0.25f))
        private val DESCANSO = listOf(Oficio(-0.42f, 0.02f, 0f, Pose3d.SENTADO, SENTADOS, 0.45f, -0.36f), Oficio(0.42f, 0.02f, 0f, Pose3d.SENTADO, SENTADOS, 0.35f, -0.36f))
        /** Quién acompaña a cada puesto. Los de `seguido` menor a 1 no siempre están; los que quedan a más de [HOLGURA] del puesto piden banqueta ancha. */
        internal val OFICIOS: Map<String, List<Oficio>> = mapOf(
            "puesto_tacos" to TAQUERIA, "puesto_tacos_rojo" to TAQUERIA, "puesto_tacos_blanco" to TAQUERIA, "puesto_tortas" to TAQUERIA,
            "puesto_jugos" to PUESTERO, "puesto_dulces" to PUESTERO, "puesto_flores" to PUESTERO, "puesto_juguetes" to PUESTERO, "puesto_mascaras" to PUESTERO,
            "puesto_fundas" to PUESTERO, "puesto_frutas" to PUESTERO, "puesto_ropa" to listOf(Oficio(-1.65f, 0.1f, -90f, Pose3d.ATENDER, MARCHANTES), Oficio(0.5f, 1.2f, 180f, Pose3d.QUIETO, CLIENTES, 0.4f)),
            "carrito_elotes" to CARRITERO, "carrito_camotes" to CARRITERO, "carrito_hot_dogs" to CARRITERO, "carrito_paletas" to listOf(Oficio(-1.12f, 0f, -90f, Pose3d.ATENDER, MARCHANTES)),
            "puesto_elotes" to listOf(Oficio(1.32f, 0f, 90f, Pose3d.ATENDER, MARCHANTES)),
            "puesto_tamales" to listOf(Oficio(-0.25f, -0.62f, 0f, Pose3d.ATENDER, MARCHANTES)),
            "carrito_helados" to listOf(Oficio(-1.55f, 0f, -90f, Pose3d.ATENDER, MARCHANTES)),
            "puesto_periodicos" to listOf(Oficio(0.3f, 0.98f, 180f, Pose3d.QUIETO, CLIENTES, 0.7f)),
            "puesto_tianguis" to listOf(Oficio(0.5f, -0.5f, 0f, Pose3d.ATENDER, MARCHANTES), Oficio(-0.6f, 1.55f, 180f, Pose3d.QUIETO, CLIENTES, 0.3f)),
            "globero" to listOf(Oficio(0.5f, 0.05f, 0f, Pose3d.QUIETO, listOf("abuelo", "vendedor"))),
            "organillo" to listOf(Oficio(0.05f, -0.42f, 0f, Pose3d.ATENDER, listOf("abuelo"))),
            "parabus" to listOf(
                Oficio(0.75f, 0.35f, 0f, Pose3d.QUIETO, CLIENTES, 0.6f), Oficio(-1.1f, 0.5f, 12f, Pose3d.TELEFONO, CLIENTES, 0.5f),
            ),
            "telefono" to LLAMADA, "telefono_verde" to LLAMADA,
            // La cadera de los personajes está a 0.88 m y el asiento a 0.45.
            "banca" to DESCANSO, "banca_herreria" to DESCANSO,
            "mesa_plastico" to listOf(Oficio(0f, 0.72f, 180f, Pose3d.SENTADO, CLIENTES, 0.7f, -0.36f), Oficio(0f, -0.72f, 0f, Pose3d.SENTADO, CLIENTES, 0.5f, -0.36f)),
        )
        const val HOLGURA = 0.9f
    }
}
