package ke.pesatrack.app.data.parser

import java.math.BigDecimal
import java.math.RoundingMode

object AmountParser {
    private val amountPattern = Regex(
        "(?:Kshs?|KES)\\.?\\s*([\\d,]+(?:\\.\\d{1,2})?)",
        RegexOption.IGNORE_CASE
    )

    private val leadingCurrencyRegex = Regex(
        """^(?:Kshs?|KES|USD|ZAR|EUR|GBP|\$|£|€)\.?\s*""",
        RegexOption.IGNORE_CASE
    )

    private val numericSeparators = Regex("""[\s,\u00A0]""")

    fun parseCents(value: String): Long {
        val numericValue = value.trim()
            .replaceFirst(leadingCurrencyRegex, "")
            .replace(numericSeparators, "")
        val amount = numericValue.toBigDecimal()
        return amount.setScale(2, RoundingMode.UNNECESSARY)
            .movePointRight(2)
            .longValueExact()
    }

    fun findCents(text: String): Long? =
        amountPattern.find(text)?.groupValues?.get(1)?.let(::parseCents)
}
