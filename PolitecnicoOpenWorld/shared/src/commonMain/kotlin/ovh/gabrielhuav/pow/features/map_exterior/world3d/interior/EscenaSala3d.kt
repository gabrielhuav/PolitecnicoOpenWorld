package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerAction
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerSkin
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Actor3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Animacion3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Calidad3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ClaseActor
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Escena3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.LugarGente
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Pose3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ReglasGente
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Seguido3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Vista3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.suavizado
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Lo que el motor de cuartos dice en este cuadro, ya en metros del paquete (x = px/112, z = py/112). Quien dibuja llena siempre la misma:
 * nada se crea.
 */
class EntradaSala3d {
    /** Piso del cuarto actual: su posición en la lista del paquete. */
    var nivel = 0
    var x = 0f; var z = 0f
    /** Hacia dónde mira (0 = -z, + hacia +x). NaN = hacia donde camina. */
    var rumbo = Float.NaN
    var accion = PlayerAction.IDLE
    var skin = PlayerSkin.LAZARO
    var apunta = false
    /** Cayó: sale la pantalla de siempre. */
    var caido = false
    /** Hora del juego, 0..24. */
    var hora = 12f
    var clima = Weather.CLEAR
    /** Se fue la luz en el edificio. */
    var apagon = false
}

/**
 * Traduce el motor de cuartos a lo que se dibuja dentro de un edificio: al jugador y a los demás sin tirones entre un aviso y otro, la
 * altura en las escaleras, la cámara, la luz y a quién de la gente del paquete se dibuja. Vive en el hilo que dibuja; se construye en
 * segundo plano, junto con el paquete, y ya andando no crea nada.
 *
 * En cada cuadro: [otro] por cada jugador ajeno y luego [actualizar].
 */
class EscenaSala3d(val paquete: PaqueteInterior) : EscenaInterior {
    val obstaculos = ObstaculosSala(paquete)
    val camara = CamaraSala3d(obstaculos)
    val luz = LuzSala3d(paquete.datos)
    override val mirada = MiradaInterior()
    override val jugador = Actor3d("jugador", ClaseActor.PERSONA)
    override val gente = ArrayList<Actor3d>(MAX_GENTE + 8)
    override var tiempo = 0f
        private set
    override val lamparas: FloatArray get() = luz.lamparas
    override val ventanas: FloatArray get() = luz.ventanas

    /**
     * Modelos de `gente.p3d` que ya están en la tarjeta gráfica. Lo pone quien dibuja, igual que en `Escena3d`; mientras esté vacío cada
     * quien usa el de antes.
     */
    var disponibles: Set<String> = emptySet()
        set(v) { field = v; for (i in fijos.indices) fijos[i].vestir(v); for (i in otros.indices) otros[i].vestir(v) }

    /** Lo que se lee en pantalla: «Edificio 4, PB, Salón 2009». */
    var letrero = ""
        private set
    /** El cuarto en el que está el jugador, si el paquete lo nombra. */
    var lugar: LugarInterior? = null
        private set

    private val yo = Andante(jugador, paquete)
    private val otros = ArrayList<Andante>(8)
    private val fijos = paquete.datos.gente.mapIndexed(::fijo)
    private val sigue = Seguido3d()
    private var cuadro = 0
    private var nivelLetrero = -1
    // Con qué se eligió a la gente la última vez: mientras no cambie, son los mismos.
    private var eCelda = -2; private var eCamara = -2; private var eNivel = -1; private var eTope = -1; private var eArriba = false

    /** Piso en el que se está dibujando al jugador. Va unos cuadros detrás del cuarto del juego. */
    val nivel: Int get() = yo.piso.nivel

    private fun fijo(i: Int, p: PersonaInterior): Fijo {
        val id = "${paquete.id}_$i"; val a = Actor3d(id, ClaseActor.PERSONA)
        a.pose = when (p.pose) { "sentado" -> Pose3d.SENTADO; "telefono" -> Pose3d.TELEFONO; "atiende" -> Pose3d.ATENDER; else -> Pose3d.QUIETO }
        a.x = p.x; a.z = p.z; a.rumbo = p.rumbo; a.fase = (i * 1.7f) % 6.28f
        // Las posturas de sentado están hechas para una banca a 45 cm con los pies hundidos 36: se corrige con el asiento de verdad.
        a.y = Nivel3d.altura(paquete, p.nivel, p.x, p.z) + if (a.pose == Pose3d.SENTADO) p.asiento - ASIENTO else 0f
        val cocina = a.pose == Pose3d.ATENDER && paquete.lugarEn(p.nivel, p.x, p.z)?.tipo == "cafeteria"
        // Siempre por las reglas de la gente y con las listas de adultos: dentro de la escuela no hay niños.
        val lista = (if (cocina) ReglasGente.VENDEDORES["puesto_tortas"] else null) ?: ReglasGente.quienes(LugarGente.CAMPUS, ReglasGente.momento(12, false), adulto = true)
        return Fijo(a, p.nivel, paquete.celdaEn(p.nivel, p.x, p.z), lista.elegir(paquete.id.hashCode() + p.nivel, i), ReglasGente.deAntes(id, true)).also { it.vestir(disponibles) }
    }

