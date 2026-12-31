package org.openboox.app.statistics

import android.content.Context
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.openboox.app.R
import org.openboox.app.action
import org.openboox.app.dp
import org.openboox.app.label
import org.openboox.app.library.Book
import org.openboox.app.library.ReadingState
import org.openboox.app.options
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

internal class StatisticsPane(
    private val context: Context,
    initial: StatisticsSelection,
    private val onSelection: (StatisticsSelection) -> Unit,
    private val openUsageAccess: () -> Unit,
) {
    val root: View = LayoutInflater.from(context).inflate(R.layout.statistics_pane, null)
    private val selector = root.findViewById<LinearLayout>(R.id.stats_selector)
    private val range = root.findViewById<TextView>(R.id.stats_range)
    private val metricContent = root.findViewById<LinearLayout>(R.id.stats_metrics)
    private val libraryContent = root.findViewById<LinearLayout>(R.id.stats_library)
    private val previous = root.findViewById<Button>(R.id.stats_previous)
    private val next = root.findViewById<Button>(R.id.stats_next)
    private val numbers = java.text.NumberFormat.getIntegerInstance()
    private val shortDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    private val dayLabel = DateTimeFormatter.ofPattern("dd.MM.", Locale.getDefault())
    private val monthLabel = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
    private var selection = initial

    init {
        selector.addView(context.options(StatisticsPeriod.entries.map { context.getString(it.title) }, initial.period.ordinal) {
            val period = StatisticsPeriod.entries[it]
            if (selection.period != period) onSelection(StatisticsSelection(period, LocalDate.now()))
        }.apply { contentDescription = context.getString(R.string.stats_period) })
        previous.setOnClickListener { onSelection(selection.shift(-1)) }
        next.setOnClickListener { onSelection(selection.shift(1)) }
    }

    fun showLoading(value: StatisticsSelection) {
        selection = value
        val window = value.window()
        val today = LocalDate.now()
        range.text = when (value.period) {
            StatisticsPeriod.ALL -> context.getString(R.string.stats_all)
            StatisticsPeriod.DAY -> window.start?.format(shortDate).orEmpty()
            else -> context.getString(R.string.stats_date_range, window.start?.format(shortDate),
                window.end.minusDays(1).format(shortDate))
        }
        previous.isEnabled = window.start != null && window.start > LocalDate.of(1970, 1, 1)
        next.isEnabled = window.start != null && !window.includes(today)
        metricContent.removeAllViews()
        metricContent.addView(context.label(context.getString(R.string.stats_loading)))
    }

    fun showLibrary(books: List<Book>) {
        val states = books.groupingBy(Book::state).eachCount()
        libraryContent.removeAllViews()
        libraryContent.addView(heading(R.string.nav_library))
        libraryContent.addView(metric(R.string.stats_library_total, books.size))
        libraryContent.addView(metric(R.string.filter_new, states[ReadingState.NEW] ?: 0))
        libraryContent.addView(metric(R.string.filter_reading, states[ReadingState.READING] ?: 0))
        libraryContent.addView(metric(R.string.filter_finished, states[ReadingState.FINISHED] ?: 0))
    }

    fun showResult(stats: ReadingStatistics?) {
        metricContent.removeAllViews()
        if (stats == null) {
            metricContent.addView(context.label(context.getString(R.string.stats_error)))
            return
        }
        metricContent.addView(heading(R.string.stats_boox))
        if (stats.readerAvailable) {
            metricContent.addView(metric(R.string.stats_read_time, duration(stats.readingMillis)))
            metricContent.addView(metric(R.string.stats_pages, stats.pages))
            metricContent.addView(metric(R.string.stats_books_read, stats.booksRead))
        } else {
            metricContent.addView(context.label(context.getString(R.string.stats_boox_unavailable)))
        }
        metricContent.addView(metric(R.string.stats_books_finished, stats.booksFinished))
        if (stats.readerAvailable) {
            metricContent.addView(metric(R.string.stats_annotations, stats.annotations))
            metricContent.addView(metric(R.string.stats_days_read, stats.days.size))
        }
        if (stats.days.isNotEmpty()) {
            metricContent.addView(metric(R.string.stats_daily_average, duration(stats.readingMillis / stats.days.size)))
            metricContent.addView(metric(R.string.stats_streak, stats.longestStreak))
            stats.days.maxByOrNull(DailyReading::millis)?.takeIf { it.millis > 0 }?.let {
                metricContent.addView(metric(R.string.stats_best_day, context.getString(R.string.stats_best_value,
                    it.day.format(shortDate), duration(it.millis))))
            }
            if (selection.period != StatisticsPeriod.DAY) showChart(stats.days)
        }
        metricContent.addView(heading(R.string.stats_app_time))
        for ((label, time) in stats.appTime.entries.sortedByDescending { it.value }) {
            metricContent.addView(metric(label, duration(time)))
        }
        if (stats.appTime.isEmpty()) metricContent.addView(context.label(context.getString(R.string.stats_app_empty)))
        metricContent.addView(context.label(context.getString(R.string.stats_app_help), 14f))
        if (!stats.appUsageAllowed) {
            metricContent.addView(context.action(context.getString(R.string.resume_usage_access), openUsageAccess))
        }
    }

    private fun showChart(days: List<DailyReading>) {
        val byDate = days.associateBy(DailyReading::day)
        val window = selection.window()
        val today = LocalDate.now()
        val start = window.start
        val bars = when (selection.period) {
            StatisticsPeriod.DAY -> emptyList()
            StatisticsPeriod.WEEK, StatisticsPeriod.MONTH ->
                generateSequence(start) { it.plusDays(1) }.takeWhile { it < window.end && it <= today }.map { day ->
                    val data = byDate[day]
                    Triple(day.format(dayLabel), data?.millis ?: 0L, data?.pages ?: 0)
                }.toList()
            StatisticsPeriod.YEAR ->
                generateSequence(start) { it.plusMonths(1) }.takeWhile { it < window.end && it <= today }.map { month ->
                    val rows = days.filter { it.day.month == month.month }
                    Triple(month.format(monthLabel), rows.sumOf(DailyReading::millis), rows.sumOf(DailyReading::pages))
                }.toList()
            StatisticsPeriod.ALL -> days.groupBy { it.day.year }.entries.toList().takeLast(12).map { (year, rows) ->
                Triple(year.toString(), rows.sumOf(DailyReading::millis), rows.sumOf(DailyReading::pages))
            }
        }
        val peak = bars.maxOfOrNull { it.second } ?: return
        val mostPages = bars.maxOfOrNull { it.third } ?: 0
        metricContent.addView(heading(R.string.stats_chart))
        for ((name, time, pages) in bars) {
            val ratio = if (peak > 0) time.toDouble() / peak else pages.toDouble() / mostPages.coerceAtLeast(1)
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                minimumHeight = context.dp(24)
            }
            row.addView(context.label(name, 13f), LinearLayout.LayoutParams(context.dp(54), -2))
            val track = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(panelColor())
            }
            if (ratio > 0) {
                val bar = View(context).apply { setBackgroundColor(accentColor()) }
                track.addView(bar, LinearLayout.LayoutParams(0, -1, ratio.toFloat()))
                if (ratio < 1) track.addView(View(context), LinearLayout.LayoutParams(0, -1, (1 - ratio).toFloat()))
            }
            row.addView(track, LinearLayout.LayoutParams(0, context.dp(8), 1f))
            val value = context.getString(R.string.stats_chart_value, duration(time), numbers.format(pages))
            row.addView(context.label(value, 13f).apply {
                gravity = android.view.Gravity.END
                setPadding(context.dp(6), 0, 0, 0)
            }, LinearLayout.LayoutParams(context.dp(100), -2))
            metricContent.addView(row)
        }
    }

    private fun metric(label: Int, count: Int): View = metric(label, numbers.format(count))

    private fun metric(label: Int, value: String): View =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            minimumHeight = context.dp(32)
            addView(context.label(context.getString(label), 15f), LinearLayout.LayoutParams(0, -2, 1f))
            addView(context.label(value, 16f).apply {
                setTypeface(typeface, Typeface.BOLD)
                gravity = android.view.Gravity.END
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, -2))
        }

    private fun heading(text: Int): TextView =
        context.label(context.getString(text), 21f).apply {
            isAccessibilityHeading = true
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, context.dp(18), 0, context.dp(6))
        }

    private fun duration(millis: Long): String {
        if (millis in 1 until 60_000) {
            return context.getString(R.string.stats_duration_seconds, (millis / 1000).coerceAtLeast(1))
        }
        val minutes = millis / 60_000
        return if (minutes >= 60) context.getString(R.string.stats_duration_hours, minutes / 60, minutes % 60)
        else context.getString(R.string.stats_duration_minutes, minutes)
    }

    private fun panelColor(): Int = themeColor(R.attr.booxPanel)
    private fun accentColor(): Int = themeColor(android.R.attr.colorAccent)

    private fun themeColor(attr: Int): Int {
        val value = android.util.TypedValue()
        context.theme.resolveAttribute(attr, value, true)
        return value.data
    }
}
