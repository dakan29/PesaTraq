package ke.pesatrack.app.domain.insights

import ke.pesatrack.app.data.db.CategoryEntity
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import java.time.Instant
import java.time.YearMonth
import java.util.IdentityHashMap
import java.util.Locale
import kotlin.math.abs

/**
 * Turns raw transaction rows into dashboard rows. The rules mirror the web dashboard:
 * Fuliza legs, bank credits, transfers, bank-to-M-Pesa mirrors and duplicate bank debits
 * are removed before any total is calculated.
 */
object InsightsCleaner {
    private val ownInflow = Regex(
        "Equity Bulk Account|Equity Disbursement|IM BANK LIMITED",
        RegexOption.IGNORE_CASE
    )
    private val checkBalance = Regex("check balance", RegexOption.IGNORE_CASE)
    private val mirrorTypes = setOf(TxType.PAYBILL, TxType.TILL, TxType.SENT)

    fun clean(
        transactions: List<TransactionEntity>,
        categoryById: Map<Long, CategoryEntity>
    ): List<InsightRow> {
        val sorted = transactions.sortedWith(compareBy({ it.timestamp }, { it.id }))
        val roles = IdentityHashMap<TransactionEntity, InsightRole>()
        fun mark(transaction: TransactionEntity, role: InsightRole) {
            if (!roles.containsKey(transaction)) roles[transaction] = role
        }

        for (transaction in sorted) {
            val category = categoryById[transaction.categoryId]
            val currency = transaction.currency.ifBlank { HOME_CURRENCY }.uppercase()
            val sender = transaction.sender
            val counterparty = transaction.counterparty
            when {
                transaction.type == TxType.FULIZA_DRAW ->
                    mark(
                        transaction,
                        if (currency == HOME_CURRENCY) InsightRole.FULIZA_DRAW else InsightRole.IGNORED
                    )
                transaction.type == TxType.FULIZA_REPAY -> mark(transaction, InsightRole.FULIZA_REPAY)
                transaction.type == TxType.BANK_CREDIT -> mark(transaction, InsightRole.IGNORED)
                category?.kind == CategoryKind.TRANSFER -> mark(transaction, InsightRole.IGNORED)
                sender.equals("MPESAGLOBAL", ignoreCase = true) -> mark(transaction, InsightRole.IGNORED)
                sender.equals("KENYA POWER", ignoreCase = true) -> mark(transaction, InsightRole.IGNORED)
                transaction.type == TxType.SENT &&
                    counterparty.contains("KPLC PREPAID", ignoreCase = true) ->
                    mark(transaction, InsightRole.IGNORED)
                transaction.type == TxType.RECEIVED &&
                    ownInflow.containsMatchIn(counterparty) -> mark(transaction, InsightRole.TOPUP)
                transaction.type == TxType.RECEIVED &&
                    checkBalance.containsMatchIn(counterparty) -> mark(transaction, InsightRole.IGNORED)
            }
        }

        // A bank card debit is often mirrored by an M-Pesa payment a few seconds later.
        val mpesaRows = sorted.filter {
            (it.source == TxSource.MPESA || it.sender.contains("MPESA", ignoreCase = true) ||
                it.sender.contains("M-PESA", ignoreCase = true)) &&
                it.type in mirrorTypes
        }
        for (transaction in sorted) {
            if (roles.containsKey(transaction)) continue
            if (transaction.type == TxType.BANK_DEBIT &&
                transaction.currency.ifBlank { HOME_CURRENCY }.uppercase() == HOME_CURRENCY
            ) {
                val mirrored = mpesaRows.any { mpesa ->
                    mpesa.amountCents == transaction.amountCents &&
                        mpesa.currency.ifBlank { HOME_CURRENCY }.uppercase() == HOME_CURRENCY &&
                        abs(mpesa.timestamp - transaction.timestamp) <= FOUR_MINUTES_MS
                }
                if (mirrored) mark(transaction, InsightRole.IGNORED)
            }
        }

        // The same bank debit can arrive from two bank alert senders.
        val keptBankDebits = ArrayList<TransactionEntity>()
        for (transaction in sorted) {
            if (roles.containsKey(transaction)) continue
            if (transaction.type == TxType.BANK_DEBIT) {
                val currency = transaction.currency.ifBlank { HOME_CURRENCY }.uppercase()
                val duplicate = keptBankDebits.any { kept ->
                    kept.currency.ifBlank { HOME_CURRENCY }.uppercase() == currency &&
                        kept.amountCents == transaction.amountCents &&
                        !kept.sender.equals(transaction.sender, ignoreCase = true) &&
                        abs(kept.timestamp - transaction.timestamp) <= FOUR_MINUTES_MS
                }
                if (duplicate) mark(transaction, InsightRole.IGNORED) else keptBankDebits.add(transaction)
            }
        }

        return sorted.map { transaction ->
            val role = roles[transaction] ?: when (transaction.type) {
                TxType.RECEIVED -> InsightRole.INCOME
                TxType.REVERSAL -> InsightRole.REFUND
                else -> InsightRole.SPEND
            }
            val category = categoryById[transaction.categoryId]
            InsightRow(
                txn = transaction,
                role = role,
                categoryId = category?.id ?: 0L,
                categoryName = category?.name ?: "Other",
                categoryNameSw = category?.nameSw ?: "Nyingine",
                local = Instant.ofEpochMilli(transaction.timestamp).atZone(INSIGHTS_ZONE)
            )
        }
    }

