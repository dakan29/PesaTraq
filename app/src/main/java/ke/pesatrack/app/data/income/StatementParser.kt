package ke.pesatrack.app.data.income

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import ke.pesatrack.app.domain.IncomeCategory

enum class DocumentType { PAYSLIP, BANK_STATEMENT, PROFIT_LOSS, OTHER }

enum class ParseIssue {
    NO_CONTENT,
    UNSUPPORTED_FORMAT,
    MISSING_NET_PAY,
    MISSING_PERIOD,
    ARITHMETIC_MISMATCH,
    NEGATIVE_PROFIT,
    NO_INCOME_LINES,
    UNKNOWN_LAYOUT,
    MULTIPLE_CURRENCIES
}

data class ExtractedField(
    val key: String,
    val amountCents: Long? = null,
    val text: String? = null,
    val confidence: Double = 1.0
)

data class ParsedIncomeLine(
    val category: IncomeCategory,
    val amountCents: Long,
    val timestamp: Long,
    val description: String,
    val sourceText: String,
    val confidence: Double = 1.0,
    val recurring: Boolean = false
)

data class ParsedExpenseLine(
    val amountCents: Long,
    val timestamp: Long,
    val description: String,
    val sourceText: String
)

data class ParsedDocument(
    val type: DocumentType,
    val issuer: String = "",
    val periodStart: Long? = null,
    val periodEnd: Long? = null,
    val incomeLines: List<ParsedIncomeLine> = emptyList(),
    val expenseLines: List<ParsedExpenseLine> = emptyList(),
    val fields: List<ExtractedField> = emptyList(),
    val warnings: List<ParseIssue> = emptyList(),
    val rejectedReason: ParseIssue? = null
)

/**
 * On-device parser for payslip text, bank statement CSV/text and P&L statements.
 * It is deliberately deterministic: no network, no language model and no file upload.
 * PDFs and photos are not text-extracted here; the app asks the user to type those
 * fields instead so the no-INTERNET guarantee stays intact.
 */
object StatementParser {
    private val bankNames = listOf(
        "KCB", "Equity", "Co-op", "Cooperative", "NCBA", "Absa", "Stanbic", "I&M",
        "Family Bank", "DTB", "Diamond Trust", "M-PESA", "Mpesa"
    )
    private val dateFormats = listOf(
        "yyyy-MM-dd", "yyyy/MM/dd", "dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy", "d-M-yyyy",
        "dd.MM.yyyy", "dd MMM yyyy", "d MMM yyyy", "dd MMM, yyyy", "d MMM, yyyy",
        "dd-MMM-yyyy", "dd/MM/yy", "d/M/yy"
    )
    private val monthNames = listOf(
        "january", "february", "march", "april", "may", "june", "july", "august",
        "september", "october", "november", "december", "jan", "feb", "mar", "apr",
        "jun", "jul", "aug", "sep", "oct", "nov", "dec"
    )
    private val monthRegex = Regex(
        "(?i)\\b(january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sep|oct|nov|dec)[a-z]*[ ,\\-/]+(\\d{4})\\b"
    )

    private val payLabels = mapOf(
        "gross" to listOf("gross pay", "gross salary", "gross earnings", "mshahara ghafi"),
        "basic" to listOf("basic pay", "basic salary", "basic", "mshahara msingi"),
        "allowances" to listOf("allowances", "allowance", "posho"),
        "paye" to listOf("paye", "pay as you earn", "kodi ya mapato"),
        "nssf" to listOf("nssf", "social security"),
        "shif" to listOf("shif", "nhif", "social health"),
        "housing" to listOf("housing levy", "housing"),
        "sacco" to listOf("sacco", "sacco deductions"),
        "loan" to listOf("loan deduction", "loan deductions", "loan repayment", "loan"),
        "other_deductions" to listOf("other deductions", "other deduction", "deductions"),
        "net" to listOf("net pay", "net salary", "net earnings", "take home", "mshahara halisi")
    )

