package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

private typealias Seg = WorldMapViewModel.Seg

internal fun WorldMapViewModel.ensureIndex() {
        if (indexedRef === roadNetwork) return
        val newSegs = ArrayList<Seg>(roadNetwork.sumOf { it.nodes.size }.toInt())
        val newGrid = HashMap<Long, MutableList<Seg>>()
        for (way in roadNetwork) {
            for (i in 0 until way.nodes.size - 1) {
                val a = way.nodes[i]; val b = way.nodes[i + 1]
                val seg = Seg(GeoPoint(a.lat, a.lon), GeoPoint(b.lat, b.lon),
                    min(a.lat, b.lat), max(a.lat, b.lat), min(a.lon, b.lon), max(a.lon, b.lon))
                newSegs.add(seg)
                for (r in cell(seg.minLat)..cell(seg.maxLat))
                    for (c in cell(seg.minLon)..cell(seg.maxLon))
                        newGrid.getOrPut(pack(r, c)) { mutableListOf() }.add(seg)
            }
        }
        indexedRef = roadNetwork; segs = newSegs; grid = newGrid
    }

internal fun WorldMapViewModel.candidates(loc: GeoPoint): List<Seg> {
        val r = cell(loc.latitude); val c = cell(loc.longitude)
        val res = LinkedHashSet<Seg>()
        for (dr in -1..1) for (dc in -1..1) grid[pack(r + dr, c + dc)]?.let { res.addAll(it) }
        return if (res.isNotEmpty()) res.toList() else segs
    }

internal fun WorldMapViewModel.getNearestPointOnNetwork(t: GeoPoint): GeoPoint {
        // SINCRONIZADO con la versión que vivía como miembro en WorldMapViewModel (que era
        // la canónica): dentro de un landmark (rectángulo rotado) el movimiento es LIBRE.
        // Esta extensión es ahora la ÚNICA implementación (el miembro duplicado se eliminó).
        val insideLandmark = _uiState.value.landmarks.any { landmark ->
            landmark.contains(t)
        }
        if (insideLandmark) {
            return t // Eres 100% libre solo si estás tocando un píxel de la imagen
        }

        ensureIndex()
        val cands = candidates(t); if (cands.isEmpty()) return t
        var best = Double.MAX_VALUE; var pt = t
        for (seg in cands) {
            val p = project(t, seg.s, seg.e); val d = distance(t, p)
            if (d < best) { best = d; pt = p }
        }
        return pt
    }

// ─── ÍNDICE PARA VÍAS DE AUTOMÓVIL ─────────────────────────────────────────────
// Duplicado del índice espacial genérico, pero filtrando SOLO las vías donde
// isForCars == true. Así el coche no puede circular por banquetas, ciclovías ni
// andadores peatonales.

internal fun WorldMapViewModel.ensureIndexForCars() {
    if (indexedRefForCars === roadNetwork) return
    val carRoads = roadNetwork.filter { it.isForCars && it.id !in npcAiManager.sinCoches }
    val newSegs = ArrayList<Seg>(carRoads.sumOf { it.nodes.size }.toInt())
    val newGrid = HashMap<Long, MutableList<Seg>>()
    for (way in carRoads) {
        for (i in 0 until way.nodes.size - 1) {
            val a = way.nodes[i]; val b = way.nodes[i + 1]
            val seg = Seg(GeoPoint(a.lat, a.lon), GeoPoint(b.lat, b.lon),
                min(a.lat, b.lat), max(a.lat, b.lat), min(a.lon, b.lon), max(a.lon, b.lon))
            newSegs.add(seg)
            for (r in cell(seg.minLat)..cell(seg.maxLat))
                for (c in cell(seg.minLon)..cell(seg.maxLon))
                    newGrid.getOrPut(pack(r, c)) { mutableListOf() }.add(seg)
        }
    }
    indexedRefForCars = roadNetwork; segsForCars = newSegs; gridForCars = newGrid
}

internal fun WorldMapViewModel.candidatesForCars(loc: GeoPoint): List<Seg> {
    val r = cell(loc.latitude); val c = cell(loc.longitude)
    val res = LinkedHashSet<Seg>()
    for (dr in -1..1) for (dc in -1..1) gridForCars[pack(r + dr, c + dc)]?.let { res.addAll(it) }
    return if (res.isNotEmpty()) res.toList() else segsForCars
}

