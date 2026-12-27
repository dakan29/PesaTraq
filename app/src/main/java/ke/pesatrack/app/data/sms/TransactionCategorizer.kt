package ke.pesatrack.app.data.sms

import java.security.MessageDigest
import ke.pesatrack.app.data.db.MerchantRuleEntity
import ke.pesatrack.app.data.parser.ParsedTx
import ke.pesatrack.app.domain.MatchType
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType

internal val codeDedupeSources = setOf(TxSource.MPESA, TxSource.AIRTEL)

internal fun matchingCategory(counterparty: String, rules: List<MerchantRuleEntity>): Long? {
    val normalizedCounterparty = normalizeMerchant(counterparty)
    if (normalizedCounterparty.isEmpty()) return null
    return rules.firstOrNull { rule ->
        val pattern = normalizeMerchant(rule.pattern)
        if (pattern.isEmpty()) return@firstOrNull false
        when (rule.matchType) {
            MatchType.CONTAINS -> normalizedCounterparty.contains(pattern)
            MatchType.EXACT -> normalizedCounterparty == pattern
        }
    }?.categoryId
}

private fun normalizeMerchant(value: String): String =
    value.trim().uppercase().replace(Regex("[^A-Z0-9]+"), " ").trim()

internal fun normalizeCounterpartyKey(value: String): String =
    value.trim().uppercase().replace(Regex("\\s+"), " ")

internal fun defaultCategoryFor(type: TxType): Long = when (type) {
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

internal fun transactionDedupeKey(transaction: ParsedTx): String {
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
        normalizeCounterpartyKey(transaction.counterparty)
    ).joinToString("|")
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(material.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }
    return "${transaction.source}|$digest"
}

private const val MINUTE_MILLIS = 60_000L
