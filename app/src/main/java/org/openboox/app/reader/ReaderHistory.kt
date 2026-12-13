package org.openboox.app.reader

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import org.openboox.app.boox.NeoReader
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

    fun remember(packageName: String): Boolean {
        if (!supports(packageName)) return false
        save(ReaderUse(packageName, System.currentTimeMillis()))
        return true
    }

    fun latest(): String? {
        if (hasUsageAccess) lastForegroundReader()?.let(::save)
        return preferences.getString(PACKAGE, null)?.takeIf(::supports)
    }

    private fun supports(packageName: String): Boolean =
        packageName == NeoReader.PACKAGE_NAME || ReadingApps.resumeLabel(packageName) != null

    private fun lastForegroundReader(): ReaderUse? {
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
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED && supports(packageName) &&
                (latest == null || event.timeStamp >= latest.time)
            ) {
                latest = ReaderUse(packageName, event.timeStamp)
            }
        }
        return latest
    }

    @Synchronized
    private fun save(use: ReaderUse) {
        if (use.time >= preferences.getLong(TIME, 0)) {
            preferences.edit().putString(PACKAGE, use.packageName).putLong(TIME, use.time).apply()
        }
    }

    private data class ReaderUse(val packageName: String, val time: Long)

    private companion object {
        const val PACKAGE = "last_reader_package"
        const val TIME = "last_reader_time"
        val HISTORY_WINDOW = TimeUnit.DAYS.toMillis(7)
    }
}
