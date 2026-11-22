package ke.pesatrack.app.data.parser

import ke.pesatrack.app.domain.TxType

class MpesaParser : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        if (!sender.contains("MPESA", ignoreCase = true) &&
            !sender.contains("M-PESA", ignoreCase = true) &&
            !body.contains("M-PESA balance", ignoreCase = true)
        ) return ParseResult.Failed("Sender is not identified as M-Pesa")

        val match = patterns.firstNotNullOfOrNull { (type, regex) ->
            regex.find(body)?.let { type to it }
        } ?: return ParseResult.Failed("Message does not match a supported M-Pesa format")

        val (type, groups) = match
        val amount = groups.amount() ?: return ParseResult.Failed("Transaction amount is missing or invalid")
        val counterparty = groups.value("counterparty").orEmpty()
        val reference = groups.value("reference")
            ?: counterparty.phoneReference()
        val cleanedName = counterparty.cleanedCounterparty()
        val tx = buildTransaction(
            sender = sender,
            body = body,
            receivedAt = receivedAt,
            type = type,
            amountCents = amount,
            counterparty = cleanedName.ifEmpty { defaultCounterparty(type) },
            reference = reference,
            feeCents = groups.value("fee")?.let(AmountParser::parseCents) ?: feeCents(body),
            fulizaDueDate = groups.value("dueDate")?.let {
                DateParser.parseFormatted(it, dateFormatFor(it), receivedAt)
            }
        )
        val outstanding = groups.value("outstanding")?.let(AmountParser::parseCents)
        val originalCode = groups.value("originalCode")
        return ParseResult.Success(
            tx.copy(
                balanceCents = outstanding ?: tx.balanceCents,
                originalCode = originalCode
            )
        )
    }

    private fun feeCents(body: String): Long =
        feeRegex.find(body)?.groups?.get("fee")?.value?.let(AmountParser::parseCents) ?: 0L

    private fun defaultCounterparty(type: TxType): String = when (type) {
        TxType.AIRTIME -> "Airtime"
        TxType.FULIZA_DRAW, TxType.FULIZA_REPAY -> "Fuliza"
        TxType.REVERSAL -> "Refund"
        else -> "M-Pesa"
    }

    private fun dateFormatFor(date: String): String =
        if (date.substringAfterLast('/').length == 2) "d/M/yy" else "d/M/yyyy"

    private fun MatchResult.amount(): Long? =
        value("amount")?.let(AmountParser::parseCents)

    private fun MatchResult.value(name: String): String? =
        namedGroup(name)?.trim()?.takeIf(String::isNotEmpty)

    private companion object {
        const val AMOUNT = """(?:Kshs?|KES)\.?\s*[\d,]+(?:\.\d{1,2})?"""
        const val DATE = """\d{1,2}/\d{1,2}/\d{2,4}"""
        const val TIME = """\d{1,2}:\d{2}\s?[AP]M"""
        const val CODE = """(?<code>[A-Z0-9]{10,11})\s+Confirmed\.?\s+"""
        const val DATE_TIME = """(?<date>$DATE)\s+at\s+(?<time>$TIME)"""

        val patterns = listOf(
            TxType.RECEIVED to Regex(
                """${CODE}You have received (?<amount>$AMOUNT) from (?<counterparty>.+?)\s+on $DATE_TIME""",
                RegexOption.IGNORE_CASE
            ),
            TxType.PAYBILL to Regex(
                """$CODE(?<amount>$AMOUNT) sent to (?<counterparty>.+?)\s+for account (?<reference>\S+)\s+on $DATE_TIME""",
                RegexOption.IGNORE_CASE
            ),
            TxType.TILL to Regex(
                """$CODE(?<amount>$AMOUNT) paid to (?<counterparty>.+?)\.?\s+on $DATE_TIME""",
                RegexOption.IGNORE_CASE
            ),
            TxType.WITHDRAWAL to Regex(
                """${CODE}on $DATE_TIME\s+Withdraw (?<amount>$AMOUNT) from (?<reference>\S+)\s+-\s+(?<counterparty>.+?)\s+New""",
                RegexOption.IGNORE_CASE
            ),
            TxType.DEPOSIT to Regex(
                """${CODE}On $DATE_TIME\s+Give (?<amount>$AMOUNT) cash to (?<counterparty>.+?)\s+New""",
                RegexOption.IGNORE_CASE
            ),
            TxType.AIRTIME to Regex(
                """${CODE}You bought (?<amount>$AMOUNT) of airtime on $DATE_TIME""",
                RegexOption.IGNORE_CASE
            ),
            TxType.FULIZA_DRAW to Regex(
                """${CODE}Fuliza M-PESA amount is (?<amount>$AMOUNT)\.?\s+(?:Access fee|Interest) charged (?<fee>$AMOUNT)\.?\s+Total Fuliza M-PESA outstanding amount is (?<outstanding>$AMOUNT)\s+due on (?<dueDate>$DATE)""",
                RegexOption.IGNORE_CASE
            ),
            TxType.FULIZA_REPAY to Regex(
                """$CODE(?<amount>$AMOUNT) from your M-PESA has been used to (?:fully |partially )?pay your outstanding Fuliza M-PESA""",
                RegexOption.IGNORE_CASE
            ),
            TxType.REVERSAL to Regex(
                """${CODE}Reversal of transaction (?<originalCode>[A-Z0-9]{10,11}).*?on $DATE_TIME.*?(?<amount>$AMOUNT) is credited""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            ),
            TxType.SENT to Regex(
                """$CODE(?<amount>$AMOUNT) sent to (?<counterparty>.+?)\s+on $DATE_TIME""",
                RegexOption.IGNORE_CASE
            )
        )
        val feeRegex = Regex(
            """Transaction cost,?\s*(?<fee>(?:Kshs?|KES)\.?\s*[\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
    }
}
