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
        val originalCode = groups.value("originalCode")
        // A Fuliza message reports the outstanding loan, not the M-PESA wallet balance.
        // Keeping the two separate stops a loan from looking like available cash.
        // Fuliza alerts carry only the repayment due date, so using the message date as the
        // transaction time would date every draw wrongly. Keep the true received time instead.
        val isFuliza = type == TxType.FULIZA_DRAW || type == TxType.FULIZA_REPAY
        return ParseResult.Success(
            tx.copy(
                originalCode = originalCode,
                timestamp = if (isFuliza) receivedAt else tx.timestamp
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
        const val CODE = """\b(?<code>[A-Z0-9]{10,11})\s+Confirmed\.?\s*"""
        const val DATE_TIME = """(?<date>$DATE)\s+at\s+(?<time>$TIME)"""

        val patterns = listOf(
            TxType.RECEIVED to Regex(
                """${CODE}You have received (?<amount>$AMOUNT) from (?<counterparty>.+?)\s+on $DATE_TIME""",
                RegexOption.IGNORE_CASE
            ),
            // Till-to-till transfers can say "sent to ... TILL ..." or "transferred to ..."
            // instead of the classic "paid to <merchant>" wording. Match them before the
            // generic paybill/sent patterns so they stay in the TILL bucket.
            TxType.TILL to Regex(
                """$CODE(?<amount>$AMOUNT)\s+(?:paid|sent|transferred)\s+to\s+(?<counterparty>.+?(?:\btill\b|\bbuy\s+goods\b).+?)\.?\s+on $DATE_TIME""",
                RegexOption.IGNORE_CASE
            ),
            TxType.TILL to Regex(
                """$CODE(?<amount>$AMOUNT)\s+(?:paid|sent|transferred)\s+to\s+(?:TILL\s*)?(?<reference>\d{4,8})\s*[-–]?\s*(?<counterparty>.*?)\.?\s+on $DATE_TIME""",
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
                """(?:$CODE)?Fuliza(?:\s+M-PESA)?\s+amount\s+is\s+(?<amount>$AMOUNT)(?:\.?\s+(?:Access fee|Interest|Fee|Service fee)\s+charged\s+(?<fee>$AMOUNT))?(?:\.?\s+Total\s+Fuliza(?:\s+M-PESA)?\s+outstanding\s+amount\s+is\s+$AMOUNT)?(?:\.?\s+due\s+on\s+(?<dueDate>$DATE))?""",
                RegexOption.IGNORE_CASE
            ),
            TxType.FULIZA_DRAW to Regex(
                """(?:$CODE)?You have (?:drawn|received)\s+(?<amount>$AMOUNT)\s+from\s+Fuliza(?:\s+M-PESA)?""",
                RegexOption.IGNORE_CASE
            ),
            TxType.FULIZA_REPAY to Regex(
                """(?:$CODE)?(?<amount>$AMOUNT)\s+(?:from your M-PESA\s+)?(?:has been|was|is)\s+(?:used|deducted)\s+to\s+(?:fully |partially )?(?:pay|repay)\s+(?:your|the)?\s*(?:outstanding\s+)?Fuliza""",
                RegexOption.IGNORE_CASE
            ),
            TxType.FULIZA_REPAY to Regex(
                """(?:$CODE)?Fuliza(?:\s+M-PESA)?\s+repayment\s+of\s+(?<amount>$AMOUNT)""",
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
