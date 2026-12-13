package ke.pesatrack.app.data.parser

import ke.pesatrack.app.domain.TxType

class AirtelParser : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        if (!sender.contains("AIRTEL", ignoreCase = true) &&
            !body.contains("Airtel Money", ignoreCase = true)
        ) return ParseResult.Failed("Sender is not identified as Airtel Money")

        val match = formats.firstNotNullOfOrNull { (type, regex) ->
            regex.find(body)?.let { type to it }
        } ?: return ParseResult.Failed("Message does not match a supported Airtel Money format")
        val (type, groups) = match
        val amountText = groups.namedGroup("amount")
            ?: return ParseResult.Failed("Transaction amount is missing")
        val counterparty = groups.namedGroup("counterparty").orEmpty()
        val tx = buildTransaction(
            sender = sender,
            body = body,
            receivedAt = receivedAt,
            type = type,
            amountCents = AmountParser.parseCents(amountText),
            counterparty = counterparty.ifEmpty { if (type == TxType.AIRTIME) "Airtime" else "Airtel Money" },
            reference = groups.namedGroup("reference") ?: counterparty.phoneReference(),
            feeCents = feeRegex.find(body)?.groups?.get("fee")?.value
                ?.let(AmountParser::parseCents) ?: 0L
        )
        return ParseResult.Success(tx)
    }

    private companion object {
        const val AMOUNT = """(?:Kshs?|KES)\.?\s*[\d,]+(?:\.\d{1,2})?"""
        const val DATE = """(?<date>\d{1,2}/\d{1,2}/\d{2,4})\s+at\s+(?<time>\d{1,2}:\d{2}\s?[AP]M)"""
        const val ID = """(?:(?:Transaction\s+ID|Txn)\s*:?\s*)?(?<code>[A-Z0-9]{10})"""

        val feeRegex = Regex(
            """(?:fee|charge)\s*:?\s*(?<fee>(?:Kshs?|KES)\.?\s*[\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )

        val formats = listOf(
            TxType.RECEIVED to Regex(
                """$ID.*?received (?<amount>$AMOUNT) from (?<counterparty>.+?)\s+on $DATE""",
                RegexOption.IGNORE_CASE
            ),
            TxType.SENT to Regex(
                """$ID.*?(?:sent|transferred) (?<amount>$AMOUNT) to (?<counterparty>.+?)\s+on $DATE""",
                RegexOption.IGNORE_CASE
            ),
            TxType.PAYBILL to Regex(
                """$ID.*?paid (?<amount>$AMOUNT) to (?<counterparty>.+?)\s+on $DATE""",
                RegexOption.IGNORE_CASE
            ),
            TxType.WITHDRAWAL to Regex(
                """$ID.*?withdrawn (?<amount>$AMOUNT) at (?<counterparty>.+?)\s+on $DATE""",
                RegexOption.IGNORE_CASE
            ),
            TxType.WITHDRAWAL to Regex(
                """$ID.*?(?<amount>$AMOUNT) withdrawn at (?<counterparty>.+?)\s+on $DATE""",
                RegexOption.IGNORE_CASE
            ),
            TxType.AIRTIME to Regex(
                """$ID.*?(?:bought|purchased) (?<amount>$AMOUNT) airtime\s+on $DATE""",
                RegexOption.IGNORE_CASE
            )
        )
    }
}
