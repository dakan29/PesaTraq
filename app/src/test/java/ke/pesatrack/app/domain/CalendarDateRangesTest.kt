package ke.pesatrack.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarDateRangesTest {
    private val zone = ZoneId.of("Africa/Nairobi")

    @Test
    fun monthRangeCoversTheWholeCalendarMonth() {
        val range = CalendarDateRanges.month(YearMonth.of(2026, 11), zone)

        assertEquals(Instant.parse("2026-10-31T21:00:00Z").toEpochMilli(), range.startInclusiveMillis)
        assertEquals(Instant.parse("2026-11-30T21:00:00Z").toEpochMilli(), range.endExclusiveMillis)
    }

    @Test
    fun customDateRangeIncludesBothSelectedCalendarDates() {
        val range = CalendarDateRanges.inclusiveDates(
            LocalDate.of(2026, 10, 25),
            LocalDate.of(2026, 11, 3),
            zone
        )

        assertEquals(Instant.parse("2026-10-24T21:00:00Z").toEpochMilli(), range.startInclusiveMillis)
        assertEquals(Instant.parse("2026-11-03T21:00:00Z").toEpochMilli(), range.endExclusiveMillis)
    }

    @Test
    fun customRangeRejectsDatesInReverseOrder() {
        assertTrue(
            runCatching {
                CalendarDateRanges.inclusiveDates(
                    LocalDate.of(2026, 11, 3),
                    LocalDate.of(2026, 10, 25),
                    zone
                )
            }.isFailure
        )
    }
}
