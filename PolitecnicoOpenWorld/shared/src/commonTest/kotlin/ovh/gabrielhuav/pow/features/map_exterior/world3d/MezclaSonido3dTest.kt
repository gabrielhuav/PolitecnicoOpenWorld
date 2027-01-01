package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d as S

/** La mezcla vuelta por vuelta: qué canales suenan, cuándo se dispara cada sonido suelto y qué música toca. */
class MezclaSonido3dTest {
    private val m = MezclaSonido3d(Random(7))
    private val o = Oyente3d()
    private val lugar = LugarSonido3d()
    private val calle = ArrayList<Actor3d>()
    private var ahora = 1_000_000L

    private val propio get() = m.voces.subList(0, 3)
    private val fondo get() = m.voces[3]
    private val trafico get() = m.voces.drop(9)
    private fun suena(s: S) = m.voces.any { it.suena && it.sonido == s }

    private fun coche(id: String, x: Float, z: Float, v: Float = 10f, modelo: String = "") =
        Actor3d(id, ClaseActor.COCHE).also { it.x = x; it.z = z; it.velocidad = v; it.modelo = modelo; calle.add(it) }

    /** Da [n] vueltas de una décima de segundo y cuenta todo lo suelto que sonó. */
    private fun vueltas(n: Int, cada: () -> Unit = {}): Map<S, Int> {
        val sonaron = HashMap<S, Int>()
        repeat(n) {
            cada(); ahora += 100
            m.actualizar(o, lugar, calle, ahora, 0.1f)
            for (i in 0 until m.sueltos.n) sonaron[m.sueltos.sonido[i]] = (sonaron[m.sueltos.sonido[i]] ?: 0) + 1
        }
        return sonaron
    }

    private fun manejar(modelo: String = "tsuru", v: Float = 0f) { o.conduciendo = true; o.coche = "mio"; o.familia = FamiliaMotor.de(modelo); o.velocidad = v }

    @Test
    fun a_pie_y_quieto_solo_se_oye_la_calle() {
        assertTrue(vueltas(40).isEmpty())
        assertTrue(fondo.suena)
        assertEquals(1, m.voces.count { it.suena })
    }

    @Test
    fun el_motor_arranca_cambia_de_bucle_con_la_velocidad_y_se_apaga_al_bajar() {
        vueltas(3); manejar()
        val subir = vueltas(10)
        assertFalse(propio.any { it.suena }, "suena antes de arrancar")
        assertEquals(1, subir[S.MOTOR_SEDAN_VIEJO_ARRANQUE])
        vueltas(20)
        assertEquals(listOf(true, false, false), propio.map { it.suena })
        o.velocidad = 26f; vueltas(20)
        assertEquals(listOf(false, false, true), propio.map { it.suena })
        assertEquals(propio[2].izquierda, propio[2].derecha, "el motor propio va al centro")
        o.conduciendo = false; o.velocidad = 0f
        assertEquals(1, vueltas(20)[S.MOTOR_SEDAN_VIEJO_APAGADO])
        assertFalse(propio.any { it.suena })
    }

    @Test
    fun al_subir_suena_el_coche_nuevo_aunque_el_dibujo_siga_con_el_anterior() {
        val escena = Escena3d().also { it.coche.modelo = "vocho" }
        val pesero = (0..99).map { "bus$it" }.first { Escena3d.modeloCoche(CarModel.WAGON, it) == "pesero" }
        vueltas(3)
        o.leer(WorldMapState(isDriving = true, currentVehicleModel = CarModel.WAGON, currentVehicleId = pesero), escena, 0f)
        val s = vueltas(1)
        assertEquals(1, s[S.PUERTA_CAMION]); assertEquals(1, s[S.MOTOR_MICROBUS_ARRANQUE]); assertNull(s[S.PUERTA_COCHE_ABRIR])
        o.leer(WorldMapState(), escena, 0f)
        assertEquals(FamiliaMotor.MICROBUS, o.familia, "al bajar se apaga el que se traía")
        o.leer(WorldMapState(isDriving = true, currentVehicleModel = CarModel.SEDAN, currentVehicleId = "x", isDrivingPoliceCar = true), escena, 0f)
        assertEquals(FamiliaMotor.PATRULLA, o.familia)
    }