// Versión para automóviles de getNearestPointOnNetwork.
// A diferencia de la versión peatonal, NO otorga paso libre sobre landmarks
// (el coche no debe atravesar edificios) y solo considera vías con isForCars == true.
internal fun WorldMapViewModel.getNearestCarRoadPoint(t: GeoPoint): GeoPoint {
    ensureIndexForCars()
    val cands = candidatesForCars(t)
    if (cands.isEmpty()) return t
    var best = Double.MAX_VALUE; var pt = t
    for (seg in cands) {
        val p = project(t, seg.s, seg.e); val d = distance(t, p)
        if (d < best) { best = d; pt = p }
    }
    return pt
}

internal fun WorldMapViewModel.project(p: GeoPoint, v: GeoPoint, w: GeoPoint): GeoPoint {
        val l2 = (w.latitude - v.latitude).pow(2) + (w.longitude - v.longitude).pow(2)
        if (l2 == 0.0) return v
        val t = max(0.0, min(1.0, ((p.latitude - v.latitude) * (w.latitude - v.latitude) +
                (p.longitude - v.longitude) * (w.longitude - v.longitude)) / l2))
        return GeoPoint(v.latitude + t * (w.latitude - v.latitude),
            v.longitude + t * (w.longitude - v.longitude))
    }

// TOMBSTONE: `updateDestinationRoute`/`calculateRouteOnNetwork` (extensiones muertas) se ELIMINARON;
// el canónico es el miembro del VM, que delega en `RoadRouter.route` (puro + tests). NO recrearlas.
// Detalle: CHECKPOINT_SENIOR_refactor.md (Etapa 2) y 09 §12.

// ─── GRAFO DE CALLES + A* (pathfinding de la policía) ───────────────────────────
// Construye, a partir de la red, la adyacencia por id de nodo (dos nodos consecutivos
// de una misma vía quedan conectados; las intersecciones comparten id de nodo en OSM,
// así que el grafo queda conectado), las posiciones por id y una rejilla id→celda para
// localizar el nodo más cercano a un punto. Se llama al cargar/recargar la red.
internal fun WorldMapViewModel.buildRoadGraph(network: List<MapWay>) { grafoCalles = trazarGrafo(network) }

/** Calles conectadas para el A*: vecinos y lugar de cada nodo, y la rejilla para hallar el más cercano. */
internal class GrafoCalles(val vecinos: Map<Long, List<Long>>, val lugar: Map<Long, GeoPoint>, val rejilla: Map<Pair<Int, Int>, List<Long>>)

/** Lado de las celdas de la rejilla de nodos, en grados (unos 110 m). */
private const val ROAD_NODE_GRID_SIZE_DEG = 0.001

internal fun trazarGrafo(network: List<MapWay>): GrafoCalles {
    val adj = HashMap<Long, MutableSet<Long>>()
    val pos = HashMap<Long, GeoPoint>()
    val grid = HashMap<Pair<Int, Int>, MutableList<Long>>()
    for (way in network) {
        val ns = way.nodes
        for (i in ns.indices) {
            val n = ns[i]
            if (n.id !in pos) {
                pos[n.id] = GeoPoint(n.lat, n.lon)
                val cell = floor(n.lat / ROAD_NODE_GRID_SIZE_DEG).toInt() to floor(n.lon / ROAD_NODE_GRID_SIZE_DEG).toInt()
                grid.getOrPut(cell) { mutableListOf() }.add(n.id)
            }
            if (i > 0) {
                val p = ns[i - 1]
                adj.getOrPut(p.id) { mutableSetOf() }.add(n.id)
                adj.getOrPut(n.id) { mutableSetOf() }.add(p.id)
            }
        }
    }
    return GrafoCalles(adj.mapValues { it.value.toList() }, pos, grid.mapValues { it.value.toList() })
}

