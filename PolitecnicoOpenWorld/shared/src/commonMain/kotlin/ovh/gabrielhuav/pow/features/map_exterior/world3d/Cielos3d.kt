package ovh.gabrielhuav.pow.features.map_exterior.world3d

import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import kotlin.math.max
import kotlin.math.min

/**
 * Qué cielo pintado se ve a cada hora. La tabla es la de `tools/mundo3d/lote_cielos.py` (HORAS y CLIMA) y RotulosYCielosTest las compara.
 * Con el clima manda el clima; despejado, entre dos horas seguidas se mezcla un cielo con el otro.
 */
object Cielos3d {
    const val RUTA_FRANJA = "WORLD3D/cielos/franja.webp"
    fun ruta(nombre: String) = "WORLD3D/cielos/cielo_$nombre.webp"

    /** Desde [hora], el cielo de los días pares y el de los nones. */
    class Renglon(val hora: Float, val par: String, val non: String)

    val HORAS = listOf(
        Renglon(0f, "noche_luna", "noche_ciudad"), Renglon(4.8f, "noche_luna", "noche_ciudad"), Renglon(6.2f, "amanecer", "amanecer"),
        Renglon(7.2f, "amanecer", "amanecer"), Renglon(8.4f, "manana", "manana"), Renglon(10f, "manana", "manana"),
        Renglon(11.5f, "mediodia", "dia_claro"), Renglon(15f, "mediodia", "dia_claro"), Renglon(16.3f, "tarde", "esmog"),
        Renglon(17.4f, "tarde", "esmog"), Renglon(18.2f, "atardecer", "atardecer"), Renglon(18.9f, "atardecer", "atardecer"),
        Renglon(19.8f, "anochecer", "anochecer"), Renglon(21.5f, "anochecer", "anochecer"), Renglon(23f, "noche_luna", "noche_ciudad"),
    )

    /** El día del cielo cambia a esta hora: a medianoche, el cielo de la noche brincaría a la vista; a las 8 los dos días se ven igual. */
    private const val CAMBIO_DE_DIA = 8.0

    /** Número del día de juego: fijo desde las 8 de la mañana hasta las 8 de la siguiente. [hora] = la de juego, continua. */
    fun dia(ahoraMs: Long, hora: Double, diaMs: Long): Long =
        (ahoraMs - (((hora - CAMBIO_DE_DIA + 24.0) % 24.0) / 24.0 * diaMs).toLong()).floorDiv(diaMs)

    /** El clima que se ve y se oye. Solo cambia con la supervivencia encendida: al apagarla, el estado se queda con el último que hubo. */
    fun clima(e: WorldMapState): Weather = if (e.survivalMode) e.survivalWeather else Weather.CLEAR

    /** Lo elegido: [b] sobre [a] con fuerza [mezcla] (0..1). Se reutiliza: aquí no se crea nada por cuadro. */
    class Eleccion {
        var a = ""; var b = ""; var mezcla = 0f
        internal fun uno(n: String) { a = n; b = n; mezcla = 0f }
    }

    fun elegir(hora: Float, dia: Long, clima: Weather, sale: Eleccion) {
        when (clima) {
            Weather.RAIN -> return sale.uno(if (hora < 12f) "nublado" else "tormenta")
            Weather.FOG -> return sale.uno(if (hora < 10f) "amanecer" else "esmog")
            Weather.CLEAR -> Unit
        }
        var i = HORAS.size - 1
        while (i > 0 && HORAS[i].hora > hora) i--
        val r = HORAS[i]; val s = HORAS[(i + 1) % HORAS.size]; val par = dia and 1L == 0L
        sale.a = if (par) r.par else r.non; sale.b = if (par) s.par else s.non
        val fin = if (s.hora > r.hora) s.hora else 24f
        sale.mezcla = if (sale.a == sale.b) 0f else ((hora - r.hora) / (fin - r.hora)).coerceIn(0f, 1f)
    }
}

/**
 * Lleva los dos lugares del cielo pintado: el que se ve y el que entra encima. El segundo solo se pide cuando de verdad se va a ver y
 * se suelta al terminar. [pedir] encarga un cielo; quien lo cargue avisa con [llego]. Sin tarjeta gráfica: se prueba en la PC.
 */
