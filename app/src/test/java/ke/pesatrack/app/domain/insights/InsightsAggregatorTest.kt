package ke.pesatrack.app.domain.insights

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import ke.pesatrack.app.data.db.CategoryEntity
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import ke.pesatrack.app.ui.formatForeign
import ke.pesatrack.app.ui.formatKes
import ke.pesatrack.app.ui.formatKesNumber
import ke.pesatrack.app.ui.foreignLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class InsightsAggregatorTest {
    private val zone = ZoneId.of("Africa/Nairobi")

    private val categories = listOf(
        category(1, "Food and Dining", "Chakula", "#F47230"),
        category(2, "Other", "Nyingine", "#90A4AE"),
        category(3, "Transfers", "Uhamisho", "#607D8B", CategoryKind.TRANSFER),
        category(4, "Income", "Mapato", "#4CAF50", CategoryKind.INCOME),
        category(5, "Sent abroad", "Kutumwa nje", "#9C27B0")
    )

    private fun category(
        id: Long,
        name: String,
        nameSw: String,
        color: String,
        kind: CategoryKind = CategoryKind.EXPENSE
    ) = CategoryEntity(
        id = id,
        name = name,
        nameSw = nameSw,
        icon = "•",
        colorHex = color,
        kind = kind,
        isDefault = true,
        sortOrder = id.toInt()
    )

    private fun at(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 12,
        minute: Int = 0
    ): Long = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone)
        .toInstant()
        .toEpochMilli()

    private fun tx(
        id: Long,
        type: TxType,
        amountCents: Long,
        timestamp: Long,
        currency: String = "KES",
        feeCents: Long = 0L,
        counterparty: String = "JAVA HOUSE",
        sender: String = "MPESA",
        source: TxSource = TxSource.MPESA,
        categoryId: Long = 1L
    ) = TransactionEntity(
        id = id,
        sender = sender,
        source = source,
        type = type,
        amountCents = amountCents,
        feeCents = feeCents,
        counterparty = counterparty,
        counterpartyKey = counterparty.lowercase(),
        categoryId = categoryId,
        timestamp = timestamp,
        rawBody = "",
        dedupeKey = "tx-$id",
        createdAt = 0L,
        currency = currency
    )

    private fun keepsFirstFiveDays(
        startId: Long,
        year: Int,
        month: Int,
        totalCents: Long,
        foreign: Long = 0L
    ): List<TransactionEntity> {
        val part = totalCents / 5
        val remainder = totalCents - part * 4
        val rows = ArrayList<TransactionEntity>()
        for (day in 1..5) {
            rows += tx(
                id = startId + day,
                type = TxType.SENT,
                amountCents = if (day == 5) remainder else part,
                timestamp = at(year, month, day)
            )
        }
        if (foreign > 0L) {
            rows += tx(
                id = startId + 6,
                type = TxType.PAYBILL,
                amountCents = foreign,
                timestamp = at(year, month, 6),
                currency = "USD",
                counterparty = "OPENAI",
                categoryId = 2L
            )
        }
        return rows
    }

    @Test
    fun foreignAmountsStayInTheirOwnCurrencyAndOutOfKes() {
        val rows = keepsFirstFiveDays(1, 2026, 9, 170_000L) + listOf(
            tx(
                id = 20,
                type = TxType.PAYBILL,
                amountCents = 2_500L,
                timestamp = at(2026, 9, 6),
                currency = "USD",
                counterparty = "OPENAI",
                categoryId = 2L
            ),
            tx(
                id = 21,
                type = TxType.TILL,
                amountCents = 11_999L,
                timestamp = at(2026, 9, 7),
                currency = "ZAR",
                counterparty = "CAFE",
                categoryId = 1L
            ),
            tx(
                id = 22,
                type = TxType.SENT,
                amountCents = 300_000L,
                timestamp = at(2026, 10, 17, hour = 8)
            )
        )
        val dash = InsightsAggregator.build(rows, categories)

        val sep = dash.stats[YearMonth.of(2026, 9)]!!
        assertEquals(170_000L, sep.kesSpend)
        assertEquals(2_500L, sep.spendByCurrency["USD"])
        assertEquals(11_999L, sep.spendByCurrency["ZAR"])
        assertEquals(300_000L, dash.stats[YearMonth.of(2026, 10)]!!.kesSpend)
        assertEquals(2, dash.foreignTxns.size)
        assertEquals("USD", dash.foreignTxns.last().currency)
        assertEquals("ZAR", dash.foreignTxns.first().currency)
        assertFalse(dash.stats.values.any { it.kesSpend == 172_500L || it.kesSpend == 184_499L })
        assertEquals(2_500L, dash.categoryTotals[2L]?.get(YearMonth.of(2026, 9))?.get("USD"))
        assertEquals(11_999L, dash.categoryTotals[1L]?.get(YearMonth.of(2026, 9))?.get("ZAR"))
    }

    @Test
    fun cleanerRemovesFulizaTopupsTransfersAndNetZeroMoves() {
        val rows = keepsFirstFiveDays(1, 2026, 9, 100_000L) + listOf(
            tx(20, TxType.FULIZA_DRAW, 10_000L, at(2026, 9, 6), feeCents = 100L),
            tx(21, TxType.FULIZA_REPAY, 5_000L, at(2026, 9, 7)),
            tx(
                22, TxType.RECEIVED, 50_000L, at(2026, 9, 7, hour = 9),
                counterparty = "Equity Bulk Account", categoryId = 4L
            ),
            tx(23, TxType.SENT, 20_000L, at(2026, 9, 8), categoryId = 3L),
            tx(
                24, TxType.BANK_CREDIT, 9_000L, at(2026, 9, 8, hour = 10),
                sender = "EQUITY", source = TxSource.BANK, categoryId = 4L
            ),
            tx(25, TxType.RECEIVED, 8_000L, at(2026, 9, 9), categoryId = 4L),
            tx(
                26, TxType.SENT, 7_000L, at(2026, 9, 9, hour = 11),
                counterparty = "M-PESA GLOBAL", sender = "MPESAGLOBAL", categoryId = 5L
            ),
            tx(
                27, TxType.PAYBILL, 6_000L, at(2026, 9, 9, hour = 12),
                counterparty = "KPLC PREPAID", sender = "KENYA POWER"
            ),
            tx(
                28, TxType.RECEIVED, 1_000L, at(2026, 9, 10),
                counterparty = "Check balance", categoryId = 4L
            )
        )
        val dash = InsightsAggregator.build(rows, categories)
        val sep = dash.stats[YearMonth.of(2026, 9)]!!

        assertEquals(100_000L, sep.kesSpend)
        assertEquals(10_000L, sep.fulizaKes)
        assertEquals(1, sep.fulizaCount)
        assertEquals(100L, sep.fulizaFeeKes)
        assertEquals(5_000L, sep.fulizaRepaidKes)
        assertEquals(50_000L, sep.topupsKes)
        assertEquals(2, dash.removedFuliza)
        assertEquals(1, dash.removedTopups)
        assertEquals(5, dash.removedIgnored)
    }

    @Test
    fun bankMirrorsAndDuplicateDebitsAreRemoved() {
        val rows = keepsFirstFiveDays(1, 2026, 9, 100_000L) + listOf(
            tx(
                20, TxType.TILL, 5_000L, at(2026, 9, 6, hour = 10),
                counterparty = "SHOP"
            ),
            tx(
                21, TxType.BANK_DEBIT, 5_000L, at(2026, 9, 6, hour = 10, minute = 1),
                sender = "EQUITY", source = TxSource.BANK, counterparty = "CARD"
            ),
            tx(
                22, TxType.BANK_DEBIT, 8_000L, at(2026, 9, 6, hour = 11),
                sender = "EQUITY", source = TxSource.BANK, counterparty = "STORE"
            ),
            tx(
                23, TxType.BANK_DEBIT, 8_000L, at(2026, 9, 6, hour = 11, minute = 2),
                sender = "KCB", source = TxSource.BANK, counterparty = "STORE"
            ),
            tx(
                24, TxType.BANK_DEBIT, 9_000L, at(2026, 9, 6, hour = 12),
                sender = "EQUITY", source = TxSource.BANK, counterparty = "MALL"
            ),
            tx(
                25, TxType.BANK_DEBIT, 9_000L, at(2026, 9, 6, hour = 12, minute = 5),
                sender = "KCB", source = TxSource.BANK, counterparty = "MALL"
            )
        )
        val dash = InsightsAggregator.build(rows, categories)
        val sep = dash.stats[YearMonth.of(2026, 9)]!!

        // 5,000 mirrored bank debit and 8,000 duplicate are removed; both 9,000 debits remain.
        assertEquals(100_000L + 5_000L + 8_000L + 9_000L + 9_000L, sep.kesSpend)
    }

    @Test
    fun monthAndHeatUseNairobiTime() {
        val instant = Instant.parse("2026-10-31T22:30:00Z")
        val rows = listOf(
            tx(
                id = 1,
                type = TxType.SENT,
                amountCents = 150_000L,
                timestamp = instant.toEpochMilli()
            )
        )
        val dash = InsightsAggregator.build(rows, categories)
        val november = YearMonth.of(2026, 11)
        val stats = dash.stats[november]!!

        assertEquals(listOf(november), dash.months)
        assertEquals(1, stats.elapsedDays)
        assertEquals(30, stats.daysInMonth)
        // 2026-11-01 is a Sunday, index 6 when Monday is 0.
        assertEquals(1, dash.heat[november]!![6][1].count)
        assertEquals(150_000L, dash.heat[november]!![6][1].kesCents)
        assertEquals(200_000L, dash.defaultBudgetCents())
    }

    @Test
    fun partialFirstMonthIsDroppedAndDefaultBudgetUsesEarlierMonths() {
        val rows = listOf(
            tx(1, TxType.SENT, 10_000L, at(2026, 8, 30)),
            tx(2, TxType.SENT, 10_000L, at(2026, 8, 31))
        ) + keepsFirstFiveDays(10, 2026, 9, 10_831_100L) +
            tx(20, TxType.SENT, 10_123_700L, at(2026, 10, 12)) +
            tx(21, TxType.SENT, 10_011_100L, at(2026, 11, 9), currency = "KES") +
            tx(
                22, TxType.PAYBILL, 5_452_000L, at(2026, 12, 17),
                counterparty = "OPENAI"
            ) + listOf(
                tx(
                    23, TxType.PAYBILL, 2_500L, at(2026, 11, 10),
                    currency = "USD", counterparty = "OPENAI", categoryId = 2L
                )
            )
        val dash = InsightsAggregator.build(rows, categories)

        assertEquals(
            listOf(9, 10, 11, 12),
            dash.months.map { it.monthValue }
        )
        val september = dash.stats[YearMonth.of(2026, 9)]!!
        assertEquals(108_311L * 100L, september.kesSpend)
        assertEquals(17, dash.stats[YearMonth.of(2026, 12)]!!.elapsedDays)
        assertEquals(103_000L * 100L, dash.defaultBudgetCents())
        assertEquals("103,000", formatKesNumber(dash.defaultBudgetCents()))
    }

    @Test
    fun reversalNetsAgainstSpendAndMpesaGlobalPayee() {
        val rows = keepsFirstFiveDays(1, 2026, 9, 100_000L) + listOf(
            tx(
                20, TxType.PAYBILL, 25_000L, at(2026, 9, 6, hour = 10),
                counterparty = "M-PESA GLOBAL", categoryId = 5L
            ),
            tx(
                21, TxType.REVERSAL, 4_000L, at(2026, 9, 6, hour = 11),
                counterparty = "M-PESA GLOBAL", categoryId = 5L
            )
        )
        val dash = InsightsAggregator.build(rows, categories)
        val sep = dash.stats[YearMonth.of(2026, 9)]!!

        assertEquals(121_000L, sep.kesSpend)
        assertEquals(21_000L, dash.payees.first { it.name == "M-Pesa Global" }.kesCents)
        assertEquals(2, dash.payees.first { it.name == "M-Pesa Global" }.count)
    }

    @Test
    fun topSpendingSlicesFollowMonthFilterAndRollUpTheRemainder() {
        val manyCategories = (1L..7L).map { id ->
            category(id, "Cat $id", "Kategoria $id", "#11223$id")
        }
        val rows = keepsFirstFiveDays(1, 2026, 9, 500_000L) + listOf(
            tx(20, TxType.SENT, 400_000L, at(2026, 9, 6), categoryId = 2L),
            tx(21, TxType.SENT, 300_000L, at(2026, 9, 7), categoryId = 3L),
            tx(22, TxType.SENT, 200_000L, at(2026, 9, 8), categoryId = 4L),
            tx(23, TxType.SENT, 100_000L, at(2026, 9, 9), categoryId = 5L),
            tx(24, TxType.SENT, 50_000L, at(2026, 9, 10), categoryId = 6L),
            tx(25, TxType.SENT, 25_000L, at(2026, 9, 11), categoryId = 7L),
            tx(30, TxType.SENT, 50_000L, at(2026, 10, 1), categoryId = 7L)
        )
        val dash = InsightsAggregator.build(rows, manyCategories)

        val september = dash.spendSlicesFor(listOf(YearMonth.of(2026, 9)))
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L, null), september.map { it.categoryId })
        assertEquals(500_000L, september.first().kesCents)
        assertEquals(75_000L, september.last().kesCents)

        val october = dash.spendSlicesFor(listOf(YearMonth.of(2026, 10)))
        assertEquals(1, october.size)
        assertEquals(7L, october.single().categoryId)
        assertEquals(50_000L, october.single().kesCents)
    }

    @Test
    fun formatHelpersUseWholeShillingsAndTwoDecimalForeign() {
        assertEquals("103,000", formatKesNumber(10_300_000L))
        assertEquals("103,000 KES", formatKes(10_300_000L))
        assertEquals("USD 25.00", formatForeign(2_500L, "usd"))
        assertEquals("ZAR 119.99", formatForeign(11_999L, "ZAR"))
        assertEquals(
            "USD 25.00 · ZAR 119.99",
            foreignLine(mapOf("ZAR" to 11_999L, "USD" to 2_500L))
        )
    }
}