private fun WorldMapViewModel.nearestGraphNode(p: GeoPoint, g: GrafoCalles): Long? {
    if (g.rejilla.isEmpty()) return null
    val latCell = floor(p.latitude / ROAD_NODE_GRID_SIZE_DEG).toInt()
    val lonCell = floor(p.longitude / ROAD_NODE_GRID_SIZE_DEG).toInt()
    var best: Long? = null
    var bestD = Double.MAX_VALUE
    // Expande el anillo de celdas hasta encontrar candidatos (red dispersa incluida).
    for (ring in 0..6) {
        for (dLat in -ring..ring) for (dLon in -ring..ring) {
            if (ring > 0 && kotlin.math.abs(dLat) != ring && kotlin.math.abs(dLon) != ring) continue
            g.rejilla[(latCell + dLat) to (lonCell + dLon)]?.forEach { id ->
                val np = g.lugar[id] ?: return@forEach
                val d = distance(p, np)
                if (d < bestD) { bestD = d; best = id }
            }
        }
        if (best != null) return best
    }
    return best
}

// A* sobre el grafo de calles. Garantiza una ruta CONECTADA POR CALLES de 'from' a 'to'
// (si existe). Si no hay conexión o no hay grafo, cae a la línea recta como último recurso.
internal fun WorldMapViewModel.findRoadRoute(from: GeoPoint, to: GeoPoint, g: GrafoCalles = grafoCalles): List<GeoPoint> {
    val start = nearestGraphNode(from, g) ?: return listOf(from, to)
    val goal = nearestGraphNode(to, g) ?: return listOf(from, to)
    if (start == goal) return listOf(from, g.lugar[goal] ?: to, to)

    val goalPos = g.lugar[goal]!!
    val gScore = HashMap<Long, Double>().apply { put(start, 0.0) }
    val cameFrom = HashMap<Long, Long>()
    val closed = HashSet<Long>()
    // Cola por fScore = gScore + heurística (distancia euclídea al goal).
    val open = java.util.PriorityQueue<Pair<Long, Double>>(11, compareBy { it.second })
    open.add(start to distance(g.lugar[start]!!, goalPos))

    var expansions = 0
    val maxExpansions = 6000
    var found = false
    while (open.isNotEmpty()) {
        val (cur, _) = open.poll()
        if (cur == goal) { found = true; break }
        if (!closed.add(cur)) continue
        if (++expansions > maxExpansions) break
        val curPos = g.lugar[cur] ?: continue
        val curG = gScore[cur] ?: continue
        for (nb in g.vecinos[cur] ?: emptyList()) {
            if (nb in closed) continue
            val nbPos = g.lugar[nb] ?: continue
            val tentative = curG + distance(curPos, nbPos)
            if (tentative < (gScore[nb] ?: Double.MAX_VALUE)) {
                gScore[nb] = tentative
                cameFrom[nb] = cur
                open.add(nb to tentative + distance(nbPos, goalPos))
            }
        }
    }
    if (!found && cameFrom[goal] == null) return listOf(from, to) // sin camino → recurso final

    // Reconstrucción.
    val path = ArrayList<GeoPoint>()
    var node: Long? = goal
    while (node != null) {
        g.lugar[node]?.let { path.add(it) }
        node = cameFrom[node]
    }
    path.reverse()
    val out = ArrayList<GeoPoint>(path.size + 2)
    out.add(from); out.addAll(path); out.add(to)
    return out
}

// ETAPA 2 · paso 1 (de-dup routing, ver CHECKPOINT_SENIOR_refactor.md): esta extensión es ahora
// la ÚNICA implementación (el miembro privado del VM, que estaba MUERTO — nada dentro de la clase
// lo llamaba, detekt lo confirmó — se ELIMINÓ) y DELEGA en el RoadRouter puro (testeado en
// RoadRouterTest). La conversión LatLng→GeoPoint solo ocurre al (re)construir la red (rara vez).
internal fun WorldMapViewModel.rebuildRoadNodeGrid(network: List<MapWay>) {
        roadNetworkNodeGrid = roadRouter.buildNodeGrid(network).mapValues { (_, points) ->
            points.map { GeoPoint(it.lat, it.lon) }
        }
    }

// TOMBSTONE: `nearbyRoadNodes` (extensión) eliminada; canónico = `RoadRouter.nearbyNodes`. NO recrear.
