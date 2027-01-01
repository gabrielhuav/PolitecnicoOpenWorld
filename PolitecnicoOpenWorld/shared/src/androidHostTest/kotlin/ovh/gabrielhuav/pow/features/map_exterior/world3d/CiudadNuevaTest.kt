package ovh.gabrielhuav.pow.features.map_exterior.world3d

import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Las reglas de cómo se ve la ciudad, medidas sobre lo que de verdad se dibuja alrededor de la UAM y de la ESCOM: pisos, muros sin
 * nada, murales repetidos, colores y peso.
 */
class CiudadNuevaTest {
    private companion object {
        val carpeta = File("../app/src/main/assets")
        fun paquete(n: String) = PaqueteP3d.leer(File(carpeta, "WORLD3D/$n.p3d").readBytes())!!
        val modelos by lazy { Recursos3d.modelosDe(paquete("kit"), 0) + Recursos3d.modelosDe(paquete("objetos"), 2) + Recursos3d.modelosDe(paquete("letreros"), 3) }

        fun armar(n: String, ruta: String): Mundo3d {
            val campus = paquete(n); val calles = PaqueteCalles.leer(File(carpeta, ruta).readText())!!
            val proy = Proyeccion3d(campus.cabecera.lat0, campus.cabecera.lon0); val puesto = CampusPuesto(campus, 0f, 0f)
            val c = Mundo3d.calles(calles.red, proy, Recursos3d.RADIO_CIUDAD, 0f, 0f, calles.datos)
            val plan = CiudadPlan(c, calles.huellas(proy), listOf(puesto.perimetro), puesto.puertas).also(puesto::registrarEn)
            return Mundo3d(proy, listOf(puesto), plan) { modelos[it] }
        }

        /** Las dos ciudades con su regla y los triángulos que pesaba su zona mediana antes de cambiarle la cara (31 de diciembre). */
        class Ciudad(val nombre: String, val mundo: Mundo3d, val antes: Int) { val regla = ReglaCiudad(mundo) }
        val ciudades by lazy {
            listOfNotNull(
                Ciudad("uam", armar("uam_azc", PaqueteCalles.RUTA_UAM_AZC), 3135),
                if (File(carpeta, "WORLD3D/escom.p3d").exists()) Ciudad("escom", armar("escom", PaqueteCalles.RUTA_ESCOM), 2834) else null,
            )
        }
    }

    @Test
    fun las_banquetas_son_grises_y_casi_todas_de_concreto() {
        for (c in ciudades) {
            val metros = HashMap<Celda, Float>(); var todo = 0f
            for ((i, calle) in c.mundo.plan.calles.withIndex()) if (calle.acera > 0f) { metros.merge(c.mundo.plan.suelos.acera(i), calle.total, Float::plus); todo += calle.total }
            fun parte(x: Celda) = (metros[x] ?: 0f) / todo
            println("${c.nombre}: " + metros.entries.sortedByDescending { it.value }.joinToString { "${it.key} %.1f %%".format(it.value / todo * 100) })
            assertTrue(metros.keys.none { it in ReglaCiudad.ROJOS }, "hay banquetas rojas o de laja: ${metros.keys}")
            // El reparto es 70/20/10; entre calles vecinas se pegan un poco.
            assertTrue(parte(Celda.banqueta_losas) in 0.55f..0.85f, "de concreto van ${parte(Celda.banqueta_losas)}")
            assertTrue(parte(Celda.piso_banqueta_concreto_lavado) in 0.10f..0.30f); assertTrue(parte(Celda.piso_adoquin_hexagonal_gris) in 0.03f..0.20f)
        }
    }

