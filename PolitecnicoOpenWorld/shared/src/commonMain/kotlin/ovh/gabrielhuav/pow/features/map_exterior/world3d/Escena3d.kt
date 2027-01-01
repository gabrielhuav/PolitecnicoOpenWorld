package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.concurrent.Volatile
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.CarVariantRules
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.map.WagonVariant
import ovh.gabrielhuav.pow.domain.models.survival.DayRules
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerAction
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerSkin
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import ovh.gabrielhuav.pow.platform.concurrencia.PowListaConcurrente
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class ClaseActor { PERSONA, GATO, COCHE }

/**
 * Algo que se mueve en la escena. El ViewModel manda posiciones cada 33–100 ms; aquí se estima su velocidad y se
 * dibuja un movimiento continuo a los fps de la pantalla.
 */
class Actor3d(val id: String, var clase: ClaseActor) {
    var modelo = ""
    /** Malla ya resuelta por el renderer (evita buscar por nombre en cada cuadro). */
    var recurso: Any? = null
    var recursoDe = ""
    var x = 0f; var y = 0f; var z = 0f
    var rumbo = 0f
    /** Metros por segundo, con signo en coches (negativo = reversa). */
    var velocidad = 0f
    var pose = Pose3d.QUIETO
    var avance = 0f
    var fase = 0f
    var rueda = 0f; var cabeceo = 0f; var balanceo = 0f
    var color = 0xFFFFFF
    var torreta = false
    var frenando = false
    /** Luz de farol que le llega (0..1); se recalcula cada pocos cuadros. */
    var farol = 0f

    internal var lat = Double.NaN; internal var lon = Double.NaN
    internal var tx = 0f; internal var tz = 0f; internal var vx = 0f; internal var vz = 0f
    internal var edad = 0f
    internal var visto = 0
    /** Cómo se ve esta persona mientras exista; ver [ReglasGente]. */
    internal var traje: Traje? = null
    internal var poseDesde = 0f
    internal var velAntes = 0f; internal var rumboAntes = 0f
    internal var nuevo = true
    /** Cuánto se hizo a un lado para rodear un bulto, y ese corrimiento en x, z (solo afecta al dibujo). */
    private var corre = 0f; private var rx = 0f; private var rz = 0f
    /** Segundo en que un vecino salió huyendo (negativo = tranquilo) y hacia dónde va. */
    internal var huye = -1f; internal var hx = 0f; internal var hz = 0f
    internal var atropellado = false

    /** Registra una posición del juego (metros locales) si cambió. */
    internal fun muestra(la: Double, lo: Double, nx: Float, nz: Float) {
        if (la == lat && lo == lon) return
        val dx = nx - tx; val dz = nz - tz
        if (nuevo || dx * dx + dz * dz > SALTO * SALTO) {
            x = nx; z = nz; vx = 0f; vz = 0f; nuevo = false; corre = 0f; rx = 0f; rz = 0f
        } else {
            val t = edad.coerceIn(0.03f, 0.35f)
            vx += (dx / t - vx) * 0.5f; vz += (dz / t - vz) * 0.5f
        }
        lat = la; lon = lo; tx = nx; tz = nz; edad = 0f
    }

    /** Avanza la posición dibujada hacia la del juego. */
    internal fun mover(dt: Float, tau: Float) {
        x -= rx; z -= rz; rx = 0f; rz = 0f
        edad += dt
        // Sin muestras nuevas: ya se detuvo.
        if (edad > 0.28f) { val k = 1f - suavizado(dt, 0.07f); vx *= k; vz *= k }
        val adelanto = min(edad, 0.16f)
        val mx = tx + vx * adelanto; val mz = tz + vz * adelanto
        x += vx * dt; z += vz * dt
        val k = suavizado(dt, tau)
        x += (mx - x) * k; z += (mz - z) * k
    }

    /** Quien camina hacia un poste, un árbol o un puesto se hace a un lado. */
    internal fun rodear(bultos: Bultos3d, dt: Float) {
        val dx = sin(rumbo); val dz = -cos(rumbo)
        corre += (bultos.rodeo(x, z, dx, dz) - corre) * suavizado(dt, 0.1f)
        if (abs(corre) < 0.01f) return
        rx = -dz * corre; rz = dx * corre
        x += rx; z += rz
    }

    internal fun girarA(r: Float, dt: Float, tau: Float) { rumbo = normalizarAngulo(rumbo + normalizarAngulo(r - rumbo) * suavizado(dt, tau)) }

    internal fun ponerPose(p: Pose3d, t: Float) { if (p != pose) { pose = p; poseDesde = t } }

    companion object { private const val SALTO = 14f }
}

