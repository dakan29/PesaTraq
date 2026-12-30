package ke.pesatrack.app.data.parser

import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType

sealed interface ParseResult {
    data class Success(val transaction: ParsedTx) : ParseResult
    data class Ignored(val reason: String) : ParseResult
    data class Failed(val reason: String) : ParseResult
}

data class ParsedTx(
    val code: String?,
    val source: TxSource,
    val type: TxType,
    val amountCents: Long,
    val feeCents: Long = 0,
    val balanceCents: Long? = null,
    val counterparty: String,
    val reference: String? = null,
    val timestamp: Long,
    val rawBody: String,
    val fulizaDueDate: Long? = null,
    val originalCode: String? = null,
    val suggestedCategoryId: Long? = null,
    val currency: String = "KES"
)

fun interface MessageParser {
    fun parse(sender: String, body: String, receivedAt: Long): ParseResult
}

/**
 * Bank alerts frequently contain 10 or 11 digit account numbers. Treating those as
 * transaction codes collapses every alert from the same account into one deduplicated
 * transaction, so only accept bare codes when they carry a letter or look like a
 * confirmed M-Pesa code. Labelled references are always accepted.
 */
private val confirmedCodeRegex = Regex(
    """\b(?<code>[A-Z0-9]{10,11})\s+Confirmed\b""",
    RegexOption.IGNORE_CASE
)
private val labelledCodeRegex = Regex(
    """\b(?:transaction\s+(?:code|id|no\.?)|txn(?:\s+id)?|ref(?:erence)?(?:\s+(?:no\.?|number))?|code)\s*[:#-]?\s*(?<code>[A-Z0-9][A-Z0-9/-]{3,19})""",
    RegexOption.IGNORE_CASE
)
internal val amountRegex = Regex(
    "(?:Kshs?|KES)\\.?\\s*([\\d,]+(?:\\.\\d{1,2})?)",
    RegexOption.IGNORE_CASE
)

internal fun String.codeOrNull(): String? =
    confirmedCodeRegex.find(this)?.groups?.get("code")?.value
        ?: labelledCodeRegex.find(this)?.groups?.get("code")?.value

internal fun MatchResult.namedGroup(name: String): String? =
    try {
        groups[name]?.value
    } catch (_: IllegalArgumentException) {
        null
    }

internal fun String.dateOr(receivedAt: Long): Long = DateParser.parseFromMessage(this, receivedAt)

internal fun String.amountAfter(label: Regex): Long? {
    val match = label.find(this) ?: return null
    return AmountParser.parseCents(match.groupValues.last())
}

internal fun String.cleanedCounterparty(): String =
    trim().trimEnd('.', ',', ';').replace(Regex("\\s+"), " ")
        // Strip mobile numbers and masked numbers like 0712***456 or 2547****89 that
        // Safaricom appends to hide the recipient's digits, while keeping the visible name.
        .replace(
            Regex("\\s+\\(?\\+?\\d[\\d *xX#-]{6,18}\\)?$"),
            ""
        )
        .replace(Regex("\\s+[xX*#]{3,}[\\d*#]{0,8}$"), "")
        .trim()

internal fun String.phoneReference(): String? =
    Regex("(\\+?\\d[\\d ]{8,13})\\s*$").find(this)?.groupValues?.get(1)
        ?.replace(" ", "")

internal fun buildTransaction(
    sender: String,
    body: String,
    receivedAt: Long,
    type: TxType,
    amountCents: Long,
    counterparty: String = "",
    reference: String? = null,
    feeCents: Long = 0,
    fulizaDueDate: Long? = null,
    suggestedCategoryId: Long? = null,
    currency: String = "KES",
    source: TxSource? = null
): ParsedTx = ParsedTx(
    code = body.codeOrNull(),
    source = source ?: sourceFor(sender, body),
    type = type,
    amountCents = amountCents,
    feeCents = feeCents,
    balanceCents = body.amountAfter(newBalanceRegex),
    counterparty = counterparty.cleanedCounterparty().ifEmpty { sender.trim() },
    reference = reference?.trim()?.takeIf(String::isNotEmpty),
    timestamp = body.dateOr(receivedAt),
    rawBody = body,
    fulizaDueDate = fulizaDueDate,
    suggestedCategoryId = suggestedCategoryId,
    currency = currency
)

private val LOAN_APP_SENDERS = listOf(
    "TALA", "BRANCH", "MSHWARI", "M-SHWARI", "FULIZA",
    "ZENKA", "OKASH", "OPESA", "FINSA", "KASH", "PEZESHA"
)

private val LOAN_BANK_SENDERS = listOf("FAULU", "KCBMPESA", "KCB M-PESA")
private val LOAN_MESSAGE_HINTS = listOf("LOAN", "DISBURS", "REPAY", "FULIZA")

internal fun sourceFor(sender: String, body: String = ""): TxSource {
    val address = sender.uppercase()
    return when {
        address.contains("AIRTEL") -> TxSource.AIRTEL
        LOAN_APP_SENDERS.any(address::contains) -> TxSource.LOAN_APP
        LOAN_BANK_SENDERS.any(address::contains) &&
            LOAN_MESSAGE_HINTS.any(body.uppercase()::contains) -> TxSource.LOAN_APP
        address.contains("MPESA") || address.contains("M-PESA") -> TxSource.MPESA
        else -> TxSource.BANK
    }
}

internal val newBalanceRegex = Regex(
    "(?:(?:New|Available|Current)\\s+)?(?:M-PESA|M-PESA\\s+Account|Airtel\\s+Money|Airtel\\s+Money\\s+Account|Wallet)?\\s*balance(?:\\s+is|\\s*[:=])\\s*(?:Kshs?|KES)\\.?\\s*([\\d,]+(?:\\.\\d{1,2})?)",
    RegexOption.IGNORE_CASE
)