    /** Vueltas que tarda en oírse el motor si su arranque dura [ms]. */
    private fun esperaDelMotor(ms: Long): Int {
        m.silencio(); o.conduciendo = false; vueltas(2); manejar(); vueltas(1)
        assertEquals(S.MOTOR_SEDAN_VIEJO_ARRANQUE, m.arranque)
        m.arranqueDura(ms)
        assertNull(m.arranque)
        var n = 1
        while (!propio[0].suena && n < 100) { vueltas(1); n++ }
        return n
    }

    @Test
    fun el_motor_espera_a_su_arranque_dure_lo_que_dure() {
        assertTrue(esperaDelMotor(1_500L) in 19..21)
        assertTrue(esperaDelMotor(3_000L) in 34..36, "el ralentí no se encima en un arranque largo")
        assertTrue(esperaDelMotor(300L) in 11..13)
        assertTrue(esperaDelMotor(0L) in 19..21, "sin medir")
    }

    @Test
    fun la_puerta_suena_al_subir_y_al_bajar_pero_no_al_empezar_ya_manejando() {
        manejar()
        assertNull(vueltas(10)[S.PUERTA_COCHE_ABRIR])
        o.conduciendo = false
        assertEquals(1, vueltas(10)[S.PUERTA_COCHE_CERRAR])
        manejar("pesero")
        val s = vueltas(10)
        assertEquals(1, s[S.PUERTA_CAMION]); assertNull(s[S.PUERTA_COCHE_ABRIR])
    }

    @Test
    fun solo_suenan_los_tres_coches_en_marcha_mas_cercanos_y_cada_uno_con_su_motor() {
        coche("estacionado", 3f, 0f, 0f)
        coche("a", 8f, 0f, modelo = "vocho"); coche("b", -12f, 0f, modelo = "pesero"); coche("c", 0f, 20f); coche("d", 0f, 40f)
        calle.add(Actor3d("persona", ClaseActor.PERSONA).also { it.velocidad = 5f })
        vueltas(10)
        assertEquals(3, trafico.count { it.suena })
        assertTrue(trafico.single { it.sonido == S.MOTOR_AIRE_MARCHA_MEDIA }.let { it.derecha > it.izquierda * 2f })
        assertTrue(trafico.single { it.sonido == S.MOTOR_MICROBUS_MARCHA_MEDIA }.let { it.izquierda > it.derecha * 2f })
    }

    @Test
    fun el_canal_de_un_coche_que_se_va_se_apaga_antes_de_pasar_a_otro() {
        val a = coche("a", 8f, 0f); coche("b", 12f, 0f); coche("c", 0f, 14f); val d = coche("d", 0f, 25f)
        vueltas(10)
        a.x = 200f; d.z = 6f
        var minimo = 1f
        vueltas(14) { minimo = minOf(minimo, trafico.minOf { maxOf(it.izquierda, it.derecha) }) }
        assertTrue(minimo < 0.01f, "el canal se reusó de golpe")
        vueltas(1)
        assertEquals(3, trafico.count { it.suena })
    }

    @Test
    fun dos_coches_parejos_no_se_roban_el_canal() {
        coche("a", 8f, 0f); coche("b", 9f, 0f); val c = coche("c", 20f, 0f); val d = coche("d", 0f, 20.5f)
        vueltas(10)
        c.x = 20.5f; d.z = 20f
        vueltas(10)
        assertEquals(3, trafico.count { it.derecha > it.izquierda * 1.5f })
    }

    @Test
    fun un_canal_que_cambia_de_sonido_pasa_por_el_silencio() {
        vueltas(40)
        lugar.tipo = TipoLugar.AVENIDA
        var minimo = 1f
        vueltas(60) { minimo = minOf(minimo, fondo.izquierda) }
        assertTrue(minimo < 0.01f)
        assertTrue(suena(S.AMBIENTE_AVENIDA_DIA))
        o.hora = 23; vueltas(60)
        assertTrue(suena(S.AMBIENTE_AVENIDA_NOCHE))
    }