    /** Aparece ahí mirando hacia [rumbo], con la cámara ya acomodada. Si el punto no cabe, en el más cercano del mismo cuarto. */
    fun aparecer(nivel: Int, x: Float, z: Float, rumbo: Float) {
        val p = Nivel3d.libreCerca(paquete, nivel, x, z)
        yo.aparecer(nivel, p?.x ?: x, p?.z ?: z); jugador.rumbo = rumbo; camara.mirarA(rumbo)
        mirada.celda = -1; mirada.celdaCamara = -1
    }

    /** Otro jugador, o alguien que mueva el juego. [modelo] = `null` para que se vista solo. Quien deja de avisarse deja de dibujarse. */
    fun otro(id: String, nivel: Int, x: Float, z: Float, accion: PlayerAction, caido: Boolean = false, modelo: String? = null) {
        var o: Andante? = null
        for (i in otros.indices) if (otros[i].a.id == id) { o = otros[i]; break }
        if (o == null) {
            o = Andante(Actor3d(id, ClaseActor.PERSONA), paquete)
            o.elegido = modelo ?: ReglasGente.quienes(LugarGente.CAMPUS, ReglasGente.momento(12, false), adulto = true).elegir(id.hashCode())
            o.deAntes = modelo ?: ReglasGente.deAntes(id, true)
            o.vestir(disponibles); otros.add(o)
        }
        o.visto = cuadro; o.accion = accion; o.caido = caido
        o.muestra(nivel, x, z)
    }

    /** [dt] en segundos; [aspecto] = ancho entre alto de la pantalla. */
    fun actualizar(e: EntradaSala3d, dt: Float, aspecto: Float, calidad: Calidad3d) {
        tiempo += dt
        if (!yo.puesto) aparecer(e.nivel, e.x, e.z, if (e.rumbo.isNaN()) paquete.datos.niveles[e.nivel.coerceIn(0, paquete.nNiveles - 1)].entrada.rumbo else e.rumbo)
        luz.actualizar(e.hora, e.clima, e.apagon, dt)
        yo.muestra(e.nivel, e.x, e.z); yo.avanzar(dt)
        val a = jugador
        if (a.recursoDe.isEmpty() || (cuadro and 31) == 0) a.modelo = Escena3d.modeloSkin(e.skin)
        posar(yo, dt, e.accion, e.caido, e.apunta, e.rumbo)
        val s = sigue
        s.x = a.x; s.y = a.y; s.z = a.z; s.rumbo = a.rumbo; s.velocidad = a.velocidad
        camara.actualizar(dt, s, yo.piso.nivel, aspecto)
        mirar()
        losDemas(dt, calidad)
        if ((cuadro and 7) == 0 || nivelLetrero != nivel) nombrar()
        cuadro++
    }

    /** Pasa la cámara a [mirada] y decide desde qué celdas se mira. */
    private fun mirar() {
        val m = mirada; val c = camara; val n = yo.piso.nivel
        m.x = c.x; m.y = c.y; m.z = c.z; m.yaw = c.yaw; m.pitch = c.pitch; m.fov = c.fov; m.vista = c.vista; m.nivel = n
        m.cuerpo = !c.encima
        m.celda = celda(n, jugador.x, jugador.z, m.celda)
        m.celdaCamara = if (c.vista == Vista3d.CHINATOWN) m.celda else celda(c.nivel, c.x, c.z, m.celdaCamara)
        if (m.celdaCamara != m.celda) return
        // En una escalera se ven los dos pisos que une, sin importar en cuál diga la regla que se está: así nada se borra al cruzar la línea.
        val l = paquete.escaleras
        for (i in l.indices) {
            val e = l[i]; val q = e.caja
            if ((n == e.de || n == e.a) && a(q)) { m.celdaCamara = paquete.celdaEn(if (n == e.de) e.a else e.de, jugador.x, jugador.z, -1); return }
        }
    }

    private fun a(caja: FloatArray) = jugador.x >= caja[0] && jugador.z >= caja[1] && jugador.x <= caja[2] && jugador.z <= caja[3]