/** El modelo que le tocó a alguien ([elegido]) y el que usa si ese no está cargado ([deAntes]). [tipo] = qué era al elegirlo: un peatón puede volverse zombi. */
internal class Traje(val tipo: NpcType, val elegido: String, val deAntes: String) {
    /** Última revisión en que su dueño seguía existiendo. */
    var visto = 0
}

/** Algo que un coche mandó a volar: sube, da vueltas, rebota y se queda tirado unos segundos. */
class Resto3d(val modelo: String, val alto: Float, val grueso: Float, val k: Float, var x: Float, var y: Float, var z: Float, val rumbo: Float) {
    var vx = 0f; var vy = 0f; var vz = 0f
    var giro = 0f; var vGiro = 0f
    internal var edad = 0f
    /** Falso en los parpadeos del final. */
    var visible = true
        internal set
    /** Altura de dibujo: acostado apoya de lado, no de punta. */
    val yDibujo: Float get() = y - (alto / 2f - grueso) * abs(sin(giro))
}

/** Traduce el [WorldMapState] a actores 3D interpolados. Vive en el hilo que dibuja. */
class Escena3d {
    val restos = ArrayList<Resto3d>(12)
    /** Cuánta gente de la calle ha atropellado el jugador. Lo escribe el dibujo y lo lee el juego, que sube la búsqueda. */
    @Volatile var atropellos = 0
        private set
    private val nuevos = PowListaConcurrente<Resto3d>()
    val actores = ArrayList<Actor3d>(96)
    private val porId = HashMap<String, Actor3d>(128)
    val jugador = Actor3d("jugador", ClaseActor.PERSONA)
    val coche = Actor3d("coche", ClaseActor.COCHE)
    private val companero = Actor3d("prankedy", ClaseActor.PERSONA)
    val seguido = Seguido3d()
    var tiempo = 0f
        private set
    private var cuadro = 0
    /** Giro del volante para la cámara de primera persona (radianes). */
    var volante = 0f
        private set
    /** Segundo en que empezó el salto; negativo = en el suelo. */
    var saltoDesde = -1f

    fun saltar() { if (saltoDesde < 0f) saltoDesde = tiempo }

    // Vecinos: quienes atienden, bailan o pasean. No existen para el juego; se eligen los más cercanos unas veces por segundo.
    private val cercanos = arrayOfNulls<Vecino3d>(TOPE_VECINOS)
    private val distancias = FloatArray(TOPE_VECINOS)
    private var nCercanos = 0
    private val deVecino = HashMap<Vecino3d, Actor3d>()

    /**
     * Modelos que se pueden dibujar. Lo pone el renderer cuando tiene `gente.p3d` y su textura en la tarjeta gráfica: mientras esté vacío
     * cada quien usa el modelo de antes, sin olvidar el que le tocó.
     */
    var disponibles: Set<String> = emptySet()
    // El modelo se recuerda aparte del actor, que se borra al salir de la vista: quien vuelve a verse viste igual.
    private val trajes = HashMap<String, Traje>(128)
    private val trajesVecinos = HashMap<Long, Traje>()
    private var revision = 0
    private var hora = -1
    private var diaDesde = 0L
    private var finDeSemana = false

    /** Desde el hilo del juego: algo salió volando. Lo recoge el siguiente cuadro. */
    fun volar(r: Resto3d) { nuevos.add(r) }

    private fun restos(mundo: Mundo3d, dt: Float) {
        if (!nuevos.isEmpty()) restos.addAll(nuevos.drenar())
        while (restos.size > TOPE_RESTOS) restos.removeAt(0)
        var i = 0
        while (i < restos.size) {
            val r = restos[i]
            r.edad += dt
            if (r.edad > SEGUNDOS_RESTO) { restos.removeAt(i); continue }
            r.visible = r.edad < SEGUNDOS_RESTO - 0.8f || (cuadro shr 2) and 1 == 0
            r.vy -= 17f * dt; r.x += r.vx * dt; r.z += r.vz * dt; r.y += r.vy * dt; r.giro += r.vGiro * dt
            val piso = mundo.suelo(r.x, r.z)
            if (r.y <= piso) {
                r.y = piso
                if (r.vy < -2.2f) { r.vy *= -0.34f; r.vx *= 0.6f; r.vz *= 0.6f; r.vGiro *= 0.55f } else {
                    // Ya en el piso: se frena y termina acostado.
                    r.vy = 0f; val f = 1f - suavizado(dt, 0.22f); r.vx *= f; r.vz *= f; r.vGiro *= f
                    val meta = (floor(r.giro / PI.toFloat()) + 0.5f) * PI.toFloat()
                    r.giro += (meta - r.giro) * suavizado(dt, 0.12f)
                }
            }
            i++
        }
    }