    private const val FOUR_MINUTES_MS = 4L * 60L * 1000L
}

object InsightsAggregator {
    fun build(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        rawCount: Int = transactions.size
    ): InsightsDashboard {
        val categoryById = categories.associateBy { it.id }
        val rows = InsightsCleaner.clean(transactions, categoryById)
        if (rows.isEmpty()) return InsightsDashboard.empty(rawCount)

        val lastDate = rows.maxOf { it.local.toLocalDate() }
        val daysByMonth = rows.groupBy { it.month }
            .mapValues { (_, monthRows) -> monthRows.map { it.local.toLocalDate() }.distinct().size }
        var months = daysByMonth.keys.sorted()
        if (months.size > 1 && (daysByMonth[months.first()] ?: 0) < 5) {
            months = months.drop(1)
        }
        if (months.isEmpty()) return InsightsDashboard.empty(rawCount)
        val monthSet = months.toHashSet()

        val spendRows = rows.filter {
            (it.role == InsightRole.SPEND || it.role == InsightRole.REFUND) && it.month in monthSet
        }
        fun signedCents(row: InsightRow): Long =
            if (row.role == InsightRole.REFUND) -row.amountCents else row.amountCents

        val stats = LinkedHashMap<YearMonth, InsightMonthStats>()
        months.forEach { month ->
            val monthRows = rows.filter { it.month == month }
            val spend = LinkedHashMap<String, Long>()
            var fees = 0L
            var payments = 0
            monthRows.forEach { row ->
                if (row.role == InsightRole.SPEND || row.role == InsightRole.REFUND) {
                    spend[row.currency] = (spend[row.currency] ?: 0L) + signedCents(row)
                    fees += row.feeCents
                    payments++
                }
            }
            val draws = monthRows.filter {
                it.role == InsightRole.FULIZA_DRAW && it.currency == HOME_CURRENCY
            }
            val elapsed = if (month == YearMonth.from(lastDate)) {
                lastDate.dayOfMonth
            } else {
                month.lengthOfMonth()
            }
            stats[month] = InsightMonthStats(
                month = month,
                elapsedDays = elapsed.coerceIn(1, month.lengthOfMonth()),
                daysInMonth = month.lengthOfMonth(),
                spendByCurrency = spend.toMap(),
                payments = payments,
                txFeesKes = fees,
                fulizaKes = draws.sumOf { it.amountCents },
                fulizaCount = draws.size,
                fulizaFeeKes = draws.sumOf { it.feeCents },
                fulizaRepaidKes = monthRows
                    .filter { it.role == InsightRole.FULIZA_REPAY && it.currency == HOME_CURRENCY }
                    .sumOf { it.amountCents },
                topupsKes = monthRows
                    .filter { it.role == InsightRole.TOPUP && it.currency == HOME_CURRENCY }
                    .sumOf { it.amountCents }
            )
        }

        val categoryTotals = LinkedHashMap<Long, LinkedHashMap<YearMonth, LinkedHashMap<String, Long>>>()
        spendRows.forEach { row ->
            val byMonth = categoryTotals.getOrPut(row.categoryId) { LinkedHashMap() }
            val byCurrency = byMonth.getOrPut(row.month) { LinkedHashMap() }
            byCurrency[row.currency] = (byCurrency[row.currency] ?: 0L) + signedCents(row)
        }

        val daily = LinkedHashMap<YearMonth, LongArray>()
        months.forEach { daily[it] = LongArray(31) }
        spendRows.filter { it.currency == HOME_CURRENCY }.forEach { row ->
            daily[row.month]?.let { values ->
                values[row.local.dayOfMonth - 1] += signedCents(row)
            }
        }

        val heat = LinkedHashMap<YearMonth, Array<Array<HeatCell>>>()
        months.forEach { month ->
            heat[month] = Array(7) { Array(24) { HeatCell() } }
        }
        spendRows.filter { it.role == InsightRole.SPEND }.forEach { row ->
            val grid = heat[row.month] ?: return@forEach
            val day = row.local.dayOfWeek.value - 1
            val hour = row.local.hour
            val cell = grid[day][hour]
            grid[day][hour] = if (row.currency == HOME_CURRENCY) {
                cell.copy(count = cell.count + 1, kesCents = cell.kesCents + row.amountCents)
            } else {
                cell.copy(count = cell.count + 1, foreignCount = cell.foreignCount + 1)
            }
        }

        val payeeTypes = setOf(
            TxType.SENT, TxType.TILL, TxType.PAYBILL,
            TxType.AIRTIME, TxType.BANK_DEBIT, TxType.REVERSAL
        )
        val payees = spendRows
            .filter { it.currency == HOME_CURRENCY && it.txn.type in payeeTypes }
            .groupBy { if (it.role == InsightRole.REFUND) "M-PESA GLOBAL" else it.txn.counterparty }
            .map { (rawName, group) ->
                val category = group.groupBy { it.categoryName }
                    .maxByOrNull { it.value.size }
                    ?.value
                    ?.firstOrNull()
                InsightPayee(
                    name = prettyCounterparty(rawName),
                    kesCents = group.sumOf { signedCents(it) },
                    count = group.size,
                    months = group.map { it.month }.distinct().size,
                    categoryName = category?.categoryName ?: "Other",
                    categoryNameSw = category?.categoryNameSw ?: "Nyingine"
                )
            }
            .sortedByDescending { it.kesCents }
            .take(12)

        val foreignTxns = spendRows
            .filter { it.currency != HOME_CURRENCY }
            .map {
                InsightForeignTxn(
                    local = it.local,
                    currency = it.currency,
                    amountCents = signedCents(it),
                    name = prettyCounterparty(it.txn.counterparty),
                    categoryName = it.categoryName,
                    categoryNameSw = it.categoryNameSw
                )
            }
            .sortedByDescending { it.local }

        val rides = spendRows.filter {
            it.currency == HOME_CURRENCY && it.txn.counterparty.equals("SM446", ignoreCase = true)
        }

        val categoriesById = LinkedHashMap<Long, InsightCategory>()
        categories.forEach {
            categoriesById[it.id] = InsightCategory(it.id, it.name, it.nameSw, it.colorHex)
        }
        categoriesById.putIfAbsent(0L, InsightCategory(0L, "Other", "Nyingine", "#90A4AE"))

        return InsightsDashboard(
            months = months,
            stats = stats,
            categories = categoriesById,
            categoryTotals = categoryTotals,
            dailyKes = daily,
            heat = heat,
            payees = payees,
            foreignTxns = foreignTxns,
            rawRows = rawCount,
            removedFuliza = rows.count {
                it.role == InsightRole.FULIZA_DRAW || it.role == InsightRole.FULIZA_REPAY
            },
            removedTopups = rows.count { it.role == InsightRole.TOPUP },
            removedIgnored = rows.count { it.role == InsightRole.IGNORED },
            smRideCount = rides.size,
            smRideKes = rides.sumOf { signedCents(it) },
            smRideDays = rides.map { it.local.toLocalDate() }.distinct().size,
            rows = rows
        )
    }

    fun prettyCounterparty(raw: String): String {
        val compact = raw.trim().replace(Regex("\\s+"), " ")
        if (compact.isBlank()) return "Unknown"
        if (compact.equals("M-PESA GLOBAL", ignoreCase = true) ||
            compact.equals("MPESA GLOBAL", ignoreCase = true)
        ) {
            return "M-Pesa Global"
        }
        return compact.lowercase(Locale.getDefault())
            .split(' ')
            .joinToString(" ") { word ->
                word.replaceFirstChar { character ->
                    if (character.isLowerCase()) character.titlecase(Locale.getDefault()) else character.toString()
                }
            }
            .replace("Kplc", "KPLC")
            .replace(Regex(" Ke$"), "")
            .replace("Atm", "ATM")
    }
}
