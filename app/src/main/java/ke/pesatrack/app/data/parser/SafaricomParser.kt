package ke.pesatrack.app.data.parser

import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType

/**
 * Handles airtime and data-bundle alerts sent by Safaricom itself. M-PESA purchase
 * confirmations are already handled by [MpesaParser]; this parser makes sure direct
 * Safaricom messages are tracked under Airtime and Data (category 7).
 *
 * Safaricom also sends recharge confirmations that duplicate the M-PESA payment, plus a
 * lot of promotions that mention a shilling amount ("Spend Ksh 8.80 more on SMS"). Those
 * are ignored explicitly so the generic parser can never turn an advert into an expense.
 */
class SafaricomParser : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        if (!sender.contains("SAFARICOM", ignoreCase = true)) {
            return ParseResult.Failed("Sender is not Safaricom")
        }
        if (fibreRegex.containsMatchIn(body)) {
            return ParseResult.Ignored("Safaricom Home fibre message")
        }
        if (!purchaseRegex.containsMatchIn(body) || !airtimeOrDataRegex.containsMatchIn(body)) {
            return ParseResult.Ignored("Safaricom notification or promotion, not a purchase")
        }
        val amountText = amountRegex.find(body)?.groupValues?.get(1)
            ?: return ParseResult.Failed("Airtime or data amount was not found")
        val amount = try {
            AmountParser.parseCents(amountText)
        } catch (_: NumberFormatException) {
            return ParseResult.Failed("Airtime or data amount is invalid")
        } catch (_: ArithmeticException) {
            return ParseResult.Failed("Airtime or data amount is outside the supported range")
        }
        val isData = dataRegex.containsMatchIn(body)
        return ParseResult.Success(
            buildTransaction(
                sender = sender,
                body = body,
                receivedAt = receivedAt,
                type = TxType.AIRTIME,
                amountCents = amount,
                counterparty = if (isData) "Safaricom Data" else "Safaricom Airtime",
                suggestedCategoryId = AIRTIME_AND_DATA_CATEGORY,
                source = TxSource.OTHER
            )
        )
    }

    private companion object {
        const val AIRTIME_AND_DATA_CATEGORY = 7L
        val purchaseRegex = Regex(
            """(?:you\s+have\s+(?:successfully\s+)?(?:bought|purchased|topped\s+up|recharged)""" +
                """|you\s+(?:bought|purchased|topped\s+up|recharged)""" +
                """|has\s+been\s+(?:successfully\s+)?(?:recharged|topped\s+up|loaded)""" +
                """|successfully\s+(?:bought|purchased|recharged|topped\s+up)""" +
                """|thank\s+you\s+for\s+(?:buying|purchasing|topping\s+up)""" +
                """|umefanikiwa|umenunua|umepokea)""",
            RegexOption.IGNORE_CASE
        )
        val airtimeOrDataRegex = Regex(
            """\b(?:airtime|data|bundle|\d+(?:\.\d+)?\s*(?:GB|MB|GIGABYTES?|MEGABYTES?))\b""",
            RegexOption.IGNORE_CASE
        )
        val dataRegex = Regex(
            """\b(?:data|bundle|\d+(?:\.\d+)?\s*(?:GB|MB|GIGABYTES?|MEGABYTES?))\b""",
            RegexOption.IGNORE_CASE
        )
        val fibreRegex = Regex(
            """\b(?:fibre|fiber|home\s+internet|home\s+fibre|safaricom\s+home)\b""",
            RegexOption.IGNORE_CASE
        )
    }
}
