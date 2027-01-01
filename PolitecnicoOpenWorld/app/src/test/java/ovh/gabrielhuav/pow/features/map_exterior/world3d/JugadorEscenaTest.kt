package ovh.gabrielhuav.pow.features.map_exterior.world3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.survival.DayRules
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import java.io.File
import kotlin.math.PI
import kotlin.math.abs

/** El jugador en la escena: subirse y bajarse sin teletransporte, el salto y las posturas según lo que de veras se mueve. */
class JugadorEscenaTest {
    private val dt = 1f / 60f
    private val mundo by lazy {
        val campus = CampusPuesto(PaqueteP3d.leer(File("src/main/assets/WORLD3D", "uam_azc.p3d").readBytes())!!, 0f, 0f); val cab = campus.paquete.cabecera
        Mundo3d(Proyeccion3d(cab.lat0, cab.lon0), listOf(campus), CiudadPlan(emptyList(), emptyList(), listOf(campus.perimetro))) { null }
    }
    private val x0 by lazy { mundo.campus[0].paquete.cabecera.aparicion!!.x }
    private val z0 by lazy { mundo.campus[0].paquete.cabecera.aparicion!!.z }
    private fun en(x: Float, z: Float): GeoPoint = mundo.proy.geo(x0 + x, z0 + z)
    private val hora = (70_000L * 7 + 1) * DayRules.DAY_MS + 12 * (DayRules.DAY_MS / 24)
    private fun Escena3d.cuadro(e: WorldMapState) { actualizar(e, mundo, dt, hora, Calidad3d.MEDIA) }

    @Test
    fun bajarse_y_subirse_desliza_en_vez_de_brincar() {
        val e = Escena3d(); val manejando = WorldMapState(currentLocation = en(0f, 0f), isDriving = true, vehicleRotation = 90f)
        repeat(30) { e.cuadro(manejando) }; assertTrue(e.seguido.conduciendo)
        // Se baja 2.2 m a un lado: medio segundo para llegar, sin pasos de más de 15 cm.
        val abajo = WorldMapState(currentLocation = en(0f, 2.2f)); var z = e.seguido.z; var peor = 0f; var tarda = 0
        repeat(60) { e.cuadro(abajo); val d = abs(e.seguido.z - z); peor = maxOf(peor, d); if (d > 0.0005f) tarda++; z = e.seguido.z }
        assertTrue("brincó $peor m", peor < 0.15f); assertTrue("tardó $tarda cuadros", tarda in 24..33); assertEquals(z0 + 2.2f, z, 0.02f); assertFalse(e.seguido.conduciendo)
        peor = 0f
        repeat(60) { e.cuadro(manejando); peor = maxOf(peor, abs(e.seguido.z - z)); z = e.seguido.z }
        assertTrue("al subir brincó $peor m", peor < 0.2f); assertEquals(z0, z, 0.02f)
        // El coche nunca se movió de su lugar y quedó en su rumbo desde el primer cuadro.
        assertEquals(PI.toFloat() / 2f, e.seguido.rumbo, 0.01f)
        // Un viaje (metro, mapa) no se desliza.
        e.cuadro(WorldMapState(currentLocation = en(0f, 120f))); repeat(2) { e.cuadro(WorldMapState(currentLocation = en(0f, 120f))) }
        assertEquals(z0 + 120f, e.seguido.z, 0.5f)
    }

    @Test
    fun el_salto_mide_lo_mismo_a_30_y_a_60_cuadros_y_el_piso_de_la_camara_no_sube() {
        for (paso in listOf(1f / 60f, 1f / 30f, 1f / 20f)) {
            val e = Escena3d(); val quieto = WorldMapState(currentLocation = en(0f, 0f)); repeat(60) { e.actualizar(quieto, mundo, paso, hora, Calidad3d.MEDIA) } // la plaza está a más de un metro: los pies tardan en llegar
            val piso = e.seguido.y; var alto = 0f
            e.saltar(); repeat((1.2f / paso).toInt()) { e.actualizar(quieto, mundo, paso, hora, Calidad3d.MEDIA); alto = maxOf(alto, e.seguido.salto); assertEquals(piso, e.seguido.y, 0.01f) }
            assertEquals("a ${1 / paso} cuadros", Escena3d.ALTO_SALTO, alto, 0.06f); assertEquals(0f, e.seguido.salto, 0f)
        }
    }

    @Test
    fun la_postura_sale_de_lo_que_de_veras_avanza() {
        for ((v, pose) in listOf(1.5f to Pose3d.CAMINAR, 3.2f to Pose3d.CORRER, 6.6f to Pose3d.CORRER, 0f to Pose3d.QUIETO)) {
            val e = Escena3d(); var z = 0f
            // El juego mueve al jugador cada dos cuadros, como el reloj de 33 ms.
            repeat(120) { if (it % 2 == 0) z += v * dt * 2f; e.cuadro(WorldMapState(currentLocation = en(0f, z), playerMoveAngle = 0f)) }
            val yo = e.jugador
            assertEquals("a $v m/s", pose, yo.pose); assertEquals(v, yo.velocidad, 0.4f)
        }
    }
}
