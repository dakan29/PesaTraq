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
import org.junit.Assert.assertNull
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
    fun fulizaDrawKeepsOutstandingAmountOutOfTheWalletBalance() {
        val body = "SHK1A2B3C72 Confirmed. Fuliza M-PESA amount is Ksh200.00. " +
            "Access fee charged Ksh2.00. Total Fuliza M-PESA outstanding amount is Ksh202.00 due on 6/12/26."
        val result = pipeline.parse("MPESA", body, receivedAt = 1L)
        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.FULIZA_DRAW, transaction.type)
        assertEquals(20_000L, transaction.amountCents)
        assertEquals(200L, transaction.feeCents)
        assertNull(transaction.balanceCents)
        assertNotNull(transaction.fulizaDueDate)
    }

    @Test
    fun fulizaDrawAcceptsShortAndAlternativeWording() {
        val short = pipeline.parse(
            "MPESA",
            "Fuliza M-PESA amount is Ksh1,500.00. Total Fuliza M-PESA outstanding amount is " +
                "Ksh1,515.00 due on 6/12/26.",
            receivedAt = 1L
        )
        assertTrue(short is ParseResult.Success)
        assertEquals(TxType.FULIZA_DRAW, (short as ParseResult.Success).transaction.type)
        assertEquals(150_000L, short.transaction.amountCents)

        val alternative = pipeline.parse(
            "MPESA",
            "QWE1R2T3Y4 Confirmed. You have drawn Ksh2,000.00 from Fuliza M-PESA.",
            receivedAt = 1L
        )
        assertTrue(alternative is ParseResult.Success)
        assertEquals(TxType.FULIZA_DRAW, (alternative as ParseResult.Success).transaction.type)
    }

    @Test
    fun fulizaDrawUsesReceivedTimeNotTheRepaymentDueDate() {
        val received = 1_796_000_000_000L
        val body = "SHK1A2B3C72 Confirmed. Fuliza M-PESA amount is Ksh200.00. " +
            "Access fee charged Ksh2.00. Total Fuliza M-PESA outstanding amount is " +
            "Ksh202.00 due on 30/12/26."
        val result = pipeline.parse("MPESA", body, receivedAt = received)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(received, transaction.timestamp)
        assertNotNull(transaction.fulizaDueDate)
        assertTrue(transaction.fulizaDueDate!! > received)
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
    fun equityCardAuthorizationParsesMerchantReferenceAmountAndTransactionTime() {
        val body = "Equity Bank card purchase at Naivas Supermarket on 26/11/2026 14:05. " +
            "Transaction reference: EQ-92831. Amount authorized: KES 1,250.75."
        val result = pipeline.parse("EQUITYBANK", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_DEBIT, transaction.type)
        assertEquals(TxSource.BANK, transaction.source)
        assertEquals(125_075L, transaction.amountCents)
        assertEquals("Naivas Supermarket", transaction.counterparty)
        assertEquals("EQ-92831", transaction.reference)
        assertEquals(
            LocalDateTime.of(2026, 11, 26, 14, 5)
                .atZone(ZoneId.of("Africa/Nairobi")).toInstant().toEpochMilli(),
            transaction.timestamp
        )
    }

    @Test
    fun equityCardAuthorizationParsesTextualDateWithoutReplacingReceivedTime() {
        val body = "Card transaction at Carrefour. Date of transaction: 5-Nov-2026. " +
            "Reference number: EQ-12345. Amount authorised: KES 200.00."
        val receivedAt = LocalDateTime.of(2026, 11, 26, 16, 30)
            .atZone(ZoneId.of("Africa/Nairobi")).toInstant().toEpochMilli()
        val result = pipeline.parse("EQUITY", body, receivedAt)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(20_000L, transaction.amountCents)
        assertEquals("Carrefour", transaction.counterparty)
        assertEquals("EQ-12345", transaction.reference)
        assertEquals(
            LocalDateTime.of(2026, 11, 5, 16, 30)
                .atZone(ZoneId.of("Africa/Nairobi")).toInstant().toEpochMilli(),
            transaction.timestamp
        )
    }

    @Test
    fun cardBalanceNoticeDoesNotBecomeAExpense() {
        val result = BankCardParser().parse(
            "EQUITYBANK",
            "Your card balance is KES 500.00.",
            receivedAt = 1L
        )

        assertTrue(result is ParseResult.Failed)
    }

    @Test
    fun iAndMBankDebitTemplateAcceptsItsBankSenderAlias() {
        val body = "Account XXXX debited with KES 2,500.00 on 05/11/2026. " +
            "Ref RENT NOV. Bal KES 37,620.55"
        val result = pipeline.parse("IANDMBANK", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_DEBIT, transaction.type)
        assertEquals(TxSource.BANK, transaction.source)
        assertEquals(250_000L, transaction.amountCents)
        assertEquals(3_762_055L, transaction.balanceCents)
        assertEquals("RENT NOV", transaction.reference)
    }

    @Test
    fun equityDebitAlertParsesAmountReferenceAndBalance() {
        val body = "Equity Bank: Ksh 1,250.00 debited from your account 0170123456789 on " +
            "26/11/2026 at 14:05. Ref: RENT NOV. Balance Ksh 5,000.00."
        val result = pipeline.parse("EQUITYBANK", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_DEBIT, transaction.type)
        assertEquals(125_000L, transaction.amountCents)
        assertEquals(500_000L, transaction.balanceCents)
        assertEquals("RENT NOV", transaction.reference)
        assertEquals("RENT NOV", transaction.counterparty)
    }

    @Test
    fun equityTransferToMpesaIsATransferNotSpending() {
        val body = "Equity Bank: Ksh 5,000.00 transferred from your account 0170123456789 to " +
            "M-PESA 254712345678 on 26/11/2026 at 09:12. New balance Ksh 2,000.00."
        val result = pipeline.parse("EQUITYBANK", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_DEBIT, transaction.type)
        assertEquals(500_000L, transaction.amountCents)
        assertEquals(200_000L, transaction.balanceCents)
        assertEquals(25L, transaction.suggestedCategoryId)
        assertEquals("M-PESA", transaction.counterparty)
    }

    @Test
    fun equityCreditAlertIsIncomeNotSpending() {
        val body = "EquityBank: You have received Ksh 3,000.00 from JANE DOE on 26/11/2026 " +
            "at 08:00. Your available balance is Ksh 9,000.00."
        val result = pipeline.parse("EQUITY", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_CREDIT, transaction.type)
        assertEquals(300_000L, transaction.amountCents)
        assertEquals(900_000L, transaction.balanceCents)
        assertEquals("JANE DOE", transaction.counterparty)
    }

    @Test
    fun equityCardAuthorizationAuthForCardFormatWithSpacedAmountParsesAsSpending() {
        val body = "CONFIRMED. KES 5 103.00, Auth for card 4478..1489 at QUICK MART LIMITED- " +
            "JOSNA on 2026-11-30 18:37:47 Ref:633433038285.For any queries, contact " +
            "0763000000. #KulipaNiEquityCard"
        val result = pipeline.parse("Equity Bank", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_DEBIT, transaction.type)
        assertEquals(TxSource.BANK, transaction.source)
        assertEquals(510_300L, transaction.amountCents)
        assertEquals("QUICK MART LIMITED- JOSNA", transaction.counterparty)
        assertEquals("633433038285", transaction.reference)
    }

    @Test
    fun foreignCurrencyCardAuthorizationIsCapturedInItsOwnCurrency() {
        val usd = "CONFIRMED. USD 2.75, Auth for card 4478..1489 at Google CLOUD ZZ25xJ " +
            "on 2026-12-01 23:45:03 Ref:633520348701."
        val zar = "CONFIRMED. ZAR 119.99, Auth for card 4478..1489 at TIDAL on " +
            "2026-11-29 21:39:02 Ref:633318274227."
        val usdResult = pipeline.parse("Equity Bank", usd, receivedAt = 1L)
        val zarResult = pipeline.parse("Equity Bank", zar, receivedAt = 1L)

        assertTrue(usdResult is ParseResult.Success)
        assertEquals("USD", (usdResult as ParseResult.Success).transaction.currency)
        assertEquals(275L, usdResult.transaction.amountCents)
        assertTrue(zarResult is ParseResult.Success)
        assertEquals("ZAR", (zarResult as ParseResult.Success).transaction.currency)
        assertEquals(11_999L, zarResult.transaction.amountCents)
    }

    @Test
    fun dollarSignCardAuthorizationIsCapturedAsUsd() {
        val body = "CONFIRMED. \$25.00, Auth for card 4478..1489 at Google Play on " +
            "2026-11-29 21:20:56 Ref:633318483017."
        val result = pipeline.parse("Equity Bank", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals("USD", transaction.currency)
        assertEquals(2_500L, transaction.amountCents)
    }

    @Test
    fun equityMerchantPaymentParsesAsSpending() {
        val body = "Confirmed. Payment of KES. 1,050.00 to PAUL KAMAU Till No. 0707896464 has " +
            "been received. Ref. UKU5L4DCLV on 30-11-2026 at 19:01. Thank you."
        val result = pipeline.parse("Equity Bank", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_DEBIT, transaction.type)
        assertEquals(105_000L, transaction.amountCents)
        assertEquals("PAUL KAMAU", transaction.counterparty)
    }

    @Test
    fun equityBillPaymentParsesAsSpending() {
        val body = "Confirmed, Bill payment to ALBA NUTS COMPANY LIMITED of KES. 460.00 for " +
            "account 845982 and Ref. UKK5L323JG on 20-11-2026 at 17:38.Thank you."
        val result = pipeline.parse("Equity Bank", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_DEBIT, transaction.type)
        assertEquals(46_000L, transaction.amountCents)
        assertEquals("ALBA NUTS COMPANY LIMITED", transaction.counterparty)
    }

    @Test
    fun equityBankToMpesaTransferIsATransferNotSpending() {
        val body = " DAVID KANYI has sent KShs. 13000.0 to your MPESA. The MPESA receipt " +
            "number is  UKT5L472N3 and transaction reference is  903157885662."
        val result = pipeline.parse("Equity Bank", body, receivedAt = 1L)

        assertTrue(result is ParseResult.Success)
        val transaction = (result as ParseResult.Success).transaction
        assertEquals(TxType.BANK_DEBIT, transaction.type)
        assertEquals(1_300_000L, transaction.amountCents)
        assertEquals(25L, transaction.suggestedCategoryId)
        assertEquals("M-PESA", transaction.counterparty)
    }

    @Test
    fun bankAccountNumbersAreNotMistakenForTransactionCodes() {
        val body = "Equity Bank: Ksh 1,250.00 debited from your account 0123456789 on " +
            "26/11/2026 at 14:05. Balance Ksh 5,000.00."
        assertNull(body.codeOrNull())
        assertNotNull(
            "SHK1A2B3C4D Confirmed. Ksh500.00 sent to JANE DOE on 5/11/26 at 2:15 PM."
                .codeOrNull()
        )
    }

    @Test
    fun amountsUseExactMinorUnitsAndRejectMoreThanTwoDecimals() {
        assertEquals(150_050L, AmountParser.parseCents("1,500.50"))
        assertEquals(100L, AmountParser.parseCents("1"))
        assertFalse(runCatching { AmountParser.parseCents("1.001") }.isSuccess)
    }
}