    fun reiniciar() {
        restos.clear()
        actores.clear(); porId.clear(); deVecino.clear(); nCercanos = 0
        jugador.nuevo = true; coche.nuevo = true; companero.nuevo = true
    }

    fun actualizar(e: WorldMapState, mundo: Mundo3d, dt: Float, ahoraMs: Long, calidad: Calidad3d) {
        tiempo += dt; cuadro++
        reloj(e.gameHour, ahoraMs)
        jugador(e, mundo, dt)
        actores.clear()
        var personas = 0; var coches = 0
        val r2 = calidad.lejos * calidad.lejos
        val lista = e.npcs
        val cerca2 = calidad.lejosDetalle * calidad.lejosDetalle
        // Tres vueltas para llenar el cupo: quien persigue o amenaza, lo cercano y lo lejano. Una patrulla nunca es invisible.
        for (vuelta in 0..2) for (i in lista.indices) {
            val n = lista[i]
            val urgente = n.type == NpcType.POLICE_CAR || n.type == NpcType.POLICE_COP || n.type == NpcType.ZOMBIE || n.isPoliceSkin
            if (urgente != (vuelta == 0)) continue
            val nx = mundo.proy.x(n.location.longitude); val nz = mundo.proy.z(n.location.latitude)
            val dx = nx - jugador.x; val dz = nz - jugador.z
            val d2 = dx * dx + dz * dz
            if (d2 > r2 || (vuelta == 1 && d2 > cerca2) || (vuelta == 2 && d2 <= cerca2)) continue
            val esCoche = n.type == NpcType.CAR || n.type == NpcType.POLICE_CAR
            if (!urgente && if (esCoche) coches >= calidad.maxCoches else personas >= calidad.maxPersonas) continue
            if (esCoche) coches++ else personas++
            val a = porId.getOrPut(n.id) { Actor3d(n.id, ClaseActor.PERSONA).also { it.fase = (n.id.hashCode() and 1023) * 0.0061f } }
            a.visto = cuadro
            a.muestra(n.location.latitude, n.location.longitude, nx, nz)
            if (esCoche) coche(a, n, dt) else { persona(a, n, mundo, dt, ahoraMs); if (a.clase == ClaseActor.PERSONA && a.pose != Pose3d.CAIDO) a.rodear(mundo.plan.bultos, dt) }
            ambiente(a, mundo)
            actores.add(a)
        }
        companero(e, mundo, dt)
        restos(mundo, dt)
        if (cuadro % 16 == 1) elegirVecinos(mundo, calidad)
        for (i in 0 until nCercanos) vecino(cercanos[i] ?: continue, e, mundo, dt)
        if (cuadro % 120 == 0) { val it = porId.values.iterator(); while (it.hasNext()) if (cuadro - it.next().visto > 120) it.remove() }
        if (cuadro % REVISAR_TRAJES == 0) olvidarTrajes(lista)
    }

    /** El día de la semana solo cambia a medianoche, o si el 3D estuvo cerrado más de un día. */
    private fun reloj(ahora: Int, ahoraMs: Long) {
        if (hora < 0 || ahora < hora || ahoraMs - diaDesde >= DayRules.DAY_MS) { finDeSemana = ReglasGente.esFinDeSemana(ReglasGente.dia(ahoraMs, ahora)); diaDesde = ahoraMs }
        hora = ahora
    }

    /** Suelta el modelo de quien ya no existe. El de un NPC se guarda aunque no se vea: puede volver a acercarse. */
    private fun olvidarTrajes(lista: List<Npc>) {
        revision++
        for (i in lista.indices) trajes[lista[i].id]?.visto = revision
        val n = trajes.values.iterator()
        while (n.hasNext()) if (revision - n.next().visto > 1) n.remove()
        for (a in deVecino.values) if (cuadro - a.visto <= OLVIDAR_VECINO) a.traje?.visto = revision
        val v = trajesVecinos.values.iterator()
        while (v.hasNext()) if (revision - v.next().visto > 1) v.remove()
    }

    private fun lugarDe(mundo: Mundo3d, x: Float, z: Float): LugarGente {
        if (mundo.enCampus(x, z) != null) return LugarGente.CAMPUS
        if (mundo.plan.plazas.any { (it[0] - x) * (it[0] - x) + (it[1] - z) * (it[1] - z) < RADIO_PLAZA * RADIO_PLAZA }) return LugarGente.PLAZA
        // Todos los parques y no solo los de las zonas de junto: uno grande se guarda nada más en la de su centro.
        if (mundo.plan.huellas.any { it.clase == ClaseHuella.PARQUE && dentroPoligono(it.p, x, z) }) return LugarGente.PLAZA
        val calle = mundo.plan.rejilla.calleEn(x, z)
        return if (calle >= 0 && mundo.plan.calles[calle].tipo == TipoCalle.AVENIDA) LugarGente.AVENIDA else LugarGente.CALLE
    }