    private val plLabels = mapOf(
        "revenue" to listOf("revenue", "turnover", "total sales", "sales", "income"),
        "cost_of_sales" to listOf("cost of sales", "cost of goods sold", "direct costs", "direct cost"),
        "gross_profit" to listOf("gross profit", "gross margin"),
        "operating_expenses" to listOf("operating expenses", "total operating expenses", "operating costs", "expenses"),
        "net_profit" to listOf("net profit", "net income", "profit for the period", "profit after tax", "net loss"),
        "owner_drawings" to listOf("owner drawings", "drawings", "owner's drawings", "owners drawings")
    )

    fun parse(
        fileName: String,
        text: String,
        zone: ZoneId = ZoneId.systemDefault(),
        defaultDate: LocalDate = LocalDate.now()
    ): ParsedDocument {
        val trimmed = text.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) {
            return ParsedDocument(
                type = DocumentType.OTHER,
                rejectedReason = ParseIssue.NO_CONTENT
            )
        }
        if (trimmed.startsWith("%PDF") || looksBinary(trimmed)) {
            return ParsedDocument(
                type = detectType(fileName, trimmed),
                rejectedReason = ParseIssue.UNSUPPORTED_FORMAT
            )
        }
        val type = detectType(fileName, trimmed)
        val issuer = detectIssuer(fileName, trimmed)
        return when {
            isStatementText(trimmed, type) -> parseBankStatement(trimmed, issuer, zone, defaultDate)
            type == DocumentType.PAYSLIP -> parsePayslip(trimmed, issuer, zone, defaultDate)
            type == DocumentType.PROFIT_LOSS -> parseProfitLoss(trimmed, issuer, zone, defaultDate)
            else -> parseGeneric(trimmed, issuer, zone, defaultDate)
        }
    }

    fun detectType(fileName: String, text: String): DocumentType {
        val lower = "$fileName\n$text".lowercase(Locale.ROOT)
        return when {
            lower.contains("payslip") || lower.contains("pay slip") ||
                (lower.contains("net pay") && lower.contains("gross")) ||
                (lower.contains("mshahara") && lower.contains("ghafi")) -> DocumentType.PAYSLIP
            lower.contains("profit and loss") || lower.contains("profit & loss") ||
                lower.contains("p&l") || (lower.contains("cost of sales") && lower.contains("revenue")) ||
                (lower.contains("net profit") && lower.contains("revenue")) -> DocumentType.PROFIT_LOSS
            lower.contains("statement") || lower.contains("opening balance") ||
                lower.contains("closing balance") || lower.contains("credited") ||
                lower.contains("debited") || isCsvBankTable(text) -> DocumentType.BANK_STATEMENT
            else -> DocumentType.OTHER
        }
    }

    fun detectIssuer(fileName: String, text: String): String {
        val haystack = "$fileName\n$text"
        return bankNames.firstOrNull { haystack.contains(it, ignoreCase = true) }
            ?.let { if (it == "Mpesa") "M-PESA" else it }
            .orEmpty()
    }

    private fun looksBinary(text: String): Boolean {
        val sample = text.take(2048)
        if (sample.isEmpty()) return false
        val control = sample.count { it.code < 9 || (it.code in 14..31) }
        return control > sample.length / 10
    }

    private fun isCsvBankTable(text: String): Boolean {
        val firstLine = text.lineSequence().firstOrNull()?.lowercase(Locale.ROOT) ?: return false
        return (firstLine.contains("date") && (firstLine.contains("description") ||
            firstLine.contains("narration") || firstLine.contains("details"))) &&
            (firstLine.contains("credit") || firstLine.contains("debit") ||
                firstLine.contains("amount") || firstLine.contains("balance"))
    }

    private fun isStatementText(text: String, type: DocumentType): Boolean {
        if (type == DocumentType.BANK_STATEMENT) return true
        if (type != DocumentType.OTHER) return false
        val lower = text.lowercase(Locale.ROOT)
        return isCsvBankTable(text) ||
            (lower.contains("opening balance") && lower.contains("closing balance")) ||
            (lower.contains("date") && lower.contains("description") && lower.contains("balance"))
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var index = 0
        while (index < line.length) {
            val ch = line[index]
            when {
                ch == '"' && inQuotes && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result += current.toString().trim()
                    current.clear()
                }
                else -> current.append(ch)
            }
            index++
        }
        result += current.toString().trim()
        return result
    }

    private fun parseBankStatement(
        text: String,
        issuer: String,
        zone: ZoneId,
        defaultDate: LocalDate
    ): ParsedDocument {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val headerIndex = lines.indexOfFirst { line ->
            val lower = line.lowercase(Locale.ROOT)
            lower.contains("date") && (lower.contains("description") || lower.contains("narration") ||
                lower.contains("details") || lower.contains("particulars")) &&
                (lower.contains("credit") || lower.contains("debit") || lower.contains("amount"))
        }
        if (headerIndex < 0) {
            return parseBankStatementText(lines, issuer, zone, defaultDate)
        }
        val separatorIsComma = lines[headerIndex].contains(',')
        val header = if (separatorIsComma) splitCsvLine(lines[headerIndex])
        else lines[headerIndex].split(Regex("\\s{2,}|\\t")).map { it.trim() }
        fun findColumn(vararg names: String): Int = header.indexOfFirst { cell ->
            val lower = cell.lowercase(Locale.ROOT)
            names.any { lower.contains(it) }
        }
        val dateCol = findColumn("date")
        val descCol = findColumn("description", "narration", "details", "particulars", "reference")
        val creditCol = findColumn("credit", "money in", "deposit", "paid in")
        val debitCol = findColumn("debit", "money out", "withdrawal", "paid out")
        val amountCol = findColumn("amount")
        val typeCol = findColumn("type", "dr/cr", "cr/dr")
        val balanceCol = findColumn("balance")
        val holderCol = findColumn("account holder", "account name", "customer name")
        var accountHolder = ""
        val incomeLines = mutableListOf<ParsedIncomeLine>()
        val expenseLines = mutableListOf<ParsedExpenseLine>()
        val warnings = mutableSetOf<ParseIssue>()
        var previousBalance: Long? = null
        var balanceMismatches = 0
        var balanceChecks = 0
        var minDate: LocalDate? = null
        var maxDate: LocalDate? = null
        var currencies = mutableSetOf<String>()

        for (line in lines.drop(headerIndex + 1)) {
            val cells = if (separatorIsComma) splitCsvLine(line)
            else line.split(Regex("\\s{2,}|\\t")).map { it.trim() }
            if (cells.size <= maxOf(dateCol, descCol)) continue
            val dateText = cells.getOrNull(dateCol).orEmpty()
            val date = parseDate(dateText) ?: continue
            val description = cells.getOrNull(descCol).orEmpty().ifBlank { dateText }
            if (holderCol >= 0 && cells.getOrNull(holderCol).orEmpty().isNotBlank() && accountHolder.isEmpty()) {
                accountHolder = cells.getOrNull(holderCol).orEmpty()
            }
            val credit = creditCol.takeIf { it >= 0 }?.let { parseCents(cells.getOrNull(it)) } ?: 0L
            val debit = debitCol.takeIf { it >= 0 }?.let { parseCents(cells.getOrNull(it)) } ?: 0L
            val rawAmount = amountCol.takeIf { it >= 0 }?.let { parseCents(cells.getOrNull(it)) } ?: 0L
            val typeText = typeCol.takeIf { it >= 0 }?.let { cells.getOrNull(it).orEmpty() }.orEmpty()
            var creditCents = credit.coerceAtLeast(0)
            var debitCents = debit.coerceAtLeast(0)
            if (creditCents == 0L && debitCents == 0L && rawAmount != 0L) {
                val isDebit = typeText.contains("deb", true) || typeText.contains("dr", true) ||
                    typeText.startsWith("d", true) && !typeText.startsWith("dep", true)
                if (isDebit || rawAmount < 0) debitCents = kotlin.math.abs(rawAmount)
                else creditCents = rawAmount
            }
            val balance = balanceCol.takeIf { it >= 0 }?.let { parseCents(cells.getOrNull(it)) }
            if (balance != null) {
                val prior = previousBalance
                if (prior != null) {
                    balanceChecks++
                    val expected = prior - debitCents + creditCents
                    if (kotlin.math.abs(expected - balance) > 200) balanceMismatches++
                }
                previousBalance = balance
            }
            extractCurrency(cells.joinToString(" ")).let { if (it != null) currencies += it }
            val timestamp = date.atStartOfDay(zone).toInstant().toEpochMilli()
            if (minDate == null || date.isBefore(minDate)) minDate = date
            if (maxDate == null || date.isAfter(maxDate)) maxDate = date
            val sourceText = line
            if (creditCents > 0) {
                incomeLines += ParsedIncomeLine(
                    category = categorizeCredit(description),
                    amountCents = creditCents,
                    timestamp = timestamp,
                    description = description,
                    sourceText = sourceText,
                    confidence = 0.98
                )
            }
            if (debitCents > 0) {
                expenseLines += ParsedExpenseLine(
                    amountCents = debitCents,
                    timestamp = timestamp,
                    description = description,
                    sourceText = sourceText
                )
            }
        }
        if (incomeLines.isEmpty() && expenseLines.isEmpty()) {
            return parseBankStatementText(lines, issuer, zone, defaultDate)
        }
        if (balanceChecks >= 2 && balanceMismatches > balanceChecks / 3) {
            warnings += ParseIssue.ARITHMETIC_MISMATCH
        }
        if (currencies.size > 1) warnings += ParseIssue.MULTIPLE_CURRENCIES
        val start = minDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
        val end = maxDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
        val fields = buildList {
            if (accountHolder.isNotBlank()) add(ExtractedField("account_holder", text = maskAccount(accountHolder)))
            add(ExtractedField("period", text = periodLabel(minDate, maxDate), confidence = 0.95))
            add(ExtractedField("income_lines", text = incomeLines.size.toString()))
            add(ExtractedField("expense_lines", text = expenseLines.size.toString()))
            incomeLines.take(5).forEach { line ->
                add(
                    ExtractedField(
                        key = "credit",
                        amountCents = line.amountCents,
                        text = line.description,
                        confidence = line.confidence
                    )
                )
            }
        }
        val flagged = markRecurring(incomeLines)
        return ParsedDocument(
            type = DocumentType.BANK_STATEMENT,
            issuer = issuer,
            periodStart = start,
            periodEnd = end,
            incomeLines = flagged,
            expenseLines = expenseLines,
            fields = fields,
            warnings = warnings.distinct(),
            rejectedReason = if (flagged.isEmpty() && expenseLines.isNotEmpty()) ParseIssue.NO_INCOME_LINES else null
        )
    }

    /** Fallback for plain-text statements with one transaction per line. */
    private fun parseBankStatementText(
        lines: List<String>,
        issuer: String,
        zone: ZoneId,
        defaultDate: LocalDate
    ): ParsedDocument {
        val income = mutableListOf<ParsedIncomeLine>()
        val expense = mutableListOf<ParsedExpenseLine>()
        var minDate: LocalDate? = null
        var maxDate: LocalDate? = null
        val lineRegex = Regex(
            "(?i)(\\d{1,2}[/.\\-]\\d{1,2}[/.\\-]\\d{2,4}|\\d{4}-\\d{2}-\\d{2}|\\d{1,2}\\s+(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\s+\\d{4})\\s+(.+?)\\s+([\\-+]?(?:KES|KSH)?\\s?[\\d,]+(?:\\.\\d{1,2})?)(?:\\s+(CR|DR))?\\s*$"
        )
        for (line in lines) {
            val match = lineRegex.matchEntire(line) ?: continue
            val date = parseDate(match.groupValues[1]) ?: continue
            val description = match.groupValues[2].trim()
            val amount = parseCents(match.groupValues[3]) ?: continue
            val marker = match.groupValues[4].uppercase(Locale.ROOT)
            val timestamp = date.atStartOfDay(zone).toInstant().toEpochMilli()
            if (minDate == null || date.isBefore(minDate)) minDate = date
            if (maxDate == null || date.isAfter(maxDate)) maxDate = date
            if (marker == "DR" || amount < 0) {
                expense += ParsedExpenseLine(kotlin.math.abs(amount), timestamp, description, line)
            } else {
                income += ParsedIncomeLine(
                    category = categorizeCredit(description),
                    amountCents = kotlin.math.abs(amount),
                    timestamp = timestamp,
                    description = description,
                    sourceText = line,
                    confidence = 0.85
                )
            }
        }
        if (income.isEmpty() && expense.isEmpty()) {
            return ParsedDocument(
                type = DocumentType.BANK_STATEMENT,
                issuer = issuer,
                rejectedReason = ParseIssue.UNKNOWN_LAYOUT
            )
        }
        return ParsedDocument(
            type = DocumentType.BANK_STATEMENT,
            issuer = issuer,
            periodStart = minDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
            periodEnd = maxDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
            incomeLines = markRecurring(income),
            expenseLines = expense,
            fields = listOf(
                ExtractedField("period", text = periodLabel(minDate, maxDate), confidence = 0.85),
                ExtractedField("income_lines", text = income.size.toString()),
                ExtractedField("expense_lines", text = expense.size.toString())
            ),
            warnings = listOf(ParseIssue.UNKNOWN_LAYOUT),
            rejectedReason = if (income.isEmpty()) ParseIssue.NO_INCOME_LINES else null
        )
    }

    private fun parsePayslip(
        text: String,
        issuer: String,
        zone: ZoneId,
        defaultDate: LocalDate
    ): ParsedDocument {
        val amounts = payLabels.mapValues { (_, labels) -> findAmount(text, labels) }
        val gross = amounts["gross"]
        val net = amounts["net"]
        val deductions = listOf("paye", "nssf", "shif", "housing", "sacco", "loan", "other_deductions")
            .mapNotNull { amounts[it] }
            .sum()
        val employer = Regex("(?im)^\\s*(?:employer|company|organisation|organization)\\s*[:\\-]\\s*(.+)$")
            .find(text)?.groupValues?.get(1)?.trim()
            ?.ifBlank { issuer } ?: issuer
        val period = parsePeriod(text, zone, defaultDate)
        val resolvedNet = net ?: gross?.let { (it - deductions).coerceAtLeast(0) }
        val fields = mutableListOf<ExtractedField>()
        fields += ExtractedField("employer", text = employer.ifBlank { null })
        fields += ExtractedField("period", text = periodLabel(period.first, period.second))
        amounts.forEach { (key, value) ->
            if (value != null) {
                fields += ExtractedField(key, amountCents = value, confidence = if (key == "net" || key == "gross") 0.98 else 0.9)
            }
        }
        if (resolvedNet == null || resolvedNet <= 0) {
            return ParsedDocument(
                type = DocumentType.PAYSLIP,
                issuer = issuer,
                periodStart = period.first?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
                periodEnd = period.second?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
                fields = fields,
                warnings = listOf(ParseIssue.MISSING_NET_PAY),
                rejectedReason = ParseIssue.MISSING_NET_PAY
            )
        }
        val warnings = mutableListOf<ParseIssue>()
        if (gross != null && net != null) {
            val expectedDeductions = gross - net
            if (expectedDeductions >= 0 && kotlin.math.abs(expectedDeductions - deductions) > 500 &&
                deductions > 0
            ) {
                warnings += ParseIssue.ARITHMETIC_MISMATCH
            } else if (expectedDeductions < 0) {
                warnings += ParseIssue.ARITHMETIC_MISMATCH
            }
        }
        if (warnings.contains(ParseIssue.ARITHMETIC_MISMATCH)) {
            return ParsedDocument(
                type = DocumentType.PAYSLIP,
                issuer = issuer,
                periodStart = period.first?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
                periodEnd = period.second?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
                fields = fields,
                warnings = warnings,
                rejectedReason = ParseIssue.ARITHMETIC_MISMATCH
            )
        }
        val timestamp = (period.first ?: defaultDate).atStartOfDay(zone).toInstant().toEpochMilli()
        val deductionSummary = buildList {
            listOf(
                "paye" to "PAYE", "nssf" to "NSSF", "shif" to "SHIF", "housing" to "Housing Levy",
                "sacco" to "SACCO", "loan" to "Loan", "other_deductions" to "Other"
            ).forEach { (key, label) ->
                amounts[key]?.takeIf { it > 0 }?.let { add("$label ${formatPlain(it)}") }
            }
        }.joinToString(", ")
        val description = buildString {
            append(employer.ifBlank { "Payslip" })
            if (deductionSummary.isNotBlank()) append(" — deductions: $deductionSummary")
        }
        val line = ParsedIncomeLine(
            category = IncomeCategory.SALARY,
            amountCents = resolvedNet,
            timestamp = timestamp,
            description = description,
            sourceText = text.take(4000),
            confidence = if (net != null) 0.98 else 0.85,
            recurring = true
        )
        if (period.first == null) warnings += ParseIssue.MISSING_PERIOD
        return ParsedDocument(
            type = DocumentType.PAYSLIP,
            issuer = employer,
            periodStart = period.first?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
            periodEnd = period.second?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
            incomeLines = listOf(line),
            fields = fields,
            warnings = warnings,
            rejectedReason = null
        )
    }

    private fun parseProfitLoss(
        text: String,
        issuer: String,
        zone: ZoneId,
        defaultDate: LocalDate
    ): ParsedDocument {
        val amounts = plLabels.mapValues { (_, labels) -> findAmount(text, labels) }
        val revenue = amounts["revenue"]
        val cost = amounts["cost_of_sales"] ?: 0
        val gross = amounts["gross_profit"] ?: revenue?.let { it - cost }
        val opex = amounts["operating_expenses"] ?: 0
        val net = amounts["net_profit"] ?: gross?.let { it - opex }
        val period = parsePeriod(text, zone, defaultDate)
        val fields = mutableListOf<ExtractedField>()
        fields += ExtractedField("period", text = periodLabel(period.first, period.second))
        amounts.forEach { (key, value) ->
            if (value != null) {
                fields += ExtractedField(key, amountCents = value, confidence = if (key == "revenue" || key == "net_profit") 0.96 else 0.9)
            }
        }
        if (net == null) {
            return ParsedDocument(
                type = DocumentType.PROFIT_LOSS,
                issuer = issuer,
                periodStart = period.first?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
                periodEnd = period.second?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
                fields = fields,
                warnings = listOf(ParseIssue.UNKNOWN_LAYOUT),
                rejectedReason = ParseIssue.UNKNOWN_LAYOUT
            )
        }
        val warnings = mutableListOf<ParseIssue>()
        if (revenue != null && gross != null && kotlin.math.abs((revenue - cost) - gross) > 500) {
            warnings += ParseIssue.ARITHMETIC_MISMATCH
        }
        if (gross != null && kotlin.math.abs((gross - opex) - net) > 500 && amounts["net_profit"] != null) {
            warnings += ParseIssue.ARITHMETIC_MISMATCH
        }
        if (net < 0) warnings += ParseIssue.NEGATIVE_PROFIT
        if (period.first == defaultDate && period.second == defaultDate && !text.contains(defaultDate.year.toString())) {
            warnings += ParseIssue.MISSING_PERIOD
        }
        val timestamp = (period.first ?: defaultDate).atStartOfDay(zone).toInstant().toEpochMilli()
        val line = ParsedIncomeLine(
            category = IncomeCategory.BUSINESS_PROFIT,
            amountCents = net.coerceAtLeast(0),
            timestamp = timestamp,
            description = if (net < 0) "Profit and loss — loss ${formatPlain(-net)}" else "Profit and loss — net profit",
            sourceText = text.take(4000),
            confidence = 0.94
        )
        return ParsedDocument(
            type = DocumentType.PROFIT_LOSS,
            issuer = issuer,
            periodStart = period.first?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
            periodEnd = period.second?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
            incomeLines = listOf(line),
            fields = fields,
            warnings = warnings.distinct(),
            rejectedReason = null
        )
    }

    private fun parseGeneric(
        text: String,
        issuer: String,
        zone: ZoneId,
        defaultDate: LocalDate
    ): ParsedDocument {
        // Try the payslip and P&L extractors if a labelled amount is present.
        val net = findAmount(text, payLabels["net"].orEmpty())
        val revenue = findAmount(text, plLabels["revenue"].orEmpty())
        return when {
            net != null -> parsePayslip(text, issuer, zone, defaultDate)
            revenue != null -> parseProfitLoss(text, issuer, zone, defaultDate)
            else -> ParsedDocument(
                type = DocumentType.OTHER,
                issuer = issuer,
                rejectedReason = ParseIssue.UNKNOWN_LAYOUT
            )
        }
    }

    private fun findAmount(text: String, labels: List<String>): Long? {
        if (labels.isEmpty()) return null
        val labelPattern = labels.joinToString("|") { Regex.escape(it) }
        val regex = Regex(
            "(?im)^\\s*(?:$labelPattern)\\b[^\\n\\d-]{0,24}(?:KES|KSH|Ksh|KSh)?\\s*(-?\\(?[0-9][0-9,]*(?:\\.\\d{1,2})?\\)?)\\s*(?:KES|KSH|Ksh|KSh)?\\s*$"
        )
        val inline = regex.find(text)
        if (inline != null) return parseCents(inline.groupValues[1])
        val flexible = Regex(
            "(?i)(?:$labelPattern)\\b[^\\n\\d-]{0,24}(?:KES|KSH|Ksh|KSh)?\\s*(-?\\(?[0-9][0-9,]*(?:\\.\\d{1,2})?\\)?)"
        )
        return flexible.find(text)?.let { parseCents(it.groupValues[1]) }
    }

    private fun parseCents(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val cleaned = value.trim()
            .replace(Regex("(?i)(KES|KSH|\\bCR\\b|\\bDR\\b)"), "")
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "+") return null
        val negative = cleaned.startsWith("-") || (cleaned.startsWith("(") && cleaned.endsWith(")"))
        val numeric = cleaned.removePrefix("-").removePrefix("+").trim('(', ')')
        return runCatching {
            val amount = BigDecimal(numeric).movePointRight(2).longValueExact()
            if (negative) -amount else amount
        }.getOrNull()
    }

    private fun parseDate(value: String): LocalDate? {
        val cleaned = value.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return null
        dateFormats.forEach { pattern ->
            try {
                return LocalDate.parse(cleaned, DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
            } catch (_: DateTimeParseException) {
                // Try the next format.
            }
        }
        monthRegex.find(cleaned)?.let { match ->
            val month = parseMonth(match.groupValues[1])
            val year = match.groupValues[2].toIntOrNull()
            if (month != null && year != null) {
                val dayMatch = Regex("\\b(\\d{1,2})\\b").find(cleaned)
                val day = dayMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, YearMonth.of(year, month).lengthOfMonth()) ?: 1
                return runCatching { LocalDate.of(year, month, day) }.getOrNull()
            }
        }
        return null
    }

    private fun parseMonth(name: String): Int? {
        val token = name.lowercase(Locale.ENGLISH).take(3)
        val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
        val index = months.indexOf(token)
        return if (index >= 0) index + 1 else null
    }

    private fun parsePeriod(
        text: String,
        zone: ZoneId,
        defaultDate: LocalDate
    ): Pair<LocalDate?, LocalDate?> {
        val explicit = Regex("(?i)period\\s*[:\\-]\\s*([^\\n]+)").find(text)?.groupValues?.get(1)
        val source = explicit?.takeIf { it.isNotBlank() } ?: text
        val matches = monthRegex.findAll(source).toList()
        if (matches.isEmpty()) {
            val range = Regex("(\\d{4}-\\d{2}-\\d{2})\\s*(?:to|to|–|-)\\s*(\\d{4}-\\d{2}-\\d{2})")
                .find(text)
            if (range != null) {
                return parseDate(range.groupValues[1]) to parseDate(range.groupValues[2])
            }
            return defaultDate to defaultDate
        }
        val parsed = matches.mapNotNull { match ->
            val month = parseMonth(match.groupValues[1])
            val year = match.groupValues[2].toIntOrNull()
            if (month != null && year != null) YearMonth.of(year, month) else null
        }
        if (parsed.isEmpty()) return defaultDate to defaultDate
        val first = parsed.first().atDay(1)
        val last = parsed.last().atEndOfMonth()
        return first to last
    }

    private fun periodLabel(start: LocalDate?, end: LocalDate?): String {
        if (start == null || end == null) return ""
        return if (start == end) start.toString() else "$start to $end"
    }

    private fun categorizeCredit(description: String): IncomeCategory {
        val lower = description.lowercase(Locale.ROOT)
        return when {
            lower.contains("salary") || lower.contains("payroll") || lower.contains("wages") ->
                IncomeCategory.SALARY
            lower.contains("bonus") || lower.contains("13th") -> IncomeCategory.BONUS
            lower.contains("allowance") || lower.contains("per diem") -> IncomeCategory.ALLOWANCE
            lower.contains("interest") || lower.contains("int.") -> IncomeCategory.INTEREST
            lower.contains("dividend") -> IncomeCategory.DIVIDEND
            lower.contains("rent") -> IncomeCategory.RENTAL
            lower.contains("loan") || lower.contains("fuliza") || lower.contains("credit facility") ->
                IncomeCategory.LOAN_INFLOW
            lower.contains("own transfer") || lower.contains("self transfer") ||
                lower.contains("transfer from") && lower.contains("account") -> IncomeCategory.OWN_TRANSFER
            lower.contains("gift") || lower.contains("zawadi") -> IncomeCategory.GIFT
            lower.contains("revenue") || lower.contains("sales") || lower.contains("invoice") ||
                lower.contains("payment from") || lower.contains("client") || lower.contains("business") ->
                IncomeCategory.BUSINESS_REVENUE
            else -> IncomeCategory.OTHER
        }
    }

    private fun markRecurring(lines: List<ParsedIncomeLine>): List<ParsedIncomeLine> {
        if (lines.isEmpty()) return lines
        fun keyOf(line: ParsedIncomeLine): String {
            val normalized = line.description.lowercase(Locale.ROOT)
                .replace(Regex("\\b(january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sep|oct|nov|dec)\\b"), " ")
                .replace(Regex("[0-9]+"), " ")
                .replace(Regex("[^a-z]+"), " ")
                .trim()
            return "${line.category.name}:$normalized"
        }
        val groups = lines.groupBy(::keyOf)
        val recurringMonths = groups.mapValues { (_, group) ->
            group.map {
                val date = java.time.Instant.ofEpochMilli(it.timestamp)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                YearMonth.from(date)
            }.toSet()
        }
        return lines.map { line ->
            val months = recurringMonths[keyOf(line)].orEmpty()
            val recurring = line.category != IncomeCategory.LOAN_INFLOW &&
                line.category != IncomeCategory.OWN_TRANSFER &&
                months.size >= 2
            line.copy(recurring = recurring)
        }
    }

    private fun extractCurrency(value: String): String? {
        val tokens = Regex("\\b(USD|EUR|GBP|ZAR|KES|KSH|TZS|UGX)\\b", RegexOption.IGNORE_CASE)
            .findAll(value).map { it.value.uppercase(Locale.ROOT) }.toSet()
        return tokens.firstOrNull()
    }

    private fun maskAccount(value: String): String {
        val digits = value.filter { it.isDigit() }
        if (digits.length <= 4) return value
        return "•••• ${digits.takeLast(4)}"
    }

    private fun formatPlain(cents: Long): String =
        BigDecimal.valueOf(cents, 2).stripTrailingZeros().toPlainString()
}
