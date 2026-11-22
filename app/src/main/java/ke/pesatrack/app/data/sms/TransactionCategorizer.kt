package ke.pesatrack.app.data.sms

import ke.pesatrack.app.data.db.MerchantRuleEntity
import ke.pesatrack.app.domain.MatchType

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