    private fun momento() = ReglasGente.momento(hora, finDeSemana)

    /** El modelo que se dibuja: el que le tocó si está cargado. Se llama en cada cuadro y no crea nada. */
    private fun modeloDe(t: Traje): String = if (t.elegido in disponibles) t.elegido else t.deAntes

    /** Una sola vez por persona, donde se le ve por primera vez (y otra si se vuelve zombi). */
    private fun vestir(a: Actor3d, n: Npc, mundo: Mundo3d, ahora: Long): Traje {
        trajes[n.id]?.let { if (it.tipo == n.type) return it }
        val lugar = lugarDe(mundo, a.tx, a.tz)
        val antes = when (n.type) {
            NpcType.POLICE_COP -> ReglasGente.POLICIA_DE_ANTES
            NpcType.ZOMBIE -> ReglasGente.zombiDeAntes(n.id)
            else -> ReglasGente.deAntes(n.id, lugar == LugarGente.CAMPUS)
        }
        val elegido = when {
            ReglasGente.deGuion(n.id) -> antes
            n.type == NpcType.POLICE_COP -> ReglasGente.policia(n.id)
            n.type == NpcType.ZOMBIE -> ReglasGente.zombi(n.id)
            else -> ReglasGente.peaton(n.id, lugar, momento(), ReglasGente.soloAdulto(n, ahora))
        }
        return Traje(n.type, elegido, antes).also { it.visto = revision; trajes[n.id] = it }
    }

    /** Un vecino es siempre el mismo aunque la ciudad se vuelva a armar a su alrededor: se le reconoce por dónde está. */
    private fun vestirVecino(v: Vecino3d, mundo: Mundo3d): Traje {
        val sitio = ((v.x * 4f).toLong() * 73_856_093L) xor ((v.z * 4f).toLong() * 19_349_663L shl 16) xor (v.rumbo * 10f).toLong()
        return trajesVecinos.getOrPut(sitio) {
            val puesto = puestoQueAtiende(v, mundo)
            val ix = CiudadPlan.indice(v.x); val iz = CiudadPlan.indice(v.z)
            val turno = if (puesto == null) mundo.plan.zona(ix, iz)?.vecinos?.indexOf(v) ?: 0 else 0
            val semilla = if (puesto == null) ix * 7919 + iz else sitio.hashCode()
            Traje(NpcType.PERSON, ReglasGente.vecino(puesto, v.pose, v.vuelta > 0f, lugarDe(mundo, v.x, v.z), momento(), semilla, turno), v.modelo)
        }.also { it.visto = revision }
    }

    /** Modelo del puesto del que [v] es el encargado; `null` si es cliente o no tiene puesto. El encargado es el primero de su gente. */
    private fun puestoQueAtiende(v: Vecino3d, mundo: Mundo3d): String? {
        for (i in CiudadPlan.indice(v.x - JUNTO_AL_PUESTO)..CiudadPlan.indice(v.x + JUNTO_AL_PUESTO)) {
            for (j in CiudadPlan.indice(v.z - JUNTO_AL_PUESTO)..CiudadPlan.indice(v.z + JUNTO_AL_PUESTO)) {
                val o = mundo.plan.zona(i, j)?.objetos?.firstOrNull { it.gente?.firstOrNull() === v } ?: continue
                return o.modelo.takeIf { it in ReglasGente.VENDEDORES }
            }
        }
        return null
    }

    private fun elegirVecinos(mundo: Mundo3d, calidad: Calidad3d) {
        val tope = min(TOPE_VECINOS, calidad.maxPersonas / 2)
        val r = min(calidad.lejosDetalle, ALCANCE_VECINOS); val x = jugador.x; val z = jugador.z
        nCercanos = 0
        for (i in CiudadPlan.indice(x - r)..CiudadPlan.indice(x + r)) for (j in CiudadPlan.indice(z - r)..CiudadPlan.indice(z + r)) {
            val l = mundo.plan.zona(i, j)?.vecinos ?: continue
            for (k in l.indices) {
                val v = l[k]; val d = (v.x - x) * (v.x - x) + (v.z - z) * (v.z - z)
                if (d > r * r || (nCercanos == tope && d >= distancias[tope - 1])) continue
                var p = if (nCercanos < tope) nCercanos++ else tope - 1
                while (p > 0 && distancias[p - 1] > d) { cercanos[p] = cercanos[p - 1]; distancias[p] = distancias[p - 1]; p-- }
                cercanos[p] = v; distancias[p] = d
            }
        }
        val it = deVecino.values.iterator()
        while (it.hasNext()) if (cuadro - it.next().visto > OLVIDAR_VECINO) it.remove()
    }