    @Test
    fun el_rojo_de_una_plaza_es_puro_dibujo() {
        for (c in ciudades) {
            var plaza = 0f; var rojo = 0f
            for (p in c.mundo.plan.plazas) for ((z, malla) in c.regla.zonas) {
                if (abs((z.ix + 0.5f) * CiudadPlan.ZONA - p[0]) > CiudadPlan.ZONA || abs((z.iz + 0.5f) * CiudadPlan.ZONA - p[1]) > CiudadPlan.ZONA) continue
                for (q in c.regla.piezas(malla)) {
                    if (q.parada || q.y.min() < 0.105f || q.y.max() > 0.135f || hypot(q.x.average().toFloat() - p[0], q.z.average().toFloat() - p[1]) > 20f) continue
                    if (q.celda in ReglaCiudad.ROJOS) rojo += q.area else plaza += q.area
                }
            }
            println("${c.nombre}: ${c.mundo.plan.plazas.size} plazas, $plaza m2, $rojo de rojo")
            assertTrue(plaza > 500f && rojo > 0f && rojo < plaza * 0.15f, "$rojo m2 rojos de $plaza")
        }
    }

    @Test
    fun ningun_muro_que_se_ve_desde_la_calle_pasa_de_ocho_metros_sin_nada() {
        for (c in ciudades) {
            val l = c.regla.muros(3f); val malos = l.filter { it.hueco > 8.05f }
            println("${c.nombre}: ${l.size} muros a la vista, tramo liso más largo ${l.maxOf { it.hueco }} m")
            assertTrue(l.size > 3000, "se ven muy pocos muros: ${l.size}")
            assertTrue(malos.isEmpty(), "${malos.size} muros ciegos, por ejemplo ${malos.take(5).map { "${it.lote.uso} en ${it.lote.cx}, ${it.lote.cz}, cara ${it.cara}: ${it.hueco} de ${it.largo} m" }}")
        }
    }

    @Test
    fun los_murales_y_los_balcones_van_uno_por_lote_y_lejos_de_otro_igual() {
        val gritan = (ArteCiudad.EN_BARDA + ArteCiudad.EN_COSTADO + ArteCiudad.EN_CORTINA + ArteCiudad.BALCONES).toSet()
        for (c in ciudades) {
            val puestos = HashMap<Celda, ArrayList<FloatArray>>(); var n = 0
            for ((z, malla) in c.regla.zonas) {
                // Cada uno son dos triángulos: se juntan por su centro.
                val vistos = HashSet<String>()
                for (q in c.regla.piezas(malla)) if (q.parada && q.celda in gritan && q.y.max() - q.y.min() > 1f) {
                    val x = (q.x.min() + q.x.max()) / 2f; val w = (q.z.min() + q.z.max()) / 2f
                    if (vistos.add("${q.celda} ${(x * 10f).toInt()} ${(w * 10f).toInt()} ${q.y.min().toInt()}")) { puestos.getOrPut(q.celda) { ArrayList() }.add(floatArrayOf(x, w)); n++ }
                }
                for (l in z.lotes) if (l.ilustrado != null) assertTrue(l.uso != UsoLote.BODEGA && !l.interior)
            }
            println("${c.nombre}: $n murales, grafiti y balcones")
            assertTrue(n > 150, "casi no hay murales: $n")
            // Un mural de dos pisos son cuatro pedazos del mismo dibujo: entre ellos hay menos de 6 m.
            val altos = c.mundo.plan.todosLosLotes().filter { it.muralAlto }.mapNotNull { it.ilustrado }.toSet()
            for ((celda, l) in puestos) for (i in l.indices) for (j in i + 1 until l.size) {
                val d = hypot(l[i][0] - l[j][0], l[i][1] - l[j][1])
                assertTrue(d >= 12f || (d < 6f && celda in altos), "dos $celda a $d m, en ${l[i].toList()}")
            }
            val lotes = c.mundo.plan.todosLosLotes().filter { it.ilustrado != null }
            assertTrue(lotes.size > 200 && lotes.map { it.ilustrado }.toSet().size >= 12, "${lotes.size} lotes con mural")
        }
    }

