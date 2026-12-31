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
    fun `un cambio de clave corta la pausa`() = runBlocking {
        val juego = MutableStateFlow(0 to "a pie"); val vistos = ArrayList<Pair<Int, String>>()
        val pantalla = launch { juego.espaciado({ it.second }) { 5_000L }.collect { vistos.add(it) } }
        delay(20)
        juego.value = 1 to "a pie"; delay(20)
        assertEquals(listOf(0 to "a pie"), vistos)
        juego.value = 2 to "en coche"
        withTimeout(2_000) { while (vistos.last() != (2 to "en coche")) delay(5) }
        pantalla.cancel()
        assertEquals(2, vistos.size)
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
