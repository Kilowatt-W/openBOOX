package org.openboox.app.reader

import android.app.Activity
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Process
import android.os.StrictMode
import org.openboox.app.R
import org.openboox.app.boox.NeoReader
import org.openboox.app.library.BookFormat
import org.openboox.app.resume.BookFolder
import java.text.Collator

internal object ReadingApps {
    const val KINDLE_PACKAGE = "com.amazon.kindle"
    const val MIHON_PACKAGE = "app.mihon"
    private const val ONLEIHE_PACKAGE = "de.divibib.onleihe"
    private const val LIBBY_PACKAGE = "com.overdrive.mobile.android.libby"
    private const val CDISPLAYEX_PACKAGE = "com.progdigy.cdisplay"
    private const val CDISPLAYEX_LITE_PACKAGE = "com.progdigy.cdisplay.free"
    private const val COMIC_RESUME_PREFERENCES = "cdisplayex_resume"
    // Libby publishes this Android shortcut for its most recently opened title.
    private const val LIBBY_CURRENT_TITLE_SHORTCUT = "2"

    data class Reader(val name: String, val component: ComponentName, val mime: String)
    data class InstalledReader(val packageName: String, val name: String)

    val defaultPackages = setOf(
        NeoReader.PACKAGE_NAME, KINDLE_PACKAGE, ONLEIHE_PACKAGE, LIBBY_PACKAGE, MIHON_PACKAGE,
        CDISPLAYEX_PACKAGE, CDISPLAYEX_LITE_PACKAGE, "org.koreader.launcher", "org.koreader.launcher.fdroid",
    )

