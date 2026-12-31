package ovh.gabrielhuav.pow.domain.models.ai

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import ovh.gabrielhuav.pow.platform.tiempo.ahoraMs
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.CarVariantRules
import ovh.gabrielhuav.pow.domain.models.map.MapNode
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcTrait
import ovh.gabrielhuav.pow.domain.models.map.NpcType

/**
 * RED DE SEGURIDAD antes de bajar `NpcAiManager` a `commonMain` (doc 12 §fase 3: "escribe tests de
 * sus reglas ANTES de tocarlo"). Fija el comportamiento OBSERVABLE de hoy —el que tiene que seguir
 * igual cuando `CopyOnWriteArrayList`, `AtomicReference` y `System.currentTimeMillis` se cambien
 * por sus equivalentes multiplataforma— no la implementación.
 *
 * ⚠️ Se escribieron primero en `:app` para correrlos contra la versión Android... y NO CORRIERON:
 * `ExceptionInInitializerError`. `NpcAiManager` tenía `android.graphics.Color.rgb(...)` en el
 * inicializador de `CAR_COLORS`, y en un test JVM sin Robolectric eso lanza. **Por eso esta clase
 * tenía 0 tests.** Al sustituirlo por `colorArgb` la clase por fin se puede construir en un test,
 * así que la red de seguridad existe DESDE la migración, no antes. Es lo que hay: no había forma
 * de tener una foto del "antes" sin cambiar la configuración global de tests de `:app`.
 */
class NpcAiManagerReglasTest {

    /**
     * ⚠️ `updateNpcs` **no hace NADA** si no se ha llamado antes a [NpcAiManager.updateRoadNetwork]
     * con una red no vacía: sale por `if (!networkIsReady …) return`. Es deliberado (sin calles no
     * hay dónde simular), y es la primera piedra con la que tropieza quien escribe un test aquí.
     */
    private fun conCalles() = NpcAiManager().apply {
        updateRoadNetwork(listOf(via(listOf(19.4990 to -99.1410, 19.5010 to -99.1390))))
    }

    private fun peaton(id: String, lat: Double, lon: Double, trait: NpcTrait = NpcTrait.PASSIVE) = Npc(
        id = id, type = NpcType.PERSON, location = GeoPoint(lat, lon),
        speed = NpcAiManager.PERSON_SPEED, isRemote = false, trait = trait
    )

    @Test
    fun `setServerNpcs reemplaza la lista entera`() {
        val m = NpcAiManager()
        m.setServerNpcs(listOf(peaton("a", 19.5, -99.14), peaton("b", 19.5, -99.14)))
        m.setServerNpcs(listOf(peaton("c", 19.5, -99.14)))
        assertEquals(listOf("c"), m.getServerNpcs().map { it.id })
    }

    @Test
    fun `addServerNpcs conserva los que ya estaban y deduplica por id`() {
        val m = NpcAiManager()
        m.setServerNpcs(listOf(peaton("a", 19.5, -99.14)))
        m.addServerNpcs(listOf(peaton("a", 19.6, -99.15), peaton("b", 19.5, -99.14)))
        assertEquals(listOf("a", "b"), m.getServerNpcs().map { it.id }.sorted())
        // El duplicado NO pisa al original: se ignora entero.
        assertEquals(19.5, m.getServerNpcs().first { it.id == "a" }.location.latitude, 1e-9)
    }

    @Test
    fun `addServerNpcs con lista vacia no toca nada`() {
        val m = NpcAiManager()
        m.setServerNpcs(listOf(peaton("a", 19.5, -99.14)))
        m.addServerNpcs(emptyList())
        assertEquals(1, m.getServerNpcs().size)
    }

