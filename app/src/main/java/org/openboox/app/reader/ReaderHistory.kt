package org.openboox.app.reader

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import java.util.concurrent.TimeUnit

internal class ReaderHistory(private val context: Context) {
    private val preferences = context.getSharedPreferences("reader_history", Context.MODE_PRIVATE)

    val hasUsageAccess: Boolean
        @Suppress("DEPRECATION")
        get() = context.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            context.applicationInfo.uid,
            context.packageName,
        ) == AppOpsManager.MODE_ALLOWED

    fun remember(packageName: String) {
        save(ReaderUse(packageName, System.currentTimeMillis()))
    }

    fun latest(eligible: Set<String>): String? {
        if (eligible.isEmpty()) return null
        if (hasUsageAccess) lastForegroundReader(eligible)?.let(::save)
        val legacyPackage = preferences.getString(PACKAGE, null)
        val legacyTime = preferences.getLong(TIME, 0)
        return eligible.mapNotNull { packageName ->
            val recorded = preferences.getLong(useKey(packageName), 0)
            val time = if (packageName == legacyPackage) maxOf(recorded, legacyTime) else recorded
            time.takeIf { it > 0 }?.let { ReaderUse(packageName, it) }
        }.maxByOrNull(ReaderUse::time)?.packageName
    }

    private fun lastForegroundReader(eligible: Set<String>): ReaderUse? {
        val now = System.currentTimeMillis()
        val recent = try {
            context.getSystemService(UsageStatsManager::class.java).queryEvents(now - HISTORY_WINDOW, now)
        } catch (_: SecurityException) {
            return null
        } ?: return null

        var latest: ReaderUse? = null
        val event = UsageEvents.Event()
        while (recent.getNextEvent(event)) {
            val packageName = event.packageName ?: continue
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED && packageName in eligible &&
                (latest == null || event.timeStamp >= latest.time)
            ) {
                latest = ReaderUse(packageName, event.timeStamp)
            }
        }
        return latest
    }

    @Synchronized
    private fun save(use: ReaderUse) {
        val key = useKey(use.packageName)
        if (use.time > preferences.getLong(key, 0)) {
            preferences.edit().putLong(key, use.time).apply()
        }
    }

    private fun useKey(packageName: String) = "last_used.$packageName"

    private data class ReaderUse(val packageName: String, val time: Long)

    private companion object {
        const val PACKAGE = "last_reader_package"
        const val TIME = "last_reader_time"
        val HISTORY_WINDOW = TimeUnit.DAYS.toMillis(7)
    }
}