    private fun vecino(v: Vecino3d, e: WorldMapState, mundo: Mundo3d, dt: Float) {
        val a = deVecino.getOrPut(v) {
            Actor3d("vecino", ClaseActor.PERSONA).also {
                it.traje = vestirVecino(v, mundo); it.x = v.x; it.y = v.y; it.z = v.z; it.rumbo = v.rumbo; it.pose = v.pose
                it.fase = (v.x * 1.7f + v.z * 2.3f) % 6.28f; it.farol = mundo.plan.luzFarol(v.x, v.z); it.tx = v.rumbo
            }
        }
        a.visto = cuadro
        a.traje?.let { a.modelo = modeloDe(it) }
        if (a.huye < 0f && (v.sinPuesto || peligro(a, e))) espantar(a)
        if (a.huye >= 0f) { if (!huir(a, v, dt)) return } else if (v.vuelta > 0f) {
            // `tx` guarda aquí el ángulo de quien camina en círculo.
            a.tx = normalizarAngulo(a.tx + v.paso * dt / v.vuelta)
            a.x = v.x + sin(a.tx) * v.vuelta; a.z = v.z - cos(a.tx) * v.vuelta
            a.rumbo = normalizarAngulo(a.tx + if (v.paso > 0f) MEDIO_PI else -MEDIO_PI)
            a.fase += abs(v.paso) * dt * PASO
            if ((cuadro and 15) == 0) a.farol = mundo.plan.luzFarol(a.x, a.z)
        }
        actores.add(a)
    }

    /** ¿El jugador le echa el coche encima o reparte golpes junto a él? */
    private fun peligro(a: Actor3d, e: WorldMapState): Boolean {
        val dx = a.x - jugador.x; val dz = a.z - jugador.z
        if (!e.isDriving) return e.playerAction == PlayerAction.SPECIAL && dx * dx + dz * dz < 3.4f * 3.4f
        val v = coche.velocidad
        if (abs(v) < 4f) return false
        val s = if (v < 0f) -1f else 1f
        val fx = sin(coche.rumbo) * s; val fz = -cos(coche.rumbo) * s
        return dx * fx + dz * fz in -1f..(4f + abs(v) * 0.9f) && abs(dz * fx - dx * fz) < 2.7f
    }

    private fun espantar(a: Actor3d) {
        val dx = a.x - jugador.x; val dz = a.z - jugador.z
        a.huye = tiempo
        if (seguido.conduciendo) {
            // Se quita del camino del coche por el lado en que ya estaba.
            val fx = sin(coche.rumbo); val fz = -cos(coche.rumbo); val lado = if (dz * fx - dx * fz < 0f) -1f else 1f
            a.hx = -fz * lado; a.hz = fx * lado
        } else { val l = max(0.1f, sqrt(dx * dx + dz * dz)); a.hx = dx / l; a.hz = dz / l }
        a.rumbo = atan2(a.hx, -a.hz)
    }

    /** Corre unos segundos y se pierde de vista; vuelve cuando el jugador ya se alejó. Falso = no se dibuja. */
    private fun huir(a: Actor3d, v: Vecino3d, dt: Float): Boolean {
        val t = tiempo - a.huye
        if (!a.atropellado && t < SEGUNDOS_HUIDA) {
            a.x += a.hx * dt * 5.6f; a.z += a.hz * dt * 5.6f; a.y = v.y.coerceAtLeast(0.1f); a.fase += 5.6f * dt * PASO
            a.ponerPose(Pose3d.HUIR, tiempo)
            if (seguido.conduciendo && abs(coche.velocidad) > 3f) {
                val dx = a.x - jugador.x; val dz = a.z - jugador.z; val fx = sin(coche.rumbo); val fz = -cos(coche.rumbo)
                if (abs(dx * fx + dz * fz) < 2.4f && abs(dz * fx - dx * fz) < 1.05f) {
                    a.atropellado = true; a.huye = tiempo; a.ponerPose(Pose3d.CAIDO, tiempo)
                    if (abs(coche.velocidad) > 7f) atropellos++
                }
            }
        }
        val dura = if (a.atropellado) SEGUNDOS_TIRADO else SEGUNDOS_HUIDA
        a.avance = min(1f, (tiempo - a.poseDesde) / 0.55f)
        // Al final parpadea y desaparece, como en los juegos de la época.
        if (t < dura) return dura - t > 0.7f || (cuadro shr 2) and 1 == 0
        val dx = v.x - jugador.x; val dz = v.z - jugador.z
        if (!v.sinPuesto && t > SEGUNDOS_VUELVE && dx * dx + dz * dz > 30f * 30f) {
            a.huye = -1f; a.atropellado = false; a.x = v.x; a.y = v.y; a.z = v.z; a.rumbo = v.rumbo; a.pose = v.pose
        }
        return false
    }

