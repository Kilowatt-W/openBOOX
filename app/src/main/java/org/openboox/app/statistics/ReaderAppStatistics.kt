package org.openboox.app.statistics

import android.app.usage.UsageStatsManager
import android.content.Context
import org.openboox.app.reader.ReadingApps
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal class ReaderAppStatistics(context: Context) {
    private val history = context.getSharedPreferences("reader_daily_usage", Context.MODE_PRIVATE)
    private val system = context.getSystemService(UsageStatsManager::class.java)

    fun capture(now: Long, zone: ZoneId) {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val oldest = today.minusDays(9)
        val start = oldest.atStartOfDay(zone).toInstant().toEpochMilli()
        val entries = try {
            system?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, now).orEmpty()
        } catch (_: SecurityException) {
            return
        }
        val byDay = entries.asSequence().filter {
            ReadingApps.resumeLabel(it.packageName) != null && it.totalTimeInForeground > 0
        }.map {
            val day = Instant.ofEpochMilli(it.firstTimeStamp).atZone(zone).toLocalDate()
            Triple(day, it.packageName, it.totalTimeInForeground)
        }.filter { (day, _, _) -> day in oldest..today }.groupBy { (day, name, _) -> "$day|$name" }
        val edit = history.edit()
        for ((key, copies) in byDay) {
            val duration = copies.maxOf { it.third }
            if (duration > history.getLong(key, 0)) edit.putLong(key, duration)
        }
        edit.apply()
    }

    fun saved(): List<ReaderAppTime> = history.all.mapNotNull { (key, value) ->
        val label = ReadingApps.resumeLabel(key.substringAfter('|')) ?: return@mapNotNull null
        val day = runCatching { LocalDate.parse(key.substringBefore('|')) }.getOrNull() ?: return@mapNotNull null
        val millis = (value as? Long)?.takeIf { it > 0 } ?: return@mapNotNull null
        ReaderAppTime(day, label, millis)
    }
}
