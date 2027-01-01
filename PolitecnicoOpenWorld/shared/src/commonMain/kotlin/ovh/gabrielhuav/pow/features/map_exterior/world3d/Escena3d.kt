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
    /** Cuánto lleva de la postura y de cuál viene; ver [Animacion3d.avance]. */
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
    internal var poseAntes = Pose3d.QUIETO
    /** Segundo en que se quedó sin hacer nada (negativo = está en algo) y un número suyo, para que no todos hagan lo mismo a la vez. */
    internal var quietoDesde = -1f
    internal var quien = ReglasGente.mezclar(id.hashCode()) and 1023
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

    internal fun ponerPose(p: Pose3d, t: Float) {
        if (p == pose) return
        // De un gesto que ya terminó se vuelve como si nada: las manos ya bajaron.
        poseAntes = if (gesticula(pose) && t - poseDesde > Animacion3d.SEGUNDOS_GESTO * 0.85f) Pose3d.QUIETO else pose
        pose = p; poseDesde = t
        if (p != Pose3d.QUIETO && !gesticula(p)) quietoDesde = -1f
    }

    private fun gesticula(p: Pose3d) = p == Pose3d.REVISAR || p == Pose3d.ACOMODARSE

    /** Camina o corre según su velocidad; si espera, de vez en cuando hace algo. */
    internal fun andar(t: Float): Pose3d {
        val p = Animacion3d.andar(velocidad, pose)
        if (p != Pose3d.QUIETO) return p
        if (quietoDesde < 0f) quietoDesde = t
        return Animacion3d.reposo(t - quietoDesde, quien)
    }

    /** Anota en [avance] en qué parte de su postura va. Se llama después de [ponerPose]. */
    internal fun animar(t: Float) {
        val d = t - poseDesde
        avance = when (pose) {
            Pose3d.CAIDO -> min(1f, d / Animacion3d.SEGUNDOS_CAIDA)
            Pose3d.GOLPEAR -> Animacion3d.avance(if (d < Animacion3d.SEGUNDOS_GOLPE) poseAntes else pose, 0f, (d / Animacion3d.SEGUNDOS_GOLPE) % 1f)
            Pose3d.REVISAR, Pose3d.ACOMODARSE -> Animacion3d.avance(Pose3d.QUIETO, 0f, d / Animacion3d.SEGUNDOS_GESTO)
            Pose3d.SALTAR -> Animacion3d.avance(poseAntes, 0f, d / Escena3d.DURACION_SALTO)
            else -> Animacion3d.avance(poseAntes, Animacion3d.fuerza(velocidad), 1f - d / Animacion3d.MEZCLA)
        }
    }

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
    // Gente junto al jugador (x, z), para que no camine a través de ella: la llena el dibujo y la lee el juego. Son dos que se turnan: nadie lee la que se escribe.
    private var cuerposNuevos = FloatArray(CUERPOS * 2) { LEJISIMOS }
    @Volatile private var cuerpos = FloatArray(CUERPOS * 2) { LEJISIMOS }

    private fun anotarCuerpos() {
        val l = cuerposNuevos; var n = 0
        for (i in actores.indices) {
            val a = actores[i]
            if (n == CUERPOS || a.clase != ClaseActor.PERSONA || a === companero || a.pose !in FIRMES) continue
            val dx = a.x - jugador.x; val dz = a.z - jugador.z
            if (dx * dx + dz * dz < 9f) { l[n * 2] = a.x; l[n * 2 + 1] = a.z; n++ }
        }
        while (n < CUERPOS) { l[n * 2] = LEJISIMOS; n++ }
        cuerposNuevos = cuerpos; cuerpos = l
    }

    /** ¿Un paso a pie del jugador de (ax, az) a (bx, bz) se mete en alguien? Alejarse siempre se puede: nadie lo deja encerrado. */
    fun topaGente(ax: Float, az: Float, bx: Float, bz: Float): Boolean {
        val l = cuerpos
        for (i in 0 until CUERPOS) {
            val x = l[i * 2]; val z = l[i * 2 + 1]
            val d = (x - bx) * (x - bx) + (z - bz) * (z - bz)
            if (d < CUERPO * CUERPO && d < (x - ax) * (x - ax) + (z - az) * (z - az)) return true
        }
        return false
    }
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
    /** Altura del piso bajo el jugador, ya suave. El salto va aparte: ni la cámara ni la sombra suben con él. */
    private var pisoJugador = 0f
    /** Al subir o bajar del coche no brinca de lugar: lo que le falta por recorrer (x, z) y desde cuándo y en cuánto tiempo lo hace. */
    private var conducia: Boolean? = null
    private var faltaX = 0f; private var faltaZ = 0f; private var falta = 0f
    private var trasladoDesde = -1f; private var trasladoDura = SEGUNDOS_BAJAR
    /** Hacia dónde caminaba antes de subirse: al bajar ya no dice nada. */
    private var anguloViejo: Float? = null

    fun saltar() { if (saltoDesde < 0f) saltoDesde = tiempo }

    // Vecinos: quienes atienden, bailan o pasean. No existen para el juego; se eligen los más cercanos unas veces por segundo.
    private val cercanos = arrayOfNulls<Vecino3d>(TOPE_VECINOS)
    private val distancias = FloatArray(TOPE_VECINOS)
    private var nCercanos = 0
    private val deVecino = HashMap<Vecino3d, Actor3d>()
    private val caminantes = Caminantes3d()
    /** Cuántos vecinos recorren su banqueta ahora mismo. */
    val paseantes: Int get() = caminantes.elegidos.size
    private var topeCaminantes = 0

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
        actores.clear(); porId.clear(); deVecino.clear(); nCercanos = 0; caminantes.olvidar(); conducia = null; trasladoDesde = -1f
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
        if (cuadro % 8 == 2) elegirCaminantes(mundo, calidad)
        for (i in 0 until nCercanos) vecino(cercanos[i] ?: continue, e, mundo, dt)
        for (i in caminantes.elegidos.indices) vecino(caminantes.elegidos[i], e, mundo, dt)
        anotarCuerpos()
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

    /** Quien recorre su banqueta viste según la calle; dos de la misma cuadra nunca salen iguales. */
    private fun vestirCaminante(v: Vecino3d, mundo: Mundo3d): Traje =
        trajesVecinos.getOrPut((v.persona * 1_048_576L + v.orden) * 4L + 3L) {
            Traje(NpcType.PERSON, ReglasGente.caminante(lugarDe(mundo, v.x, v.z), momento(), v.persona, v.orden), ReglasGente.deAntes("$CAMINANTE${v.persona}_${v.orden}", false))
        }.also { it.visto = revision }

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
        topeCaminantes = Caminantes3d.tope(calidad)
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

    /** Los que recorren la banqueta ocupan lo que dejan libre los de los puestos. */
    private fun elegirCaminantes(mundo: Mundo3d, calidad: Calidad3d) {
        val camara = seguido.camara
        caminantes.elegir(mundo, jugador.x, jugador.z, min(calidad.lejosDetalle, ALCANCE_CAMINANTES), max(0, topeCaminantes - nCercanos), ReglasGente.densidad(hora), tiempo) { x, z, hasta ->
            camara == null || camara.veria(x, z, hasta)
        }
    }

    private fun vecino(v: Vecino3d, e: WorldMapState, mundo: Mundo3d, dt: Float) {
        val a = deVecino.getOrPut(v) {
            Actor3d("vecino", ClaseActor.PERSONA).also {
                it.quien = ReglasGente.mezclar((v.x * 7f).toInt() * 31 + (v.z * 7f).toInt()) and 1023
                it.traje = if (v.ruta != null) vestirCaminante(v, mundo) else vestirVecino(v, mundo); it.x = v.x; it.y = v.y; it.z = v.z; it.rumbo = v.rumbo; it.pose = v.pose
                it.fase = (v.x * 1.7f + v.z * 2.3f) % 6.28f; it.farol = mundo.plan.luzFarol(v.x, v.z); it.tx = v.rumbo
            }
        }
        a.visto = cuadro
        a.traje?.let { a.modelo = modeloDe(it) }
        if (a.huye < 0f && (v.sinPuesto || peligro(a, e))) espantar(a)
        val ruta = v.ruta
        if (a.huye >= 0f) { if (!huir(a, v, dt)) return } else if (ruta != null) pasear(a, ruta, mundo, dt) else if (v.vuelta > 0f) {
            // `tx` guarda aquí el ángulo de quien camina en círculo.
            a.tx = normalizarAngulo(a.tx + v.paso * dt / v.vuelta)
            a.x = v.x + sin(a.tx) * v.vuelta; a.z = v.z - cos(a.tx) * v.vuelta
            a.rumbo = normalizarAngulo(a.tx + if (v.paso > 0f) MEDIO_PI else -MEDIO_PI)
            a.velocidad = abs(v.paso); a.fase += Animacion3d.zancada(a.velocidad, dt)
            if ((cuadro and 15) == 0) a.farol = mundo.plan.luzFarol(a.x, a.z)
        } else if (v.pose == Pose3d.QUIETO) a.ponerPose(a.andar(tiempo), tiempo)
        a.animar(tiempo)
        actores.add(a)
    }

    /** Un cuadro de quien recorre su banqueta: sigue su ruta, rodea los bultos y cede el paso. */
    private fun pasear(a: Actor3d, ruta: RutaAcera3d, mundo: Mundo3d, dt: Float) {
        ruta.en(tiempo)
        // (tx, tz) = su lugar en la ruta, sin lo que se hizo a un lado. En las vueltas la banqueta da un quiebre: lo alcanza a paso vivo.
        val nuevo = a.nuevo; a.nuevo = false
        val ex = ruta.x - a.tx; val ez = ruta.z - a.tz; val k = if (nuevo) 1f else alcanza(ex, ez, ruta.paso * 1.6f * dt)
        a.tx += ex * k; a.tz += ez * k
        // (vx, vz) = cuánto se hizo a un lado por un bulto o por otra persona. Va en metros del mundo: al darse la vuelta no cambia de lado.
        val quita = mundo.plan.bultos.rodeo(a.tx, a.tz, ruta.dx, ruta.dz); val cede = porDonde(a, ruta.dx, ruta.dz, ceder(a, ruta.dx, ruta.dz), mundo)
        val lx = -ruta.dz * (quita + cede) - a.vx; val lz = ruta.dx * (quita + cede) - a.vz
        val q = if (nuevo) 1f else min(suavizado(dt, 0.2f), alcanza(lx, lz, AL_LADO * dt))
        a.vx += lx * q; a.vz += lz * q
        a.x = a.tx + a.vx; a.z = a.tz + a.vz
        a.girarA(atan2(ruta.dx, -ruta.dz), dt, 0.2f)
        a.velocidad = if (ruta.andando) ruta.paso else 0f
        a.fase += Animacion3d.zancada(a.velocidad, dt)
        ambiente(a, mundo)
        a.ponerPose(a.andar(tiempo), tiempo)
    }

    /** Qué parte de (x, z) se recorre sin pasar de [tope] metros. */
    private fun alcanza(x: Float, z: Float, tope: Float): Float { val d = sqrt(x * x + z * z); return if (d <= tope) 1f else tope / d }

    /** Metros que se hace a un lado por quien viene de frente o está parado en medio; el jugador cuenta. Positivo = a su derecha. */
    private fun ceder(a: Actor3d, dx: Float, dz: Float): Float {
        var cede = estorba(a, jugador, dx, dz)
        for (i in actores.indices) { val o = actores[i]; if (o !== a && o.clase != ClaseActor.COCHE) { val k = estorba(a, o, dx, dz); if (abs(k) > abs(cede)) cede = k } }
        // Tampoco se cruza entre la cámara y el jugador: taparía la pantalla.
        val c = seguido.camara
        if (c != null && c.vista == Vista3d.TERCERA && !seguido.conduciendo) for (i in 1..4) {
            val f = i / 4f; val k = estorba(a, jugador.x + (c.x - jugador.x) * f, jugador.z + (c.z - jugador.z) * f, dx, dz)
            if (abs(k) > abs(cede)) cede = k
        }
        return cede
    }

    /** Si hacia donde iba a hacerse a un lado hay una pared, pasa por el otro; y si tampoco, sigue derecho. */
    private fun porDonde(a: Actor3d, dx: Float, dz: Float, cede: Float, mundo: Mundo3d): Float {
        if (cede == 0f || abre(a, dx, dz, cede, mundo)) return cede
        val otro = cede + if (cede < 0f) HOLGURA * 2f else -HOLGURA * 2f
        return if (abre(a, dx, dz, otro, mundo)) otro else 0f
    }

    private fun abre(a: Actor3d, dx: Float, dz: Float, k: Float, mundo: Mundo3d): Boolean {
        val l = k + if (k < 0f) -0.25f else 0.25f
        return mundo.libre(a.tx, 1f, a.tz, a.tx - dz * l, 1f, a.tz + dx * l) >= 1f
    }

    private fun estorba(a: Actor3d, o: Actor3d, dx: Float, dz: Float): Float =
        // De la pareja que va al lado no se aparta: va igual de rápido y hacia donde mismo.
        if (o.velocidad > 0.3f && abs(normalizarAngulo(o.rumbo - a.rumbo)) < 0.5f) 0f else estorba(a, o.x, o.z, dx, dz)

    private fun estorba(a: Actor3d, ox: Float, oz: Float, dx: Float, dz: Float): Float {
        val x = ox - a.tx; val z = oz - a.tz
        val frente = x * dx + z * dz
        if (frente < -0.4f || frente > 1.8f) return 0f
        val lado = z * dx - x * dz
        if (abs(lado) > HOLGURA) return 0f
        // El lado se escoge por donde va de veras, no por su ruta: si ya se quitó, no se cruza de regreso.
        return if (lado - (a.vz * dx - a.vx * dz) > 0.02f) lado - HOLGURA else lado + HOLGURA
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
            a.x += a.hx * dt * 5.6f; a.z += a.hz * dt * 5.6f; a.y = v.y.coerceAtLeast(0.1f); a.fase += Animacion3d.zancada(5.6f, dt)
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
        // Al final parpadea y desaparece, como en los juegos de la época.
        if (t < dura) return dura - t > 0.7f || (cuadro shr 2) and 1 == 0
        val dx = v.x - jugador.x; val dz = v.z - jugador.z
        if (!v.sinPuesto && t > SEGUNDOS_VUELVE && dx * dx + dz * dz > 30f * 30f) {
            a.huye = -1f; a.atropellado = false; a.nuevo = true; a.x = v.x; a.y = v.y; a.z = v.z; a.rumbo = v.rumbo; a.pose = v.pose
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
        a.fase += Animacion3d.zancada(v, dt)
        val p = when {
            n.isDying || now(n.downedUntil, ahora) -> Pose3d.CAIDO
            n.type == NpcType.ZOMBIE -> Pose3d.ZOMBI
            now(n.fearUntil, ahora) -> if (v > 0.4f) Pose3d.HUIR else Pose3d.MANOS_ARRIBA
            now(n.callingUntil, ahora) && v < 0.4f -> Pose3d.TELEFONO
            n.type == NpcType.POLICE_COP && n.policeCanShoot && v < 1.2f -> { a.girarA(atan2(jugador.x - a.x, -(jugador.z - a.z)), dt, 0.12f); Pose3d.APUNTAR }
            now(n.aggroUntil, ahora) && v < 1f -> Pose3d.GOLPEAR
            else -> a.andar(tiempo)
        }
        a.ponerPose(p, tiempo)
        a.animar(tiempo)
    }

    private fun now(hasta: Long, ahora: Long) = hasta > ahora

    private fun jugador(e: WorldMapState, mundo: Mundo3d, dt: Float) {
        val l = e.currentLocation ?: return
        val nx = mundo.proy.x(l.longitude); val nz = mundo.proy.z(l.latitude)
        val a = jugador
        a.x -= faltaX * falta; a.z -= faltaZ * falta; falta = 0f
        if (conducia != e.isDriving) trasladar(e, nx, nz)
        a.muestra(l.latitude, l.longitude, nx, nz)
        a.mover(dt, if (e.isDriving) 0.09f else 0.11f)
        if (trasladoDesde >= 0f) {
            val f = (tiempo - trasladoDesde) / trasladoDura
            if (f >= 1f) trasladoDesde = -1f else { falta = 1f - f * f * (3f - 2f * f); a.x += faltaX * falta; a.z += faltaZ * falta }
        }
        val suelo = mundo.suelo(a.x, a.z)
        pisoJugador += (suelo - pisoJugador) * suavizado(dt, 0.07f); a.y = pisoJugador
        if (cuadro and 7 == 0) a.farol = mundo.plan.luzFarol(a.x, a.z)
        a.modelo = modeloSkin(e.selectedSkin)
        if (e.isDriving) enCoche(e, dt) else aPie(e, dt)
        val s = seguido
        s.x = a.x; s.z = a.z; s.y = pisoJugador; s.salto = a.y - pisoJugador
    }

    /** Se acaba de subir o de bajar: sale de donde estaba hacia su nuevo lugar en vez de aparecer ahí. */
    private fun trasladar(e: WorldMapState, nx: Float, nz: Float) {
        val a = jugador
        if (conducia != null && !a.nuevo) {
            faltaX = a.x - nx; faltaZ = a.z - nz
            trasladoDesde = if (faltaX * faltaX + faltaZ * faltaZ < 8f * 8f) tiempo else -1f
            trasladoDura = if (e.isDriving) SEGUNDOS_SUBIR else SEGUNDOS_BAJAR
            a.nuevo = true; a.lat = Double.NaN
            anguloViejo = if (e.isDriving) null else e.playerMoveAngle
        }
        conducia = e.isDriving
    }

    private fun enCoche(e: WorldMapState, dt: Float) {
        val c = coche; val a = jugador
        val rumbo = (e.vehicleRotation * PI / 180.0).toFloat()
        // El coche no sale del cuerpo del jugador: está en su lugar desde que se sube, y solo la cámara llega poco a poco.
        c.x = a.x - faltaX * falta; c.y = a.y; c.z = a.z - faltaZ * falta; c.farol = a.farol
        if (c.nuevo) { c.nuevo = false; c.rumbo = normalizarAngulo(rumbo); c.rumboAntes = c.rumbo; c.velAntes = 0f; c.cabeceo = 0f; c.balanceo = 0f }
        c.girarA(rumbo, dt, 0.05f)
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
        val saliendo = trasladoDesde >= 0f
        if (saliendo) a.girarA(atan2(-faltaX, faltaZ), dt, 0.08f) else {
            if (anguloViejo != e.playerMoveAngle || v > 0.6f) anguloViejo = null
            if (anguloViejo == null) e.playerMoveAngle?.let { a.girarA(rumboDeAnguloMatematico(it.toDouble()), dt, 0.09f) }
        }
        a.fase += Animacion3d.zancada(if (saliendo) PASO_AL_BAJAR else v, dt)
        var pose = when {
            e.showWastedScreen -> Pose3d.CAIDO
            e.playerAction == PlayerAction.SPECIAL -> Pose3d.GOLPEAR
            saliendo -> Pose3d.CAMINAR
            else -> a.andar(tiempo)
        }
        if (saltoDesde >= 0f) {
            val f = (tiempo - saltoDesde) / DURACION_SALTO
            if (f >= 1f) saltoDesde = -1f
            else { a.y = pisoJugador + ALTO_SALTO * 4f * f * (1f - f); if (pose != Pose3d.CAIDO) pose = Pose3d.SALTAR }
        }
        a.ponerPose(pose, tiempo)
        a.animar(tiempo)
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
        a.velocidad = v; a.modelo = "prankedy"; a.fase += Animacion3d.zancada(v, dt)
        if (v > 0.25f) a.girarA(atan2(a.vx, -a.vz), dt, 0.14f)
        a.ponerPose(if (e.prankedyProjectileActive) Pose3d.GOLPEAR else a.andar(tiempo), tiempo)
        a.animar(tiempo)
        a.rodear(mundo.plan.bultos, dt)
        ambiente(a, mundo)
        actores.add(a)
    }

    companion object {
        private const val SEGUNDOS_TICK = 0.033
        private const val JUNTOS = 0.9f
        const val DURACION_SALTO = 0.62f
        private const val TOPE_VECINOS = 24
        /** Subirse y bajarse del coche: cuánto tarda el jugador en cruzar la puerta y a qué paso mueve los pies. */
        private const val SEGUNDOS_BAJAR = 0.5f
        private const val SEGUNDOS_SUBIR = 0.35f
        private const val PASO_AL_BAJAR = 1.6f
        private const val CAMINANTE = "CAMINA_"
        /** Cuánta gente cercana le estorba el paso al jugador, a qué distancia, y quiénes: los que están en calma y de pie. */
        private const val CUERPOS = 12
        private const val CUERPO = 0.48f
        private const val LEJISIMOS = 1e6f
        private val FIRMES = setOf(Pose3d.QUIETO, Pose3d.ATENDER, Pose3d.CAMINAR, Pose3d.REVISAR, Pose3d.ACOMODARSE, Pose3d.TELEFONO)
        private const val ALCANCE_CAMINANTES = 75f
        /** Separación con la que dos personas se cruzan sin encimarse. */
        private const val HOLGURA = 0.55f
        /** A cuántos metros por segundo se hace a un lado un vecino. */
        private const val AL_LADO = 0.8f
        private const val TOPE_RESTOS = 14
        private const val SEGUNDOS_RESTO = 7f
        private const val ALCANCE_VECINOS = 62f
        private const val MEDIO_PI = (PI / 2).toFloat()
        private const val SEGUNDOS_HUIDA = 3.6f
        private const val SEGUNDOS_TIRADO = 9f
        private const val SEGUNDOS_VUELVE = 25f
        /** Metros que sube un salto: lo que da su duración con la gravedad de verdad, y un poco más. */
        const val ALTO_SALTO = 0.62f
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
