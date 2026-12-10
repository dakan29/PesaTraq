package ke.pesatrack.app.data.sms

import java.security.MessageDigest
import javax.inject.Inject
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.data.db.UnparsedMessageEntity
import ke.pesatrack.app.data.parser.ParseResult
import ke.pesatrack.app.data.parser.ParserPipeline
import ke.pesatrack.app.domain.TxType

class RoomSmsMessageStore @Inject constructor(
    private val database: AppDatabase,
    private val parserPipeline: ParserPipeline
) : SmsMessageStore {
    override suspend fun process(message: FinancialSms) {
        when (val result = parserPipeline.parse(message.sender, message.body, message.timestamp)) {
            is ParseResult.Ignored -> hideSupersededAutoEntry(message)
            is ParseResult.Failed -> {
                val unparsedDao = database.unparsedMessageDao()
                if (!unparsedDao.exists(message.sender, message.body, message.timestamp)) {
                    unparsedDao.insert(UnparsedMessageEntity(
                    sender = message.sender,
                    body = message.body,
                    timestamp = message.timestamp,
                    reason = result.reason,
                    resolved = false
                    ))
                }
            }
            is ParseResult.Success -> {
                val transaction = result.transaction
                val categoryId = transaction.suggestedCategoryId
                    ?: matchingCategory(transaction.counterparty, database.merchantRuleDao().all())
                    ?: defaultCategory(transaction.type)
                val transactionDao = database.transactionDao()
                // A message may be re-imported after parser improvements. Never store the
                // same SMS twice, but refresh its category when the parser now knows better.
                val existingForSms = message.id?.let { transactionDao.bySmsId(it) }
                if (existingForSms != null) {
                    if (!existingForSms.userEdited && existingForSms.categoryId != categoryId) {
                        transactionDao.assignCategory(existingForSms.id, categoryId)
                    }
                    return
                }
                // A prepaid token SMS repeats the M-PESA payment that bought it. Attach the
                // token to that expense instead of counting the same money twice.
                if (message.isKenyaPowerMessage() && transaction.reference != null) {
                    val match = transactionDao.matchingUtilityPayment(
                        amountCents = transaction.amountCents,
                        currency = transaction.currency,
                        start = transaction.timestamp - UTILITY_MATCH_WINDOW_MILLIS,
                        end = transaction.timestamp + UTILITY_MATCH_WINDOW_MILLIS,
                        anchor = transaction.timestamp
                    )
                    if (match != null) {
                        transactionDao.updateReference(match.id, transaction.reference)
                        return
                    }
                }
                // Parser improvements change the dedupe key. Skip a message whose money movement
                // is already stored so re-importing never doubles earlier bank transactions.
                if (transaction.source == ke.pesatrack.app.domain.TxSource.BANK &&
                    transactionDao.sameEvent(
                        transaction.source,
                        transaction.type,
                        transaction.amountCents,
                        transaction.currency,
                        transaction.timestamp
                    ) != null
                ) return
                if (transaction.source in codeDedupeSources) {
                    val code = transaction.code
                    if (code != null) {
                        val existing = transactionDao.byCodeType(transaction.source, code, transaction.type)
                        if (existing != null) {
                            // Older imports dated Fuliza rows by their repayment due date. Repair
                            // those timestamps now that the true received time is known.
                            if (transaction.type in fulizaTypes &&
                                kotlin.math.abs(existing.timestamp - transaction.timestamp) > DAY_MILLIS
                            ) {
                                transactionDao.updateTimestamp(existing.id, transaction.timestamp)
                            }
                            return
                        }
                    }
                }
                transactionDao.insert(
                    TransactionEntity(
                        code = transaction.code,
                        sender = message.sender,
                        source = transaction.source,
                        type = transaction.type,
                        amountCents = transaction.amountCents,
                        currency = transaction.currency,
                        feeCents = transaction.feeCents,
                        balanceCents = transaction.balanceCents,
                        counterparty = transaction.counterparty,
                        counterpartyKey = normalizeCounterparty(transaction.counterparty),
                        reference = transaction.reference,
                        categoryId = categoryId,
                        timestamp = transaction.timestamp,
                        smsId = message.id,
                        rawBody = message.body,
                        dedupeKey = dedupeKey(transaction),
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private fun dedupeKey(transaction: ke.pesatrack.app.data.parser.ParsedTx): String {
        // Only mobile-money confirmation codes are globally unique. Bank references are often
        // reused (for example a standing "RENT" reference), so dedupe those by content instead.
        transaction.code
            ?.takeIf { transaction.source in codeDedupeSources }
            ?.let { return "${transaction.source}|${transaction.type.name}|$it" }
        val material = listOf(
            transaction.source.name,
            transaction.type.name,
            transaction.currency,
            transaction.amountCents.toString(),
            (transaction.timestamp / MINUTE_MILLIS).toString(),
            normalizeCounterparty(transaction.counterparty)
        ).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return "${transaction.source}|$digest"
    }

    private suspend fun hideSupersededAutoEntry(message: FinancialSms) {
        val transactionDao = database.transactionDao()
        // Match by SMS id first, then by the original text for rows imported before ids
        // were stored. A message the pipeline now rejects (promotion, notification, OTP)
        // can never be a transaction, so hide any row it once produced.
        val existing = message.id?.let { transactionDao.bySmsId(it) }
            ?: transactionDao.autoEntryByRawBody(message.body)
            ?: return
        if (!existing.hidden) transactionDao.hide(existing.id)
    }

    private fun FinancialSms.isKenyaPowerMessage(): Boolean {
        val compact = sender.uppercase().replace(Regex("[^A-Z0-9]"), "")
        return compact.contains("KPLC") || compact.contains("KENYAPOWER")
    }

    private fun defaultCategory(type: TxType): Long = when (type) {
        TxType.RECEIVED -> 21
        TxType.REVERSAL -> 23
        TxType.BANK_CREDIT -> 24
        TxType.AIRTIME -> 7
        TxType.WITHDRAWAL -> 16
        TxType.SENT -> 15
        TxType.PAYBILL, TxType.TILL, TxType.BANK_DEBIT -> 18
        TxType.FULIZA_DRAW, TxType.LOAN_DRAW -> 27
        else -> 25
    }

    private fun normalizeCounterparty(value: String): String =
        value.trim().uppercase().replace(Regex("\\s+"), " ")

    private companion object {
        const val MINUTE_MILLIS = 60_000L
        const val DAY_MILLIS = 86_400_000L
        const val UTILITY_MATCH_WINDOW_MILLIS = 10 * MINUTE_MILLIS
        val fulizaTypes = setOf(TxType.FULIZA_DRAW, TxType.FULIZA_REPAY)
        val codeDedupeSources = setOf(
            ke.pesatrack.app.domain.TxSource.MPESA,
            ke.pesatrack.app.domain.TxSource.AIRTEL
        )
    }
}
