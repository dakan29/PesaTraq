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
    private val flexibleDateTimeRegex = Regex(
        """(?<date>\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{4}-\d{1,2}-\d{1,2})\s+(?:at\s+)?(?<time>\d{1,2}:\d{2}(?::\d{2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val flexibleDateOnlyRegex = Regex(
        """(?:\bon\s+|\b(?:transaction\s+)?date(?:\s+of\s+transaction)?\s*[:=]?\s*)(?<date>\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{1,2}[- ]?[A-Z]{3}[- ]\d{4}|\d{4}-\d{1,2}-\d{1,2})""",
        RegexOption.IGNORE_CASE
    )
    private val flexibleDateTimePatterns = listOf(
        "d/M/uuuu H:mm:ss",
        "d/M/uuuu H:mm",
        "d/M/yy H:mm:ss",
        "d/M/yy H:mm",
        "d-M-uuuu H:mm:ss",
        "d-M-uuuu H:mm",
        "d-M-yy H:mm:ss",
        "d-M-yy H:mm",
        "uuuu-MM-dd H:mm:ss",
        "uuuu-MM-dd H:mm"
    )
    private val flexibleDateOnlyPatterns = listOf(
        "d/M/uuuu",
        "d/M/yy",
        "d-M-uuuu",
        "d-M-yy",
        "d-MMM-uuuu",
        "d MMM uuuu",
        "uuuu-MM-dd"
    )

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

    fun parseFromMessage(body: String, fallbackMillis: Long): Long {
        val standardDateTime = standardDateTimeRegex.find(body)
        if (standardDateTime != null) {
            return parse(standardDateTime.groupValues[1], standardDateTime.groupValues[2], fallbackMillis)
        }
        val match = flexibleDateTimeRegex.find(body)
        if (match != null) {
            val value = "${match.groups["date"]?.value} ${match.groups["time"]?.value}"
            for (pattern in flexibleDateTimePatterns) {
                try {
                    val local = LocalDateTime.parse(value, DateTimeFormatter.ofPattern(pattern, Locale.US))
                    return local.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                } catch (_: DateTimeParseException) {
                    continue
                }
            }
        }
        val dateMatch = flexibleDateOnlyRegex.find(body) ?: return fallbackMillis
        val dateText = dateMatch.groups["date"]?.value ?: return fallbackMillis
        for (pattern in flexibleDateOnlyPatterns) {
            try {
                val formatter = DateTimeFormatterBuilder()
                    .parseCaseInsensitive()
                    .appendPattern(pattern)
                    .toFormatter(Locale.US)
                val date = LocalDate.parse(dateText, formatter)
                val time = Instant.ofEpochMilli(fallbackMillis)
                    .atZone(ZoneId.systemDefault()).toLocalTime()
                return date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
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

    private val standardDateTimeRegex = Regex(
        """(\d{1,2}/\d{1,2}/\d{2,4})\s+at\s+(\d{1,2}:\d{2}\s?[AP]M)""",
        RegexOption.IGNORE_CASE
    )
}
