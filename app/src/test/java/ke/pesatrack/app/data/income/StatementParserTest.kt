package ke.pesatrack.app.data.income

import java.time.LocalDate
import java.time.ZoneId
import ke.pesatrack.app.domain.IncomeCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatementParserTest {
    private val zone = ZoneId.of("UTC")
    private val defaultDate = LocalDate.of(2026, 6, 15)

    @Test
    fun `bank statement csv extracts credits and debits`() {
        val csv = """
            Date,Description,Credit,Debit,Balance
            01/05/2026,Salary May,100000.00,,100000.00
            05/05/2026,Rent payment,,20000.00,80000.00
            01/06/2026,Salary June,100000.00,,180000.00
        """.trimIndent()
        val parsed = StatementParser.parse("statement.csv", csv, zone, defaultDate)
        assertEquals(DocumentType.BANK_STATEMENT, parsed.type)
        assertNull(parsed.rejectedReason)
        assertEquals(2, parsed.incomeLines.size)
        assertEquals(1, parsed.expenseLines.size)
        assertEquals(10_000_000L, parsed.incomeLines.first().amountCents)
        assertEquals(2_000_000L, parsed.expenseLines.first().amountCents)
        assertEquals(IncomeCategory.SALARY, parsed.incomeLines.first().category)
        assertTrue(parsed.incomeLines.first().recurring)
        assertNotNull(parsed.periodStart)
        assertNotNull(parsed.periodEnd)
    }

    @Test
    fun `bank statement csv with quoted descriptions parses`() {
        val csv = """
            Date,Description,Amount,Balance
            2026-05-02,"Transfer from, Client A",50000,150000
            2026-05-03,"Loan disbursement",30000,180000
        """.trimIndent()
        val parsed = StatementParser.parse("statement.csv", csv, zone, defaultDate)
        // Positive amounts without a type column are treated as credits.
        assertEquals(2, parsed.incomeLines.size)
        assertEquals(IncomeCategory.BUSINESS_REVENUE, parsed.incomeLines.first().category)
        assertEquals(IncomeCategory.LOAN_INFLOW, parsed.incomeLines[1].category)
    }

    @Test
    fun `plain text bank statement fallback works`() {
        val text = """
            KCB Bank Statement
            01/05/2026 SALARY PAYROLL 100,000.00 CR
            05/05/2026 RENT PAYMENT 20,000.00 DR
        """.trimIndent()
        val parsed = StatementParser.parse("kcb.txt", text, zone, defaultDate)
        assertEquals(DocumentType.BANK_STATEMENT, parsed.type)
        assertEquals("KCB", parsed.issuer)
        assertEquals(1, parsed.incomeLines.size)
        assertEquals(1, parsed.expenseLines.size)
    }

    @Test
    fun `payslip extracts net pay and checks arithmetic`() {
        val text = """
            Employer: Acme Kenya Ltd
            Pay Period: May 2026
            Gross Pay: 100,000.00
            PAYE: 20,000.00
            NSSF: 1,080.00
            SHIF: 2,750.00
            Housing Levy: 1,500.00
            Net Pay: 74,670.00
        """.trimIndent()
        val parsed = StatementParser.parse("payslip.txt", text, zone, defaultDate)
        assertEquals(DocumentType.PAYSLIP, parsed.type)
        assertNull(parsed.rejectedReason)
        assertEquals(1, parsed.incomeLines.size)
        assertEquals(7_467_000L, parsed.incomeLines.first().amountCents)
        assertEquals(IncomeCategory.SALARY, parsed.incomeLines.first().category)
        assertTrue(parsed.incomeLines.first().recurring)
        assertEquals("Acme Kenya Ltd", parsed.issuer)
        assertTrue(parsed.fields.any { it.key == "gross" && it.amountCents == 10_000_000L })
    }

    @Test
    fun `payslip with mismatched totals is rejected`() {
        val text = """
            Employer: Acme Kenya Ltd
            Period: May 2026
            Gross Pay: 100,000.00
            PAYE: 20,000.00
            NSSF: 1,080.00
            Net Pay: 80,000.00
        """.trimIndent()
        val parsed = StatementParser.parse("payslip.txt", text, zone, defaultDate)
        assertEquals(ParseIssue.ARITHMETIC_MISMATCH, parsed.rejectedReason)
        assertTrue(parsed.incomeLines.isEmpty())
    }

    @Test
    fun `profit and loss extracts net profit`() {
        val text = """
            Period: January 2026 to March 2026
            Revenue: 500,000
            Cost of Sales: 200,000
            Gross Profit: 300,000
            Operating Expenses: 100,000
            Net Profit: 200,000
            Owner Drawings: 50,000
        """.trimIndent()
        val parsed = StatementParser.parse("pnl.txt", text, zone, defaultDate)
        assertEquals(DocumentType.PROFIT_LOSS, parsed.type)
        assertNull(parsed.rejectedReason)
        assertEquals(1, parsed.incomeLines.size)
        assertEquals(20_000_000L, parsed.incomeLines.first().amountCents)
        assertEquals(IncomeCategory.BUSINESS_PROFIT, parsed.incomeLines.first().category)
    }

    @Test
    fun `negative profit is recorded as zero with a warning`() {
        val text = """
            Period: April 2026
            Revenue: 100,000
            Cost of Sales: 120,000
            Gross Profit: -20,000
            Operating Expenses: 10,000
            Net Profit: -30,000
        """.trimIndent()
        val parsed = StatementParser.parse("pnl.txt", text, zone, defaultDate)
        assertNull(parsed.rejectedReason)
        assertTrue(parsed.warnings.contains(ParseIssue.NEGATIVE_PROFIT))
        assertEquals(0L, parsed.incomeLines.first().amountCents)
    }

    @Test
    fun `pdf bytes are rejected with unsupported format`() {
        val parsed = StatementParser.parse("statement.pdf", "%PDF-1.7 binary content", zone, defaultDate)
        assertEquals(ParseIssue.UNSUPPORTED_FORMAT, parsed.rejectedReason)
    }

    @Test
    fun `blank input is rejected`() {
        val parsed = StatementParser.parse("empty.csv", "   ", zone, defaultDate)
        assertEquals(ParseIssue.NO_CONTENT, parsed.rejectedReason)
    }
}
