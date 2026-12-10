package ke.pesatrack.app.data.parser

import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType

/**
 * Kenya Power prepaid token and meter recharge alerts. The common prepaid format is a
 * bare `Mtr`/`Token`/`Date`/`Amt` block without a `Ksh` prefix, so it needs its own
 * parsing rather than the generic amount matcher. Tokens are stored as Utilities
 * expenses; outage and billing notices are ignored.
 */
class KenyaPowerParser : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        if (!looksLikeKenyaPower(sender, body)) {
            return ParseResult.Failed("Sender is not Kenya Power")
        }
        val token = tokenRegex.find(body)?.groups?.get("token")?.value
            ?.replace(Regex("[\\s-]+"), "")
        val labeledAmount = labeledAmountRegex.find(body)?.groups?.get("amt")?.value
        if (token != null && labeledAmount != null) {
            val amount = parseCentsOrNull(labeledAmount)
                ?: return ParseResult.Failed("Kenya Power amount is invalid")
            return ParseResult.Success(
                buildTransaction(
                    sender = sender,
                    body = body,
                    receivedAt = compactTimestamp(body) ?: receivedAt,
                    type = TxType.PAYBILL,
                    amountCents = amount,
                    counterparty = "Kenya Power",
                    reference = token,
                    suggestedCategoryId = UTILITIES_CATEGORY,
                    source = TxSource.OTHER
                )
            )
        }
        // Other purchase wording still carries a labelled shilling amount.
        if (purchaseRegex.containsMatchIn(body) && electricityRegex.containsMatchIn(body)) {
            val amountText = amountRegex.find(body)?.groupValues?.get(1)
            val amount = amountText?.let(::parseCentsOrNull)
            if (amount != null) {
                return ParseResult.Success(
                    buildTransaction(
                        sender = sender,
                        body = body,
                        receivedAt = receivedAt,
                        type = TxType.PAYBILL,
                        amountCents = amount,
                        counterparty = "Kenya Power",
                        reference = token,
                        suggestedCategoryId = UTILITIES_CATEGORY,
                        source = TxSource.OTHER
                    )
                )
            }
        }
        return ParseResult.Ignored("Kenya Power notification without a purchase amount")
    }

    private fun looksLikeKenyaPower(sender: String, body: String): Boolean {
        val compactSender = sender.uppercase().replace(Regex("[^A-Z0-9]"), "")
        return compactSender.contains("KENYAPOWER") ||
            compactSender.contains("KPLC") ||
            body.trimStart().startsWith("Kenya Power", ignoreCase = true)
    }

    private fun compactTimestamp(body: String): Long? {
        val match = compactDateRegex.find(body) ?: return null
        val groups = match.groups
        return try {
            LocalDateTime.of(
                groups["year"]!!.value.toInt(),
                groups["month"]!!.value.toInt(),
                groups["day"]!!.value.toInt(),
                groups["hour"]!!.value.toInt(),
                groups["minute"]!!.value.toInt()
            ).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: DateTimeException) {
            null
        } catch (_: NullPointerException) {
            null
        }
    }

    private fun parseCentsOrNull(value: String): Long? = try {
        AmountParser.parseCents(value)
    } catch (_: NumberFormatException) {
        null
    } catch (_: ArithmeticException) {
        null
    }

    private companion object {
        const val UTILITIES_CATEGORY = 5L
        val purchaseRegex = Regex(
            """(?:you\s+have\s+(?:bought|purchased)""" +
                """|you\s+(?:bought|purchased)""" +
                """|has\s+been\s+(?:successfully\s+)?(?:credited|loaded|recharged|topped\s+up)""" +
                """|successfully\s+(?:recharged|loaded|bought|purchased|topped\s+up)""" +
                """|thank\s+you\s+for\s+(?:buying|purchasing)""" +
                """|umepokea|umenunua|umefanikiwa|imewekwa)""",
            RegexOption.IGNORE_CASE
        )
        val electricityRegex = Regex(
            """\b(?:electricity|umeme|token|prepaid|meter|recharge|power)\b""",
            RegexOption.IGNORE_CASE
        )
        val tokenRegex = Regex(
            """\btokens?\b(?:\s+(?:is|number|no\.?|yako))?\s*[:=-]?\s*(?<token>\d[\d\s-]{15,29}\d)""",
            RegexOption.IGNORE_CASE
        )
        val labeledAmountRegex = Regex(
            """\b(?:Amt|Amount)\s*:\s*(?<amt>[\d,]+(?:\.\d{1,2})?)""",
            RegexOption.IGNORE_CASE
        )
        val compactDateRegex = Regex(
            """\bDate\s*:\s*(?<year>\d{4})(?<month>\d{2})(?<day>\d{2})\s+(?<hour>\d{2}):(?<minute>\d{2})""",
            RegexOption.IGNORE_CASE
        )
    }
}
