package ovh.gabrielhuav.pow.domain.platform

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PoliticaDePrivacidadTest {

    @Test
    fun `la politica de ios es https y vive en las paginas del repositorio`() {
        assertTrue(POLITICA_PRIVACIDAD_IOS_URL.startsWith("https://gabrielhuav.github.io/PolitecnicoOpenWorld/"))
        assertTrue(POLITICA_PRIVACIDAD_IOS_URL.endsWith(".html"))
    }

    @Test
    fun `ios no enlaza las paginas de google play`() {
        // policy_en_es.html describe cuentas, Firebase y ubicación (Android); account-deletion.html es de Play.
        assertFalse(POLITICA_PRIVACIDAD_IOS_URL.endsWith("/policy_en_es.html"))
        assertFalse(POLITICA_PRIVACIDAD_IOS_URL.endsWith("/account-deletion.html"))
    }
}
