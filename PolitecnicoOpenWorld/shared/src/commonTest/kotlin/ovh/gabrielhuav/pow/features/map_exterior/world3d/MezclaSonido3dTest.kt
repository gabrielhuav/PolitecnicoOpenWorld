package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.survival.Weather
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

    /** Cuántas veces sonó la familia que empieza en [primero], sin importar cuál de sus variantes. */
    private fun Map<S, Int>.de(primero: S): Int = entries.sumOf { if (it.key.familia == primero.familia) it.value else 0 }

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
        assertEquals(1, s[S.CHOQUE]); assertEquals(1, s.de(S.VIDRIO_ROTO)); assertEquals(0, s.de(S.CAMBIO_VELOCIDAD), "el rebote no es meter reversa")
        o.velocidad = 14f; vueltas(12)
        val alto = vueltas(8) { o.velocidad = maxOf(0.01f, o.velocidad - 1.7f) }
        assertTrue(alto.keys.none { it.name.startsWith("CHOQUE") })
    }

    @Test
    fun meter_reversa_suena_a_cambio() {
        manejar(v = 3f); vueltas(40)
        val s = vueltas(8) { o.velocidad = maxOf(-3f, o.velocidad - 1.7f) }
        assertEquals(1, s.de(S.CAMBIO_VELOCIDAD)); assertTrue(s.keys.none { it.name.startsWith("CHOQUE") })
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
        vueltas(10); lugar.rodado = Piso3d.PASTO
        val t = vueltas(12) { o.rumbo = normalizarAngulo(o.rumbo + 0.08f) }
        assertEquals(1, t[S.DERRAPE_TIERRA])
    }

    @Test
    fun los_pasos_siguen_al_piso_y_no_repiten_la_misma_variante() {
        o.aPie = Movimiento3d.CAMINAR.toFloat(); lugar.piso = Piso3d.PASTO
        var antes: S? = null
        val s = vueltas(50) { for (i in 0 until m.sueltos.n) { assertNotEquals(antes, m.sueltos.sonido[i]); antes = m.sueltos.sonido[i] } }
        assertTrue(s.keys.all { it.name.startsWith("PASO_CAMINANDO_PASTO") }, "$s")
        assertTrue(s.values.sum() in 8..11, "${s.values.sum()} pasos en 5 s")
        o.aPie = Movimiento3d.TROTAR.toFloat(); assertTrue(vueltas(20).keys.all { it.name.startsWith("PASO_CORRIENDO_PASTO") })
        o.aPie = Movimiento3d.CORRER.toFloat(); o.lluvia = true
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
        assertEquals(1, vueltas(20)[S.SUBE_NIVEL_BUSQUEDA_4])
        assertTrue(suena(S.AMBIENTE_HELICOPTERO_LEJANO))
        calle.clear(); o.estrellas = 0
        assertEquals(1, vueltas(40).de(S.BAJA_NIVEL_BUSQUEDA))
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
        m.acaboVictoria(); lugar.bafles = 5f; vueltas(1); assertEquals(MusicaMundo3d.PLAZA_SONIDERO, m.musica)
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
        assertEquals(listOf(S.BOTE_BASURA.familia), (0 until m.sueltos.n).map { m.sueltos.sonido[it].familia })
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
    fun cada_bucle_tiene_su_canal_y_sobran_para_los_sueltos() {
        assertEquals(ReglasSonido3d.VOCES, m.voces.size)
        assertTrue(ReglasSonido3d.VOCES + 4 <= ReglasSonido3d.CANALES)
    }

    @Test
    fun la_alarma_usa_el_canal_del_puesto_y_se_lo_devuelve() {
        lugar.comida = 3f; o.hora = 12; vueltas(40)
        assertTrue(suena(S.AMBIENTE_FONDA_PLATOS))
        val ajeno = (0..99).map { "c$it" }.first { it.hashCode().mod(3) == 0 }
        coche(ajeno, 2f, 0f, v = 0f); vueltas(1)
        manejar(); o.coche = ajeno; vueltas(20)
        assertTrue(suena(S.ALARMA_COCHE)); assertFalse(suena(S.AMBIENTE_FONDA_PLATOS))
        vueltas(80)
        assertTrue(suena(S.AMBIENTE_FONDA_PLATOS)); assertFalse(suena(S.ALARMA_COCHE))
    }

    /** El fondo que queda después de un rato en este lugar. */
    private fun fondoDe(tipo: TipoLugar, hora: Int): S { lugar.tipo = tipo; o.hora = hora; vueltas(60); return fondo.sonido }

    @Test
    fun cada_lugar_tiene_su_fondo_segun_la_hora() {
        assertEquals(S.AMBIENTE_AVENIDA_AMANECER, fondoDe(TipoLugar.AVENIDA, 5)); assertEquals(S.AMBIENTE_HORA_PICO, fondoDe(TipoLugar.AVENIDA, 8))
        assertEquals(S.AMBIENTE_AVENIDA_DIA, fondoDe(TipoLugar.AVENIDA, 9)); assertEquals(S.AMBIENTE_HORA_PICO, fondoDe(TipoLugar.AVENIDA, 19))
        assertEquals(S.AMBIENTE_AVENIDA_NOCHE, fondoDe(TipoLugar.AVENIDA, 20))
        assertEquals(S.AMBIENTE_CALLE_TRANQUILA, fondoDe(TipoLugar.CALLE, 12)); assertEquals(S.AMBIENTE_COLONIA_NOCHE, fondoDe(TipoLugar.CALLE, 22))
        assertEquals(S.AMBIENTE_CAMPUS, fondoDe(TipoLugar.CAMPUS, 10)); assertEquals(S.AMBIENTE_NOCHE_GRILLOS, fondoDe(TipoLugar.CAMPUS, 2))
        assertEquals(S.AMBIENTE_PARQUE_PAJAROS, fondoDe(TipoLugar.VERDE, 10)); assertEquals(S.AMBIENTE_VIENTO_ARBOLES, fondoDe(TipoLugar.VERDE, 17))
        o.niebla = true; assertEquals(S.AMBIENTE_VIENTO_ARBOLES, fondoDe(TipoLugar.VERDE, 10)); o.niebla = false
        lugar.plaza = 20f; assertEquals(S.AMBIENTE_PLAZA_TARDE, fondoDe(TipoLugar.CALLE, 12))
        lugar.plaza = 33f; assertEquals(S.AMBIENTE_PLAZA_TARDE, fondoDe(TipoLugar.CALLE, 12), "en la orilla no va y viene")
        lugar.cancha = true; assertEquals(S.AMBIENTE_CANCHA, fondoDe(TipoLugar.CALLE, 12))
        assertEquals(S.AMBIENTE_COLONIA_NOCHE, fondoDe(TipoLugar.CALLE, 22))
        o.zombis = true; assertEquals(S.AMBIENTE_ZOMBIS_LEJOS, fondoDe(TipoLugar.CALLE, 22))
        o.apagon = true; assertEquals(S.AMBIENTE_APAGON, fondoDe(TipoLugar.CALLE, 22))
        assertEquals(S.AMBIENTE_CANCHA, fondoDe(TipoLugar.CALLE, 12), "de día el apagón y los zombis no cambian el fondo")
    }

    @Test
    fun cada_puesto_suena_a_lo_que_vende_y_descansa_de_madrugada_y_sin_luz() {
        lugar.comida = 3f; lugar.puesto = S.PUESTO_TROMPO_PASTOR; vueltas(40)
        assertTrue(suena(S.PUESTO_TROMPO_PASTOR))
        o.friendo = true; vueltas(60); assertTrue(suena(S.PUESTO_FRITURA)); assertFalse(suena(S.PUESTO_TROMPO_PASTOR)); o.friendo = false
        o.fogata = true; vueltas(60); assertTrue(suena(S.FUEGO)); o.fogata = false
        lugar.puesto = S.PUESTO_JUGOS; lugar.comida = 17f; vueltas(60); assertFalse(suena(S.PUESTO_JUGOS) || suena(S.FUEGO))
        lugar.puesto = S.AMBIENTE_MERCADO; vueltas(60); assertTrue(suena(S.AMBIENTE_MERCADO), "la hilera se oye de más lejos")
        o.hora = 3; vueltas(60); assertFalse(suena(S.AMBIENTE_MERCADO))
        o.hora = 12; vueltas(60); assertTrue(suena(S.AMBIENTE_MERCADO))
        o.apagon = true; vueltas(60); assertFalse(suena(S.AMBIENTE_MERCADO))
    }

    @Test
    fun la_lluvia_cambia_de_noche_bajo_techo_y_en_la_cabina() {
        o.lluvia = true; o.hora = 12; vueltas(60)
        assertTrue(suena(MezclaSonido3d.lluviaDe(12)))
        o.hora = 23; vueltas(60); assertTrue(suena(S.AMBIENTE_TORMENTA))
        // El mapa isométrico de la supervivencia escoge la lluvia con la misma cuenta.
        assertEquals(setOf(S.AMBIENTE_TORMENTA), ((20..23) + (0..5)).map(MezclaSonido3d::lluviaDe).toSet())
        assertEquals(setOf(S.AMBIENTE_LLUVIA_FUERTE, S.AMBIENTE_LLUVIA_LIGERA), (6..19).map(MezclaSonido3d::lluviaDe).toSet())
        lugar.techo = 2f
        val s = vueltas(300)
        assertTrue(suena(S.AMBIENTE_LLUVIA_SOBRE_LAMINA)); assertTrue(s.de(S.LLUVIA_GOTA_1) in 4..20, "${s.de(S.LLUVIA_GOTA_1)} gotas en 30 s")
        assertNull(s[S.LIMPIAPARABRISAS])
        manejar(); o.enCabina = true
        val c = vueltas(170)
        assertEquals(S.AMBIENTE_DENTRO_COCHE_LLUVIA, fondo.sonido); assertFalse(m.voces[5].suena)
        assertEquals(10, c[S.LIMPIAPARABRISAS])
    }

    @Test
    fun las_llantas_suenan_al_piso_y_el_viento_las_tapa_sin_ir_y_venir() {
        val llantas = m.voces[8]
        vueltas(5); assertFalse(llantas.suena)
        manejar(v = 12f); vueltas(20)
        fun con(p: Piso3d): S { lugar.rodado = p; vueltas(20); assertTrue(llantas.suena); return llantas.sonido }
        assertEquals(S.LLANTA_ASFALTO, con(Piso3d.CONCRETO)); assertEquals(S.LLANTA_PASTO, con(Piso3d.PASTO)); assertEquals(S.LLANTA_TIERRA, con(Piso3d.GRAVA))
        assertEquals(S.LLANTA_ADOQUIN, con(Piso3d.LOSETA))
        o.lluvia = true; assertEquals(S.LLANTA_MOJADA, con(Piso3d.CONCRETO))
        o.velocidad = 21f; assertEquals(S.VIENTO_VELOCIDAD, con(Piso3d.CONCRETO))
        o.velocidad = 18.5f; assertEquals(S.VIENTO_VELOCIDAD, con(Piso3d.CONCRETO))
        o.velocidad = 17f; assertEquals(S.LLANTA_MOJADA, con(Piso3d.CONCRETO))
        o.velocidad = 0f; vueltas(20); assertFalse(llantas.suena, "parado no rueda")
    }

    @Test
    fun el_coche_maltratado_suena_roto_a_cualquier_velocidad() {
        manejar(v = 20f); o.maltratado = true; vueltas(30)
        assertTrue(suena(S.MOTOR_DANADO)); assertTrue(propio[2].suena, "sus marchas siguen")
        o.maltratado = false; vueltas(30); assertFalse(suena(S.MOTOR_DANADO))
    }

    /** Maneja derecho hacia el norte [n] vueltas a [v] m/s, moviéndose de verdad. */
    private fun rodar(n: Int, v: Float): Map<S, Int> { o.velocidad = v; return vueltas(n) { o.z -= v * 0.1f } }

    @Test
    fun un_tope_suena_una_vez_por_pasada_y_mas_fuerte_entre_mas_rapido() {
        for (i in 0..2) { lugar.topes[i * 2] = (i - 1) * 3f; lugar.topes[i * 2 + 1] = -20f }
        lugar.nTopes = 3
        manejar(); vueltas(20)
        o.x = 1.5f; o.z = 0f; rodar(1, 0f)
        assertEquals(1, rodar(30, 10f).de(S.TOPE_1), "entre dos pedazos del tope también se siente")
        o.z = 0f; assertEquals(0, rodar(1, 10f).de(S.TOPE_1), "regresar de golpe no es pasar encima")
        assertEquals(1, rodar(20, 27f).de(S.TOPE_1), "ni a toda velocidad se salta")
        o.z = -20.5f; rodar(1, 0f); assertEquals(0, rodar(30, 0f).de(S.TOPE_1), "parado encima no suena")
        o.x = 30f; o.z = 0f; rodar(1, 0f); assertEquals(0, rodar(30, 10f).de(S.TOPE_1), "en la calle de junto")
    }

    @Test
    fun coladeras_baches_y_banquetas_suenan_al_pasar() {
        lugar.coladeras[0] = 0f; lugar.coladeras[1] = -20f; lugar.nColaderas = 1
        manejar(); o.orilla = -3f; vueltas(20)
        assertEquals(1, rodar(30, 10f).de(S.BACHE_1))
        lugar.nColaderas = 0; assertEquals(0, rodar(100, 10f).de(S.BACHE_1))
        lugar.bacheada = true; assertTrue(rodar(300, 10f).de(S.BACHE_1) in 3..12)
        assertEquals(0, rodar(100, 0f).de(S.BACHE_1)); lugar.bacheada = false
        rodar(5, 6f); o.orilla = 1f; assertEquals(1, rodar(10, 6f).de(S.BANQUETA_SUBIR_1))
        o.orilla = 0.1f; assertEquals(0, rodar(10, 6f).de(S.BANQUETA_SUBIR_1), "al ras no cuenta")
        o.orilla = -1f; assertEquals(1, rodar(10, 6f).de(S.BANQUETA_SUBIR_1))
        lugar.tipo = TipoLugar.VERDE; o.orilla = 1f; assertEquals(0, rodar(10, 6f).de(S.BANQUETA_SUBIR_1))
    }

    @Test
    fun el_de_atras_pita_si_el_jugador_le_estorba_y_no_si_esta_en_la_banqueta() {
        manejar(); o.orilla = -2f; vueltas(30)
        val a = coche("a", 0f, 30f); vueltas(10)
        a.z = 7f; a.velocidad = 0f
        assertEquals(0, vueltas(28).de(S.CLAXON_LARGO_1)); assertEquals(1, vueltas(20).de(S.CLAXON_LARGO_1))
        o.orilla = 1f; assertEquals(0, vueltas(200).de(S.CLAXON_LARGO_1))
        o.orilla = -2f; a.z = -7f; assertEquals(0, vueltas(200).de(S.CLAXON_LARGO_1), "va adelante: no le estorba")
    }

    /** Esperan unos doce segundos: en ese rato alcanza a oírse, pero no en cada alto. */
    @Test
    fun el_que_espera_parado_a_veces_pisa_el_acelerador() {
        val a = coche("a", 8f, 10f); var s = 0
        repeat(20) { a.velocidad = 9f; vueltas(10); a.velocidad = 0f; s += vueltas(120).de(S.ACELERONES_1) }
        assertTrue(s in 4..20, "$s en 20 altos")
    }

    @Test
    fun un_coche_estacionado_no_acelera_ni_pita() {
        coche("estacionado", 0f, 7f, v = 0f); o.orilla = -2f
        val s = vueltas(1_200)
        assertEquals(0, s.de(S.CLAXON_LARGO_1)); assertEquals(0, s.de(S.ACELERONES_1))
    }

    @Test
    fun nunca_hay_dos_adornos_a_la_vez_ni_tapan_lo_que_importa() {
        lugar.comida = 3f; lugar.puesto = S.PUESTO_TACOS_PLANCHA; lugar.paletas = 10f; lugar.globero = 10f; lugar.plaza = 10f
        var ultimo = 0L; var cuantos = 0
        val s = vueltas(6_000) {
            var ahorita = 0
            for (i in 0 until m.sueltos.n) if (m.sueltos.adorno[i]) ahorita++
            assertTrue(ahorita <= 1)
            if (ahorita == 1) { assertTrue(ahora - ultimo >= ReglasSonido3d.ENTRE_ADORNOS_MS, "se encimaron"); ultimo = ahora; cuantos++ }
        }
        assertTrue(cuantos in 40..86, "$cuantos adornos en diez minutos")
        for (f in listOf(S.CUCHILLO_TABLA_1, S.PLANCHA_VOLTEAR_1, S.CAMPANA_PALETERO_1, S.SILBATO_GLOBERO, S.AVE_CANTO_1, S.PALOMA_ARRULLO_1, S.AVION_PASA)) assertTrue(s.de(f) > 0, "$f")
        o.estrellas = 2; vueltas(1)
        vueltas(1_000) { for (i in 0 until m.sueltos.n) assertFalse(m.sueltos.adorno[i], "huyendo no hay adornos") }
        manejar(v = 24f); o.estrellas = 0; vueltas(30); o.velocidad = -2.9f; vueltas(1)
        for (i in 0 until m.sueltos.n) if (m.sueltos.sonido[i] == S.CHOQUE) assertFalse(m.sueltos.adorno[i])
    }

    @Test
    fun de_noche_ladran_lejos_y_con_lluvia_no_cantan_las_aves() {
        o.hora = 23
        val s = vueltas(6_000)
        assertTrue(s.de(S.PERRO_LEJANO_1) in 2..10); assertEquals(0, s.de(S.AVE_CANTO_1))
        o.hora = 12; o.lluvia = true
        val l = vueltas(3_000)
        assertEquals(0, l.de(S.AVE_CANTO_1)); assertTrue(l.de(S.TRUENO_1) in 4..16)
    }

    @Test
    fun el_perro_de_cada_casa_ladra_una_vez_y_de_su_lado() {
        lugar.perro = 20f; lugar.perroX = 20f; lugar.perroCasa = 7L
        assertEquals(0, vueltas(20).de(S.PERRO_LADRA_1))
        o.x = 12f; var derecha = false
        assertEquals(1, vueltas(20) { for (i in 0 until m.sueltos.n) derecha = derecha || m.sueltos.derecha[i] > m.sueltos.izquierda[i] * 2f }.de(S.PERRO_LADRA_1))
        assertTrue(derecha)
        o.x = 0f; vueltas(20); o.x = 12f; assertEquals(0, vueltas(100).de(S.PERRO_LADRA_1), "ya le ladró")
        lugar.perroCasa = 8L; assertEquals(1, vueltas(20).de(S.PERRO_LADRA_1))
    }

    @Test
    fun las_palomas_vuelan_al_llegar_corriendo() {
        lugar.plaza = 20f; o.aPie = 2f; assertEquals(0, vueltas(30).de(S.PALOMA_VUELO_1))
        o.aPie = 6f; assertEquals(1, vueltas(100).de(S.PALOMA_VUELO_1))
        lugar.plaza = 60f; vueltas(5); lugar.plaza = 20f; assertEquals(1, vueltas(100).de(S.PALOMA_VUELO_1))
    }

    @Test
    fun las_cortinas_suenan_a_las_nueve_donde_hay_negocios() {
        o.hora = 9; assertEquals(0, vueltas(600).de(S.CORTINA_LOCAL_1))
        lugar.negocio = 15f; assertTrue(vueltas(600).de(S.CORTINA_LOCAL_1) > 0)
        o.hora = 10; assertEquals(0, vueltas(600).de(S.CORTINA_LOCAL_1))
    }

    private fun persona(modelo: String, x: Float, pose: Pose3d = Pose3d.QUIETO) = Actor3d(modelo, ClaseActor.PERSONA).also { it.modelo = modelo; it.x = x; it.pose = pose; calle.add(it) }

    @Test
    fun en_la_plaza_toca_el_musico_mas_cercano() {
        lugar.plaza = 8f; lugar.bafles = 20f; vueltas(1); assertEquals(MusicaMundo3d.PLAZA_SONIDERO, m.musica)
        val mariachi = persona("mariachi_traje_charro_negro", 3f); vueltas(1); assertEquals(MusicaMundo3d.PLAZA_MARIACHI, m.musica)
        mariachi.x = 15f; lugar.organillo = 2f; vueltas(1); assertEquals(MusicaMundo3d.PLAZA_ORGANILLERO, m.musica)
        lugar.organillo = LugarSonido3d.LEJOS; persona("danzante_penacho_plumas", 2f); vueltas(1); assertEquals(MusicaMundo3d.PLAZA_DANZANTE, m.musica)
        calle.clear(); o.apagon = true; vueltas(1); assertNotEquals(MusicaMundo3d.PLAZA_SONIDERO, m.musica, "sin luz no hay bocinas")
        o.apagon = false; o.hora = 2; vueltas(1); assertEquals(MusicaMundo3d.TEMA_EXPLORACION_NOCHE, m.musica)
        lugar.plaza = 500f; o.hora = 12; lugar.bafles = LugarSonido3d.LEJOS; persona("mariachi_traje_charro_negro", 3f)
        vueltas(1); assertEquals(MusicaMundo3d.TEMA_EXPLORACION_DIA, m.musica, "el que va por la calle no toca")
    }

    @Test
    fun el_tema_de_paseo_sigue_al_clima_al_lugar_y_al_peligro() {
        fun toca(): MusicaMundo3d? { vueltas(1); return m.musica }
        lugar.tipo = TipoLugar.CAMPUS; assertEquals(MusicaMundo3d.TEMA_CAMPUS, toca())
        o.lluvia = true; assertEquals(MusicaMundo3d.TEMA_EXPLORACION_LLUVIA, toca())
        o.hora = 22; o.apagon = true; assertEquals(MusicaMundo3d.TEMA_APAGON, toca())
        o.sigilo = true; assertEquals(MusicaMundo3d.TEMA_SIGILO, toca())
        val z = persona("zombi", 12f, Pose3d.ZOMBI); assertEquals(MusicaMundo3d.TEMA_ZOMBIS, toca())
        assertTrue(vueltas(200).de(S.ZOMBI_ARRASTRA_1) in 2..13)
        z.x = 90f; vueltas(50); assertEquals(MusicaMundo3d.TEMA_ZOMBIS, toca(), "el susto dura un poco")
        vueltas(40); assertEquals(MusicaMundo3d.TEMA_SIGILO, toca())
        z.x = 5f; o.estrellas = 1; assertEquals(MusicaMundo3d.TEMA_PERSECUCION, toca())
    }

    @Test
    fun cada_persecucion_cambia_de_tema_pero_no_a_media_huida() {
        fun toca(estrellas: Int): MusicaMundo3d? { o.estrellas = estrellas; vueltas(1); return m.musica }
        vueltas(1)
        assertEquals(MusicaMundo3d.TEMA_PERSECUCION, toca(1)); toca(4); assertEquals(MusicaMundo3d.TEMA_PERSECUCION, toca(3))
        toca(0); assertEquals(MusicaMundo3d.TEMA_PERSECUCION_2, toca(2)); toca(0); assertEquals(MusicaMundo3d.TEMA_PERSECUCION, toca(1))
        // Cruzar una puerta a media huida no la vuelve otra; que lo maten sí la termina, aunque la mezcla no vea caer las estrellas.
        m.silencio(); assertEquals(MusicaMundo3d.TEMA_PERSECUCION, toca(1))
        m.silencio(); m.despedida(porUnaPuerta = false, derrota = true); m.silencio()
        toca(0); assertEquals(MusicaMundo3d.TEMA_PERSECUCION_2, toca(1))
    }

    @Test
    fun la_patrulla_trae_radio_de_policia_y_el_helicoptero_pasa_a_las_cuatro_estrellas() {
        manejar("patrulla"); val s = vueltas(600)
        assertTrue(s.de(S.RADIO_POLICIA_ESTATICA_1) in 2..10); assertNull(m.musica)
        o.estrellas = 3; assertEquals(0, vueltas(5).de(S.HELICOPTERO_PASA))
        o.estrellas = 4; assertEquals(1, vueltas(5).de(S.HELICOPTERO_PASA))
        o.estrellas = 5; assertEquals(0, vueltas(5).de(S.HELICOPTERO_PASA))
    }

    @Test
    fun lo_que_se_lleva_el_coche_suena_a_su_material() {
        fun tumba(modelo: String): String? {
            vueltas(3); m.tumbado(emptyList(), 10f); vueltas(1)
            m.tumbado(listOf(Resto3d(modelo, 1f, 0.3f, 1f, 0f, 0f, 0f, 0f)), 10.1f)
            return if (m.sueltos.n == 0) null else m.sueltos.sonido[0].familia
        }
        assertEquals("PUESTO_CAE", tumba("puesto_tacos_rojo")); assertEquals("PUESTO_CAE", tumba("carrito_paletas")); assertEquals("ATROPELLO_CONO", tumba("cono"))
        assertEquals("MACETA_ROMPE", tumba("macetas_geranio")); assertEquals("CAJA_CARTON", tumba("huacales")); assertEquals("CHOQUE_MOTO", tumba("triciclo"))
        assertEquals("CHOQUE_CONTRA_LAMINA", tumba("buzon")); assertNull(tumba("sombrilla"))
    }

    @Test
    fun quien_cae_suena_al_suelo_o_al_cofre() {
        fun cae(): Map<S, Int> { calle.clear(); persona("x", 3f, Pose3d.CAIDO); return vueltas(2) }
        vueltas(1)
        assertEquals(1, cae().de(S.CAIDA_CUERPO_1)); lugar.piso = Piso3d.PASTO; assertEquals(1, cae().de(S.CAIDA_PASTO_1))
        manejar(); vueltas(1); assertEquals(1, cae().de(S.CAIDA_LAMINA_1))
    }

    @Test
    fun un_zombi_que_cae_suena_a_zombi_y_no_a_persona() {
        for (alVolante in listOf(false, true)) {
            if (alVolante) manejar()
            vueltas(2); calle.clear()
            persona("z", 3f, Pose3d.CAIDO).traje = Traje(NpcType.ZOMBIE, "z", "z")
            val s = vueltas(20)
            assertEquals(1, s.de(S.ZOMBI_CAE_1)); assertEquals(0, s.de(S.CAIDA_CUERPO_1) + s.de(S.CAIDA_LAMINA_1))
        }
    }

    @Test
    fun con_lluvia_uno_de_cada_seis_pasos_cae_en_un_charco() {
        o.aPie = Movimiento3d.CAMINAR.toFloat(); o.lluvia = true
        val s = vueltas(3_000); val pasos = s.de(S.PASO_CAMINANDO_AGUA_1); val charcos = s.de(S.CHARCO_1)
        assertEquals(1f / 6f, charcos / (pasos + charcos).toFloat(), 0.05f)
        o.lluvia = false; vueltas(2); assertEquals(0, vueltas(300).de(S.CHARCO_1))
    }

    @Test
    fun el_oyente_lee_la_supervivencia_solo_si_esta_encendida() {
        val escena = Escena3d()
        val s = WorldMapState(survivalMode = true, survivalDay = 9, survivalSneaking = true, survivalVehicleHealth = 10.0, survivalWeather = Weather.FOG, streetFoodStall = "puesto_tacos_rojo", survivalWarm = true)
        o.leer(s, escena, 0f); assertTrue(o.apagon && o.sigilo && o.maltratado && o.niebla && o.friendo && o.fogata && !o.zombis)
        o.leer(s.copy(survivalMode = false, globalZombieMode = true, streetFoodStall = "puesto_elotes"), escena, 0f)
        assertFalse(o.apagon || o.sigilo || o.maltratado || o.niebla || o.friendo || o.fogata); assertTrue(o.zombis)
    }

    /** El mapa 3D también se puede escoger en Ajustes con el estilo de supervivencia: ahí es donde se oye todo lo de la lluvia y el apagón. */
    @Test
    fun con_supervivencia_en_el_mapa_3d_se_oye_su_clima_y_su_noche() {
        val escena = Escena3d(); val s = WorldMapState(survivalMode = true, survivalDay = 9, survivalWeather = Weather.RAIN, gameHour = 23)
        fun con(e: WorldMapState, n: Int = 60): Map<S, Int> = vueltas(n) { o.leer(e, escena, 0f) }
        con(s); assertTrue(suena(S.AMBIENTE_TORMENTA) && suena(S.AMBIENTE_APAGON)); assertEquals(MusicaMundo3d.TEMA_APAGON, m.musica)
        con(s.copy(gameHour = 12), 5); assertEquals(MusicaMundo3d.TEMA_EXPLORACION_LLUVIA, m.musica)
        con(s.copy(survivalSneaking = true), 5); assertEquals(MusicaMundo3d.TEMA_SIGILO, m.musica)
        val auto = s.copy(isDriving = true, currentVehicleModel = CarModel.SEDAN, currentVehicleId = "x", survivalVehicleHealth = 20.0, vehicleSpeed = 12.0 * Movimiento3d.TICK / METROS_POR_GRADO)
        con(auto); assertTrue(suena(S.MOTOR_DANADO) && suena(S.LLANTA_MOJADA))
        o.leer(auto, escena, 0f, primeraPersona = true); assertTrue(o.enCabina && o.lluvia)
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
