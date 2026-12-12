package ke.pesatrack.app.data.sms

import org.junit.Assert.assertEquals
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

    @Test
    fun utilitiesAndTelecomSendersAreReadByDefault() {
        val expanded = expandKnownSenderAliases(defaultFinancialSenders())

        assertTrue("KENYA POWER" in expanded)
        assertTrue("KPLC" in expanded)
        assertTrue("SAFARICOM" in expanded)
    }

    @Test
    fun otherWalletsAreReadByDefault() {
        val expanded = expandKnownSenderAliases(defaultFinancialSenders())

        assertTrue("AIRTEL MONEY" in expanded)
        assertTrue("PESA LINK" in expanded)
        assertTrue("EQUITEL" in expanded)
    }

    @Test
    fun senderMatchingIgnoresSpacingCaseAndPunctuation() {
        assertEquals("KENYAPOWER", "Kenya Power".compactForMatching())
        assertEquals("KPLC", "kplc".compactForMatching())
        assertEquals("SAFARICOM", " Safaricom ".compactForMatching())
    }
}
