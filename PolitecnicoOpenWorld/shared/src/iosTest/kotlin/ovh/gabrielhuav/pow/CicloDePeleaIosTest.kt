package ovh.gabrielhuav.pow

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.StreetFighterViewModel
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CicloDePeleaIosTest {
    @Test
    fun salirDePeleaCancelaElBucleYReentrarCreaOtro() {
        val recomposer = Recomposer(EmptyCoroutineContext)
        val composicion = Composition(SinNodos(), recomposer)
        var motor: StreetFighterViewModel? = null

        fun mostrarPantalla(enPelea: Boolean) {
            composicion.setContent {
                if (enPelea) motor = recordarMotorDePeleaIos()
            }
        }

        try {
            mostrarPantalla(true)
            val primero = checkNotNull(motor)
            val scopeInicial = primero.scope.coroutineContext.job
            // El constructor del motor iOS lanza el bucle de combate en este scope.
            val bucleInicial = scopeInicial.children.single()
            assertTrue(bucleInicial.isActive)

            mostrarPantalla(true)
            assertSame(primero, motor)
            assertTrue(bucleInicial.isActive)

            mostrarPantalla(false)
            assertTrue(scopeInicial.isCancelled)
            assertTrue(bucleInicial.isCancelled)

            mostrarPantalla(true)
            val segundo = checkNotNull(motor)
            assertNotSame(primero, segundo)
            val segundoBucle = segundo.scope.coroutineContext.job.children.single()
            assertTrue(segundoBucle.isActive)
            mostrarPantalla(false)
            assertTrue(segundoBucle.isCancelled)
        } finally {
            composicion.dispose()
            recomposer.cancel()
            motor?.scope?.cancel()
        }
    }

    // Esta composición ejercita remember y DisposableEffect sin montar vistas UIKit.
    private class SinNodos : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }
}
