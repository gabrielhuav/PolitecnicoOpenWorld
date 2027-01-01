package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.features.audio.BancoSonidos3d
import java.io.File
import kotlin.random.Random
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d as S

/**
 * Lo peor que se puede juntar: una plaza con puestos y bocinas, tráfico, lluvia, la policía encima y una pelea o un choque tras otro.
 * Cuenta cuántos canales se piden a la vez, a quién calla Android cuando no alcanzan y cuánto se lee del disco, con los archivos de verdad.
 */
class EscenaCargadaTest {
    private val largo = LongArray(S.entries.size)
    private val peso = IntArray(S.entries.size)

    init {
        for (s in S.entries) { val b = File("src/main/assets/${s.ruta}").readBytes(); largo[s.ordinal] = LargoOgg.milisegundos(b); peso[s.ordinal] = LargoOgg.bytes(b) }
    }

    private class Pista(val s: S, val desde: Long, val hasta: Long, val prioridad: Int)

    /** Hace lo mismo que `BancoSonidos3d` y SoundPool: sin canal libre, el nuevo calla al suelto de menos prioridad y, entre iguales, al más viejo. */
    private inner class Bocinas {
        val bucles = arrayOfNulls<S>(ReglasSonido3d.VOCES)
        private var sueltos = listOf<Pista>()
        private var pedidos = listOf<Pista>()
        private val memoria = MemoriaSonidos3d(S.entries.size, BancoSonidos3d.TOPE_BYTES)
        var masALaVez = 0
        /** A quién callaron antes de tiempo, y quién no sonó. */
        val cortados = HashMap<String, Int>()
        var leidos = 0L
        var noCupo = 0

        private fun tener(s: S, ms: Long) {
            val i = s.ordinal
            memoria.enUso(i, ms + RECIENTE_MS)
            if (memoria.esta(i)) return
            for (b in bucles) if (b != null) memoria.enUso(b.ordinal, ms + RECIENTE_MS)
            while (true) {
                val sale = memoria.sobra(peso[i], ms)
                if (sale == MemoriaSonidos3d.CABE) break
                if (sale == MemoriaSonidos3d.NO_CABE) { noCupo++; return }
                memoria.sale(sale)
            }
            memoria.entra(i, peso[i]); memoria.enUso(i, ms + RECIENTE_MS); leidos += peso[i]
        }

        fun bucles(voces: List<Voz3d>, ms: Long) {
            for (i in voces.indices) { bucles[i] = voces[i].sonido.takeIf { voces[i].suena }; bucles[i]?.let { tener(it, ms) } }
        }

        fun tocar(s: S, ms: Long, prioridad: Int) {
            sueltos = sueltos.filter { it.hasta > ms }; pedidos = pedidos.filter { it.hasta > ms }
            if (sueltos.any { it.s == s }) return
            tener(s, ms)
            val nuevo = Pista(s, ms, ms + largo[s.ordinal], prioridad)
            val ocupados = bucles.count { it != null }
            pedidos = pedidos + nuevo; masALaVez = maxOf(masALaVez, ocupados + pedidos.size)
            if (ocupados + sueltos.size >= ReglasSonido3d.CANALES) {
                val fuera = sueltos.filter { it.prioridad <= prioridad }.minWithOrNull(compareBy({ it.prioridad }, { it.desde }))
                cortados.merge((fuera ?: nuevo).s.familia, 1, Int::plus)
                if (fuera == null) return
                sueltos = sueltos - fuera
            }
            sueltos = sueltos + nuevo; memoria.enUso(s.ordinal, nuevo.hasta)
        }
    }

