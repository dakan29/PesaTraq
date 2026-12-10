package ke.pesatrack.app.data.parser

import ke.pesatrack.app.domain.TxType

class BankCardParser : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        if (!cardTransactionRegex.containsMatchIn(body)) {
            return ParseResult.Failed("Message is not a bank card transaction")
        }
        val currencyMatch = currencyAmountRegex.find(body)
        val currency = normalizeCurrency(currencyMatch?.groups?.get("currency")?.value)
        val amountText = currencyMatch?.groups?.get("amount")?.value
            ?: authorizedAmountRegex.find(body)?.groups?.get("amount")?.value
            ?: amountRegex.find(body)?.groupValues?.get(1)
            ?: return ParseResult.Failed("Bank card transaction amount was not found")
        val amount = try {
            AmountParser.parseCents(amountText)
        } catch (_: NumberFormatException) {
            return ParseResult.Failed("Bank card transaction amount is invalid")
        } catch (_: ArithmeticException) {
            return ParseResult.Failed("Bank card transaction amount is outside the supported range")
        }

        val merchant = merchantRegex.find(body)?.groups?.get("merchant")?.value.orEmpty()
        val reference = referenceRegex.find(body)?.groups?.get("reference")?.value
        return ParseResult.Success(
            buildTransaction(
                sender = sender,
                body = body,
                receivedAt = receivedAt,
                type = TxType.BANK_DEBIT,
                amountCents = amount,
                counterparty = merchant,
                reference = reference,
                currency = currency
            )
        )
    }

    private fun normalizeCurrency(raw: String?): String = when (raw?.uppercase()) {
        null, "", "KES", "KSH", "KSHS" -> "KES"
        "USD", "$" -> "USD"
        "ZAR" -> "ZAR"
        "EUR", "€" -> "EUR"
        "GBP", "£" -> "GBP"
        else -> raw.uppercase()
    }

    private companion object {
        val cardTransactionRegex = Regex(
            """(?:\bcard\b(?=.{0,80}\b(?:purchase|transaction|payment|used|authori[sz]ed)\b)|\b(?:purchase|spent|spending)\b|\bamount\s+authori[sz]ed\b|\bauthori[sz]ed\s+amount\b|\bauth(?:ori[sz]ation)?\s+for\s+card\b)""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val currencyAmountRegex = Regex(
            """(?<currency>KES|KShs?|USD|ZAR|EUR|GBP|\$|£|€)\s*\.?\s*(?<amount>\d[\d\s,]*(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
        val authorizedAmountRegex = Regex(
            """\b(?:(?:amount)\s+authori[sz]ed|authori[sz]ed\s+amount)\s*(?::|=|is)?\s*(?:(?:KES|Kshs?)\.?\s*)?(?<amount>[\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
        val merchantRegex = Regex(
            """\b(?:at|merchant(?:\s+name)?\s*[:=])\s*(?<merchant>.+?)(?=\s+(?:on|date|time|ref(?:erence)?|amount|authori[sz]ed|card|account)\b|[\r\n.;]|$)""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val referenceRegex = Regex(
            """\b(?:reference(?:\s+(?:number|no\.?))?|ref(?:erence)?(?:\s*(?:no\.?|#))?|authori[sz]ation\s+code)\s*[:=#-]?\s*(?<reference>[A-Z0-9][A-Z0-9/-]*)""",
            RegexOption.IGNORE_CASE
        )
    }
}