    /**
     * La celda de un punto. En el grueso de un muro se conserva la de antes, pero solo mientras siga junto a ella: si no, al aparecer en otro
     * lado se seguiría dibujando el cuarto equivocado.
     */
    private fun celda(nivel: Int, x: Float, z: Float, antes: Int): Int {
        val junto = antes >= 0 && paquete.datos.celdas[antes].let { it.nivel == nivel && it.lejos(x, z) < JUNTO * JUNTO }
        return paquete.celdaEn(nivel, x, z, if (junto) antes else -1)
    }

    private fun losDemas(dt: Float, calidad: Calidad3d) {
        val m = mirada; val tope = tope(calidad); val arriba = m.vista == Vista3d.CHINATOWN
        gente.clear()
        var i = 0
        while (i < otros.size) {
            val o = otros[i]
            if (o.visto != cuadro) { otros[i] = otros[otros.size - 1]; otros.removeAt(otros.size - 1); continue }
            i++
            o.avanzar(dt); posar(o, dt, o.accion, o.caido, false, Float.NaN)
            o.celda = celda(o.piso.nivel, o.a.x, o.a.z, o.celda)
            if (gente.size < tope && seVe(o.celda, o.piso.nivel, arriba)) gente.add(o.a)
        }
        val queda = tope - gente.size
        if (m.celda != eCelda || m.celdaCamara != eCamara || m.nivel != eNivel || queda != eTope || arriba != eArriba) {
            eCelda = m.celda; eCamara = m.celdaCamara; eNivel = m.nivel; eTope = queda; eArriba = arriba
            elegir(queda, arriba)
        }
        for (k in fijos.indices) {
            val f = fijos[k]
            if (!f.dibuja) continue
            val a = f.a
            if (((cuadro + k) and 15) == 0 || a.farol == 0f) a.farol = luz.en(f.nivel, a.x, a.y + 1f, a.z)
            // De pie, cada tanto se acomoda la ropa o ve el teléfono, como la gente de la calle.
            if (f.espera) a.ponerPose(a.andar(tiempo), tiempo)
            a.animar(tiempo)
            gente.add(a)
        }
    }

    private fun seVe(celda: Int, nivel: Int, arriba: Boolean) = if (arriba) nivel == mirada.nivel else paquete.seVe(mirada.celda, celda) || paquete.seVe(mirada.celdaCamara, celda)

    /** Quién de la gente del paquete ocupa los lugares que hay. El que ya estaba a la vista se queda; los demás entran por importancia. */
    private fun elegir(tope: Int, arriba: Boolean) {
        var n = 0
        for (k in fijos.indices) { val f = fijos[k]; f.dibuja = f.dibuja && n < tope && seVe(f.celda, f.nivel, arriba); if (f.dibuja) n++ }
        for (k in fijos.indices) {
            val f = fijos[k]
            if (n < tope && !f.dibuja && seVe(f.celda, f.nivel, arriba)) { f.dibuja = true; n++ }
        }
    }

    private fun posar(o: Andante, dt: Float, accion: PlayerAction, caido: Boolean, apunta: Boolean, rumbo: Float) {
        val a = o.a
        if (!rumbo.isNaN()) a.girarA(rumbo, dt, 0.09f) else if (a.velocidad > 0.3f) a.girarA(atan2(o.vx, -o.vz), dt, 0.10f)
        a.fase += Animacion3d.zancada(a.velocidad, dt)
        a.ponerPose(
            if (caido) Pose3d.CAIDO else if (accion == PlayerAction.SPECIAL) Pose3d.GOLPEAR else if (apunta && a.velocidad < 1.2f) Pose3d.APUNTAR else a.andar(tiempo),
            tiempo,
        )
        a.animar(tiempo)
        if (((cuadro + a.quien) and 7) == 0 || a.farol == 0f) a.farol = luz.en(o.piso.nivel, a.x, a.y + 1f, a.z)
    }

    /** Solo arma el texto al cambiar de cuarto o de piso. En un vano o donde no hay nombre se queda el del piso. */
    private fun nombrar() {
        val l = paquete.lugarEn(nivel, jugador.x, jugador.z)
        if (l === lugar && nivel == nivelLetrero) return
        // En el grueso de un muro no hay cuarto: se conserva el que había.
        if (l == null && nivel == nivelLetrero && letrero.isNotEmpty()) return
        lugar = l; nivelLetrero = nivel
        val piso = paquete.datos.niveles[nivel.coerceIn(0, paquete.nNiveles - 1)].corto
        letrero = if (l == null || l.letrero.isEmpty()) "${paquete.nombre}, $piso" else "${paquete.nombre}, $piso, ${l.letrero}"
    }

