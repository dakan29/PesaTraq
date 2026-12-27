package ke.pesatrack.app.ui.insights.openui

import java.util.Locale
import ke.pesatrack.app.domain.insights.InsightsDashboard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsProgramBuilderTest {
    private val locale = Locale.US

    private fun build(
        dashboard: InsightsDashboard = InsightsOpenUIFixture.dashboard(),
        filter: java.time.YearMonth? = null,
        budgetCents: Long = 0L,
        recurring: List<InsightBriefRecurring> = emptyList(),
    ): String = InsightsProgramBuilder.build(
        dashboard = dashboard,
        filter = filter,
        budgetCents = budgetCents,
        recurring = recurring,
        labels = InsightsBriefLabels(),
        locale = locale,
    )

    @Test
    fun `builds a complete offline brief from the dashboard`() {
        val program = build(
            budgetCents = 2_000_000L,
            recurring = listOf(
                InsightBriefRecurring("Rent", 750_000L),
                InsightBriefRecurring("Gym", 100_000L),
            ),
        )

        assertTrue(program.startsWith("root = InsightsBrief(\"Money brief\", \"Built on this device from your local transactions.\", ["))
        assertTrue(program.contains("InsightSummary(\"Spent this period\", \"22,500 KES\""))
        assertTrue(program.contains("InsightSummary(\"Borrowed on Fuliza\", \"4,000 KES\""))
        assertTrue(program.contains("InsightSummary(\"Fees this period\", \"200 KES\""))
        assertTrue(program.contains("InsightFacts(\"At a glance\""))
        assertTrue(program.contains("InsightFact(\"Average per day\", \"563 KES\")"))
        assertTrue(program.contains("InsightFact(\"Projected spend\", \"48,750 KES\")"))
        assertTrue(program.contains("InsightFact(\"Payments\", \"9\")"))
        assertTrue(program.contains("InsightFact(\"Monthly budget (KES)\", \"20,000 KES\")"))
        assertTrue(program.contains("InsightPieChart(\"Top 5 spending\""))
        assertTrue(program.contains("InsightSlice(\"Food\", 900000, 40, \"#FF8800\")"))
        assertTrue(program.contains("InsightSlice(\"Transport\", 500000, 22, \"#0066CC\")"))
        assertTrue(program.contains("InsightSlice(\"Bills\", 400000, 18, \"#22AA66\")"))
        assertTrue(program.contains("InsightSlice(\"Airtime\", 250000, 11, \"#AA2266\")"))
        assertTrue(program.contains("InsightSlice(\"Other\", 200000, 9, \"#999999\")"))
        assertTrue(program.contains("InsightSection(\"Where the money goes\""))
        assertTrue(program.contains("InsightCategory(\"Food\", 900000, 40, 0, \"#FF8800\")"))
        assertTrue(program.contains("InsightCategory(\"Transport\", 500000, 22, 0, \"#0066CC\")"))
        assertTrue(program.contains("InsightFacts(\"Top payees\""))
        assertTrue(program.contains("InsightFact(\"Duka\", \"3,000 KES\")"))
        assertTrue(program.contains("InsightFacts(\"Foreign currency\""))
        assertTrue(program.contains("InsightFact(\"USD\", \"12.00\")"))
        assertTrue(program.contains("InsightFacts(\"Fee breakdown\""))
        assertTrue(program.contains("InsightFact(\"Transaction fees\", \"50 KES\")"))
        assertTrue(program.contains("InsightFact(\"Fuliza fees\", \"150 KES\")"))
        assertTrue(program.contains("InsightFact(\"Total fees\", \"200 KES\")"))
        assertTrue(program.contains("InsightFacts(\"Fuliza\""))
        assertTrue(program.contains("InsightFact(\"Fuliza\", \"17% of spending\")"))
        assertTrue(program.contains("InsightFacts(\"Likely recurring payments\""))
        assertTrue(program.contains("InsightFact(\"Rent\", \"7,500 KES\")"))
        assertTrue(program.contains("InsightAction(\"Refresh brief\", @RefreshInsights(\"refresh\"))"))
        assertTrue(program.contains("InsightAction(\"Open transactions\", @OpenInsightTransactions(\"transactions\"))"))

        // Production has no category drill-down destination, so category rows are read-only.
        assertFalse(program.contains("@OpenInsightCategory"))
        assertFalse(program.contains("@OpenInsightRecurring"))
    }

    @Test
    fun `filtering to the latest month compares categories with earlier months and shows safe daily spend`() {
        val program = build(
            filter = InsightsOpenUIFixture.december,
            budgetCents = 2_000_000L,
        )

        assertTrue(program.contains("InsightSummary(\"Spent this period\", \"12,500 KES\""))
        assertTrue(program.contains("InsightFact(\"Safe daily spend\", \"357 KES\")"))
        assertTrue(program.contains("InsightSlice(\"Food\", 500000, 40, \"#FF8800\")"))
        assertTrue(program.contains("InsightSlice(\"Transport\", 250000, 20, \"#0066CC\")"))
        assertTrue(program.contains("InsightSlice(\"Other\", 150000, 12, \"#999999\")"))
        assertTrue(program.contains("InsightCategory(\"Food\", 500000, 40, 25, \"#FF8800\")"))
        assertTrue(program.contains("InsightCategory(\"Transport\", 250000, 20, 0, \"#0066CC\")"))
        assertTrue(program.contains("InsightCategory(\"Bills\", 200000, 16, 0, \"#22AA66\")"))
        assertTrue(program.contains("InsightCategory(\"Airtime\", 150000, 12, 50, \"#AA2266\")"))
        assertFalse(program.contains("InsightCategory(\"Other\""))
    }

    @Test
    fun `swahili locale uses swahili category names`() {
        val program = InsightsProgramBuilder.build(
            dashboard = InsightsOpenUIFixture.dashboard(),
            filter = InsightsOpenUIFixture.december,
            labels = InsightsBriefLabels(),
            locale = Locale("sw", "KE"),
        )

        assertTrue(program.contains("InsightCategory(\"Chakula\""))
        assertTrue(program.contains("InsightCategory(\"Usafiri\""))
    }

    @Test
    fun `empty data still produces a valid brief with actions`() {
        val program = build(dashboard = InsightsDashboard.empty())

        assertTrue(program.startsWith("root = InsightsBrief("))
        assertTrue(program.contains("InsightNote(\"No data for this period\""))
        assertTrue(program.contains("No transactions yet. Your brief will appear after your first recorded transaction."))
        assertTrue(program.contains("InsightAction(\"Refresh brief\""))
        assertTrue(program.contains("InsightAction(\"Open transactions\""))
        assertFalse(program.contains("InsightSummary"))
        assertFalse(program.contains("InsightPieChart"))
        assertFalse(program.contains("InsightSlice"))
        assertFalse(program.contains("InsightChart"))
        assertFalse(program.contains("InsightSeries"))
        assertFalse(program.contains("InsightFacts"))
    }
}
