package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CampusFootprint
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.DAY_NIGHT_CYCLE_MS
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.currentGameHour
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Un cielo pintado recién leído; sin [imagen] si falló. */
internal class CieloLeido(val nombre: String, val imagen: Imagen3d?)

/** Malla de una zona de ciudad ya calculada, esperando a que el hilo de dibujo la suba. */
internal class ZonaLista(val version: Int, val ix: Int, val iz: Int, val malla: MallaLista, val revision: Int = 0)

/**
 * Dueño del mundo 3D: archivos, plano de la ciudad, mallas en segundo plano y cámara. Lo crea el ViewModel (sobrevive a
 * giros de pantalla y a entrar y salir de interiores); el renderer solo lo lee.
 */
class Motor3d(contexto: Context) {
    private val ajustes = contexto.applicationContext.getSharedPreferences("mundo3d", Context.MODE_PRIVATE)
    /** Empieza según la memoria y los núcleos; si el teléfono no llega al ritmo, baja sola (ver [medido]). De fuera solo la cambia el escenario de depuración. */
    @Volatile var calidad: Calidad3d = calidadInicial(contexto)
        internal set(v) {
            field = v
            if (recursos != null && v.reduccion != reduccionLeida) alcance.launch { releerTexturas() }
        }
    /** Cuántas veces más chicas se leyeron las texturas que hay en memoria. */
    @Volatile private var reduccionLeida = 0
    /** Sube cada vez que las texturas del mundo cambian de medida. */
    @Volatile internal var versionTexturas = 0
        private set

    /** Solo para comparar en pruebas: si no es 0, manda sobre las líneas de la calidad. */
    @Volatile var lineasPrueba = 0
    val lineas: Int get() = if (lineasPrueba > 0) lineasPrueba else calidad.lineas
    /** La vista elegida se recuerda entre partidas. */
    val camara = Camara3d().apply { vista = Vista3d.entries.firstOrNull { it.name == ajustes.getString(VISTA, null) } ?: Vista3d.TERCERA }
    val escena = Escena3d()
    val ambiente = Ambiente3d()
    internal val sonido = Sonido3d(contexto)