class RelevoCielos(private val pedir: (String) -> Unit, private val soltar: (Int) -> Unit) {
    /** Nombres de los dos lugares; vacío = no hay. */
    var abajo = ""; private set
    var arriba = ""; private set
    /** En qué lugar (0 o 1) está cada uno: al relevarse se cambian los papeles, no las texturas. */
    var lugarAbajo = 0; private set
    /** Cuánto se ve el de arriba y cuánto se ve todo el cielo pintado (al principio entra suave sobre el degradado). */
    var mezcla = 0f; private set
    var fuerza = 0f; private set
    private var pedido = ""
    /** Por lugar: su textura es de otra medida y hay que leerla otra vez. */
    private val viejo = BooleanArray(2)

    fun actualizar(e: Cielos3d.Eleccion, dt: Float) {
        mover(e, dt)
        // Primero lo que falta; con las manos libres, se ponen a la medida nueva los que ya se ven.
        if (pedido.isNotEmpty()) return
        if (viejo[lugarAbajo]) encargar(abajo) else if (viejo[1 - lugarAbajo]) encargar(arriba)
    }

    private fun mover(e: Cielos3d.Eleccion, dt: Float) {
        if (abajo.isEmpty()) { encargar(if (e.mezcla > 0.5f) e.b else e.a); return }
        fuerza = min(1f, fuerza + dt / ENTRA)
        var sigue = abajo; var meta = 0f
        when (abajo) {
            e.a -> { sigue = e.b; meta = e.mezcla }
            e.b -> { sigue = e.a; meta = 1f - e.mezcla }
            // La hora brincó o cambió el clima: se va derecho al que toca.
            else -> { sigue = if (e.mezcla > 0.5f) e.b else e.a; meta = 1f }
        }
        if (sigue == abajo || meta < ORILLA) meta = 0f
        if (meta > 1f - ORILLA) meta = 1f
        // Otro cielo arriba: primero se quita ese.
        if (meta > 0f && arriba != sigue) { meta = 0f; if (arriba.isEmpty()) encargar(sigue) }
        if (arriba.isEmpty()) { mezcla = 0f; return }
        mezcla = if (mezcla < meta) min(meta, mezcla + dt / CAMBIA) else max(meta, mezcla - dt / CAMBIA)
        if (mezcla >= 1f) { quitar(lugarAbajo); abajo = arriba; lugarAbajo = 1 - lugarAbajo; arriba = ""; mezcla = 0f }
        else if (mezcla <= 0f && meta == 0f) { quitar(1 - lugarAbajo); arriba = "" }
    }

    private fun quitar(i: Int) {
        // Si se estaba leyendo otra vez, ya no hace falta.
        if (pedido == (if (i == lugarAbajo) abajo else arriba)) pedido = ""
        viejo[i] = false; soltar(i)
    }

    private fun encargar(n: String) { if (pedido != n) { pedido = n; pedir(n) } }

    /** Ya se leyó [n]: devuelve en qué lugar (0 o 1) va su textura, o -1 si ya no hace falta. */
    fun llego(n: String): Int {
        if (n != pedido) return -1
        pedido = ""
        if (abajo.isEmpty()) { abajo = n; return lugarAbajo }
        if (n == abajo || n == arriba) {
            val i = if (n == abajo) lugarAbajo else 1 - lugarAbajo
            return if (viejo[i]) { viejo[i] = false; i } else -1
        }
        if (arriba.isNotEmpty()) return -1
        arriba = n; mezcla = 0f
        return 1 - lugarAbajo
    }

    /** Cambió la medida a la que se leen: lo puesto sigue a la vista hasta que llega su reemplazo, que entra en el mismo lugar. */
    fun releer() { viejo[lugarAbajo] = abajo.isNotEmpty(); viejo[1 - lugarAbajo] = arriba.isNotEmpty(); pedido = "" }

    /** Se perdieron las texturas (contexto nuevo): se empieza otra vez. */
    fun reiniciar() { abajo = ""; arriba = ""; pedido = ""; mezcla = 0f; fuerza = 0f; lugarAbajo = 0; viejo.fill(false) }

    /** Lo que se había leído se soltó antes de usarse: se puede volver a pedir. */
    fun perdido() { pedido = "" }

    private companion object {
        /** Segundos en que entra el primer cielo y los que tarda, como poco, en cambiarse uno por otro. */
        const val ENTRA = 1.5f
        const val CAMBIA = 5f
        /** Menos que esto no se nota: no vale tener dos texturas. */
        const val ORILLA = 0.03f
    }
}
