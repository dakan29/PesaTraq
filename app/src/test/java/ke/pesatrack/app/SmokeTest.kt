package ke.pesatrack.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
    @Test
    fun applicationIdUsesKenyanPackage() {
        assertEquals("ke.pesatrack.app", BuildConfig.APPLICATION_ID)
    }
}
