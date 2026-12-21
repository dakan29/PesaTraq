package ke.pesatrack.app.data.parser

import ke.pesatrack.app.domain.TxType

class GenericParser : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        val direction = directionRegex.find(body)?.groups?.get("direction")?.value?.lowercase()
            ?: return ParseResult.Failed("No supported transaction direction was found")
        val amountText = amountRegex.find(body)?.groupValues?.get(1)
            ?: return ParseResult.Failed("No transaction amount was found")
        val amount = try {
            AmountParser.parseCents(amountText)
        } catch (_: NumberFormatException) {
            return ParseResult.Failed("Transaction amount is invalid")
        } catch (_: ArithmeticException) {
            return ParseResult.Failed("Transaction amount is outside the supported range")
        }
        val source = sourceFor(sender, body)
        val type = when {
            source == ke.pesatrack.app.domain.TxSource.LOAN_APP && direction in repaymentWords ->
                TxType.LOAN_REPAY
            source == ke.pesatrack.app.domain.TxSource.LOAN_APP -> TxType.LOAN_DRAW
            source == ke.pesatrack.app.domain.TxSource.BANK && direction in creditWords ->
                TxType.BANK_CREDIT
            source == ke.pesatrack.app.domain.TxSource.BANK -> TxType.BANK_DEBIT
            direction in creditWords -> TxType.RECEIVED
            else -> TxType.SENT
        }
        val party = partyRegex.find(body)?.groups?.get("party")?.value
            ?.takeWhile { it != '.' && it != '\n' }
            ?.cleanedCounterparty()
            .orEmpty()
        val fee = feeRegex.find(body)?.groups?.get("fee")?.value
            ?.let(AmountParser::parseCents) ?: 0L
        return ParseResult.Success(
            buildTransaction(
                sender = sender,
                body = body,
                receivedAt = receivedAt,
                type = type,
                amountCents = amount,
                counterparty = party.ifEmpty { sender.trim() },
                feeCents = fee
            )
        )
    }

    private companion object {
        val creditWords = setOf("credited", "received", "deposited", "deposit")
        val repaymentWords = setOf("repaid", "repayment", "repaid.")
        val directionRegex = Regex(
            """(?<direction>credited|received|deposited|deposit of|debited|sent|paid|withdrawn|purchase|spent|disbursed|repaid|repayment)""",
            RegexOption.IGNORE_CASE
        )
        val partyRegex = Regex(
            """\b(?:from|to|at|by)\s+(?<party>[A-Z][A-Z0-9 &.'-]{1,60})""",
            RegexOption.IGNORE_CASE
        )
        val feeRegex = Regex(
            """(?:fee|charge|transaction cost)\s*:?[,]?\s*(?<fee>(?:Kshs?|KES)\.?\s*[\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
    }
}
