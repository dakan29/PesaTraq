package ke.pesatrack.app.data.parser

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ParserPipelineTest {
    private val originalTimeZone = TimeZone.getDefault()
    private val pipeline = ParserPipeline()

    @Before
    fun useNairobiTime() {
        TimeZone.setDefault(TimeZone.getTimeZone("Africa/Nairobi"))
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun allParserFixturesProduceExpectedTypesOrAreIgnored() {
        val fixtures = checkNotNull(javaClass.getResourceAsStream("/parser_fixtures.tsv"))
            .bufferedReader().useLines { lines ->
                lines.filter { it.isNotBlank() && !it.startsWith("#") }
                    .map { line -> line.split('\t', limit = 3) }
                    .toList()
            }
        assertEquals(79, fixtures.size)
        assertEquals(50, fixtures.count { it[1] == "MPESA" && it[0] != "IGNORED" })
        assertEquals(5, fixtures.count { it[1] == "AIRTELMONEY" })
        assertEquals(14, fixtures.count { it[0] == "BANK_CREDIT" || it[0] == "BANK_DEBIT" })
        assertEquals(5, fixtures.count { it[0] == "IGNORED" })

        fixtures.forEachIndexed { index, fields ->
            assertEquals("Fixture row ${index + 1} has malformed columns", 3, fields.size)
            val (expected, sender, body) = fields
            val result = pipeline.parse(sender, body, receivedAt = 1_800_000_000_000L)
            if (expected == "IGNORED") {
                assertTrue("Fixture row ${index + 1}: $result", result is ParseResult.Ignored)
            } else {
                assertTrue("Fixture row ${index + 1}: $result", result is ParseResult.Success)
                val transaction = (result as ParseResult.Success).transaction
                assertEquals("Fixture row ${index + 1}", TxType.valueOf(expected), transaction.type)
                assertTrue("Fixture row ${index + 1} amount", transaction.amountCents > 0)
                assertEquals("Fixture row ${index + 1} raw body", body, transaction.rawBody)
                when (sender) {
                    "MPESA" -> assertEquals(TxSource.MPESA, transaction.source)
                    "AIRTELMONEY" -> assertEquals(TxSource.AIRTEL, transaction.source)
                    "TALA", "BRANCH", "MSHWARI" -> assertEquals(TxSource.LOAN_APP, transaction.source)
                    else -> assertEquals(TxSource.BANK, transaction.source)
                }
            }
        }
    }

    @Test
    fun acceptanceMpesaSentMessageExtractsMoneyReferenceAndNairobiTime() {
        val body = "SHK1A2B3C4D Confirmed. Ksh500.00 sent to JANE DOE 0722345678 on " +
            "5/11/26 at 2:15 PM. New M-PESA balance is Ksh2,750.50. Transaction cost, Ksh7.00."
        val result = pipeline.parse("MPESA", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.SENT, transaction.type)
        assertEquals(50_000L, transaction.amountCents)
        assertEquals(700L, transaction.feeCents)
        assertEquals(275_050L, transaction.balanceCents)
        assertEquals("JANE DOE", transaction.counterparty)
        assertEquals("0722345678", transaction.reference)
        assertEquals(
            LocalDateTime.of(2026, 11, 5, 14, 15)
                .atZone(ZoneId.of("Africa/Nairobi")).toInstant().toEpochMilli(),
            transaction.timestamp
        )
    }

    @Test
    fun fulizaDrawKeepsOutstandingAndDueDateSeparateFromPrincipal() {
        val body = "SHK1A2B3C72 Confirmed. Fuliza M-PESA amount is Ksh200.00. " +
            "Access fee charged Ksh2.00. Total Fuliza M-PESA outstanding amount is Ksh202.00 due on 6/12/26."
        val result = pipeline.parse("MPESA", body, receivedAt = 1L)
        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.FULIZA_DRAW, transaction.type)
        assertEquals(20_000L, transaction.amountCents)
        assertEquals(200L, transaction.feeCents)
        assertEquals(20_200L, transaction.balanceCents)
        assertNotNull(transaction.fulizaDueDate)
    }

    @Test
    fun parserUsesReceivedTimestampWhenMessageDateIsInvalid() {
        val fallback = 1_800_000_000_000L
        val result = DateParser.parse("35/19/26", "2:15 PM", fallback)
        assertEquals(fallback, result)
    }

    @Test
    fun parserAcceptsTimeWithoutSpaceBeforeAmPm() {
        val expected = LocalDateTime.of(2026, 11, 5, 14, 15)
            .atZone(ZoneId.of("Africa/Nairobi")).toInstant().toEpochMilli()
        assertEquals(expected, DateParser.parse("5/11/26", "2:15PM", fallbackMillis = 1L))
    }

    @Test
    fun amountsUseExactMinorUnitsAndRejectMoreThanTwoDecimals() {
        assertEquals(150_050L, AmountParser.parseCents("1,500.50"))
        assertEquals(100L, AmountParser.parseCents("1"))
        assertFalse(runCatching { AmountParser.parseCents("1.001") }.isSuccess)
    }
}
