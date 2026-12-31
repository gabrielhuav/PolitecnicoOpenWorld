package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/** Un canal en bucle: qué suena, cuánto por cada oído y a qué ritmo. Los volúmenes ya traen el de fábrica del sonido. */
class Voz3d internal constructor(val sonido: SonidoMundo3d) {
    var izquierda = 0f
        private set
    var derecha = 0f
        private set
    var ritmo = 1f
        private set
    val suena: Boolean get() = izquierda > SILENCIO || derecha > SILENCIO

    /** Se acerca a lo pedido sin saltos, que se oirían como chasquidos. Al empezar toma el ritmo de una vez. */
    internal fun acercar(volumen: Float, lado: Float, nuevoRitmo: Float, k: Float) {
        val v = volumen * sonido.volumen
        ritmo = if (suena) ritmo + (nuevoRitmo - ritmo) * k else nuevoRitmo
        izquierda += (v * ReglasSonido3d.izquierda(lado) - izquierda) * k
        derecha += (v * ReglasSonido3d.derecha(lado) - derecha) * k
    }

    internal fun callar() { izquierda = 0f; derecha = 0f }

    private companion object { const val SILENCIO = 0.004f }
}

/** Quién escucha y qué maneja. Se reutiliza para no crear basura. */
class Oyente3d {
    var x = 0f; var z = 0f
    /** Hacia dónde mira la cámara: de ahí salen izquierda y derecha. */
    var yaw = 0f
    var conduciendo = false
    /** Metros por segundo; negativo = reversa. */
    var velocidad = 0f
    var rumbo = 0f

    /** El volante y la velocidad salen del juego y no de [escena], que los suaviza y taparía los golpes. */
    fun leer(e: WorldMapState, escena: Escena3d, yawCamara: Float) {
        x = escena.jugador.x; z = escena.jugador.z; yaw = yawCamara
        conduciendo = e.isDriving
        velocidad = (e.vehicleSpeed * METROS_POR_GRADO / Movimiento3d.TICK).toFloat()
        rumbo = (e.vehicleRotation * PI / 180.0).toFloat()
    }
}

/**
 * Decide qué se oye en el mundo 3D. Cada décima de segundo recibe al oyente y a los actores y deja listos los canales
 * ([voces]) y los sonidos sueltos ([sueltos]); reproducirlos le toca a cada plataforma. No crea objetos al correr.
 */
class MezclaSonido3d {
    private val ralenti = Voz3d(SonidoMundo3d.MOTOR_RALENTI)
    private val marcha = Voz3d(SonidoMundo3d.MOTOR_MARCHA)
    private val calle = Voz3d(SonidoMundo3d.AMBIENTE_CALLE)
    private val trafico = Array(ReglasSonido3d.TRAFICO) { Voz3d(SonidoMundo3d.MOTOR_MARCHA) }

    /** Siempre los mismos canales y en el mismo orden: quien reproduce guarda uno por índice. */
    val voces: List<Voz3d> = listOf(ralenti, marcha, calle) + trafico
    /** Con qué fuerza (0..1) suena ahora cada sonido suelto, por `ordinal`; 0 = no suena. Vale solo para esta vuelta. */
    val sueltos = FloatArray(SonidoMundo3d.entries.size)
    private val ultimo = LongArray(SonidoMundo3d.entries.size) { NUNCA }

    /** Coche al que pertenece cada canal del tráfico: lo conserva mientras se oiga, para que no brinque de uno a otro. */
    private val duenios = arrayOfNulls<Actor3d>(ReglasSonido3d.TRAFICO)
    private val cercanos = arrayOfNulls<Actor3d>(ReglasSonido3d.TRAFICO)
    private val distancias = FloatArray(ReglasSonido3d.TRAFICO)
    private var nCercanos = 0

    /** Falso hasta la primera vuelta: sin un "antes" no hay puertas, choques ni derrapes. */
    private var hayAntes = false
    private var conducia = false
    private var velAntes = 0f
    private var rumboAntes = 0f
    private var giro = 0f
    private var frenado = 0f
    private var derrapando = 0f

    /** Todo callado y sin memoria de lo anterior: al volver no suena una puerta ni un choque de hace rato. */
    fun silencio() {
        for (i in voces.indices) voces[i].callar()
        duenios.fill(null); cercanos.fill(null); sueltos.fill(0f)
        hayAntes = false
    }

    fun actualizar(o: Oyente3d, actores: List<Actor3d>, ahoraMs: Long, dt: Float) {
        sueltos.fill(0f)
        val k = suavizado(dt, SUAVE)
        motor(o, k)
        calle.acercar(if (o.conduciendo) CALLE_EN_COCHE else 1f, 0f, 1f, suavizado(dt, SUAVE_CALLE))
        trafico(o, actores, k)
        golpes(o, ahoraMs, dt)
        hayAntes = true; conducia = o.conduciendo; velAntes = o.velocidad; rumboAntes = o.rumbo
    }

    private fun motor(o: Oyente3d, k: Float) {
        val rpm = ReglasSonido3d.rpm(o.velocidad); val m = ReglasSonido3d.marcha(rpm)
        ralenti.acercar(if (o.conduciendo) ReglasSonido3d.volumenRalenti(m) else 0f, 0f, ReglasSonido3d.ritmoRalenti(rpm), k)
        marcha.acercar(if (o.conduciendo) ReglasSonido3d.volumenMarcha(m, o.velocidad) else 0f, 0f, ReglasSonido3d.ritmoMarcha(rpm), k)
    }

