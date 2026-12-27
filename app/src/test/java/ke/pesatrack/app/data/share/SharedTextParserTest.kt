package ke.pesatrack.app.data.share

import ke.pesatrack.app.data.parser.ParserPipeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedTextParserTest {
    private val pipeline = ParserPipeline()
    private val now = 1_800_000_000_000L

    @Test
    fun parsesSharedMpesaTextWithoutASenderAddress() {
        val text = "SHK1A2B3C52 Confirmed. Ksh350.00 paid to NAIVAS SUPERMARKET. " +
            "on 5/11/26 at 2:15 PM. New M-PESA balance is Ksh1,200.50. " +
            "Transaction cost, Ksh0.00."

        val result = SharedTextParser.parse(text, now, pipeline) as SharedTextParse.Success

        assertEquals("MPESA", result.sender)
        assertEquals(35_000L, result.transaction.amountCents)
        assertEquals("SHK1A2B3C52", result.transaction.code)
        assertEquals("KES", result.transaction.currency)
    }

    @Test
    fun prefersMpesaWhenCounterpartyNameMentionsAirtel() {
        val text = "SHK1A2B3C4D Confirmed. Ksh500.00 sent to AIRTEL NETWORKS on " +
            "5/11/26 at 2:15 PM. New M-PESA balance is Ksh2,750.50. " +
            "Transaction cost, Ksh7.00."

        val result = SharedTextParser.parse(text, now, pipeline) as SharedTextParse.Success

        assertEquals("MPESA", result.sender)
        assertEquals(50_000L, result.transaction.amountCents)
    }

    @Test
    fun parsesSharedAirtelText() {
        val text = "A1B2C3D4E5 You have received KES 120.00 from JOHN DOE 0733333333 " +
            "on 5/11/26 at 2:15 PM. Airtel Money balance: KES 500.00."

        val result = SharedTextParser.parse(text, now, pipeline) as SharedTextParse.Success

        assertEquals("AIRTEL MONEY", result.sender)
        assertEquals(12_000L, result.transaction.amountCents)
    }

    @Test
    fun rejectsEmptyAndOversizedText() {
        assertEquals(
            SharedTextParse.Rejected(SharedImportRejection.Empty),
            SharedTextParser.parse("   \n ", now, pipeline)
        )
        assertEquals(
            SharedTextParse.Rejected(SharedImportRejection.TooLong),
            SharedTextParser.parse("a".repeat(SharedTextParser.MAX_TEXT_LENGTH + 1), now, pipeline)
        )
    }

    @Test
    fun rejectsIgnoredNotificationsAndUnreadableText() {
        assertEquals(
            SharedTextParse.Rejected(SharedImportRejection.Ignored),
            SharedTextParser.parse(
                "Your OTP verification code is 123456. Do not share it.",
                now,
                pipeline
            )
        )
        assertEquals(
            SharedTextParse.Rejected(SharedImportRejection.Ignored),
            SharedTextParser.parse(
                "Special offer: enjoy a limited time offer and discount today.",
                now,
                pipeline
            )
        )
        val unreadable = SharedTextParser.parse("Just saying hello", now, pipeline)
        assertTrue(unreadable is SharedTextParse.Rejected)
        assertEquals(SharedImportRejection.Unreadable, (unreadable as SharedTextParse.Rejected).reason)
    }
}
