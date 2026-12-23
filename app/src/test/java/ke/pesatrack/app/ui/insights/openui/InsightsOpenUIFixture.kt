package ke.pesatrack.app.ui.insights.openui

import java.time.YearMonth
import ke.pesatrack.app.domain.insights.HOME_CURRENCY
import ke.pesatrack.app.domain.insights.InsightCategory
import ke.pesatrack.app.domain.insights.InsightMonthStats
import ke.pesatrack.app.domain.insights.InsightPayee
import ke.pesatrack.app.domain.insights.InsightsDashboard

internal object InsightsOpenUIFixture {
    val november: YearMonth = YearMonth.of(2026, 11)
    val december: YearMonth = YearMonth.of(2026, 12)

    private fun stats(
        month: YearMonth,
        elapsedDays: Int,
        kesCents: Long,
        usdCents: Long,
        payments: Int,
        txFeesKes: Long,
        fulizaKes: Long,
        fulizaCount: Int,
        fulizaFeeKes: Long,
        fulizaRepaidKes: Long,
    ) = InsightMonthStats(
        month = month,
        elapsedDays = elapsedDays,
        daysInMonth = month.lengthOfMonth(),
        spendByCurrency = mapOf(HOME_CURRENCY to kesCents, "USD" to usdCents),
        payments = payments,
        txFeesKes = txFeesKes,
        fulizaKes = fulizaKes,
        fulizaCount = fulizaCount,
        fulizaFeeKes = fulizaFeeKes,
        fulizaRepaidKes = fulizaRepaidKes,
        topupsKes = 0L,
    )

    private fun categories(): Map<Long, InsightCategory> = mapOf(
        4L to InsightCategory(4L, "Food", "Chakula", "#FF8800"),
        5L to InsightCategory(5L, "Transport", "Usafiri", "#0066CC"),
        6L to InsightCategory(6L, "Bills", "Bili", "#22AA66"),
        7L to InsightCategory(7L, "Airtime", "Muda wa simu", "#AA2266"),
        8L to InsightCategory(8L, "Other", "Nyingine", "#999999"),
    )

    private fun categoryTotals(): Map<Long, Map<YearMonth, Map<String, Long>>> = mapOf(
        4L to mapOf(november to mapOf(HOME_CURRENCY to 400_000L), december to mapOf(HOME_CURRENCY to 500_000L)),
        5L to mapOf(november to mapOf(HOME_CURRENCY to 250_000L), december to mapOf(HOME_CURRENCY to 250_000L)),
        6L to mapOf(november to mapOf(HOME_CURRENCY to 200_000L), december to mapOf(HOME_CURRENCY to 200_000L)),
        7L to mapOf(november to mapOf(HOME_CURRENCY to 100_000L), december to mapOf(HOME_CURRENCY to 150_000L)),
        8L to mapOf(november to mapOf(HOME_CURRENCY to 50_000L), december to mapOf(HOME_CURRENCY to 150_000L)),
    )

    fun dashboard(): InsightsDashboard = InsightsDashboard(
        months = listOf(november, december),
        stats = mapOf(
            november to stats(
                month = november,
                elapsedDays = 30,
                kesCents = 1_000_000L,
                usdCents = 500L,
                payments = 5,
                txFeesKes = 2_000L,
                fulizaKes = 300_000L,
                fulizaCount = 2,
                fulizaFeeKes = 10_000L,
                fulizaRepaidKes = 100_000L,
            ),
            december to stats(
                month = december,
                elapsedDays = 10,
                kesCents = 1_250_000L,
                usdCents = 700L,
                payments = 4,
                txFeesKes = 3_000L,
                fulizaKes = 100_000L,
                fulizaCount = 1,
                fulizaFeeKes = 5_000L,
                fulizaRepaidKes = 50_000L,
            ),
        ),
        categories = categories(),
        categoryTotals = categoryTotals(),
        dailyKes = mapOf(
            november to LongArray(31),
            december to LongArray(31),
        ),
        heat = emptyMap(),
        payees = listOf(
            InsightPayee("Duka", 300_000L, 4, 2, "Food", "Chakula"),
            InsightPayee("Matatu", 150_000L, 3, 2, "Transport", "Usafiri"),
        ),
        foreignTxns = emptyList(),
        rawRows = 20,
        removedFuliza = 0,
        removedTopups = 0,
        removedIgnored = 0,
        smRideCount = 0,
        smRideKes = 0L,
        smRideDays = 0,
    )
}
