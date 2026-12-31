package ovh.gabrielhuav.pow.features.map_exterior.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EstadoDePantallaTest {
    @Test
    fun `espaciado se salta cuadros pero siempre termina en el ultimo`() = runBlocking {
        val juego = MutableStateFlow(0); val vistos = ArrayList<Int>()
        val pantalla = launch { juego.espaciado { 50L }.collect { vistos.add(it) } }
        launch(Dispatchers.Default) { for (i in 1..60) { juego.value = i; delay(5) } }.join()
        withTimeout(2_000) { while (vistos.last() != 60) delay(5) }
        pantalla.cancel()
        assertTrue("${vistos.size} de 60", vistos.size in 2..20)
        assertEquals(vistos.sorted(), vistos)
    }

    @Test
    fun `sin pausa no retiene nada`() = runBlocking {
        val juego = MutableStateFlow(0); val vistos = ArrayList<Int>()
        val pantalla = launch { juego.espaciado { 0L }.collect { vistos.add(it) } }
        delay(20)
        for (i in 1..20) { juego.value = i; delay(3) }
        pantalla.cancel()
        assertEquals((0..20).toList(), vistos)
    }
}
