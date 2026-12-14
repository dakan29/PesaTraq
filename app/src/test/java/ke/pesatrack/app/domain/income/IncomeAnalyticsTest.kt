package ke.pesatrack.app.domain.income

import java.time.LocalDate
import java.time.ZoneId
import ke.pesatrack.app.data.db.IncomeEntryEntity
import ke.pesatrack.app.domain.IncomeCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomeAnalyticsTest {
    private val zone = ZoneId.of("UTC")
    private val asOf = LocalDate.of(2026, 6, 15)

    private fun entry(
        month: Int,
        amountCents: Long,
        category: IncomeCategory = IncomeCategory.SALARY,
        year: Int = 2026
    ): IncomeEntryEntity {
        val timestamp = LocalDate.of(year, month, 5).atStartOfDay(zone).toInstant().toEpochMilli()
        return IncomeEntryEntity(
            category = category,
            amountCents = amountCents,
            timestamp = timestamp,
            description = "Test income"
        )
    }

    @Test
    fun `stable salary uses the three month average`() {
        val entries = listOf(
            entry(4, 10_000_000),
            entry(5, 10_000_000),
            entry(6, 10_000_000)
        )
        val summary = IncomeAnalytics.summarize(entries, asOf, zone)
        assertEquals(10_000_000L, summary.currentMonthCents)
        assertEquals(10_000_000L, summary.average3Cents)
        assertEquals(10_000_000L, summary.planningCents)
        assertTrue(summary.stable)
    }

    @Test
    fun `bonus is excluded from recurring averages`() {
        val entries = listOf(
            entry(4, 10_000_000),
            entry(5, 10_000_000),
            entry(6, 10_000_000),
            entry(6, 50_000_000, IncomeCategory.BONUS)
        )
        val summary = IncomeAnalytics.summarize(entries, asOf, zone)
        assertEquals(10_000_000L, summary.currentMonthCents)
        assertEquals(10_000_000L, summary.average3Cents)
        assertEquals(10_000_000L, summary.planningCents)
    }

    @Test
    fun `variable income plans with the lowest average`() {
        val entries = listOf(
            entry(4, 10_000_000),
            entry(5, 20_000_000),
            entry(6, 30_000_000)
        )
        val summary = IncomeAnalytics.summarize(entries, asOf, zone)
        assertFalse(summary.stable)
        assertEquals(20_000_000L, summary.average3Cents)
        assertEquals(10_000_000L, summary.average6Cents)
        assertEquals(5_000_000L, summary.average12Cents)
        assertEquals(5_000_000L, summary.planningCents)
    }

    @Test
    fun `loan inflow and own transfer never count as income`() {
        val entries = listOf(
            entry(6, 10_000_000),
            entry(6, 8_000_000, IncomeCategory.LOAN_INFLOW),
            entry(6, 9_000_000, IncomeCategory.OWN_TRANSFER)
        )
        val summary = IncomeAnalytics.summarize(entries, asOf, zone)
        assertEquals(10_000_000L, summary.currentMonthCents)
    }

    @Test
    fun `excluded entry does not count`() {
        val entries = listOf(
            entry(6, 10_000_000).copy(includedInIncome = false)
        )
        val summary = IncomeAnalytics.summarize(entries, asOf, zone)
        assertEquals(0L, summary.currentMonthCents)
    }

    @Test
    fun `series always has twelve months`() {
        val summary = IncomeAnalytics.summarize(emptyList(), asOf, zone)
        assertEquals(12, summary.series.size)
        assertEquals(0L, summary.planningCents)
    }
}
