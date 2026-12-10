package ke.pesatrack.app.data.sms

import org.junit.Assert.assertTrue
import org.junit.Test

class SenderAllowlistTest {
    @Test
    fun knownBankSenderAliasesExpandForSmsMatching() {
        val expanded = expandKnownSenderAliases(setOf("I&M", "EQUITYBANK"))

        assertTrue("IANDMBANK" in expanded)
        assertTrue("I&M BANK" in expanded)
        assertTrue("EQUITY" in expanded)
        assertTrue("EQUITY BANK" in expanded)
    }
}
