package ke.pesatrack.app.data.share

import android.database.sqlite.SQLiteConstraintException
import javax.inject.Inject
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.data.parser.ParseResult
import ke.pesatrack.app.data.parser.ParsedTx
import ke.pesatrack.app.data.parser.ParserPipeline
import ke.pesatrack.app.data.sms.codeDedupeSources
import ke.pesatrack.app.data.sms.defaultCategoryFor
import ke.pesatrack.app.data.sms.matchingCategory
import ke.pesatrack.app.data.sms.normalizeCounterpartyKey
import ke.pesatrack.app.data.sms.transactionDedupeKey
import ke.pesatrack.app.domain.CategoryKind
import ke.pesatrack.app.domain.TxSource

enum class SharedImportRejection {
    Empty,
    TooLong,
    Ignored,
    Unreadable,
    Duplicate
}

sealed interface SharedTextParse {
    data class Success(val sender: String, val transaction: ParsedTx) : SharedTextParse
    data class Rejected(val reason: SharedImportRejection) : SharedTextParse
}

/**
 * Turns arbitrary shared text into a transaction using the same parsers as SMS import.
 * Shared text has no SMS sender address, so common Kenyan senders are inferred from the
 * wording before trying the pipeline. Nothing is stored here.
 */
object SharedTextParser {
    const val MAX_TEXT_LENGTH = 20_000

    fun parse(text: String, now: Long, pipeline: ParserPipeline): SharedTextParse {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return SharedTextParse.Rejected(SharedImportRejection.Empty)
        if (trimmed.length > MAX_TEXT_LENGTH) {
            return SharedTextParse.Rejected(SharedImportRejection.TooLong)
        }
        val candidates = senderCandidates(trimmed)
        candidates.forEach { sender ->
            when (val result = pipeline.parse(sender, trimmed, now)) {
                is ParseResult.Ignored ->
                    return SharedTextParse.Rejected(SharedImportRejection.Ignored)
                is ParseResult.Success -> {
                    val transaction = result.transaction
                    if (transaction.amountCents <= 0L) {
                        return SharedTextParse.Rejected(SharedImportRejection.Unreadable)
                    }
                    return SharedTextParse.Success(
                        sender = if (sender == SHARED_SENDER) "Shared text" else sender,
                        transaction = transaction
                    )
                }
                is ParseResult.Failed -> Unit
            }
        }
        return SharedTextParse.Rejected(SharedImportRejection.Unreadable)
    }

    private fun senderCandidates(text: String): List<String> {
        val upper = text.uppercase()
        val explicitMpesa = upper.contains("M-PESA") ||
            upper.contains("MPESA") ||
            upper.contains("FULIZA") ||
            upper.contains("M-SHWARI") ||
            upper.contains("MSHWARI")
        val looksMpesa = explicitMpesa || MPESA_CONFIRMATION.containsMatchIn(text)
        return buildList {
            // M-Pesa messages can mention another provider as the payee, so put the
            // confirmed M-Pesa shape first when it is present.
            if (looksMpesa) add("MPESA")
            if (upper.contains("AIRTEL")) add("AIRTEL MONEY")
            if (upper.contains("EQUITY")) add("EQUITY BANK")
            if (upper.contains("KCB")) add("KCB")
            if (upper.contains("CO-OP") || upper.contains("COOP BANK")) add("CO-OP BANK")
            if (upper.contains("ABSA")) add("ABSA")
            if (upper.contains("STANBIC")) add("STANBIC")
            if (upper.contains("NCBA")) add("NCBA")
            if (upper.contains("DTB") || upper.contains("DIAMOND TRUST")) add("DTB")
            if (upper.contains("I&M") || upper.contains("I & M")) add("I&M BANK")
            if (!looksMpesa && upper.contains("SAFARICOM")) add("SAFARICOM")
            if (upper.contains("KPLC") || upper.contains("KENYA POWER")) add("KPLC")
            if (isEmpty()) add(SHARED_SENDER)
            add(SHARED_SENDER)
        }.distinct()
    }

    private const val SHARED_SENDER = "SHARED"
    private val MPESA_CONFIRMATION = Regex(
        """\b[A-Z0-9]{10,11}\s+Confirmed\b""",
        RegexOption.IGNORE_CASE
    )
}

data class SharedTransactionDraft(
    val sender: String,
    val parsed: ParsedTx,
    val categoryId: Long,
    val categoryName: String,
    val categoryNameSw: String,
    val dedupeKey: String
)

