package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.ui.graphics.ImageBitmap
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterState
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFinisherCatalog
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFinisherVisuals
import ovh.gabrielhuav.pow.features.streetfighter.data.SF_CLASSIC_THEME
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.StreetFighterState
import ovh.gabrielhuav.pow.instalarAssetsDelProyecto
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.imagen.PowImagen
import ovh.gabrielhuav.pow.platform.imagen.liberarImagen

/**
 * 💥 Dibuja la pelea con el Skia de iOS. En iOS una excepción a medio dibujo CIERRA LA APP, y las
 * pruebas de Android no la ven: allí el mismo código se dibuja sin quejarse.
 */
class EscenaDePeleaIosTest {

    @BeforeTest fun conAssets() = instalarAssetsDelProyecto()
    @AfterTest fun sinAssets() = PowAssets.desinstalar()

    /** El cierre de los remates: el tinte entra poco a poco y en algún milisegundo es de alfa 0. */
    @Test
    fun el_tinte_de_un_remate_se_puede_pintar_en_cualquier_milisegundo() {
        var transparentes = 0
        SfFinisherCatalog.all.distinctBy { it.fx }.forEach { remate ->
            for (ms in 0L..remate.durationMs) {
                val tinte = SfFinisherVisuals.cinematic(remate, 1, ms, "", "").tinteDeLaVictima()
                if (tinte.alpha == 0f) transparentes++
                filtroDeSprite(silhouette = false, tinte)
            }
        }
        assertTrue(transparentes > 0, "ningún remate pasó por el tinte transparente: esta prueba ya no prueba nada")
    }

    @Test
    fun todos_los_remates_se_dibujan_de_principio_a_fin() {
        val hojas = hojas()
        SfFinisherCatalog.all.forEach { remate ->
            for (ms in 0L..remate.durationMs step 130L) {
                dibujar(
                    StreetFighterState(
                        finisherVisual = SfFinisherVisuals.cinematic(remate, 1, ms, "FATALITY", remate.nameEs),
                        gameTimeMs = ms,
                    ),
                    hojas,
                )
            }
        }
    }

    @Test
    fun todos_los_movimientos_se_dibujan() {
        val hojas = hojas()
        val inicial = StreetFighterState()
        SfFighterState.entries.forEach { estado ->
            repeat(3) { cuadro ->
                dibujar(
                    inicial.copy(
                        player = inicial.player.copy(state = estado, animationFrame = cuadro * 5),
                        cpu = inicial.cpu.copy(state = estado, animationFrame = cuadro),
                        comboCount = 3, comboPlayerId = 0, winnerIndex = 0, battleEnded = true, showRoundIntro = true,
                    ),
                    hojas,
                )
            }
        }
    }

    /** Si una imagen no se pudo cargar se juega sin ella; nunca se cierra. */
    @Test
    fun sin_ninguna_imagen_tampoco_se_cierra() {
        dibujar(StreetFighterState(winnerIndex = 1, battleEnded = true, showRoundIntro = true), emptyMap(), emptyMap())
    }

    private fun hojas(): Map<SfFighterId, SfHojaDePelea> = StreetFighterState().let { listOf(it.player.id, it.cpu.id) }
        .associateWith { cargarHojaDePelea(it, muestra = 1, medirAlturas = true) }

    private val tema by lazy {
        SF_CLASSIC_THEME.imageFiles.associateWith { PowImagen.deAsset(SF_CLASSIC_THEME.imagesDir + it) }
    }

    private fun dibujar(
        estado: StreetFighterState,
        hojas: Map<SfFighterId, SfHojaDePelea>,
        imagenes: Map<String, ImageBitmap> = tema,
    ) {
        val lienzo = PowImagen.lienzo(667, 375) {
            drawScene(
                SF_CLASSIC_THEME, estado, imagenes, hojas[estado.player.id], hojas[estado.cpu.id], bg = null,
                roundBannerText = "ROUND 1", fightBannerText = "FIGHT", comboHitsLabel = "HITS", showHitboxes = true,
            )
        }
        liberarImagen(lienzo)
    }
}