    @Volatile var recursos: Recursos3d? = null
        private set
    @Volatile var mundo: Mundo3d? = null
        private set
    /** Sube con cada mundo nuevo: las mallas de una versión vieja se descartan. */
    @Volatile var version = 0
        private set
    /** 0..1 para la pantalla de carga. */
    @Volatile var avance = 0f
        private set
    @Volatile internal var atlas: Imagen3d? = null
    @Volatile internal var texFachadas: Imagen3d? = null
    /** De paso, por su reducción: el renderer la toma, la sube y suelta su memoria (32 MB en calidad alta). Si pierde su contexto la vuelve a pedir. */
    private val objetos = DePaso<Int, Imagen3d>({ Texturas3d.leer(AtlasPs1.RUTA_OBJETOS, it) }) { it.mapa.recycle() }
    @Volatile internal var texPersonajes: Imagen3d? = null
    /** La de las 81 personas nuevas. Se queda en memoria (8 MB en ALTA, 2 en las demás): al salir de un interior sube en el primer cuadro y nadie cambia de modelo a la vista. */
    @Volatile internal var texGente: Imagen3d? = null
    /** Cerros y ciudad del horizonte. */
    @Volatile internal var texCielo: Imagen3d? = null
    /** Sube si hubo que volver al cielo de respaldo. */
    @Volatile internal var versionCielo = 0
        private set
    /** También de paso, como la de objetos: rótulos y señales, y el cielo por su nombre y su reducción. */
    private val letreros = DePaso<Int, Imagen3d>({ Texturas3d.leer(AtlasPs1.RUTA_LETREROS, it, ligera = true) }) { it.mapa.recycle() }
    private val barrio = DePaso<Int, Imagen3d>({ Texturas3d.leer(AtlasPs1.RUTA_BARRIO, it) }) { it.mapa.recycle() }
    /** La imagen propia del campus en el que se está: solo una a la vez. */
    private val campus = DePaso<Pair<String, Int>, Imagen3d>({ Texturas3d.leer(it.first, it.second) }) { it.mapa.recycle() }
    private val cielos = DePaso<Pair<String, Int>, CieloLeido>({ CieloLeido(it.first, Texturas3d.leer(Cielos3d.ruta(it.first), it.second)) }) { it.imagen?.mapa?.recycle() }
    /** Faltó memoria y se soltó lo que esperaba a subirse: el renderer lo vuelve a pedir con [reponerTexturas]. */
    @Volatile internal var reponer = false
        private set
    @Volatile private var faltanObjetos = false
    @Volatile private var faltanLetreros = false
    @Volatile private var faltaBarrio = false
    private val aplicacion = contexto.applicationContext
    private val memoria = object : ComponentCallbacks2 {
        override fun onConfigurationChanged(newConfig: Configuration) = Unit
        @Deprecated("Lo pide la interfaz")
        override fun onLowMemory() = soltarPendientes()
        override fun onTrimMemory(level: Int) { @Suppress("DEPRECATION") if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) soltarPendientes() }
    }
    init { aplicacion.registerComponentCallbacks(memoria) }

    /** Fotogramas por segundo medidos en el hilo de dibujo. */
    @Volatile var fps = 0
        private set
    /** ¿La calidad ya había bajado sola en otra partida de esta semana? */
    private val cayoAntes = System.currentTimeMillis() < ajustes.getLong(CAIDA_HASTA, 0L)
    private var segundosLentos = 0
    private var segundosDeGracia = GRACIA

    /** Hora fija para depurar (0..24); negativa = la del juego. */
    @Volatile var horaFija = -1f

    /** La hora del juego con sus minutos, para que el sol y sus sombras se muevan parejo y no de hora en hora. [hora] es la que manda. */
    internal fun horaSeguida(hora: Int): Float {
        if (horaFija >= 0f) return horaFija
        val h = currentGameHour().toFloat()
        // El estado se entera del cambio de hora un momento después que el reloj: ese rato se sigue al reloj.
        return if ((h - hora + 24.2f) % 24f < 1.4f) h else hora.toFloat()
    }

    /** Clima fijo para depurar; null = el del juego. */
    @Volatile var climaFijo: Weather? = null

    internal val listas = ConcurrentLinkedQueue<ZonaLista>()
    private val pedidas = ConcurrentHashMap.newKeySet<Long>()
    private val hilos = Executors.newFixedThreadPool(if (calidad == Calidad3d.BAJA) 1 else 2) { r ->
        Thread(r, "mundo3d").apply { priority = Thread.NORM_PRIORITY - 1; isDaemon = true }
    }
    private val alcance = CoroutineScope(SupervisorJob() + hilos.asCoroutineDispatcher())
    private val armando = AtomicBoolean(false)
    private var redArmada: List<MapWay>? = null
    private var huellasArmadas: List<CampusFootprint>? = null
    private var centroX = 0f; private var centroZ = 0f

    fun cambiarVista(v: Vista3d) {
        camara.cambiarVista(v)
        ajustes.edit().putString(VISTA, v.name).apply()
    }

    /** Una vez por segundo, desde el hilo de dibujo. Tras cambiar de ciudad se perdonan unos segundos mientras sube mallas. */
    internal fun medido(cuadros: Int) {
        fps = cuadros
        if (segundosDeGracia > 0) { segundosDeGracia--; return }
        segundosLentos = if (cuadros < calidad.fpsMinimo) segundosLentos + 1 else 0
        if (segundosLentos < LENTO) return
        Log.i(ETIQUETA, "Solo $cuadros fps en $calidad: baja a ${calidad.menor()}")
        calidad = calidad.menor(); segundosLentos = 0; segundosDeGracia = GRACIA
        // Una caída suelta (recién instalado, el teléfono ocupado) vale solo para esta partida. Si ya había pasado en otra, se recuerda
        // unos días para no repetir los tirones en cada arranque; luego se le da otra oportunidad.
        val hasta = System.currentTimeMillis() + SEMANA_MS
        ajustes.edit().putLong(CAIDA_HASTA, hasta).apply { if (cayoAntes) putString(CALIDAD, calidad.name).putLong(CALIDAD_HASTA, hasta) }.apply()
    }

    private fun calidadInicial(c: Context): Calidad3d {
        val porEquipo = calidadDe(c)
        if (System.currentTimeMillis() > ajustes.getLong(CALIDAD_HASTA, 0L)) return porEquipo
        val medida = Calidad3d.entries.firstOrNull { it.name == ajustes.getString(CALIDAD, null) } ?: return porEquipo
        return minOf(porEquipo, medida)
    }

    /** Lee los archivos (una sola vez). Bloqueante. */
    @Synchronized fun cargarRecursos(): Recursos3d {
        recursos?.let { return it }
        val t = System.currentTimeMillis()
        val entre = calidad.reduccion
        val r = runBlocking(Dispatchers.Default) {
            val a = async { Texturas3d.leer(AtlasPs1.RUTA, entre) }
            val f = async { Texturas3d.leer(AtlasPs1.RUTA_FACHADAS, entre) }
            val o = async { objetos.traer(entre) }
            val p = async { Texturas3d.leer(AtlasPs1.RUTA_PERSONAJES, if (entre > 2) 2 else 1) }
            val c = async { Texturas3d.leer(Cielos3d.RUTA_FRANJA, 1) ?: Texturas3d.leer(AtlasPs1.RUTA_CIELO, 1) }
            val l = async { letreros.traer(deLetreros(entre)) }
            val b = async { barrio.traer(deBarrio(entre)) }
            val g = async { Texturas3d.leer(AtlasPs1.RUTA_GENTE, reduccionGente(entre), ligera = true) }
            Recursos3d.cargar().also {
                avance = 0.25f
                texFachadas = f.await(); atlas = a.await(); texPersonajes = p.await(); texGente = g.await(); texCielo = c.await(); o.await(); l.await(); b.await()
            }
        }
        avance = 0.4f
        reduccionLeida = entre
        recursos = r
        Log.i(ETIQUETA, "Recursos en ${System.currentTimeMillis() - t} ms; calidad $calidad, textura de ${atlas?.mapa?.width ?: 0}; campus ${r.campus.size}; kit ${r.kit?.cabecera?.modelos?.size ?: 0}")
        sonido.cargar()
        return r
    }

    /** Al cambiar de calidad: el mundo se lee a su nueva medida y el renderer la sube en su siguiente cuadro. */
    @Synchronized private fun releerTexturas() {
        val entre = calidad.reduccion; val antes = reduccionLeida
        if (entre == antes) return
        val a = Texturas3d.leer(AtlasPs1.RUTA, entre) ?: return
        val f = Texturas3d.leer(AtlasPs1.RUTA_FACHADAS, entre) ?: return
        if (reduccionGente(entre) != reduccionGente(reduccionLeida)) Texturas3d.leer(AtlasPs1.RUTA_GENTE, reduccionGente(entre), ligera = true)?.let { texGente = it }
        atlas = a; texFachadas = f; reduccionLeida = entre; versionTexturas++
        objetos.traer(entre)
        if (deLetreros(entre) != deLetreros(antes)) letreros.traer(deLetreros(entre))
        if (deBarrio(entre) != deBarrio(antes)) barrio.traer(deBarrio(entre))
        Log.i(ETIQUETA, "Texturas de ${a.mapa.width} para calidad $calidad")
    }

    /** ALTA lee la gente completa (10,7 MB en la tarjeta); MEDIA y BAJA, a la mitad (2,7 MB): más chica se pierden las caras. */
    private fun reduccionGente(entre: Int): Int = minOf(entre, 2)

    /** La textura de objetos recién leída, una sola vez; quien la toma recicla su mapa de bits. */
    internal fun tomarObjetos(): Imagen3d? = objetos.tomar()

    /** El contexto de dibujo es nuevo: la textura de objetos se perdió con el anterior y se lee otra vez en segundo plano. */
    internal fun pedirObjetos() {
        val entre = reduccionLeida
        if (recursos != null && objetos.anotar(entre)) alcance.launch { leerObjetos(entre) }
    }

    /** Espera a que termine [releerTexturas]: dos texturas grandes abiertas a la vez son demasiado para un teléfono chico. */
    @Synchronized private fun leerObjetos(entre: Int) = objetos.cumplir(entre)

    /** La hoja de rótulos ya mide la mitad, así que solo BAJA la reduce (1,3 MB en la tarjeta; las demás, 5,3). */
    private fun deLetreros(reduccion: Int): Int = maxOf(1, reduccion / 2)

    internal fun tomarLetreros(): Imagen3d? = letreros.tomar()

    internal fun pedirLetreros() {
        val entre = deLetreros(reduccionLeida)
        if (recursos != null && letreros.anotar(entre)) alcance.launch { letreros.cumplir(entre) }
    }

    /** La de barrio mide 2048 x 2048 (21 MB en la tarjeta): completa solo en ALTA, las demás a 1024 (5,3). */
    private fun deBarrio(reduccion: Int): Int = minOf(reduccion, 2)

    internal fun tomarBarrio(): Imagen3d? = barrio.tomar()

    internal fun pedirBarrio() {
        val entre = deBarrio(reduccionLeida)
        if (recursos != null && barrio.anotar(entre)) alcance.launch { barrio.cumplir(entre) }
    }

    /** 1024 x 2048 con transparencia (11 MB en la tarjeta); BAJA la lee a la mitad (2,7). */
    internal val reduccionCampus: Int get() = if (calidad == Calidad3d.BAJA) 2 else 1

    internal fun pedirCampus(hoja: Pair<String, Int>) { if (campus.anotar(hoja)) alcance.launch { campus.cumplir(hoja) } }

    internal fun tomarCampus(): Imagen3d? = campus.tomar()

    /** Día de juego para escoger el cielo: el mismo de 8 a 8, y por eso la misma elección si se sale y se vuelve a entrar. */
    internal fun diaDeJuego(): Long { val t = System.currentTimeMillis(); return Cielos3d.dia(t, currentGameHour(t), DAY_NIGHT_CYCLE_MS) }

    /** Cuántas veces más chico se lee el cielo pintado. En BAJA, a la mitad: son 240 líneas. */
    internal val reduccionCielo: Int get() = if (calidad == Calidad3d.BAJA) 2 else 1

    /** Lee un cielo pintado en segundo plano; el renderer lo recoge con [tomarCielo]. */
    internal fun pedirCielo(nombre: String) {
        val cual = nombre to reduccionCielo
        if (cielos.anotar(cual)) alcance.launch { cielos.cumplir(cual) }
    }

    internal fun tomarCielo(): CieloLeido? = cielos.tomar()

    /** No hay cielo pintado: vuelve el de siempre, con sus nubes en la franja. */
    internal fun cieloDeRespaldo() {
        alcance.launch { Texturas3d.leer(AtlasPs1.RUTA_CIELO, 1)?.let { texCielo = it; versionCielo++ } }
    }

    /** Falta memoria: lo leído que todavía no sube a la tarjeta se suelta y se vuelve a leer cuando haga falta. */
    private fun soltarPendientes() {
        if (objetos.vaciar()) faltanObjetos = true
        if (letreros.vaciar()) faltanLetreros = true
        if (barrio.vaciar()) faltaBarrio = true
        cielos.vaciar(); campus.vaciar()
        reponer = true
    }

    /** Solo lo que se soltó: lo que viene en camino llega solo. El cielo lo vuelve a pedir su relevo. */
    internal fun reponerTexturas() {
        reponer = false
        if (faltanObjetos) { faltanObjetos = false; pedirObjetos() }
        if (faltanLetreros) { faltanLetreros = false; pedirLetreros() }
        if (faltaBarrio) { faltaBarrio = false; pedirBarrio() }
    }

    /** Pone al día lo que se oye. Lo llama la superficie unas diez veces por segundo, en el hilo de dibujo. */
    internal fun sonar(e: WorldMapState) { if (mundo != null) sonido.tick(e, escena, camara.yaw, mundo, camara.vista == Vista3d.PRIMERA) }

    /**
     * Vuelve a armar el plano de la ciudad si cambió la red de calles o el jugador se alejó del centro. No bloquea.
     */
    fun asegurar(donde: GeoPoint, red: List<MapWay>, huellas: List<CampusFootprint>) {
        if (red.isEmpty()) return
        val m = mundo
        if (m != null && red === redArmada) {
            val dx = m.proy.x(donde.longitude) - centroX; val dz = m.proy.z(donde.latitude) - centroZ
            val d2 = dx * dx + dz * dz
            if (d2 < REARMAR * REARMAR && (huellas === huellasArmadas || !valenLaPena(donde, huellas, d2))) return
        }
        if (!armando.compareAndSet(false, true)) return
        alcance.launch {
            try {
                val r = cargarRecursos()
                val t = System.currentTimeMillis()
                val nuevo = r.mundo(donde, red, huellas, mundo?.proy)
                centroX = nuevo.proy.x(donde.longitude); centroZ = nuevo.proy.z(donde.latitude)
                redArmada = red; huellasArmadas = huellas
                pedidas.clear(); revisiones.clear()
                mundo = nuevo; version++; segundosDeGracia = GRACIA
                avance = 0.6f
                Log.i(ETIQUETA, "Mundo ${version}: ${nuevo.plan.calles.size} calles, ${nuevo.plan.nLotes} lotes, ${nuevo.campus.size} campus en ${System.currentTimeMillis() - t} ms")
                precargar(nuevo, centroX, centroZ)
            } catch (e: Exception) {
                Log.e(ETIQUETA, "No se pudo armar el mundo 3D", e)
            } finally {
                armando.set(false)
            }
        }
    }

    /**
     * Llegaron otros edificios de internet (pasa cada 220 m): dentro de una zona incluida no se usan, y afuera solo se
     * vuelve a planear por ellos la primera vez o ya con cierta distancia.
     */
    private fun valenLaPena(donde: GeoPoint, huellas: List<CampusFootprint>, d2: Float): Boolean {
        if (PaqueteCalles.en(donde.latitude, donde.longitude) != null) return false
        return d2 > REARMAR * REARMAR / 4f || huellas.size > 2 * (huellasArmadas?.size ?: 0)
    }

    /** ¿Ya hay ciudad lista alrededor de este punto? */
    fun listoEn(donde: GeoPoint): Boolean {
        val m = mundo ?: return false
        if (armando.get() || avance < 1f) return false
        val dx = m.proy.x(donde.longitude) - centroX; val dz = m.proy.z(donde.latitude) - centroZ
        return dx * dx + dz * dz < REARMAR * REARMAR
    }

    /** Zonas alrededor del jugador, para que al abrir ya haya ciudad. */
    private fun precargar(m: Mundo3d, x: Float, z: Float) {
        val cx = CiudadPlan.indice(x); val cz = CiudadPlan.indice(z)
        var hechas = 0
        for (r in 0..1) for (i in -r..r) for (j in -r..r) {
            if (maxOf(kotlin.math.abs(i), kotlin.math.abs(j)) != r) continue
            if (pedidas.add(RejillaCalles.clave(cx + i, cz + j))) listas.add(ZonaLista(version, cx + i, cz + j, m.zonaCiudad(cx + i, cz + j)))
            avance = 0.6f + 0.4f * ++hechas / 9f
        }
        avance = 1f
    }

    /** Pide la malla de una zona; el renderer la recoge en [listas]. */
    internal fun pedir(ix: Int, iz: Int) {
        val m = mundo ?: return
        val v = version
        if (!pedidas.add(RejillaCalles.clave(ix, iz))) return
        alcance.launch {
            if (v != version) return@launch
            val r = revision(ix, iz)
            try { listas.add(ZonaLista(v, ix, iz, m.zonaCiudad(ix, iz), r)) } catch (e: Exception) { Log.e(ETIQUETA, "Zona $ix,$iz", e) }
        }
    }

    // ── Lo que tumban los coches ────────────────────────────────────────────
    private class Tirado(val objeto: Objeto3d, val cuando: Long)

    /** Solo lo toca el hilo del juego. */
    private val tirados = ArrayList<Tirado>()
    private var versionTirados = -1
    private val revisiones = ConcurrentHashMap<Long, Int>()

    /** Cuántas veces se ha rehecho esta zona: una malla más vieja que eso se descarta. */
    internal fun revision(ix: Int, iz: Int): Int = revisiones[RejillaCalles.clave(ix, iz)] ?: 0

    private fun rehacer(m: Mundo3d, ix: Int, iz: Int) {
        val v = version
        val r = revision(ix, iz) + 1
        revisiones[RejillaCalles.clave(ix, iz)] = r
        alcance.launch {
            if (v != version || r < revision(ix, iz)) return@launch
            try { listas.add(ZonaLista(v, ix, iz, m.zonaCiudad(ix, iz), r)) } catch (e: Exception) { Log.e(ETIQUETA, "Zona $ix,$iz", e) }
        }
    }

    /**
     * Un coche de [ancho] × [largo] metros pasa por (x, z) a [vel] m/s: lo que se pueda tumbar sale volando. Devuelve qué
     * fracción de su velocidad conserva.
     */
    fun derribar(m: Mundo3d, x: Float, z: Float, rumbo: Float, ancho: Float, largo: Float, vel: Float): Float {
        var queda = 1f
        if (versionTirados != version) { tirados.clear(); versionTirados = version }
        m.plan.derribar(x, z, rumbo, ancho / 2f, largo / 2f + 0.2f) { o ->
            val frena = Bultos3d.DERRIBABLES[o.modelo] ?: 1f
            queda *= frena
            tirados.add(Tirado(o, System.currentTimeMillis()))
            volar(o, x, z, rumbo, vel, if (frena < 0.85f) 0.55f else 1f)
            rehacer(m, CiudadPlan.indice(o.x), CiudadPlan.indice(o.z))
        }
        return queda
    }

    private fun volar(o: Objeto3d, x: Float, z: Float, rumbo: Float, vel: Float, ligereza: Float) {
        val p = recursos?.modelo(o.dibujo)?.parte ?: return
        val alto = p.max[1] * o.k; val grueso = minOf((p.max[0] - p.min[0]) / 2f, (p.max[2] - p.min[2]) / 2f, p.max[1] / 2f) * o.k
        val fx = kotlin.math.sin(rumbo); val fz = -kotlin.math.cos(rumbo); val v = vel * 0.95f * ligereza
        val lado = if ((o.z - z) * fx - (o.x - x) * fz < 0f) -1f else 1f; val abre = (1f + kotlin.math.abs(vel) * 0.12f) * ligereza
        escena.volar(Resto3d(o.dibujo, alto, grueso, o.k, o.x, o.y, o.z, o.rumbo).also {
            it.vx = fx * v - fz * lado * abre; it.vz = fz * v + fx * lado * abre
            it.vy = (2.4f + kotlin.math.abs(vel) * 0.24f) * ligereza; it.vGiro = (3f + kotlin.math.abs(vel) * 0.45f) * lado * ligereza
        })
    }

    /** Lo tumbado se vuelve a levantar cuando ya pasó un rato y el jugador anda lejos. */
    fun levantar(m: Mundo3d, x: Float, z: Float) {
        if (tirados.isEmpty() || versionTirados != version) return
        val ahora = System.currentTimeMillis()
        val i = tirados.iterator()
        while (i.hasNext()) {
            val t = i.next(); val o = t.objeto
            if (ahora - t.cuando < LEVANTAR_MS || (o.x - x) * (o.x - x) + (o.z - z) * (o.z - z) < LEVANTAR_LEJOS * LEVANTAR_LEJOS) continue
            o.tumbar(false); i.remove()
            rehacer(m, CiudadPlan.indice(o.x), CiudadPlan.indice(o.z))
        }
    }

    /** El renderer soltó la zona (quedó lejos o se perdió el contexto): se puede volver a pedir. */
    internal fun soltar(ix: Int, iz: Int) { pedidas.remove(RejillaCalles.clave(ix, iz)) }

    /** Contexto nuevo: se repite todo menos lo que ya está calculado para este mundo y espera a subirse. */
    internal fun soltarTodas() {
        val v = version
        listas.removeAll { it.version != v }
        pedidas.clear()
        listas.forEach { pedidas.add(RejillaCalles.clave(it.ix, it.iz)) }
    }

    fun cerrar() { aplicacion.unregisterComponentCallbacks(memoria); alcance.cancel(); hilos.shutdown(); sonido.cerrar() }

    companion object {
        private const val ETIQUETA = "Mundo3d"
        private const val VISTA = "vista"
        private const val CALIDAD = "calidad"
        private const val CALIDAD_HASTA = "calidad_hasta"
        private const val CAIDA_HASTA = "caida_hasta"
        private const val SEMANA_MS = 7 * 24 * 3600 * 1000L
        /** Metros que se puede alejar el jugador antes de volver a planear la ciudad. */
        private const val REARMAR = 520f
        private const val LEVANTAR_MS = 40_000L
        private const val LEVANTAR_LEJOS = 130f
        /** Segundos seguidos por debajo del mínimo para bajar la calidad, y los que se perdonan tras una carga. */
        private const val LENTO = 5
        private const val GRACIA = 8

        private fun calidadDe(c: Context): Calidad3d {
            val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val i = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
            return Calidad3d.paraEquipo(i.totalMem / (1024 * 1024), Runtime.getRuntime().availableProcessors(), am.isLowRamDevice)
        }
    }
}
