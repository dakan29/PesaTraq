package ke.pesatrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SenderDirectoryTest {
    @Test
    fun knownSendersGetReadableNamesAndGroups() {
        assertEquals("Equity Bank", SenderDirectory.profile("EQUITYBANK").displayName)
        assertEquals(SenderGroup.BANK, SenderDirectory.profile("EQUITY BANK").group)
        assertEquals("M-PESA", SenderDirectory.profile("M-PESA").displayName)
        assertEquals(SenderGroup.MOBILE_MONEY, SenderDirectory.profile("MPESA").group)
        assertEquals("KCB M-PESA", SenderDirectory.profile("KCBMPESA").displayName)
        assertEquals(SenderGroup.LENDER, SenderDirectory.profile("TALA").group)
        assertEquals("Zenka", SenderDirectory.profile("ZENKA").displayName)
        assertEquals(SenderGroup.LENDER, SenderDirectory.profile("OKASH").group)
    }

    @Test
    fun unknownSendersAreTitleCasedInsteadOfShouting() {
        val profile = SenderDirectory.profile("MY  CUSTOM   BANK")
        assertEquals("My Custom Bank", profile.displayName)
        assertEquals(SenderGroup.OTHER, profile.group)
    }
}
