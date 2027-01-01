package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcTrait
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.survival.DayRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Quién anda en cada lugar: que la elección se repita, que no haya niños de noche y que la ropa llamativa sea poca. */
class ReglasGenteTest {
    private val ids = List(4000) { "npc-${it * 7}" }
    private fun todas(hacer: (LugarGente, Momento) -> Unit) { for (l in LugarGente.entries) for (m in Momento.entries) hacer(l, m) }

    @Test
    fun la_misma_persona_en_el_mismo_lugar_y_hora_sale_igual() = todas { l, m ->
        for (id in ids.take(200)) assertEquals(ReglasGente.peaton(id, l, m, false), ReglasGente.peaton(id, l, m, false))
    }

    @Test
    fun cada_modelo_sale_tanto_como_dice_su_peso() = todas { l, m ->
        val lista = ReglasGente.quienes(l, m, false); val cuenta = ids.groupingBy { ReglasGente.peaton(it, l, m, false) }.eachCount()
        for ((n, _) in lista.pesos) {
            val debe = lista.parte(setOf(n)) * ids.size; val sale = cuenta[n] ?: 0
            assertTrue(sale > debe * 0.4f && sale < debe * 1.8f, "$n en $l $m: $sale, debía $debe")
        }
    }

    @Test
    fun ninguna_lista_repite_un_modelo_ni_trae_pesos_vacios() {
        for (r in ReglasGente.TODOS) {
            assertEquals(r.pesos.size, r.pesos.map { it.first }.toSet().size, r.pesos.groupBy { it.first }.filter { it.value.size > 1 }.keys.toString())
            assertTrue(r.pesos.all { it.second > 0 })
        }
    }

    @Test
    fun los_ninos_solo_salen_de_dia_y_nunca_donde_debe_ir_un_adulto() {
        todas { l, m ->
            val ninos = ReglasGente.lista(l, m).parte(ReglasGente.NINOS)
            if (m == Momento.NOCHE || m == Momento.FIN_NOCHE || l == LugarGente.CAMPUS) assertEquals(0f, ninos, "$l $m") else assertTrue(ninos in 0.03f..0.14f, "$l $m: $ninos")
            for (id in ids) assertFalse(ReglasGente.peaton(id, l, m, true) in ReglasGente.NINOS)
            for (t in 0..200) for (p in listOf(Pose3d.SENTADO, Pose3d.TELEFONO, Pose3d.BAILAR)) {
                assertFalse(ReglasGente.vecino(null, p, false, l, m, 5, t) in ReglasGente.NINOS)
            }
        }
        for ((puesto, r) in ReglasGente.VENDEDORES) assertEquals(0f, r.parte(ReglasGente.NINOS), puesto)
        assertFalse(ReglasGente.esDeDia(6)); assertTrue(ReglasGente.esDeDia(7)); assertTrue(ReglasGente.esDeDia(18)); assertFalse(ReglasGente.esDeDia(19))
    }

    /** Ni caminando ni de adorno: mientras el dueño no los encienda no aparece ninguno, y al encenderlos sí. */
    @Test
    fun los_ninos_dependen_de_un_solo_interruptor() {
        val vistos = HashSet<String>()
        todas { l, m ->
            for (id in ids) vistos += ReglasGente.peaton(id, l, m, false)
            for (t in 0..400) for (p in Pose3d.entries) for (circulo in listOf(true, false)) vistos += ReglasGente.vecino(null, p, circulo, l, m, 9, t)
        }
        assertEquals(if (ReglasGente.CON_NINOS) ReglasGente.NINOS else emptySet(), vistos intersect ReglasGente.NINOS)
    }

    @Test
    fun otro_jugador_o_quien_puede_pelear_es_adulto() {
        val n = Npc(id = "a", type = NpcType.PERSON, location = GeoPoint(19.5, -99.18), speed = 0.0, trait = NpcTrait.COWARD)
        val ahora = 5000L
        assertFalse(ReglasGente.soloAdulto(n, ahora))
        assertFalse(ReglasGente.soloAdulto(n.copy(aggroUntil = ahora, fearUntil = ahora, callingUntil = ahora), ahora), "ya se le pasó")
        val adultos = listOf(
            n.copy(isRemote = true), n.copy(displayName = "Player_1f2e"), n.copy(trait = NpcTrait.AGGRESSIVE),
            n.copy(aggroUntil = ahora + 1), n.copy(fearUntil = ahora + 1), n.copy(callingUntil = ahora + 1),
        )
        for (a in adultos) assertTrue(ReglasGente.soloAdulto(a, ahora), "$a")
    }