    @Test
    fun el_golpazo_usa_el_choque_de_siempre_y_frenar_para_un_alto_no_suena() {
        manejar(v = 24f); vueltas(5)
        o.velocidad = -2.9f
        val s = vueltas(6)
        assertEquals(1, s[S.CHOQUE]); assertEquals(1, s[S.VIDRIO_ROTO])
        o.velocidad = 14f; vueltas(12)
        val alto = vueltas(8) { o.velocidad = maxOf(0.01f, o.velocidad - 1.7f) }
        assertTrue(alto.keys.none { it.name.startsWith("CHOQUE") })
    }

    @Test
    fun contra_un_poste_suena_a_poste() {
        manejar(v = 9f); vueltas(5)
        o.contraPoste = true; o.velocidad = -1f
        assertEquals(1, vueltas(3)[S.CHOQUE_CONTRA_POSTE])
    }

    @Test
    fun un_volantazo_corto_no_rechina_y_uno_sostenido_pasa_de_corto_a_largo() {
        manejar(v = 20f); vueltas(5)
        assertTrue(vueltas(1) { o.rumbo += 0.09f }.isEmpty())
        assertTrue(vueltas(10).keys.none { it.name.startsWith("DERRAPE") })
        val s = vueltas(30) { o.rumbo = normalizarAngulo(o.rumbo + 0.08f) }
        assertEquals(1, s[S.DERRAPE_CORTO]); assertTrue(s.getValue(S.DERRAPE_LARGO) in 1..2)
        vueltas(10); lugar.piso = Piso3d.PASTO
        val t = vueltas(12) { o.rumbo = normalizarAngulo(o.rumbo + 0.08f) }
        assertEquals(1, t[S.DERRAPE_TIERRA])
    }

    @Test
    fun los_pasos_siguen_al_piso_y_no_repiten_la_misma_variante() {
        o.aPie = 2.7f; lugar.piso = Piso3d.PASTO
        var antes: S? = null
        val s = vueltas(50) { for (i in 0 until m.sueltos.n) { assertNotEquals(antes, m.sueltos.sonido[i]); antes = m.sueltos.sonido[i] } }
        assertTrue(s.keys.all { it.name.startsWith("PASO_CAMINANDO_PASTO") }, "$s")
        assertTrue(s.values.sum() in 14..19, "${s.values.sum()} pasos en 5 s")
        o.aPie = 6.6f; o.lluvia = true
        assertTrue(vueltas(20).keys.filter { it.name.startsWith("PASO") }.all { it.name.startsWith("PASO_CORRIENDO_AGUA") })
        o.aPie = 0f
        assertTrue(vueltas(10).keys.none { it.name.startsWith("PASO") })
    }

    @Test
    fun la_sirena_cambia_al_acercarse_y_el_helicoptero_sale_con_cinco_estrellas() {
        o.estrellas = 2
        val p = coche("p", 80f, 0f, modelo = "patrulla").also { it.torreta = true }
        vueltas(20)
        assertTrue(suena(S.SIRENA_POLICIA_LEJANA))
        p.x = 12f; vueltas(20)
        assertTrue(suena(S.SIRENA_POLICIA_CERCANA) && !suena(S.AMBIENTE_HELICOPTERO_LEJANO))
        o.estrellas = 5
        assertEquals(1, vueltas(20)[S.SUBE_NIVEL_BUSQUEDA])
        assertTrue(suena(S.AMBIENTE_HELICOPTERO_LEJANO))
        calle.clear(); o.estrellas = 0
        assertEquals(1, vueltas(40)[S.BAJA_NIVEL_BUSQUEDA])
        assertFalse(suena(S.SIRENA_POLICIA_CERCANA) || suena(S.AMBIENTE_HELICOPTERO_LEJANO))
    }