sealed interface SharedImportPreview {
    data class Ready(val draft: SharedTransactionDraft) : SharedImportPreview
    data class Rejected(val reason: SharedImportRejection) : SharedImportPreview
}

sealed interface SharedImportSaveResult {
    data class Saved(val transactionId: Long) : SharedImportSaveResult
    data object Duplicate : SharedImportSaveResult
    data class Failed(val message: String?) : SharedImportSaveResult
}

class SharedImportCoordinator @Inject constructor(
    private val database: AppDatabase,
    private val parserPipeline: ParserPipeline
) {
    suspend fun preview(
        text: String,
        now: Long = System.currentTimeMillis()
    ): SharedImportPreview = when (val parsed = SharedTextParser.parse(text, now, parserPipeline)) {
        is SharedTextParse.Rejected -> SharedImportPreview.Rejected(parsed.reason)
        is SharedTextParse.Success -> {
            val transaction = parsed.transaction
            val categories = database.categoryDao().all()
            val rules = database.merchantRuleDao().all()
            val suggested = transaction.suggestedCategoryId
                ?.takeIf { id -> categories.any { it.id == id } }
            val matched = matchingCategory(transaction.counterparty, rules)
                ?.takeIf { id -> categories.any { it.id == id } }
            val default = defaultCategoryFor(transaction.type)
                .takeIf { id -> categories.any { it.id == id } }
            val categoryId = suggested ?: matched ?: default
                ?: categories.firstOrNull { it.kind == CategoryKind.EXPENSE }?.id
                ?: categories.firstOrNull()?.id
                ?: return SharedImportPreview.Rejected(SharedImportRejection.Unreadable)
            val category = categories.firstOrNull { it.id == categoryId }
            val dedupeKey = transactionDedupeKey(transaction)
            if (isDuplicate(transaction, dedupeKey)) {
                return SharedImportPreview.Rejected(SharedImportRejection.Duplicate)
            }
            SharedImportPreview.Ready(
                SharedTransactionDraft(
                    sender = parsed.sender,
                    parsed = transaction,
                    categoryId = categoryId,
                    categoryName = category?.name.orEmpty(),
                    categoryNameSw = category?.nameSw.orEmpty(),
                    dedupeKey = dedupeKey
                )
            )
        }
    }

    suspend fun save(
        draft: SharedTransactionDraft,
        now: Long = System.currentTimeMillis()
    ): SharedImportSaveResult {
        val transaction = draft.parsed
        if (isDuplicate(transaction, draft.dedupeKey)) {
            return SharedImportSaveResult.Duplicate
        }
        val entity = TransactionEntity(
            code = transaction.code,
            sender = draft.sender,
            source = transaction.source,
            type = transaction.type,
            amountCents = transaction.amountCents,
            currency = transaction.currency,
            feeCents = transaction.feeCents,
            balanceCents = transaction.balanceCents,
            counterparty = transaction.counterparty,
            counterpartyKey = normalizeCounterpartyKey(transaction.counterparty),
            reference = transaction.reference,
            categoryId = draft.categoryId,
            timestamp = transaction.timestamp,
            smsId = null,
            rawBody = transaction.rawBody,
            dedupeKey = draft.dedupeKey,
            createdAt = now
        )
        return try {
            val id = database.transactionDao().insert(entity)
            if (id >= 0L) SharedImportSaveResult.Saved(id)
            else SharedImportSaveResult.Duplicate
        } catch (_: SQLiteConstraintException) {
            SharedImportSaveResult.Duplicate
        } catch (error: Exception) {
            SharedImportSaveResult.Failed(error.localizedMessage ?: error.javaClass.simpleName)
        }
    }

    private suspend fun isDuplicate(transaction: ParsedTx, dedupeKey: String): Boolean {
        val transactionDao = database.transactionDao()
        if (transactionDao.byDedupeKey(dedupeKey) != null) return true
        if (transaction.source in codeDedupeSources) {
            val code = transaction.code
            if (code != null &&
                transactionDao.byCodeType(transaction.source, code, transaction.type) != null
            ) {
                return true
            }
        }
        if (transaction.source == TxSource.BANK &&
            transactionDao.sameEvent(
                transaction.source,
                transaction.type,
                transaction.amountCents,
                transaction.currency,
                transaction.timestamp
            ) != null
        ) {
            return true
        }
        return false
    }
}