    @Test
    fun los_colores_son_vivos_y_nunca_hay_dos_de_acento_seguidos() {
        for (c in ciudades) {
            val casas = c.mundo.plan.todosLosLotes().filter { it.uso != UsoLote.BARDA && it.uso != UsoLote.BODEGA }
            val muro = casas.sumOf { (it.ancho * it.alto).toDouble() }
            fun parte(t: ArteCiudad.Tono) = casas.filter { it.tono == t }.sumOf { (it.ancho * it.alto).toDouble() } / muro
            val acento = parte(ArteCiudad.Tono.ACENTO)
            println("${c.nombre}: " + ArteCiudad.Tono.entries.joinToString { "$it %.1f %%".format(parte(it) * 100) })
            assertTrue(parte(ArteCiudad.Tono.APAGADO) in 0.54..0.66); assertTrue(parte(ArteCiudad.Tono.MEDIO) in 0.24..0.36); assertTrue(acento in 0.07..0.14, "acento $acento")
            val vivas = casas.filter { it.tono == ArteCiudad.Tono.ACENTO }
            for (i in vivas.indices) for (j in i + 1 until vivas.size) assertTrue(hypot(vivas[i].cx - vivas[j].cx, vivas[i].cz - vivas[j].cz) > 12f, "dos de acento juntas en ${vivas[i].cx}, ${vivas[i].cz}")
            assertTrue(c.mundo.plan.todosLosLotes().filter { it.uso == UsoLote.BODEGA }.all { saturacion(ArteCiudad.colorDeNave(it.semilla)) <= 0.25f }, "una bodega grita")
        }
        // La casa de acento pinta de su color la mitad de sus costados; los demás van en un tono calmado.
        val lados = (0L until 4000L).map { ArteCiudad.colorDeCostado(it * 7919L + 5L, ArteCiudad.Tono.ACENTO, 0xE0307E) }
        assertTrue(lados.count { it == 0xE0307E } in 1700..2300); assertTrue(lados.all { it == 0xE0307E || saturacion(it) <= 0.62f })
        // Lo calmado también tiene color: de gris o blanco, casi nada.
        val calmados = (0L until 4000L).map { val f = ArteCiudad.fachada(it * 7919L + 5L, false, ArteCiudad.Tono.APAGADO); ArteCiudad.pintura(f, it * 7919L + 5L, ArteCiudad.Tono.APAGADO) }
        assertTrue(calmados.count { saturacion(it) >= 0.2f } > 3000, "${calmados.count { saturacion(it) >= 0.2f }} de 4000 con color")
    }

    /** Los dos murales que el dueño extrañó siguen donde estaban, los grandes salen enteros y dos iguales no se ven en la misma cuadra. */
    @Test
    fun los_murales_van_enteros_y_no_se_repiten_en_cuarenta_metros() {
        val uam = ciudades[0].mundo.plan.todosLosLotes()
        for ((x, z, celda) in listOf(Triple(417f, 46f, Celda.muro_mural_estudiantes), Triple(205f, 306f, Celda.barda_sonidero)))
            assertTrue(uam.any { it.ilustrado == celda && it.cara == 0 && hypot(it.cx - x, it.cz - z) < 9f }, "falta $celda en $x, $z")
        for (c in ciudades) {
            val lotes = c.mundo.plan.todosLosLotes().filter { it.ilustrado != null }; var dobles = 0
            val donde = lotes.map { l ->
                val n = Lote.modulos(if (l.cara % 2 == 0) l.ancho else l.fondo); val e = l.esquinas; val i = l.cara * 2; val j = (i + 2) % 8; val f = (l.modulo + 0.5f) / n
                // El que mide dos módulos cabe completo, y la puerta nunca cae encima de uno.
                if (ArteCiudad.mitad(l.ilustrado!!) != null) { dobles++; assertTrue(l.largoMural == 2 && (0 until n).count { l.enMural(it) } == 2, "mural cortado en ${l.cx}, ${l.cz}") }
                if (l.cara == 0 && l.uso == UsoLote.CASA) assertTrue((0 until n).none { l.enMural(it) && l.esPuerta(it) })
                floatArrayOf(e[i] + (e[j] - e[i]) * f, e[i + 1] + (e[j + 1] - e[i + 1]) * f)
            }
            var cerca = Float.MAX_VALUE
            for (i in lotes.indices) for (j in i + 1 until lotes.size) if (lotes[i].ilustrado == lotes[j].ilustrado) cerca = minOf(cerca, hypot(donde[i][0] - donde[j][0], donde[i][1] - donde[j][1]))
            println("${c.nombre}: ${lotes.size} murales, $dobles de 8 m, dos iguales a $cerca m")
            assertTrue(dobles > 20 && cerca >= 40f, "dos murales iguales a $cerca m")
        }
    }