    /**
     * El miedo se aplica en el tick, no al dispararlo. Fija las TRES reglas de `applyPendingFear`:
     * radio, exención de los AGGRESSIVE y exención de los que llevan `displayName` (jugadores).
     */
    @Test
    fun `triggerFear marca a los cercanos y respeta agresivos y jugadores`() = runBlocking<Unit> {
        val m = conCalles()
        val cerca = peaton("cerca", 19.5000, -99.1400)
        // ⚠️ FUERA del radio de miedo (0.0018) pero DENTRO de `despawnDistance` (0.0028): a 19.6
        // el tick lo despawnea por lejanía y `porId["lejos"]` sale null en vez de "sin miedo".
        val lejos = peaton("lejos", 19.5000 + 0.0023, -99.1400)
        val bravo = peaton("bravo", 19.5000, -99.1400, trait = NpcTrait.AGGRESSIVE)
        val jugador = peaton("jugador", 19.5000, -99.1400).copy(displayName = "Otro")
        m.setServerNpcs(listOf(cerca, lejos, bravo, jugador))

        m.triggerFear(19.5000, -99.1400)
        m.updateNpcs(GeoPoint(19.5000, -99.1400), amIHost = true)

        val porId = m.getServerNpcs().associateBy { it.id }
        assertTrue((porId["cerca"]?.fearUntil ?: 0L) > 0L, "el de al lado tiene que asustarse")
        assertEquals(0L, porId["lejos"]?.fearUntil, "fuera del radio, nada")
        assertEquals(0L, porId["bravo"]?.fearUntil, "los AGGRESSIVE son inmunes al miedo")
        assertEquals(0L, porId["jugador"]?.fearUntil, "un jugador remoto no es un NPC al que asustar")
    }

    /**
     * `fearUntil` es una marca de tiempo que CRUZA la frontera del módulo: la escribe el manager y
     * la compara el `WorldMapViewModel` contra su propio reloj. Este test fija que sea de ÉPOCA
     * (comparable con `ahoraMs()`), que es justo lo que rompería un reloj monótono.
     */
    @Test
    fun `fearUntil queda en el futuro cercano del reloj de epoca`() = runBlocking<Unit> {
        val m = conCalles()
        m.setServerNpcs(listOf(peaton("x", 19.5, -99.14)))
        val antes = ahoraMs()
        m.triggerFear(19.5, -99.14)
        m.updateNpcs(GeoPoint(19.5, -99.14), amIHost = true)
        val fear = m.getServerNpcs().first().fearUntil

        assertTrue(fear > antes, "debe estar por delante de ahora")
        assertTrue(
            fear <= ahoraMs() + NpcAiManager.FEAR_DURATION_MS,
            "y como mucho a FEAR_DURATION_MS de distancia (si sale un valor absurdo, hay dos relojes)"
        )
    }

    @Test
    fun `sin ser host el tick no simula`() = runBlocking<Unit> {
        val m = conCalles()
        m.setServerNpcs(listOf(peaton("a", 19.5, -99.14)))
        m.triggerFear(19.5, -99.14)
        m.updateNpcs(GeoPoint(19.5, -99.14), amIHost = false)
        assertEquals(0L, m.getServerNpcs().first().fearUntil, "un cliente no-host no aplica miedo")
    }

    /** Una vía cuenta como "solapada" con un landmark cuando MÁS del 45 % de sus nodos caen dentro. */
    @Test
    fun `isNativeWayOverlappingCustom exige mas del 45 por ciento de nodos dentro`() {
        val m = NpcAiManager()
        val lm = landmarkCuadrado(19.5, -99.14, medioLado = 0.001)

        val casiToda = via(listOf(19.5000 to -99.1400, 19.5002 to -99.1400, 19.4998 to -99.1400, 19.6 to -99.14))
        val soloUna = via(listOf(19.5000 to -99.1400, 19.6 to -99.14, 19.7 to -99.14, 19.8 to -99.14))

        assertTrue(m.isNativeWayOverlappingCustom(casiToda, listOf(lm)))
        assertTrue(!m.isNativeWayOverlappingCustom(soloUna, listOf(lm)))
        assertTrue(!m.isNativeWayOverlappingCustom(casiToda, emptyList()), "sin landmarks no hay solape posible")
    }