    @Test
    fun la_musica_sigue_lo_que_pasa() {
        vueltas(2)
        assertEquals(MusicaMundo3d.TEMA_EXPLORACION_DIA, m.musica)
        vueltas(900)
        assertNull(m.musica, "a pie descansa")
        manejar(); vueltas(30)
        assertTrue(m.musica in MusicaMundo3d.RADIO)
        val antes = m.volumenMusica
        o.platica = true; vueltas(1)
        assertTrue(m.volumenMusica < antes / 2f)
        o.estrellas = 1; vueltas(1); assertEquals(MusicaMundo3d.TEMA_PERSECUCION, m.musica)
        o.estrellas = 4; vueltas(1); assertEquals(MusicaMundo3d.TEMA_PERSECUCION_INTENSA, m.musica)
        o.estrellas = 0; o.conduciendo = false; o.misiones = 1; vueltas(1); assertNull(m.musica, "primero la fanfarria")
        vueltas(40); assertEquals(MusicaMundo3d.TEMA_VICTORIA, m.musica)
        m.acaboVictoria(); lugar.plaza = 5f; vueltas(1); assertEquals(MusicaMundo3d.RADIO_CUMBIA_SONIDERA, m.musica)
        m.silencio(); m.despedida(porUnaPuerta = false, derrota = true)
        assertEquals(MusicaMundo3d.TEMA_DERROTA, m.musica)
    }

    @Test
    fun la_victoria_dura_lo_que_su_archivo_y_nunca_mas_de_un_minuto() {
        manejar(); vueltas(30)
        o.misiones = 1; vueltas(40); assertEquals(MusicaMundo3d.TEMA_VICTORIA, m.musica)
        m.acaboVictoria(); vueltas(1); assertTrue(m.musica in MusicaMundo3d.RADIO)
        o.misiones = 2; vueltas(10); m.acaboVictoria(); vueltas(30)
        assertEquals(MusicaMundo3d.TEMA_VICTORIA, m.musica, "la que acabó era la anterior")
        vueltas(590); assertEquals(MusicaMundo3d.TEMA_VICTORIA, m.musica)
        vueltas(20); assertTrue(m.musica in MusicaMundo3d.RADIO, "nadie avisó que acabó")
    }

    @Test
    fun la_patrulla_no_trae_radio() {
        manejar("patrulla"); vueltas(30)
        assertNull(m.musica)
    }

    @Test
    fun la_puerta_de_un_edificio_suena_una_vez_al_irse_y_otra_al_volver() {
        vueltas(3)
        m.silencio(); m.despedida(porUnaPuerta = true, derrota = false)
        assertEquals(S.PUERTA_METALICA_ABRIR, m.sueltos.sonido[0]); assertEquals(1, m.sueltos.n)
        m.silencio(); m.despedida(porUnaPuerta = true, derrota = false)
        assertEquals(0, m.sueltos.n)
        m.silencio()
        assertEquals(1, vueltas(5)[S.PUERTA_METALICA_CERRAR])
    }

    @Test
    fun tumbar_algo_suena_una_vez_y_segun_lo_que_era() {
        vueltas(1); m.tumbado(emptyList(), 10f)
        val bote = Resto3d("bote_gris", 1f, 0.3f, 1f, 0f, 0f, 0f, 0f)
        vueltas(1); m.tumbado(listOf(bote), 10.1f)
        assertEquals(listOf(S.BOTE_BASURA), (0 until m.sueltos.n).map { m.sueltos.sonido[it] })
        bote.edad = 0.3f
        vueltas(1); m.tumbado(listOf(bote), 10.2f)
        assertEquals(0, m.sueltos.n)
    }

    @Test
    fun las_campanas_y_los_avisos_suenan_al_cambiar() {
        lugar.tipo = TipoLugar.CAMPUS; o.hora = 8; vueltas(2)
        o.hora = 9; assertEquals(1, vueltas(3)[S.CAMPANA_ESCOLAR])
        lugar.tipo = TipoLugar.CALLE; o.hora = 12; assertEquals(1, vueltas(3)[S.CAMPANA_IGLESIA])
        o.leyendo = true; assertEquals(1, vueltas(3)[S.PAPEL])
    }

    @Test
    fun no_caben_mas_canales_que_los_que_reserva_el_banco() {
        assertEquals(12, m.voces.size)
        assertTrue(m.voces.size < ReglasSonido3d.CANALES)
    }

    @Test
    fun al_callar_no_queda_nada_y_al_volver_no_hay_puertas_ni_choques_viejos() {
        coche("a", 8f, 0f); manejar(v = 25f); vueltas(10)
        m.silencio()
        assertFalse(m.voces.any { it.suena })
        assertEquals(0, m.sueltos.n)
        o.conduciendo = false; o.velocidad = 0f
        assertTrue(vueltas(1).isEmpty())
    }
}