    /** Lo que dibujó GPT para el barrio se usa: una celda sin dueño es espacio perdido. */
    @Test
    fun todas_las_celdas_del_barrio_salen_en_la_ciudad() {
        val usadas = HashSet<Celda>()
        for (c in ciudades) for ((_, malla) in c.regla.zonas) for (q in c.regla.piezas(malla)) if (q.celda.textura == 4) usadas.add(q.celda)
        val faltan = Celda.entries.filter { it.textura == 4 } - usadas
        assertTrue(faltan.isEmpty(), "no salen $faltan")
    }

    /** Dos «Escuela La Jacaranda» en la misma cuadra, o dos locales iguales en un frente, se leen como copiados. */
    @Test
    fun ningun_letrero_de_edificio_se_repite_cerca_ni_un_local_en_su_frente() {
        val conNombre = setOf(Celda.muro_escuela_primaria_publica, Celda.muro_clinica_barrio, Celda.muro_mercado_publico_arcos, Celda.muro_plaza_comercial_chica, Celda.muro_cine_viejo_barrio, Celda.muro_hotel_paso)
        for (c in ciudades) {
            val puestos = HashMap<Celda, HashSet<Pair<Float, Float>>>(); var frentes = 0
            for ((z, malla) in c.regla.zonas) {
                val l = c.regla.piezas(malla).filter { it.parada && it.y.max() - it.y.min() > 2f }
                for (q in l) if (q.celda in conNombre) puestos.getOrPut(q.celda) { HashSet() }.add((q.x.min() + q.x.max()) / 2f to (q.z.min() + q.z.max()) / 2f)
                val locales = l.filter { it.celda.name.startsWith("local_") }
                for (lote in z.lotes) if (lote.uso == UsoLote.EDIFICIO || lote.uso == UsoLote.NEGOCIO) {
                    frentes++
                    val vistos = HashMap<Celda, HashSet<Int>>()
                    for (q in locales) {
                        val x = (q.x.min() + q.x.max()) / 2f - lote.cx; val w = (q.z.min() + q.z.max()) / 2f - lote.cz; val s = x * lote.ux + w * lote.uz
                        if (abs(x * lote.nx + w * lote.nz) < 0.1f && abs(s) < lote.ancho / 2f) vistos.getOrPut(q.celda) { HashSet() }.add((s * 2f).toInt())
                    }
                    assertTrue(vistos.values.all { v -> v.max() - v.min() <= 1 }, "local repetido en ${lote.cx}, ${lote.cz}: $vistos")
                }
            }
            println("${c.nombre}: letreros de edificio " + puestos.entries.joinToString { (k, v) -> "$k ${v.map { "(%.0f, %.0f)".format(it.first, it.second) }}" })
            assertTrue(puestos.isNotEmpty() && frentes > 300)
            for ((celda, v) in puestos) { val l = v.toList(); for (i in l.indices) for (j in i + 1 until l.size) { val d = hypot(l[i].first - l[j].first, l[i].second - l[j].second); assertTrue(d < 0.5f || d > 80f, "dos $celda a $d m, en ${l[i]}") } }
        }
    }

