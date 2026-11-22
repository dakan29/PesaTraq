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
            is ParseResult.Ignored -> Unit
            is ParseResult.Failed -> database.unparsedMessageDao().insert(
                UnparsedMessageEntity(
                    sender = message.sender,
                    body = message.body,
                    timestamp = message.timestamp,
                    reason = result.reason,
                    resolved = false
                )
            )
            is ParseResult.Success -> {
                val transaction = result.transaction
                val categoryId = matchingCategory(
                    transaction.counterparty,
                    database.merchantRuleDao().all()
                ) ?: defaultCategory(transaction.type)
                database.transactionDao().insert(
                    TransactionEntity(
                        code = transaction.code,
                        sender = message.sender,
                        source = transaction.source,
                        type = transaction.type,
                        amountCents = transaction.amountCents,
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
        transaction.code?.let { return "${transaction.source}|$it" }
        val material = listOf(
            transaction.source.name,
            transaction.type.name,
            transaction.amountCents.toString(),
            (transaction.timestamp / MINUTE_MILLIS).toString(),
            normalizeCounterparty(transaction.counterparty)
        ).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return "${transaction.source}|$digest"
    }

    private fun defaultCategory(type: TxType): Long = when (type) {
        TxType.RECEIVED -> 21
        TxType.REVERSAL -> 23
        TxType.BANK_CREDIT -> 24
        TxType.AIRTIME -> 7
        TxType.WITHDRAWAL -> 16
        TxType.SENT -> 15
        TxType.PAYBILL, TxType.TILL, TxType.BANK_DEBIT -> 18
        else -> 25
    }

    private fun normalizeCounterparty(value: String): String =
        value.trim().uppercase().replace(Regex("\\s+"), " ")

    private companion object {
        const val MINUTE_MILLIS = 60_000L
    }
}