    private fun ambiente(a: Actor3d, mundo: Mundo3d) {
        if ((cuadro + a.id.hashCode()) and 7 != 0 && a.y != 0f) return
        val meta = mundo.suelo(a.x, a.z)
        a.y = if (a.y == 0f) meta else a.y + (meta - a.y) * 0.6f
        a.farol = mundo.plan.luzFarol(a.x, a.z)
    }

    private fun coche(a: Actor3d, n: Npc, dt: Float) {
        a.clase = ClaseActor.COCHE
        a.mover(dt, 0.14f)
        a.girarA(((n.rotationAngle + 90f) * PI / 180.0).toFloat(), dt, 0.13f)
        val patrulla = n.type == NpcType.POLICE_CAR || n.isPoliceSkin
        a.modelo = if (patrulla) "patrulla" else modeloCoche(n.carModel, n.id)
        a.color = n.carColor and 0xFFFFFF
        a.torreta = n.type == NpcType.POLICE_CAR
        val adelante = a.vx * sin(a.rumbo) - a.vz * cos(a.rumbo)
        rodar(a, adelante, dt)
    }

    private fun rodar(a: Actor3d, velocidad: Float, dt: Float) {
        a.velocidad = velocidad
        a.rueda += velocidad * dt / 0.31f
        val ac = ((velocidad - a.velAntes) / max(dt, 0.004f)).coerceIn(-14f, 14f)
        val giro = (normalizarAngulo(a.rumbo - a.rumboAntes) / max(dt, 0.004f)).coerceIn(-2.5f, 2.5f)
        a.velAntes = velocidad; a.rumboAntes = a.rumbo
        // Al frenar la trompa baja; en curva la carrocería se recarga hacia fuera.
        a.cabeceo += (-ac * 0.0045f - a.cabeceo) * suavizado(dt, 0.14f)
        a.balanceo += ((giro * velocidad * 0.0042f).coerceIn(-0.11f, 0.11f) - a.balanceo) * suavizado(dt, 0.16f)
        a.frenando = ac < -1.6f || abs(velocidad) < 0.15f
    }

    private fun persona(a: Actor3d, n: Npc, mundo: Mundo3d, dt: Float, ahora: Long) {
        a.clase = if (n.type == NpcType.CAT) ClaseActor.GATO else ClaseActor.PERSONA
        a.mover(dt, 0.16f)
        val v = sqrt(a.vx * a.vx + a.vz * a.vz)
        a.velocidad = v
        if (v > 0.25f) a.girarA(atan2(a.vx, -a.vz), dt, 0.16f)
        a.modelo = when {
            n.type == NpcType.CAT -> "gato"
            n.type == NpcType.POLICE_COP && n.policeCanShoot -> "granadero"
            else -> modeloDe(a.traje?.takeIf { it.tipo == n.type } ?: vestir(a, n, mundo, ahora).also { a.traje = it })
        }
        a.fase += v * dt * PASO
        val p = when {
            n.isDying || now(n.downedUntil, ahora) -> Pose3d.CAIDO
            n.type == NpcType.ZOMBIE -> Pose3d.ZOMBI
            now(n.fearUntil, ahora) -> if (v > 0.4f) Pose3d.HUIR else Pose3d.MANOS_ARRIBA
            now(n.callingUntil, ahora) && v < 0.4f -> Pose3d.TELEFONO
            n.type == NpcType.POLICE_COP && n.policeCanShoot && v < 1.2f -> { a.girarA(atan2(jugador.x - a.x, -(jugador.z - a.z)), dt, 0.12f); Pose3d.APUNTAR }
            now(n.aggroUntil, ahora) && v < 1f -> Pose3d.GOLPEAR
            v > 2.9f -> Pose3d.CORRER
            v > 0.25f -> Pose3d.CAMINAR
            else -> Pose3d.QUIETO
        }
        a.ponerPose(p, tiempo)
        a.avance = if (p == Pose3d.GOLPEAR) ((tiempo - a.poseDesde) / 1.3f) % 1f else min(1f, (tiempo - a.poseDesde) / 0.55f)
    }