    /** Un frente largo de un edificio del mapa no es la misma ventana de punta a punta. */
    @Test
    fun los_frentes_largos_mezclan_ventanas_y_nunca_van_tres_iguales_seguidas() {
        for (n in 2..4) for (s in 0L until 300L) for (p in 0..3) { val l = List(n) { it }; for (k in 0..17) assertTrue(!((k..k + 2).map { ArteCiudad.alterna(l, s * 7919L, it, p) }.all { it == ArteCiudad.alterna(l, s * 7919L, k, p) })) }
        for (c in ciudades) {
            var largos = 0; var menos = 99
            for ((z, malla) in c.regla.zonas) {
                val cosas by lazy { c.regla.piezas(malla).filter { it.parada && it.celda !in ReglaCiudad.LISAS && it.y.max() - it.y.min() > 0.3f } }
                for (h in z.huellas) if (h.clase == ClaseHuella.EDIFICIO) for (i in h.p.indices step 2) {
                    val j = (i + 2) % h.p.size; val dx = h.p[j] - h.p[i]; val dz = h.p[j + 1] - h.p[i + 1]; val largo = hypot(dx, dz)
                    if (largo < 28f || h.alto < 5f) continue
                    val ventanas = cosas.filter { q -> (0..2).all { k -> val x = q.x[k] - h.p[i]; val w = q.z[k] - h.p[i + 1]; val s = (x * dx + w * dz) / largo; s in -0.1f..largo + 0.1f && abs(x * dz - w * dx) / largo < 0.15f } }.map { it.celda }.toSet()
                    largos++; menos = minOf(menos, ventanas.size)
                    assertTrue(ventanas.size >= 4, "en ${h.p[i]}, ${h.p[i + 1]} solo hay $ventanas en $largo m")
                }
            }
            println("${c.nombre}: $largos frentes largos; el más parejo lleva $menos dibujos distintos")
            assertTrue(largos > 10)
        }
    }

    /** La casa de la esquina y la del mural son las que más se miran: llevan cantera, arco, macetas o azulejo. */
    @Test
    fun las_casas_con_mural_llevan_fachada_rica_y_la_morada_del_arco_sigue_en_su_lugar() {
        for (c in ciudades) {
            val casas = c.mundo.plan.todosLosLotes().filter { !it.interior && it.uso == UsoLote.CASA && it.ilustrado != null }
            assertTrue(casas.size > 20 && casas.all { ArteCiudad.esRica(it.fachada) })
        }
        assertTrue(ciudades[0].mundo.plan.todosLosLotes().any { it.fachada === ArteCiudad.MORADA && hypot(it.cx - 417f, it.cz - 39f) < 5f })
    }

    /** La tierra entre dos terrenos es una orilla, no un camino. */
    @Test
    fun la_orilla_de_tierra_entre_dos_terrenos_es_angosta() {
        for (c in ciudades) {
            val l = c.regla.zonas.flatMap { (_, malla) -> c.regla.piezas(malla).filter { !it.parada && it.capa == Capa.BARRIO_CERCA && it.celda == ArteCiudad.TRANSICION.celda } }
            val anchos = l.map { q -> q.area * 2f / (0..2).maxOf { hypot(q.x[it] - q.x[(it + 1) % 3], q.z[it] - q.z[(it + 1) % 3]) } }.sorted()
            println("${c.nombre}: ${l.size} triángulos de orilla; la mitad mide menos de ${anchos[anchos.size / 2]} m de ancho y la mayor ${anchos.last()}")
            assertTrue(anchos.last() < 1.2f && anchos[anchos.size / 2] < 0.6f)
        }
    }

    private fun saturacion(rgb: Int): Float = ArteCiudad.saturacion(rgb)

