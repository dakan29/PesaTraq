package ke.pesatrack.app.data.parser

import ke.pesatrack.app.domain.TxType

/**
 * Equity Bank alerts come in many shapes: card notices, debit alerts, salary credits and
 * bank-to-M-PESA transfers. The generic templates only recognise a rigid wording, so this
 * parser accepts the common variants while keeping transfers into a wallet out of spending.
 */
class EquityParser : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        if (!looksLikeEquity(sender, body)) {
            return ParseResult.Failed("Sender is not identified as Equity Bank")
        }
        if (cardAuthorizationRegex.containsMatchIn(body)) {
            return ParseResult.Failed("Equity card authorisation is handled by the card parser")
        }
        val amount = transactionAmountCents(body)
            ?: return ParseResult.Failed("Equity message amount was not found")
        val direction = directionRegex.find(body)?.value?.lowercase()
            ?: return ParseResult.Failed("Equity message direction was not found")
        val isCredit = direction in creditWords
        val isWalletTransfer = !isCredit && walletRegex.containsMatchIn(body)
        val type = if (isCredit) TxType.BANK_CREDIT else TxType.BANK_DEBIT
        val balance = balanceRegex.find(body)?.groups?.get("balance")?.value
            ?.let(::parseCentsOrNull)
        val fee = feeRegex.find(body)?.groups?.get("fee")?.value
            ?.let(::parseCentsOrNull) ?: 0L
        val reference = referenceRegex.find(body)?.groups?.get("reference")?.value
        val transaction = buildTransaction(
            sender = sender,
            body = body,
            receivedAt = receivedAt,
            type = type,
            amountCents = amount,
            counterparty = counterparty(body, isCredit, isWalletTransfer, reference),
            reference = reference,
            feeCents = fee,
            suggestedCategoryId = if (isWalletTransfer) TRANSFERS_CATEGORY_ID else null
        )
        return ParseResult.Success(
            transaction.copy(balanceCents = balance ?: transaction.balanceCents)
        )
    }

    private fun transactionAmountCents(body: String): Long? {
        val match = amountRegex.findAll(body).firstOrNull { candidate ->
            val prefix = body.substring(maxOf(0, candidate.range.first - 24), candidate.range.first)
            !balancePrefixRegex.containsMatchIn(prefix)
        } ?: return null
        return parseCentsOrNull(match.groupValues.getOrNull(1).orEmpty())
    }

    private fun counterparty(
        body: String,
        isCredit: Boolean,
        isWalletTransfer: Boolean,
        reference: String?
    ): String {
        if (isWalletTransfer) {
            return walletRegex.find(body)?.value?.uppercase()
                ?.replace(mpesaSpellingRegex, "M-PESA")
                ?: "M-PESA"
        }
        val pattern = if (isCredit) creditPartyRegex else debitPartyRegex
        val extracted = if (isCredit) {
            pattern.find(body)?.groups?.get("party")?.value
        } else {
            paymentOfPartyRegex.find(body)?.groups?.get("party")?.value
                ?: paymentToPartyRegex.find(body)?.groups?.get("party")?.value
                ?: pattern.find(body)?.groups?.get("party")?.value
        }
        return extracted
            ?.trim()?.trimEnd('.', ',', ';')
            ?.replace(tillSuffixRegex, "")
            ?.takeIf { it.length in 2..80 && !dateLikeRegex.matches(it) }
            ?: reference?.takeIf { it.length in 2..80 }
            ?: "Equity Bank"
    }

    private fun looksLikeEquity(sender: String, body: String): Boolean {
        val compactSender = sender.uppercase().replace(nonAlphanumericRegex, "")
        val trimmedBody = body.trimStart()
        return compactSender.contains("EQUITY") ||
            compactSender.contains("EQTY") ||
            trimmedBody.startsWith("Equity Bank", ignoreCase = true) ||
            trimmedBody.startsWith("EquityBank", ignoreCase = true)
    }

    private fun parseCentsOrNull(value: String): Long? = try {
        AmountParser.parseCents(value)
    } catch (_: NumberFormatException) {
        null
    } catch (_: ArithmeticException) {
        null
    }

    private companion object {
        const val TRANSFERS_CATEGORY_ID = 25L
        val mpesaSpellingRegex = Regex("M-?PESA")
        val tillSuffixRegex = Regex("""\s+till\s+no\.?$""", RegexOption.IGNORE_CASE)
        val nonAlphanumericRegex = Regex("[^A-Z0-9]")
        val creditWords = setOf(
            "credited", "received", "deposited", "deposit", "refund", "refunded",
            "reversal", "reversed"
        )
        val directionRegex = Regex(
            """(?<direction>credited|received|deposited|refund(?:ed)?|reversal|reversed|debited|paid|payment|sent|transferred|transfer|withdrawn|withdrawal|purchase[ds]?|spent|charged)""",
            RegexOption.IGNORE_CASE
        )
        val cardAuthorizationRegex = Regex(
            """\b(?:amount\s+authori[sz]ed|authori[sz]ed\s+amount|card\s+(?:purchase|transaction|payment)|auth(?:ori[sz]ation)?\s+for\s+card)\b""",
            RegexOption.IGNORE_CASE
        )
        val walletRegex = Regex(
            """\b(?:m-?pesa|airtel(?:\s+money)?|m-?shwari|mobile\s+wallet|pesalink)\b""",
            RegexOption.IGNORE_CASE
        )
        val balancePrefixRegex = Regex(
            """(?:balance|bal|available|limit)\s*[:=]?\s*$""",
            RegexOption.IGNORE_CASE
        )
        val balanceRegex = Regex(
            """\b(?:new|available|your|account)?\s*bal(?:ance)?\b\s*(?:is)?\s*[:=]?\s*(?:KES|Kshs?)?\s*(?<balance>[\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
        val feeRegex = Regex(
            """\b(?:transaction\s+)?(?:fee|charge|cost|commission)\s*(?:is|:|=)?\s*(?:KES|Kshs?)?\s*(?<fee>[\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
        val referenceRegex = Regex(
            """\b(?:ref(?:erence)?(?:\s+(?:no\.?|number))?|transaction\s+(?:id|code|ref)|txn(?:\s+id)?)\s*[:#-]?\s*(?<reference>[A-Z0-9][A-Z0-9 /-]{1,39}?)(?=\s*(?:[.;,]|\r|\n|$)|\s+(?:balance|bal|on|at|date|time|amount)\b)""",
            RegexOption.IGNORE_CASE
        )
        const val PARTY_SUFFIX =
            """(?=\s+(?:on|ref(?:erence)?|balance|bal|amount|date|time|via|account|transaction|for|new)\b|[.;\r\n]|$)"""
        val debitPartyRegex = Regex(
            """\b(?:at|to)\s+(?<party>.+?)$PARTY_SUFFIX""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val paymentOfPartyRegex = Regex(
            """\bpayment\s+of\b.+?\bto\s+(?<party>.+?)(?=\s+(?:till\s+no|has\s+been\s+received|on|ref(?:erence)?)\b|[.;]|$)""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val paymentToPartyRegex = Regex(
            """\b(?:bill\s+)?payment\s+to\s+(?<party>.+?)(?=\s+(?:of|for|on|ref(?:erence)?)\b|[.;]|$)""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val creditPartyRegex = Regex(
            """\b(?:from|by)\s+(?<party>.+?)$PARTY_SUFFIX""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val dateLikeRegex = Regex("""\d{1,2}[:/]\d{1,2}.*""")
    }
}
