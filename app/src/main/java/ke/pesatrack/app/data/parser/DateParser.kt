package ke.pesatrack.app.data.parser

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.ChronoField
import java.time.format.SignStyle
import java.util.Locale

object DateParser {
    private val twoDigitYear = dateFormatter(twoDigit = true)
    private val fourDigitYear = dateFormatter(twoDigit = false)

    fun parse(date: String, time: String, fallbackMillis: Long): Long {
        val normalizedTime = time.uppercase(Locale.US)
            .replace(Regex("(\\d{1,2}:\\d{2})([AP]M)"), "$1 $2")
            .replace(Regex("\\s+"), " ")
            .trim()
        for (formatter in listOf(twoDigitYear, fourDigitYear)) {
            try {
                val local = LocalDateTime.parse("$date $normalizedTime", formatter)
                return local.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            } catch (_: DateTimeParseException) {
                continue
            }
        }
        return fallbackMillis
    }

    fun parseFormatted(value: String, pattern: String?, fallbackMillis: Long): Long {
        if (pattern.isNullOrBlank()) return fallbackMillis
        return try {
            val date = LocalDate.parse(value.trim(), DateTimeFormatter.ofPattern(pattern, Locale.US))
            val fallbackTime = Instant.ofEpochMilli(fallbackMillis)
                .atZone(ZoneId.systemDefault()).toLocalTime()
            date.atTime(fallbackTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (_: IllegalArgumentException) {
            fallbackMillis
        } catch (_: DateTimeParseException) {
            fallbackMillis
        }
    }

    private fun dateFormatter(twoDigit: Boolean): DateTimeFormatter =
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendValue(ChronoField.DAY_OF_MONTH, 1, 2, SignStyle.NOT_NEGATIVE)
            .appendLiteral('/')
            .appendValue(ChronoField.MONTH_OF_YEAR, 1, 2, SignStyle.NOT_NEGATIVE)
            .appendLiteral('/')
            .apply {
                if (twoDigit) appendValueReduced(ChronoField.YEAR, 2, 2, 2000)
                else appendValue(ChronoField.YEAR, 4)
            }
            .appendPattern(" h:mm a")
            .toFormatter(Locale.US)
            .withResolverStyle(ResolverStyle.STRICT)
}