    @Test
    fun el_terreno_es_patio_tierra_o_pasto_y_nunca_una_azotea() {
        val permitidos = ArteCiudad.Terreno.entries.map { it.piso.celda }.toSet()
        for (c in ciudades) {
            val m2 = HashMap<Celda, Float>()
            for ((_, malla) in c.regla.zonas) for (q in c.regla.piezas(malla)) if (!q.parada && q.y.max() < -0.035f && q.y.min() > -0.045f) m2.merge(q.celda, q.area, Float::plus)
            println("${c.nombre}: terreno $m2")
            // Lo que va pegado encima del terreno es calca con orilla: una textura de piso ahí es un rectángulo perfecto.
            val encima = c.regla.zonas.flatMap { (_, malla) -> c.regla.piezas(malla).filter { !it.parada && it.y.min() > -0.025f && it.y.max() < -0.015f }.map { it.celda } }.toSet()
            assertTrue(encima.isNotEmpty() && encima.none { it.name.startsWith("piso_") }, "remiendos de piso completo: $encima")
            // Debajo de una calle el fondo es de su mismo asfalto.
            assertEquals(permitidos, m2.keys.filter { "asfalto" !in it.name }.toSet())
            val plan = c.mundo.plan
            // Pegado a una casa hay cemento; adentro de un parque, pasto.
            val casa = plan.todosLosLotes().first { it.uso == UsoLote.CASA && !it.interior }
            assertEquals(ArteCiudad.Terreno.PATIO, plan.terreno(casa.cx - casa.nx * (casa.fondo + 1f), casa.cz - casa.nz * (casa.fondo + 1f)))
            for ((z, _) in c.regla.zonas) for (h in z.huellas) if (h.clase == ClaseHuella.PARQUE) { assertEquals(ArteCiudad.Terreno.PASTO, plan.terreno((h.p[0] + h.p[2]) / 2f, (h.p[1] + h.p[3]) / 2f)) }
        }
    }

    /** El asfalto que va debajo de una calle no se asoma: fuera de ella se veía como picos negros clavados en el pasto. */
    @Test
    fun el_asfalto_de_abajo_nunca_sale_de_su_calle() {
        for (c in ciudades) {
            var n = 0; val malos = ArrayList<String>()
            for ((_, malla) in c.regla.zonas) for (q in c.regla.piezas(malla)) {
                if (q.parada || "asfalto" !in q.celda.name || q.y.max() > -0.035f || q.y.min() < -0.045f) continue
                n++
                for (i in 1..14) for (j in 1 until 15 - i) {
                    val a = i / 15f; val b = j / 15f; val d = 1f - a - b
                    val x = q.x[0] * a + q.x[1] * b + q.x[2] * d; val z = q.z[0] * a + q.z[1] * b + q.z[2] * d
                    // Se revisa con holgura de medio metro: la regla mira puntos salteados y una esquinita no se nota.
                    if (listOf(-0.5f, 0f, 0.5f).all { c.mundo.plan.asoma(x + it, z) && c.mundo.plan.asoma(x, z + it) }) { malos.add("%.0f, %.0f".format(x, z)) }
                }
            }
            println("${c.nombre}: $n triángulos de asfalto debajo de las calles, ${malos.size} puntos asomados")
            assertTrue(n > 1000 && malos.isEmpty(), "asoma asfalto en ${malos.take(8)}")
        }
    }