    /** Alguien del paquete: siempre en su lugar. */
    private class Fijo(val a: Actor3d, val nivel: Int, val celda: Int, val elegido: String, val deAntes: String) {
        var dibuja = false
        val espera = a.pose == Pose3d.QUIETO
        fun vestir(hay: Set<String>) { a.modelo = if (elegido in hay) elegido else deAntes }
    }

    companion object {
        private const val MAX_GENTE = 20
        /** Metros que se puede salir un punto de su celda sin dejar de contar como de ella: el grueso de un muro. */
        private const val JUNTO = 0.5f
        /** Altura de asiento para la que están medidas las posturas: 88 cm de cadera menos 7 de muslo. */
        private const val ASIENTO = 0.81f

        /** Cuánta gente se dibuja adentro, contando a los otros jugadores. */
        fun tope(c: Calidad3d): Int = when (c) { Calidad3d.ALTA -> MAX_GENTE; Calidad3d.MEDIA -> 14; Calidad3d.BAJA -> 8 }
    }
}

/**
 * Alguien que se mueve según los avisos del juego, que llegan a saltos: cada 33 ms el jugador y cada 100 los de la red. Se le dibuja
 * recorriendo el tramo entre el lugar donde iba y el último aviso. Nunca se adelanta: los dos extremos son lugares donde cabe, y así no
 * asoma del otro lado de un muro al frenar contra él.
 */
internal class Andante(val a: Actor3d, t: TerrenoInterior) {
    val piso = Nivel3d(t)
    var puesto = false
        private set
    var celda = -1
    /** Último cuadro en que se avisó de él. */
    var visto = -1
    var accion = PlayerAction.IDLE
    var caido = false
    var elegido = ""; var deAntes = ""
    var vx = 0f
        private set
    var vz = 0f
        private set
    private var ox = 0f; private var oz = 0f; private var tx = 0f; private var tz = 0f
    /** Lo que lleva del tramo, lo que tarda en recorrerlo y los segundos desde el último aviso. */
    private var lleva = 0f; private var dura = 0.05f; private var desde = 1f
    private var nivelJuego = 0; private var enOtro = 0f

    fun vestir(hay: Set<String>) { if (elegido.isNotEmpty()) a.modelo = if (elegido in hay || deAntes.isEmpty()) elegido else deAntes }

    fun aparecer(nivel: Int, x: Float, z: Float) {
        piso.poner(nivel, x, z); nivelJuego = nivel; puesto = true
        ox = x; oz = z; tx = x; tz = z; vx = 0f; vz = 0f; lleva = 1f; desde = 1f; enOtro = 0f; celda = -1
        a.x = x; a.y = piso.y; a.z = z; a.velocidad = 0f
    }

    fun muestra(nivel: Int, x: Float, z: Float) {
        val dx = x - tx; val dz = z - tz
        if (!puesto || dx * dx + dz * dz > SALTO * SALTO) { aparecer(nivel, x, z); return }
        nivelJuego = nivel
        if (dx == 0f && dz == 0f) return
        // Cada cuánto avisa; después de un rato quieto no dice nada.
        if (desde < 0.3f) dura += (desde - dura) * 0.2f
        ox = piso.x; oz = piso.z; tx = x; tz = z; lleva = 0f; desde = 0f
    }

    fun avanzar(dt: Float) {
        desde += dt; lleva += dt
        // Un poco más de lo que tarda el siguiente aviso: así siempre llega antes de quedarse parado.
        val f = min(1f, lleva / (dura * 1.25f).coerceIn(0.03f, 0.3f)); val x = ox + (tx - ox) * f; val z = oz + (tz - oz) * f
        if (dt > 0f) { val k = suavizado(dt, 0.08f); vx += ((x - piso.x) / dt - vx) * k; vz += ((z - piso.z) / dt - vz) * k }
        piso.mover(x, z, dt)
        // El piso sale de por dónde camina lo dibujado, que va atrás del juego. Si al llegar no coinciden, no fue por una escalera.
        enOtro = if (piso.nivel != nivelJuego && f >= 1f) enOtro + dt else 0f
        if (enOtro > 0.25f) aparecer(nivelJuego, tx, tz)
        a.x = piso.x; a.y = piso.y; a.z = piso.z; a.velocidad = sqrt(vx * vx + vz * vz)
    }

    private companion object {
        /** Más lejos que esto de un aviso a otro no caminó: apareció ahí. */
        const val SALTO = 3f
    }
}
