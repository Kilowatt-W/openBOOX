package org.openboox.app.statistics

import org.openboox.app.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

internal enum class StatisticsPeriod(val title: Int) {
    DAY(R.string.stats_today), WEEK(R.string.stats_week), MONTH(R.string.stats_month),
    YEAR(R.string.stats_year), ALL(R.string.stats_all),
}

internal data class StatisticsSelection(val period: StatisticsPeriod, val anchor: LocalDate) {
    fun window(): StatisticsWindow = when (period) {
        StatisticsPeriod.DAY -> StatisticsWindow(anchor, anchor.plusDays(1))
        StatisticsPeriod.WEEK -> {
            val monday = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            StatisticsWindow(monday, monday.plusWeeks(1))
        }
        StatisticsPeriod.MONTH -> StatisticsWindow(anchor.withDayOfMonth(1), anchor.withDayOfMonth(1).plusMonths(1))
        StatisticsPeriod.YEAR -> StatisticsWindow(anchor.withDayOfYear(1), anchor.withDayOfYear(1).plusYears(1))
        StatisticsPeriod.ALL -> StatisticsWindow(null, anchor.plusDays(1))
    }

    fun shift(amount: Long): StatisticsSelection = copy(anchor = when (period) {
        StatisticsPeriod.DAY -> anchor.plusDays(amount)
        StatisticsPeriod.WEEK -> anchor.plusWeeks(amount)
        StatisticsPeriod.MONTH -> anchor.plusMonths(amount)
        StatisticsPeriod.YEAR -> anchor.plusYears(amount)
        StatisticsPeriod.ALL -> anchor
    })
}

internal data class StatisticsWindow(val start: LocalDate?, val end: LocalDate) {
    fun includes(day: LocalDate): Boolean = (start == null || day >= start) && day < end
    fun startMillis(zone: ZoneId): Long = start?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: 0L
    fun endMillis(zone: ZoneId): Long = end.atStartOfDay(zone).toInstant().toEpochMilli()
}

internal data class ReadingEvent(
    val book: String,
    val time: Long,
    val kind: Kind,
    val duration: Long = 0,
    val page: Int? = null,
    val totalPages: Int = 0,
) {
    enum class Kind { PAGE, ANNOTATION, FINISHED }
}

internal data class ReaderAppTime(val day: LocalDate, val label: Int, val millis: Long)

internal data class DailyReading(val day: LocalDate, val millis: Long, val pages: Int)

internal data class ReadingStatistics(
    val readerAvailable: Boolean,
    val appUsageAllowed: Boolean,
    val readingMillis: Long,
    val booksRead: Int,
    val booksFinished: Int,
    val pages: Int,
    val annotations: Int,
    val longestStreak: Int,
    val days: List<DailyReading>,
    val appTime: Map<Int, Long>,
) {
    companion object {
        const val MAX_RECORD_DURATION = 24 * 60 * 60 * 1000L

        fun calculate(
            source: List<ReadingEvent>?,
            completions: List<ReadingEvent>,
            usage: List<ReaderAppTime>,
            usageAllowed: Boolean,
            window: StatisticsWindow,
            now: Long,
            zone: ZoneId,
        ): ReadingStatistics {
            val begin = window.startMillis(zone)
            val end = minOf(now, window.endMillis(zone))
            fun day(time: Long): LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
            val days = sortedMapOf<LocalDate, DayTotals>()
            val read = mutableSetOf<String>()
            val finished = mutableSetOf<String>()
            var annotations = 0
            for (event in source.orEmpty().distinct()) {
                when (event.kind) {
                    ReadingEvent.Kind.ANNOTATION -> if (event.time in begin until end) annotations++
                    ReadingEvent.Kind.FINISHED -> if (event.time in begin until end) finished.add(event.book)
                    ReadingEvent.Kind.PAGE -> {
                        if (event.page != null && event.time in begin until end) {
                            days.getOrPut(day(event.time), ::DayTotals).pages.add(Page(event.book, event.page, event.totalPages))
                            read.add(event.book)
                        }
                        var start = maxOf(event.time, begin)
                        val stop = minOf(event.time + event.duration.coerceIn(0L, MAX_RECORD_DURATION), end)
                        while (start < stop) {
                            val date = day(start)
                            val next = minOf(date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), stop)
                            days.getOrPut(date, ::DayTotals).millis += next - start
                            read.add(event.book)
                            start = next
                        }
                    }
                }
            }
            for (completion in completions) {
                if (completion.time in begin until end) finished.add(completion.book)
            }
            val recorded = days.map { (date, stats) -> DailyReading(date, stats.millis, stats.pages.size) }
            val apps = usage.filter { window.includes(it.day) }
                .groupBy(ReaderAppTime::label).mapValues { (_, rows) -> rows.sumOf(ReaderAppTime::millis) }
            var previous: LocalDate? = null
            var streak = 0
            var longest = 0
            for (entry in recorded) {
                streak = if (previous?.plusDays(1) == entry.day) streak + 1 else 1
                longest = maxOf(longest, streak)
                previous = entry.day
            }
            return ReadingStatistics(source != null, usageAllowed, recorded.sumOf(DailyReading::millis), read.size,
                finished.size, recorded.sumOf(DailyReading::pages), annotations, longest, recorded, apps)
        }
    }
}

private data class Page(val book: String, val page: Int, val totalPages: Int)
private class DayTotals(var millis: Long = 0, val pages: MutableSet<Page> = mutableSetOf())