    @Test
    fun todo_puesto_con_encargado_tiene_su_vendedor() {
        val conEncargado = Bultos3d.OFICIOS.filter { (_, l) -> l[0].seguido == 1f }.keys
        assertEquals(conEncargado, ReglasGente.VENDEDORES.keys)
        for (p in conEncargado) assertTrue(p in Bultos3d.DERRIBABLES, "$p no suelta a su encargado al caer")
    }

    @Test
    fun la_ropa_llamativa_es_poca_salvo_en_la_plaza_en_fin_de_semana() = todas { l, m ->
        val p = ReglasGente.quienes(l, m, false).parte(ReglasGente.LLAMATIVOS)
        val fiesta = l == LugarGente.PLAZA && (m == Momento.FIN_DIA || m == Momento.FIN_NOCHE)
        if (fiesta) assertTrue(p in 0.15f..0.35f, "$l $m: $p") else assertTrue(p < 0.08f, "$l $m: $p")
    }

    @Test
    fun dos_desconocidos_rara_vez_se_ven_iguales() = todas { l, m ->
        val iguales = ids.zipWithNext().count { (a, b) -> ReglasGente.peaton(a, l, m, false) == ReglasGente.peaton(b, l, m, false) }
        assertTrue(iguales < ids.size * 0.06f, "$l $m: $iguales de ${ids.size}")
    }

    @Test
    fun quienes_estan_juntos_en_una_plaza_no_se_repiten() {
        for (zona in 0..300) {
            val bailan = (0..7).map { ReglasGente.vecino(null, Pose3d.BAILAR, false, LugarGente.PLAZA, Momento.DIA, zona, it) }
            assertEquals(8, bailan.toSet().size, "$bailan")
        }
    }

    @Test
    fun quien_recorre_la_banqueta_es_adulto_y_los_de_una_cuadra_no_se_repiten() {
        for (lugar in LugarGente.entries) for (momento in Momento.entries) for (calle in 0..120) {
            val grupo = (0..2).map { ReglasGente.caminante(lugar, momento, calle, it) }
            assertTrue(grupo.none { it in ReglasGente.NINOS }, "$lugar $momento: $grupo"); assertEquals(3, grupo.toSet().size, "$lugar $momento $calle: $grupo")
        }
    }

    @Test
    fun de_dia_anda_toda_la_gente_de_noche_menos_y_de_madrugada_casi_nadie() {
        assertEquals(1f, ReglasGente.densidad(13)); assertEquals(0.25f, ReglasGente.densidad(22)); assertEquals(0.09f, ReglasGente.densidad(3)); assertEquals(0.09f, ReglasGente.densidad(24))
        for (h in 0..23) assertTrue(ReglasGente.densidad(h) in 0.05f..1f)
    }

    @Test
    fun la_policia_y_los_zombis_no_salen_entre_los_vecinos() {
        val zombis = ids.map(ReglasGente::zombi).toSet(); val policias = ids.map(ReglasGente::policia).toSet()
        assertEquals(4, zombis.size); assertEquals(3, policias.size)
        for (r in ReglasGente.CIVILES) assertEquals(0f, r.parte(zombis + policias + "granadero" + "paramedico"))
    }

    @Test
    fun los_personajes_con_guion_se_reconocen() {
        for (id in listOf("SM_PARAMEDICO", "M2_RUMOR_A", "M3_PRANKEDY_ZOMBIE", "DYN_ZOMBIE", "CAMPAIGN_ROUTE_3", "CAMPAIGN_COP_0", "ESCOM_FLOOD_1_2")) assertTrue(ReglasGente.deGuion(id), id)
        for (id in listOf("CAMPUS_3", "CAMPUS_PED_12_5", "4f1c2d3e-0000-4000-8000-000000000000")) assertFalse(ReglasGente.deGuion(id), id)
        assertEquals("paramedico", ReglasGente.deAntes("SM_PARAMEDICO", false))
    }

    @Test
    fun la_semana_tiene_dos_dias_de_descanso_y_el_dia_cambia_a_medianoche() {
        assertEquals(2, (100L..106L).count(ReglasGente::esFinDeSemana))
        val hora = DayRules.DAY_MS / 24; val medianoche = 20_000L * DayRules.DAY_MS + 12_345L
        val hoy = ReglasGente.dia(medianoche, 0)
        for (h in 0..23) assertEquals(hoy, ReglasGente.dia(medianoche + h * hora, h))
        assertEquals(hoy + 1, ReglasGente.dia(medianoche + DayRules.DAY_MS, 0))
    }
}
