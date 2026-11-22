package ke.pesatrack.app.data.parser

import java.math.BigDecimal
import java.math.RoundingMode

object AmountParser {
    private val amountPattern = Regex(
        "(?:Kshs?|KES)\\.?\\s*([\\d,]+(?:\\.\\d{1,2})?)",
        RegexOption.IGNORE_CASE
    )

    fun parseCents(value: String): Long {
        val numericValue = value.trim()
            .replaceFirst(Regex("""(?i)^(?:Kshs?|KES)\.?\s*"""), "")
            .replace(",", "")
        val amount = numericValue.toBigDecimal()
        return amount.setScale(2, RoundingMode.UNNECESSARY)
            .movePointRight(2)
            .longValueExact()
    }

    fun findCents(text: String): Long? =
        amountPattern.find(text)?.groupValues?.get(1)?.let(::parseCents)
}