    private fun now(hasta: Long, ahora: Long) = hasta > ahora

    private fun jugador(e: WorldMapState, mundo: Mundo3d, dt: Float) {
        val l = e.currentLocation ?: return
        val nx = mundo.proy.x(l.longitude); val nz = mundo.proy.z(l.latitude)
        val a = jugador
        a.muestra(l.latitude, l.longitude, nx, nz)
        a.mover(dt, if (e.isDriving) 0.09f else 0.11f)
        val suelo = mundo.suelo(a.x, a.z)
        a.y += (suelo - a.y) * suavizado(dt, 0.07f)
        if (cuadro and 7 == 0) a.farol = mundo.plan.luzFarol(a.x, a.z)
        a.modelo = modeloSkin(e.selectedSkin)
        if (e.isDriving) enCoche(e, dt) else aPie(e, dt)
        val s = seguido
        s.x = a.x; s.z = a.z; s.y = a.y
    }

    private fun enCoche(e: WorldMapState, dt: Float) {
        val c = coche; val a = jugador
        c.x = a.x; c.y = a.y; c.z = a.z; c.farol = a.farol
        c.girarA((e.vehicleRotation * PI / 180.0).toFloat(), dt, 0.05f)
        c.modelo = if (e.isDrivingPoliceCar) "patrulla" else modeloCoche(e.currentVehicleModel ?: CarModel.SEDAN, e.currentVehicleId.orEmpty())
        c.color = (e.currentVehicleColor ?: 0xFFFFFF) and 0xFFFFFF
        c.torreta = e.isDrivingPoliceCar && e.wantedLevel == 0
        val v = (e.vehicleSpeed * METROS_POR_GRADO / SEGUNDOS_TICK).toFloat()
        val giro = normalizarAngulo(c.rumbo - c.rumboAntes) / max(dt, 0.004f)
        volante += ((-giro * 1.6f).coerceIn(-2.2f, 2.2f) - volante) * suavizado(dt, 0.12f)
        rodar(c, v, dt)
        a.rumbo = c.rumbo; a.velocidad = v
        a.ponerPose(Pose3d.SENTADO, tiempo)
        saltoDesde = -1f
        seguido.conduciendo = true; seguido.velocidad = v; seguido.rumbo = c.rumbo
    }

    private fun aPie(e: WorldMapState, dt: Float) {
        val a = jugador
        val v = sqrt(a.vx * a.vx + a.vz * a.vz)
        a.velocidad = v
        e.playerMoveAngle?.let { a.girarA(rumboDeAnguloMatematico(it.toDouble()), dt, 0.09f) }
        a.fase += v * dt * PASO
        var pose = when {
            e.showWastedScreen -> Pose3d.CAIDO
            e.playerAction == PlayerAction.SPECIAL -> Pose3d.GOLPEAR
            v > 3.2f || (e.playerAction == PlayerAction.RUN && v > 1.5f) -> Pose3d.CORRER
            v > 0.25f -> Pose3d.CAMINAR
            else -> Pose3d.QUIETO
        }
        if (saltoDesde >= 0f) {
            val f = (tiempo - saltoDesde) / DURACION_SALTO
            if (f >= 1f) saltoDesde = -1f
            else { a.y += ALTO_SALTO * 4f * f * (1f - f) * 0.35f; if (pose != Pose3d.CAIDO) { pose = Pose3d.SALTAR; a.avance = f } }
        }
        a.ponerPose(pose, tiempo)
        if (pose == Pose3d.GOLPEAR) a.avance = ((tiempo - a.poseDesde) / 1.05f) % 1f
        else if (pose != Pose3d.SALTAR) a.avance = min(1f, (tiempo - a.poseDesde) / 0.55f)
        seguido.conduciendo = false; seguido.velocidad = v; seguido.rumbo = a.rumbo
        seguido.ojos = 1.62f; seguido.asientoAdelante = 0.12f; seguido.asientoDerecha = 0f; seguido.alto = 1.75f
        coche.nuevo = true
    }