    /** Lo que se quita por lejanía se avisa; si no, el mapa lo vuelve a mandar cada ciclo y la lista crece sin fin. */
    @Test
    fun `lo que se queda lejos se avisa menos los zombis de la mision secundaria`() = runBlocking<Unit> {
        val m = conCalles()
        val zombi = NpcAiManager.SIDE_ZOMBIE_PREFIX + 1
        val ajeno = peaton("ajeno", 19.51, -99.14).copy(isRemote = true)
        m.setServerNpcs(listOf(peaton("cerca", 19.5, -99.14), peaton("lejos", 19.51, -99.14), peaton(zombi, 19.51, -99.14), ajeno))
        m.updateNpcs(GeoPoint(19.5, -99.14), amIHost = true)
        // Ni el zombi (la misión se daría por cumplida al alejarse) ni el que maneja otro jugador.
        assertEquals(listOf("lejos"), m.lejanos)
        assertTrue(m.pendingDespawns.isEmpty(), "quedar lejos no es dejar de existir: no se avisa a los demás jugadores")
        m.updateNpcs(GeoPoint(19.5, -99.14), amIHost = false)
        assertTrue(m.lejanos.isEmpty(), "la lista es de un solo ciclo")
    }

    /** El campus se siembra una sola vez, desde 1.1 km: si se olvidaran a sus alumnos por lejanos, se llegaría a un campus vacío. */
    @Test
    fun `los alumnos esperan al jugador hasta que sale del campus y sin pasar de su tope`() = runBlocking<Unit> {
        val m = conCalles()
        fun grupo(lat: Double, n: Int) = (0 until n).map { peaton("CAMPUS_PED_$it", lat + it * 1e-6, -99.14) }
        m.setServerNpcs(grupo(19.508, 5))
        m.updateNpcs(GeoPoint(19.5, -99.14), amIHost = true)
        assertTrue(m.lejanos.isEmpty())
        m.setServerNpcs(grupo(19.508, m.maxCampusPeds + 4))
        m.updateNpcs(GeoPoint(19.5, -99.14), amIHost = true)
        assertEquals(4, m.lejanos.size)
        m.setServerNpcs(grupo(19.525, 5))
        m.updateNpcs(GeoPoint(19.5, -99.14), amIHost = true)
        assertEquals(5, m.lejanos.size)
    }

    /** Antes esto lanzaba una excepción y se perdía el ciclo entero. */
    @Test
    fun `al alejarse se quitan los estacionados y se respeta el coche que dejaste`() = runBlocking<Unit> {
        val m = conCalles()
        val aqui = GeoPoint(19.5, -99.14)
        fun alNorte(metros: Double) = GeoPoint(19.5 + metros / 111_320.0, -99.14)
        m.densidad3d = 1f
        m.cajones3d = Cajones3d(listOf(Cajon3d(alNorte(-20.0), 0f), Cajon3d(alNorte(-40.0), 0f)))
        m.updateNpcs(aqui, amIHost = true)
        val puestos = m.getServerNpcs().filter { it.id.startsWith(PREFIJO_CAJON) }
        assertEquals(2, puestos.size)
        val mio = puestos.first().copy(navState = ovh.gabrielhuav.pow.domain.models.map.NpcNavState.MACRO_OSM, location = alNorte(150.0))
        m.setServerNpcs(listOf(mio, puestos.last()))
        m.pendingDespawns.clear()
        m.updateNpcs(alNorte(200.0), amIHost = true)
        assertEquals(listOf(puestos.last().id), m.pendingDespawns.drenar().filter { it.startsWith(PREFIJO_CAJON) })
        assertTrue(m.getServerNpcs().any { it.id == mio.id })
    }

