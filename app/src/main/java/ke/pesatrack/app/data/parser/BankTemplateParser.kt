package ke.pesatrack.app.data.parser

import java.util.regex.PatternSyntaxException
import ke.pesatrack.app.data.db.ParserTemplateEntity
import ke.pesatrack.app.domain.TxType

class BankTemplateParser(
    private val templates: List<ParserTemplateEntity> = BuiltInParserTemplates.all
) : MessageParser {
    override fun parse(sender: String, body: String, receivedAt: Long): ParseResult {
        val applicable = templates.filter { it.enabled }
        var invalidTemplate = false
        applicable.forEach { template ->
            try {
                if (!Regex(template.senderPattern).containsMatchIn(sender)) return@forEach
                val match = Regex(template.bodyRegex).find(body) ?: return@forEach
                val amount = group(match, template.amountGroup)
                    ?: return ParseResult.Failed("Template '${template.name}' did not capture an amount")
                val amountCents = amount.toMinorUnitsOrNull()
                    ?: return ParseResult.Failed("Template '${template.name}' captured an invalid amount")
                val balance = group(match, template.balanceGroup)?.toMinorUnitsOrNull()
                val fee = group(match, template.feeGroup)?.toMinorUnitsOrNull() ?: 0L
                val date = group(match, template.dateGroup)
                val timestamp = date?.let {
                    DateParser.parseFormatted(it, template.dateFormat, receivedAt)
                } ?: receivedAt
                val code = group(match, template.codeGroup) ?: body.codeOrNull()
                val counterparty = group(match, template.counterpartyGroup)
                    ?: group(match, template.referenceGroup)
                    ?: sender
                return ParseResult.Success(
                    ParsedTx(
                        code = code,
                        source = sourceFor(sender),
                        type = template.type,
                        amountCents = amountCents,
                        feeCents = fee,
                        balanceCents = balance,
                        counterparty = counterparty.cleanedCounterparty(),
                        reference = group(match, template.referenceGroup),
                        timestamp = timestamp,
                        rawBody = body
                    )
                )
            } catch (_: PatternSyntaxException) {
                invalidTemplate = true
            }
        }
        return ParseResult.Failed(
            if (invalidTemplate) "An enabled parser template has an invalid regular expression"
            else "No enabled bank template matched this message"
        )
    }

    private fun group(match: MatchResult, index: Int?): String? {
        if (index == null || index !in 1 until match.groupValues.size) return null
        return match.groupValues[index].trim().takeIf(String::isNotEmpty)
    }

    private fun String.toMinorUnitsOrNull(): Long? =
        try {
            AmountParser.parseCents(this)
        } catch (_: NumberFormatException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
}