    // ── Tráfico ─────────────────────────────────────────────────────────────
    private fun trafico(o: Oyente3d, actores: List<Actor3d>, k: Float) {
        elegir(o, actores)
        for (i in trafico.indices) {
            val a = duenios[i] ?: continue
            if (esCercano(a)) { oir(trafico[i], a, o, k); continue }
            trafico[i].acercar(0f, 0f, trafico[i].ritmo, k)
            if (!trafico[i].suena) { trafico[i].callar(); duenios[i] = null }
        }
        for (i in 0 until nCercanos) {
            val a = cercanos[i] ?: continue
            if (duenios.indexOf(a) >= 0) continue
            // Sin canal libre espera a que se apague el que ya se va: tarda medio segundo.
            val libre = duenios.indexOf(null)
            if (libre < 0) break
            duenios[libre] = a
            oir(trafico[libre], a, o, k)
        }
    }

    /** Los coches en marcha más cercanos. Quien ya suena lleva ventaja, para que dos coches parejos no se roben el canal. */
    private fun elegir(o: Oyente3d, actores: List<Actor3d>) {
        nCercanos = 0
        for (i in actores.indices) {
            val a = actores[i]
            if (a.clase != ClaseActor.COCHE || abs(a.velocidad) < ReglasSonido3d.ANDANDO) continue
            var d = distancia(a, o)
            if (d >= ReglasSonido3d.ALCANCE) continue
            if (duenios.indexOf(a) >= 0) d *= VENTAJA
            if (nCercanos == cercanos.size && d >= distancias[nCercanos - 1]) continue
            var p = if (nCercanos < cercanos.size) nCercanos++ else nCercanos - 1
            while (p > 0 && distancias[p - 1] > d) { cercanos[p] = cercanos[p - 1]; distancias[p] = distancias[p - 1]; p-- }
            cercanos[p] = a; distancias[p] = d
        }
    }

    private fun esCercano(a: Actor3d): Boolean {
        for (i in 0 until nCercanos) if (cercanos[i] === a) return true
        return false
    }

    private fun oir(v: Voz3d, a: Actor3d, o: Oyente3d, k: Float) {
        val d = distancia(a, o); val rapidez = min(1f, abs(a.velocidad) / RAPIDO)
        // Cada coche un poco más grave o más agudo: tres motores idénticos sonarían a uno solo.
        val afinado = 0.92f + (a.id.hashCode() and 15) * 0.011f
        v.acercar(
            ReglasSonido3d.volumenPorDistancia(d) * (0.45f + 0.45f * rapidez),
            ReglasSonido3d.lado(a.x - o.x, a.z - o.z, d, o.yaw),
            (ReglasSonido3d.ritmoMarcha(ReglasSonido3d.rpm(a.velocidad)) * afinado).coerceAtLeast(0.5f), k,
        )
    }

    private fun distancia(a: Actor3d, o: Oyente3d): Float { val dx = a.x - o.x; val dz = a.z - o.z; return sqrt(dx * dx + dz * dz) }

    // ── Sonidos sueltos ─────────────────────────────────────────────────────
    private fun golpes(o: Oyente3d, ahoraMs: Long, dt: Float) {
        if (hayAntes && o.conduciendo != conducia) soltar(SonidoMundo3d.PUERTA_COCHE, 1f, ahoraMs)
        if (!hayAntes || !o.conduciendo || !conducia || dt <= 0f) { giro = 0f; frenado = 0f; derrapando = 0f; return }
        val choque = ReglasSonido3d.choque(velAntes, o.velocidad, dt)
        if (choque > 0f) {
            giro = 0f; frenado = 0f; derrapando = 0f
            soltar(SonidoMundo3d.CHOQUE, choque, ahoraMs)
            return
        }
        // Entre dos revisiones caben de dos a cuatro pasos del juego: sin suavizar, el giro y el freno saldrían a brincos.
        val k = suavizado(dt, SUAVE)
        giro += (normalizarAngulo(o.rumbo - rumboAntes) / dt - giro) * k
        frenado += ((abs(velAntes) - abs(o.velocidad)) / dt - frenado) * k
        val fuerza = ReglasSonido3d.derrape(o.velocidad, giro, frenado)
        derrapando = if (fuerza > 0f) derrapando + dt else 0f
        if (derrapando >= ReglasSonido3d.DERRAPE_SOSTENIDO) soltar(SonidoMundo3d.DERRAPE, fuerza, ahoraMs)
    }

    private fun soltar(s: SonidoMundo3d, fuerza: Float, ahoraMs: Long) {
        if (ahoraMs - ultimo[s.ordinal] < s.descansoMs) return
        ultimo[s.ordinal] = ahoraMs
        sueltos[s.ordinal] = fuerza
    }

    private companion object {
        const val NUNCA = Long.MIN_VALUE / 2
        /** Segundos que tarda un canal en llegar a su nuevo volumen o ritmo. */
        const val SUAVE = 0.12f
        const val SUAVE_CALLE = 0.8f
        /** Dentro del coche la calle se oye menos. */
        const val CALLE_EN_COCHE = 0.5f
        const val VENTAJA = 0.75f
        /** A esta velocidad (m/s) un coche de la calle ya suena a todo su volumen. */
        const val RAPIDO = 12f
    }
}