    /** Cinco minutos de juego, con la policía desde el segundo 2 y a cinco estrellas desde el 20. */
    private fun cincoMinutos(manejando: Boolean): Bocinas {
        val m = MezclaSonido3d(Random(7)); val variantes = Variantes3d(Random(3)); val azar = Random(5); val b = Bocinas()
        val o = Oyente3d().also { it.hora = 13; it.lluvia = true }
        val lugar = LugarSonido3d().also { it.plaza = 10f; it.comida = 4f; it.puesto = S.PUESTO_TACOS_PLANCHA; it.techo = 4f; it.bafles = 12f }
        val calle = ArrayList<Actor3d>()
        fun coche(id: String, x: Float, modelo: String) = Actor3d(id, ClaseActor.COCHE).also { it.x = x; it.velocidad = 9f; it.modelo = modelo; calle.add(it) }
        coche("a", 8f, "vocho"); coche("b", -13f, "pesero"); coche("c", 18f, "taxi"); coche("p", 15f, "patrulla").torreta = true
        if (manejando) { o.conduciendo = true; o.coche = "mio"; o.orilla = -2f } else o.aPie = 6.6f
        fun cae(n: Int) { calle.removeAll { it.clase == ClaseActor.PERSONA }; calle.add(Actor3d("x$n", ClaseActor.PERSONA).also { it.x = 2f; it.pose = Pose3d.CAIDO }) }

        var cola = listOf<Triple<Long, S, Int>>()
        for (n in 1..3_000) {
            val ms = 1_000_000L + n * 100L
            if (n == 20) { o.estrellas = 2; o.policias = 2 }
            if (n == 200) o.estrellas = 5
            if (manejando) {
                // Cada cinco segundos se estrella a 86 km/h; cada siete atropella a alguien.
                o.velocidad = if (n % 50 == 0) -2.9f else 24f * minOf(1f, (n % 50) / 20f)
                if (n % 70 == 0) cae(n)
            } else {
                // Lo que no decide la mezcla: un golpe cada seis décimas, y la policía, que pega cada dos segundos y dispara cada uno y medio.
                if (n % 6 == 0) cola = cola + Triple(ms + 300, variantes.otra(if (azar.nextInt(4) == 0) S.GOLPE_PATADA_1 else S.GOLPE_PUNO_1), 1)
                if (n % 20 == 0) cola = cola + Triple(ms, variantes.otra(S.COMBATE_POLICIA_H_ATAQUE), 1)
                if (n % 15 == 0) cola = cola + Triple(ms, variantes.otra(S.DISPARO_LEJANO_1), 1)
                if (n % 40 == 0) cae(n)
            }
            m.actualizar(o, lugar, calle, ms, 0.1f)
            // El coche se lleva un puesto cada seis segundos.
            m.tumbado(if (manejando && n % 60 == 0) listOf(Resto3d("puesto_tacos", 1f, 0.3f, 1f, 0f, 0f, 0f, 0f)) else emptyList(), n * 0.1f)
            b.bucles(m.voces, ms)
            for (i in 0 until m.sueltos.n) cola = cola + Triple(ms + m.sueltos.espera[i], m.sueltos.sonido[i], if (m.sueltos.adorno[i]) 0 else 1)
            val (ya, luego) = cola.partition { it.first < ms + 100 }
            cola = luego
            for ((cuando, s, prioridad) in ya.sortedBy { it.first }) b.tocar(s, cuando, prioridad)
        }
        return b
    }

    @Test
    fun en_una_pelea_con_todo_encima_no_se_pierde_nada() {
        val b = cincoMinutos(manejando = false)
        assertTrue("${b.masALaVez} a la vez", b.masALaVez in 12..ReglasSonido3d.CANALES)
        assertEquals(emptyMap<String, Int>(), b.cortados)
        disco(b)
    }

    /** Manejando sí se piden más de los que hay: lo que se pierde es lo que menos falta hace, nunca el choque ni a quién se lleva. */
    @Test
    fun chocando_en_plena_persecucion_solo_se_pierde_lo_de_adorno() {
        val b = cincoMinutos(manejando = true)
        assertTrue("${b.masALaVez} a la vez", b.masALaVez in 14..20)
        assertEquals("${b.cortados}", emptySet<String>(), b.cortados.keys - setOf("TRUENO", "DEFENSA_CAE", "HELICOPTERO_PASA"))
        disco(b)
    }

    /** Lo que ya sonó sigue en memoria: en cinco minutos se lee poco, y siempre hay lugar para lo que se pide. */
    private fun disco(b: Bocinas) {
        assertEquals("sin lugar en memoria", 0, b.noCupo)
        assertTrue("${b.leidos / 5} bytes por minuto", b.leidos / 5 < 1_500_000)
    }

    private companion object { const val RECIENTE_MS = 1_500L }
}
