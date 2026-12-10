package ke.pesatrack.app.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class CalendarDateRange(
    val startInclusiveMillis: Long,
    val endExclusiveMillis: Long
)

object CalendarDateRanges {
    fun month(month: YearMonth, zone: ZoneId = ZoneId.systemDefault()): CalendarDateRange =
        CalendarDateRange(
            startInclusiveMillis = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            endExclusiveMillis = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        )

    fun inclusiveDates(
        startDate: LocalDate,
        endDate: LocalDate,
        zone: ZoneId = ZoneId.systemDefault()
    ): CalendarDateRange {
        require(!startDate.isAfter(endDate)) { "Start date must not be after end date" }
        return CalendarDateRange(
            startInclusiveMillis = startDate.atStartOfDay(zone).toInstant().toEpochMilli(),
            endExclusiveMillis = endDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        )
    }
}
