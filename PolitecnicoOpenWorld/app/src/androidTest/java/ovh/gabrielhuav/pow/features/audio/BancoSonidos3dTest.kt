package ovh.gabrielhuav.pow.features.audio

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/** En la PC no hay SoundPool: solo aquí se sabe si Android de verdad carga los archivos. */
@RunWith(AndroidJUnit4::class)
class BancoSonidos3dTest {
    private val banco = BancoSonidos3d(InstrumentationRegistry.getInstrumentation().targetContext) { 1f }

    private fun listo(s: Int): Boolean {
        val r = CompletableFuture<Boolean>()
        banco.turno.post { r.complete(banco.tener(s)) }
        return r.get(5, TimeUnit.SECONDS)
    }

    /** Juntos pasan del tope de memoria: esto también prueba que los viejos dejan su lugar. */
    @Test(timeout = 180_000L)
    fun android_carga_todos_los_sonidos() {
        val fallan = ArrayList<String>()
        for (s in SonidoMundo3d.entries) {
            val hasta = SystemClock.uptimeMillis() + 4_000L
            var si = listo(s.ordinal)
            while (!si && SystemClock.uptimeMillis() < hasta) { SystemClock.sleep(20L); si = listo(s.ordinal) }
            if (!si) fallan.add(s.archivo)
            if (fallan.size == 5) break
        }
        banco.turno.post { banco.cerrar() }
        assertEquals("No cargan", emptyList<String>(), fallan)
    }
}