    /** Sin esto, desde la UAM se creaban alumnos en ESCOM: la mitad de las apariciones se perdía a 4 km. */
    @Test
    fun `un plantel lejano no gasta apariciones`() = runBlocking<Unit> {
        fun nodo(x: Float, y: Float) = LocalNode(localX = x, localY = y)
        val lejos = landmarkCuadrado(19.54, -99.14, 0.001).copy(
            navGraph = LandmarkNavGraph(ways = listOf(LocalWay(id = 200, nodes = listOf(nodo(0.2f, 0.2f), nodo(0.8f, 0.8f))))),
        )
        repeat(30) {
            val m = conCalles()
            m.setLandmarks(listOf(lejos))
            m.updateNpcs(GeoPoint(19.5, -99.14), amIHost = true)
            assertTrue(m.getServerNpcs().none { n -> n.id.startsWith("CAMPUS_PED_") })
        }
    }

    /** El descarte por cercanía no debe dejar encimados a dos vehículos largos en fila, ni mover a los estacionados. */
    @Test
    fun `los coches encimados se separan y los estacionados no se mueven`() {
        val m = NpcAiManager()
        fun coche(id: String, metrosAlEste: Double, estacionado: Boolean = false) = peaton(id, 19.5, -99.14 + metrosAlEste / (111_320.0 * 0.9426)).copy(
            type = NpcType.CAR, rotationAngle = 0f,
            navState = if (estacionado) ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED else ovh.gabrielhuav.pow.domain.models.map.NpcNavState.MACRO_OSM,
        )
        val marcha = mutableListOf(coche("a", 0.0), coche("b", 3.0), coche("c", 40.0))
        val antes = marcha.toList()
        m.separateCars(marcha)
        assertTrue(marcha[1].location.longitude - marcha[0].location.longitude > antes[1].location.longitude - antes[0].location.longitude)
        assertEquals(antes[2], marcha[2])
        // Dos autobuses en fila se tocan con los centros a 10.6 m; la latitud no debe cambiar eso.
        val autobus = checkNotNull((0..5000).map { "bus$it" }.firstOrNull { CarVariantRules.dimensionsFor(CarModel.WAGON, it).lengthMeters > 10.0 })
        for (lat in listOf(19.5, 40.4)) for (alNorte in listOf(true, false)) {
            val lon = -99.14 + if (alNorte) 0.0 else 10.0 / (111_320.0 * kotlin.math.cos(lat * kotlin.math.PI / 180.0))
            fun bus(id: String, la: Double, lo: Double) = peaton(id, la, lo).copy(
                type = NpcType.CAR, carModel = CarModel.WAGON, rotationAngle = if (alNorte) 270f else 0f, navState = ovh.gabrielhuav.pow.domain.models.map.NpcNavState.MACRO_OSM,
            )
            val fila = mutableListOf(bus(autobus, lat, -99.14), bus(autobus, lat + if (alNorte) 10.0 / 111_320.0 else 0.0, lon))
            val previo = fila.toList()
            m.separateCars(fila)
            assertTrue(fila.toList() != previo, "lat $lat, al norte $alNorte")
        }
        val quietos = mutableListOf(coche("a", 0.0, true), coche("b", 3.0, true))
        val copia = quietos.toList()
        m.separateCars(quietos)
        assertEquals(copia, quietos.toList())
    }

    private fun via(puntos: List<Pair<Double, Double>>) = MapWay(
        id = 1L,
        nodes = puntos.mapIndexed { i, (la, lo) -> MapNode(i.toLong(), la, lo) },
        isForCars = true,
        isForPeople = true
    )

    /** `contains` mira una caja centrada en `location` de `baseWidth/HeightMeters`. ~0.001° ≈ 111 m. */
    private fun landmarkCuadrado(lat: Double, lon: Double, medioLado: Double) =
        ovh.gabrielhuav.pow.domain.models.map.Landmark(
            id = 1L, name = "LM",
            location = GeoPoint(lat, lon),
            assetPath = "NADA",
            baseWidthMeters = (medioLado * 2 * 111_320.0).toFloat(),
            baseHeightMeters = (medioLado * 2 * 111_320.0).toFloat()
        )
}