    private fun companero(e: WorldMapState, mundo: Mundo3d, dt: Float) {
        val l = e.prankedyLocation
        if (l == null || !e.prankedyVisible) { companero.nuevo = true; return }
        val a = companero
        var x = mundo.proy.x(l.longitude); var z = mundo.proy.z(l.latitude)
        // Al cargar o teletransportarse aparece en el mismo punto que el jugador: se le dibuja a un lado.
        val dx = x - jugador.x; val dz = z - jugador.z
        if (dx * dx + dz * dz < JUNTOS * JUNTOS) { x = jugador.x + cos(jugador.rumbo) * JUNTOS; z = jugador.z + sin(jugador.rumbo) * JUNTOS }
        a.muestra(l.latitude, l.longitude, x, z)
        a.mover(dt, 0.14f)
        val v = sqrt(a.vx * a.vx + a.vz * a.vz)
        a.velocidad = v; a.modelo = "prankedy"; a.fase += v * dt * PASO
        if (v > 0.25f) a.girarA(atan2(a.vx, -a.vz), dt, 0.14f)
        a.ponerPose(if (e.prankedyProjectileActive) Pose3d.GOLPEAR else if (v > 2.9f) Pose3d.CORRER else if (v > 0.25f) Pose3d.CAMINAR else Pose3d.QUIETO, tiempo)
        a.avance = ((tiempo - a.poseDesde) / 1.2f) % 1f
        a.rodear(mundo.plan.bultos, dt)
        ambiente(a, mundo)
        actores.add(a)
    }

    companion object {
        /** Radianes de paso por metro recorrido (un ciclo completo = dos pasos ≈ 1.6 m). */
        private const val PASO = 3.9f
        private const val SEGUNDOS_TICK = 0.033
        private const val JUNTOS = 0.9f
        const val DURACION_SALTO = 0.62f
        private const val TOPE_VECINOS = 24
        private const val TOPE_RESTOS = 14
        private const val SEGUNDOS_RESTO = 7f
        private const val ALCANCE_VECINOS = 62f
        private const val MEDIO_PI = (PI / 2).toFloat()
        private const val SEGUNDOS_HUIDA = 3.6f
        private const val SEGUNDOS_TIRADO = 9f
        private const val SEGUNDOS_VUELVE = 25f
        private const val ALTO_SALTO = 1.05f
        /** Cuadros sin dibujarse tras los que se olvida a un vecino, y cada cuántos se revisa quién sigue existiendo. */
        private const val OLVIDAR_VECINO = 900
        private const val REVISAR_TRAJES = 600
        /** Lo más lejos que un encargado queda del centro de su puesto. */
        private const val JUNTO_AL_PUESTO = 2f
        /** Metros desde el centro de una plaza hasta donde su gente es de plaza. */
        private const val RADIO_PLAZA = 17f

        private val SEDANES = arrayOf(
            "tsuru", "taxi", "versa", "aveo", "vocho", "jetta", "taxi_aveo", "march", "tsuru", "chevy", "pickup", "vento", "spark", "taxi_vocho", "taxi", "vagoneta",
        )
        private val DEPORTIVOS = arrayOf("deportivo", "corvette", "charger")
        private val SUPERDEPORTIVOS = arrayOf("superdeportivo", "superdeportivo_v12")
        private val CAMIONETAS = arrayOf("camioneta", "camioneta_grande")
        private val CAMIONETAS_CERRADAS = arrayOf("urvan", "combi", "urvan")

        fun modeloCoche(m: CarModel, id: String): String {
            val h = id.hashCode()
            return when (m) {
                CarModel.SEDAN -> SEDANES[h.mod(SEDANES.size)]
                CarModel.SPORT -> DEPORTIVOS[h.mod(DEPORTIVOS.size)]
                CarModel.SUPERCAR -> SUPERDEPORTIVOS[h.mod(SUPERDEPORTIVOS.size)]
                CarModel.SUV -> CAMIONETAS[h.mod(CAMIONETAS.size)]
                CarModel.VAN -> CAMIONETAS_CERRADAS[h.mod(CAMIONETAS_CERRADAS.size)]
                CarModel.WAGON -> if (id.isEmpty()) "vagoneta" else when (CarVariantRules.wagonVariant(id)) {
                    WagonVariant.BOX_TRUCK -> "camion_caja"
                    WagonVariant.SEMI_TRACTOR -> "trailer"
                    WagonVariant.BUS -> if (h and 16 == 0) "pesero" else "camion"
                    else -> "vagoneta"
                }
            }
        }

        fun modeloSkin(s: PlayerSkin): String {
            val f = s.skinFolder.lowercase()
            return when {
                f.startsWith("escomboy") -> "escomboy"
                f.startsWith("escomgirl") -> "escomgirl"
                f.startsWith("robot") -> "robot"
                f.startsWith("lazaro") -> "lazaro"
                f.contains("prankedy") -> "prankedy"
                f.contains("granadero") -> "granadero"
                f.contains("policia") -> "policia"
                f.contains("paramedico") -> "paramedico"
                f.contains("planchada") -> "bata"
                f.contains("presidenta") -> "profesora"
                f.contains("tienda") -> "vendedor"
                f.contains("grupero") || f.contains("charro") -> "abuelo"
                else -> "estudiante"
            }
        }
    }
}
