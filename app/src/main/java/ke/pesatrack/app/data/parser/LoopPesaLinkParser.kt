package ke.pesatrack.app.data.parser

import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType

/**
 * Parses Loop wallet confirmations and PesaLink bank transfer notices. Both services use
 * several templates depending on the sending bank, so this parser focuses on the stable
 * direction, amount, counterparty and reference clues rather than one exact sentence.
 */
class LoopPesaLinkParser : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        val upperSender = sender.uppercase()
        val upperBody = body.uppercase()
        val isLoop = upperSender.contains("LOOP") || upperBody.contains("LOOP WALLET") ||
            upperBody.contains("LOOP MONEY")
        val isPesaLink = upperSender.replace(Regex("[^A-Z0-9]"), "").contains("PESALINK") ||
            upperBody.contains("PESALINK") || upperBody.contains("PESA LINK")
        if (!isLoop && !isPesaLink) return ParseResult.Failed("Not a Loop or PesaLink message")

        val match = formats.firstNotNullOfOrNull { (type, regex) ->
            regex.find(body)?.let { type to it }
        } ?: return ParseResult.Failed("Message does not match a supported Loop/PesaLink format")
        val (type, groups) = match
        val amountText = groups.namedGroup("amount")
            ?: return ParseResult.Failed("Transaction amount is missing")
        val amount = try {
            AmountParser.parseCents(amountText)
        } catch (_: NumberFormatException) {
            return ParseResult.Failed("Transaction amount is invalid")
        } catch (_: ArithmeticException) {
            return ParseResult.Failed("Transaction amount is outside the supported range")
        }
        val rawCounterparty = groups.namedGroup("counterparty").orEmpty().cleanedCounterparty()
        val reference = groups.namedGroup("reference")?.trim()?.takeIf(String::isNotEmpty)
            ?: rawCounterparty.phoneReference()
            ?: body.codeOrNull()
        val fee = groups.namedGroup("fee")?.let {
            runCatching { AmountParser.parseCents(it) }.getOrDefault(0L)
        } ?: feeRegex.find(body)?.groups?.get("fee")?.value?.let {
            runCatching { AmountParser.parseCents(it) }.getOrDefault(0L)
        } ?: 0L
        val resolvedType = if (isPesaLink) {
            when (type) {
                TxType.RECEIVED -> TxType.BANK_CREDIT
                TxType.SENT -> TxType.BANK_DEBIT
                else -> type
            }
        } else {
            type
        }
        val source = if (isPesaLink) TxSource.BANK else TxSource.OTHER
        return ParseResult.Success(
            buildTransaction(
                sender = sender,
                body = body,
                receivedAt = receivedAt,
                type = resolvedType,
                amountCents = amount,
                counterparty = rawCounterparty.ifEmpty {
                    if (isPesaLink) "PesaLink" else "Loop"
                },
                reference = reference,
                feeCents = fee,
                source = source
            )
        )
    }

    private companion object {
        const val AMOUNT = """(?:Kshs?|KES)\.?\s*[\d,]+(?:\.\d{1,2})?"""
        val feeRegex = Regex(
            """(?:fee|charge)\s*:?\s*(?<fee>(?:Kshs?|KES)\.?\s*[\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
        const val TRAILING_BALANCE = """(?:\s+(?:New|Available|Current)?\s*(?:balance|Bal)\b.*)?"""
        const val TRAILING_REF = """(?:[.,]\s*(?:Ref(?:erence)?|Txn|Transaction\s+ID)\s*[:#-]?\s*(?<reference>[A-Z0-9/-]+))?"""
        val formats = listOf(
            TxType.RECEIVED to Regex(
                """(?:received|credited(?:\s+with)?)\s+(?<amount>$AMOUNT)(?:\s+from\s+(?<counterparty>.+?))?(?:\s+(?:via|through|by)\s+Pesa\s?Link)?(?:\s+on\s+.+?)?$TRAILING_REF$TRAILING_BALANCE[\s.]*$""",
                RegexOption.IGNORE_CASE
            ),
            TxType.SENT to Regex(
                """(?:sent|transferred|paid|debited(?:\s+with)?)\s+(?<amount>$AMOUNT)(?:\s+to\s+(?<counterparty>.+?))?(?:\s+(?:via|through|by)\s+Pesa\s?Link)?(?:\s+on\s+.+?)?$TRAILING_REF$TRAILING_BALANCE[\s.]*$""",
                RegexOption.IGNORE_CASE
            ),
            TxType.RECEIVED to Regex(
                """(?<amount>$AMOUNT)\s+(?:has\s+been\s+|was\s+)?(?:credited|received)\s+(?:to|into|in)\s+(?:your\s+)?(?:Loop\s+)?(?:wallet|account|bank\s+account)(?:\s+from\s+(?<counterparty>.+?))?(?:\s+(?:via|through)\s+Pesa\s?Link)?$TRAILING_REF[\s.]*$""",
                RegexOption.IGNORE_CASE
            ),
            TxType.SENT to Regex(
                """(?<amount>$AMOUNT)\s+(?:has\s+been\s+|was\s+)?(?:debited|sent|transferred)\s+(?:from|to)\s+(?:your\s+)?(?:Loop\s+)?(?:wallet|account|bank\s+account)(?:\s+to\s+(?<counterparty>.+?))?$TRAILING_REF[\s.]*$""",
                RegexOption.IGNORE_CASE
            )
        )
    }
}
