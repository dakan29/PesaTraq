package ke.pesatrack.app.domain.income

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import ke.pesatrack.app.data.db.IncomeEntryEntity

data class MonthlyIncome(
    val month: YearMonth,
    val cents: Long
)

data class IncomeSummary(
    val currentMonthCents: Long,
    val average3Cents: Long,
    val average6Cents: Long,
    val average12Cents: Long,
    /** The lowest average when income is variable, per the PRD. */
    val planningCents: Long,
    val stable: Boolean,
    val series: List<MonthlyIncome>
)

/**
 * Income classification and averaging. One-off payments such as a bonus or a gift are
 * excluded from the recurring averages so they cannot inflate the planning income.
 */
object IncomeAnalytics {
    fun summarize(
        entries: List<IncomeEntryEntity>,
        asOf: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): IncomeSummary {
        val usable = entries.filter {
            it.includedInIncome && it.category.countsAsIncome && it.amountCents > 0 &&
                it.currency.equals("KES", ignoreCase = true)
        }
        val currentMonth = YearMonth.from(asOf)
        val series = (11 downTo 0).map { offset ->
            val month = currentMonth.minusMonths(offset.toLong())
            MonthlyIncome(month, monthTotal(usable, month, zone))
        }
        val current = series.last().cents
        val average3 = average(usable, currentMonth, 3, zone)
        val average6 = average(usable, currentMonth, 6, zone)
        val average12 = average(usable, currentMonth, 12, zone)
        val stable = isStable(usable, currentMonth, zone)
        val planning = when {
            stable && average3 > 0 -> average3
            average3 == 0L && average6 == 0L && average12 == 0L -> 0L
            else -> listOf(average3, average6, average12).filter { it > 0 }.minOrNull() ?: 0L
        }
        return IncomeSummary(
            currentMonthCents = current,
            average3Cents = average3,
            average6Cents = average6,
            average12Cents = average12,
            planningCents = planning,
            stable = stable,
            series = series
        )
    }

    private fun average(
        entries: List<IncomeEntryEntity>,
        currentMonth: YearMonth,
        months: Int,
        zone: ZoneId
    ): Long {
        var total = 0L
        repeat(months) { offset ->
            total += monthTotal(entries, currentMonth.minusMonths(offset.toLong()), zone)
        }
        return total / months
    }

    private fun monthTotal(
        entries: List<IncomeEntryEntity>,
        month: YearMonth,
        zone: ZoneId
    ): Long {
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return entries.asSequence()
            .filter { it.timestamp >= start && it.timestamp < end }
            .filterNot { it.category.isOneOff }
            .sumOf { it.amountCents }
    }

    private fun isStable(
        entries: List<IncomeEntryEntity>,
        currentMonth: YearMonth,
        zone: ZoneId
    ): Boolean {
        val monthly = (0 until 6).map { offset ->
            monthTotal(entries, currentMonth.minusMonths(offset.toLong()), zone)
        }.filter { it > 0 }
        if (monthly.size < 3) return false
        val mean = monthly.average()
        if (mean <= 0.0) return false
        val variance = monthly.sumOf { value -> (value - mean) * (value - mean) } / monthly.size
        val deviation = kotlin.math.sqrt(variance)
        return deviation / mean <= 0.20
    }
}