    /** Nada sólido queda en el arroyo, y a cada local se llega caminando desde la calle. */
    @Test
    fun se_llega_a_los_locales_y_el_arroyo_queda_libre() {
        for (c in ciudades) {
            val plan = c.mundo.plan; var n = 0; val malos = ArrayList<String>(); val enMedio = HashMap<String, Int>()
            for ((z, _) in c.regla.zonas) {
                for (o in z.objetos) for (b in o.bultos.orEmpty()) if (plan.rejilla.enArroyo(b.x, b.z)) enMedio.merge(o.modelo, 1, Int::plus)
                for (l in z.lotes) if (l.uso == UsoLote.NEGOCIO && !l.interior) {
                    val mods = Lote.modulos(l.ancho); val e = l.esquinas
                    for (k in 0 until mods) {
                        val f = (k + 0.5f) / mods; val x = e[0] + (e[2] - e[0]) * f; val w = e[1] + (e[3] - e[1]) * f; n++
                        // Se camina por una cuadrícula de 25 cm, rodeando lo que haya, desde el arroyo (o 5 m afuera) hasta el frente del local.
                        val visto = HashSet<Int>(); val cola = ArrayDeque<Int>(); var libre = false
                        fun pasa(a: Int, b: Int) {
                            if (a !in 0..40 || b !in 2..20 || !visto.add(a * 100 + b)) return
                            val s = (a - 20) * 0.25f; val d = b * 0.25f
                            if (!plan.bultos.cerca(x + l.ux * s + l.nx * d, w + l.uz * s + l.nz * d, 0.3f)) cola.add(a * 100 + b)
                        }
                        for (a in 16..24) pasa(a, 2)
                        while (!libre && cola.isNotEmpty()) {
                            val q = cola.removeFirst(); val a = q / 100; val b = q % 100; val s = (a - 20) * 0.25f; val d = b * 0.25f
                            libre = b == 20 || plan.rejilla.enArroyo(x + l.ux * s + l.nx * d, w + l.uz * s + l.nz * d)
                            pasa(a + 1, b); pasa(a - 1, b); pasa(a, b + 1); pasa(a, b - 1)
                        }
                        if (!libre) malos.add("%.0f, %.0f (k $k/$mods, %s)".format(x, w, c.regla.zonas.flatMap { it.first.objetos }.filter { hypot(it.x - x, it.z - w) < 4f }.joinToString { o -> o.modelo + " %.1f %.1f".format((o.x - x) * l.ux + (o.z - w) * l.uz, (o.x - x) * l.nx + (o.z - w) * l.nz) }))
                    }
                }
            }
            println("${c.nombre}: en el arroyo $enMedio")
            println("${c.nombre}: $n frentes de local, ${malos.size} tapados")
            assertTrue(n > 300 && malos.isEmpty(), "locales tapados en ${malos.take(8)}")
        }
    }

    /** Lo que ganó la ciudad en detalle no puede costarle la fluidez a un teléfono barato. */
    @Test
    fun una_zona_no_pesa_mas_de_quince_por_ciento_que_antes() {
        for (c in ciudades) {
            val l = (-13..13).flatMap { i -> (-13..13).mapNotNull { j -> if (c.mundo.plan.zona(i, j)?.lotes?.isNotEmpty() == true) c.mundo.zonaCiudad(i, j).triangulos else null } }.sorted()
            println("${c.nombre}: zona mediana ${l[l.size / 2]} triángulos (antes ${c.antes}), la peor ${l.last()}")
            val vertices = (-13..13).maxOf { i -> (-13..13).maxOf { j -> c.mundo.zonaCiudad(i, j).nVertices } }
            println("${c.nombre}: la zona con más vértices trae $vertices")
            assertTrue(vertices < 60_000, "una zona con $vertices vértices")
            assertTrue(l[l.size / 2] <= c.antes * 1.15f, "la zona mediana pesa ${l[l.size / 2]}")
        }
    }

    @Test
    fun cada_edificio_mezcla_tres_ventanas_y_la_mas_comun_no_pasa_de_dos_tercios() {
        for (s in 0L until 500L) for (edificio in listOf(false, true)) assertEquals(3, ArteCiudad.ventanas(s * 7919L + 13L, edificio).toSet().size)
        for (c in ciudades) {
            // La misma ventana, tan repetida que se lee como papel tapiz: ninguna junta más de una quinta parte.
            val cuenta = HashMap<Celda, Int>(); var n = 0
            // La herrería que va encima de un módulo pintado es la misma ventana: no se cuenta dos veces.
            for ((_, malla) in c.regla.zonas) for (q in c.regla.piezas(malla)) if (q.parada && (q.celda.textura != 4 || q.area > 2f) && q.y.min() > 0.5f && q.celda !in ReglaCiudad.LISAS && (q.celda.name.startsWith("casa_") || q.celda.name.startsWith("alto_") || q.celda.name.startsWith("piso_") || q.celda.name.startsWith("ventana"))) { cuenta.merge(q.celda, 1, Int::plus); n++ }
            val mayor = cuenta.maxBy { it.value }
            println("${c.nombre}: ${cuenta.size} ventanas distintas; la que más sale, ${mayor.key}, ${mayor.value * 100 / n} %")
            assertTrue(cuenta.size >= 20 && mayor.value < n / 5)
        }
    }
}