    @Suppress("DEPRECATION")
    fun installedReaders(context: Context): List<InstalledReader> {
        val packages = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val available = packages.queryIntentActivities(launcher, 0).asSequence()
            .filter { it.activityInfo.exported && it.activityInfo.packageName != context.packageName }
            .map { it.activityInfo.packageName }
            .toMutableSet()
        try {
            if (packages.getApplicationInfo(NeoReader.PACKAGE_NAME, 0).enabled) {
                available.add(NeoReader.PACKAGE_NAME)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            // Other Android devices may not ship NeoReader.
        }
        val order = Collator.getInstance().apply { strength = Collator.PRIMARY }
        return available.map { InstalledReader(it, displayName(context, it)) }
            .sortedWith { a, b -> order.compare(a.name, b.name).takeIf { it != 0 }
                ?: a.packageName.compareTo(b.packageName) }
    }

    fun displayName(context: Context, packageName: String): String {
        if (packageName == NeoReader.PACKAGE_NAME) return context.getString(R.string.reading_app_neoreader)
        resumeLabel(packageName)?.let { return context.getString(it) }
        val packages = context.packageManager
        return try {
            packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0))
                .toString().ifBlank { packageName }
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    fun viewIntent(document: Uri, mime: String): Intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(document, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun resumeLabel(packageName: String): Int? = when (packageName) {
        KINDLE_PACKAGE -> R.string.reading_app_kindle
        MIHON_PACKAGE -> R.string.reading_app_mihon
        ONLEIHE_PACKAGE -> R.string.reading_app_onleihe
        LIBBY_PACKAGE -> R.string.reading_app_libby
        CDISPLAYEX_PACKAGE -> R.string.reading_app_cdisplayex
        CDISPLAYEX_LITE_PACKAGE -> R.string.reading_app_cdisplayex_lite
        "org.koreader.launcher", "org.koreader.launcher.fdroid" -> R.string.reading_app_koreader
        else -> null
    }

    fun icon(context: Context, packageName: String): Drawable = try {
        context.packageManager.getApplicationIcon(packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        context.packageManager.defaultActivityIcon
    }

    fun reopen(activity: Activity, packageName: String): Int {
        if (isCDisplayEx(packageName)) {
            val preferences = activity.getSharedPreferences(COMIC_RESUME_PREFERENCES, Context.MODE_PRIVATE)
            val document = preferences.getString(packageName, null)?.let(Uri::parse)
            val mime = preferences.getString("$packageName.mime", null)
            if (document != null && mime != null) {
                val reader = compatibleWith(activity, document, mime)
                    .firstOrNull { it.component.packageName == packageName }
                if (reader != null) return launch(activity, document, reader)
            }
        }
        if (packageName == LIBBY_PACKAGE && openLibbyCurrentTitle(activity)) {
            return R.string.reader_external_requested
        }
        val packages = activity.packageManager
        val intent = if (isKoReader(packageName)) {
            // Use the ordinary launcher task so a running reading session stays in place.
            // After a cold start, KOReader applies its own "Start with" preference.
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(packageName)
            packages.resolveActivity(main, 0)?.activityInfo?.let {
                Intent.makeMainActivity(ComponentName(it.packageName, it.name))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
        } else {
            packages.getLaunchIntentForPackage(packageName)
        } ?: return R.string.resume_reader_unavailable
        return try {
            activity.startActivity(intent)
            R.string.reader_external_requested
        } catch (_: ActivityNotFoundException) {
            R.string.resume_reader_unavailable
        } catch (_: SecurityException) {
            R.string.reader_access_denied
        }
    }

    private fun openLibbyCurrentTitle(activity: Activity): Boolean {
        val launcher = activity.getSystemService(LauncherApps::class.java) ?: return false
        return try {
            if (!launcher.hasShortcutHostPermission()) return false
            launcher.startShortcut(LIBBY_PACKAGE, LIBBY_CURRENT_TITLE_SHORTCUT, null, null, Process.myUserHandle())
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun compatibleWith(context: Context, document: Uri, mime: String): List<Reader> {
        val packages = context.packageManager
        val order = Collator.getInstance().apply { strength = Collator.PRIMARY }
        val types = BookFormat.fromMime(mime)?.androidMimeTypes ?: listOf(mime)
        return types.asSequence().flatMap { type ->
            packages.queryIntentActivities(viewIntent(document, type), PackageManager.MATCH_DEFAULT_ONLY)
                .asSequence()
                .filter { it.activityInfo.exported && it.activityInfo.packageName != context.packageName }
                .map { it to type }
        }.map { (result, type) ->
            val component = ComponentName(result.activityInfo.packageName, result.activityInfo.name)
            val label = when (component.packageName) {
                CDISPLAYEX_PACKAGE -> context.getString(R.string.reading_app_cdisplayex)
                CDISPLAYEX_LITE_PACKAGE -> context.getString(R.string.reading_app_cdisplayex_lite)
                "org.koreader.launcher" -> "KOReader"
                "org.koreader.launcher.fdroid" -> "KOReader (F-Droid)"
                "com.onyx.kreader" -> "NeoReader"
                else -> result.loadLabel(packages).toString().ifBlank { component.packageName }
            }
            Reader(label, component, type)
        }
            .distinctBy { it.component.packageName }
            .sortedWith { a, b -> order.compare(a.name, b.name) }
            .toList()
    }

    private fun isCDisplayEx(packageName: String): Boolean =
        packageName == CDISPLAYEX_PACKAGE || packageName == CDISPLAYEX_LITE_PACKAGE

    private fun isKoReader(packageName: String): Boolean =
        packageName == "org.koreader.launcher" || packageName == "org.koreader.launcher.fdroid"

    fun launch(activity: Activity, document: Uri, reader: Reader): Int = try {
        val packageName = reader.component.packageName
        val file = if (isKoReader(packageName)) BookFolder.localFile(activity, document) else null
        if (file == null) {
            val intent = viewIntent(document, reader.mime).setComponent(reader.component)
            if (isCDisplayEx(packageName)) {
                val session = ComponentName(activity, ComicReaderSession::class.java)
                val tasks = activity.getSystemService(ActivityManager::class.java).appTasks
                val openTask = tasks.firstOrNull {
                    val base = it.taskInfo.baseIntent
                    base.component == session && base.data == document && base.type == reader.mime &&
                        base.identifier == packageName
                }
                if (openTask?.taskInfo?.topActivity?.packageName == packageName) {
                    openTask.moveToFront()
                } else {
                    openTask?.finishAndRemoveTask()
                    activity.startActivity(Intent().setComponent(session)
                        .setDataAndType(document, reader.mime)
                        .setIdentifier(packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT))
                }
                activity.getSharedPreferences(COMIC_RESUME_PREFERENCES, Context.MODE_PRIVATE).edit()
                    .putString(packageName, document.toString())
                    .putString("$packageName.mime", reader.mime)
                    .apply()
            } else {
                if (isKoReader(packageName)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                activity.startActivity(intent)
            }
        } else {
            // KOReader on BOOX can reopen a shared-storage path, but its resolved SAF path points at an internal mount.
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.fromFile(file), reader.mime)
                .setComponent(reader.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val policy = StrictMode.getVmPolicy()
            try {
                StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().build())
                activity.startActivity(intent)
            } finally {
                StrictMode.setVmPolicy(policy)
            }
        }
        R.string.reader_external_requested
    } catch (_: ActivityNotFoundException) {
        R.string.reader_external_unavailable
    } catch (_: SecurityException) {
        R.string.reader_access_denied
    }
}
