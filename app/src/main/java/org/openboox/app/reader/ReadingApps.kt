package org.openboox.app.reader

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.StrictMode
import org.openboox.app.R
import org.openboox.app.resume.BookFolder
import java.text.Collator

internal object ReadingApps {
    const val KINDLE_PACKAGE = "com.amazon.kindle"

    data class Reader(val name: String, val component: ComponentName)

    fun viewIntent(document: Uri, mime: String): Intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(document, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun resumeLabel(packageName: String): Int? = when (packageName) {
        KINDLE_PACKAGE -> R.string.reading_app_kindle
        "org.koreader.launcher", "org.koreader.launcher.fdroid" -> R.string.reading_app_koreader
        else -> null
    }

    fun icon(context: Context, packageName: String): Drawable = try {
        context.packageManager.getApplicationIcon(packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        context.packageManager.defaultActivityIcon
    }

    fun reopen(activity: Activity, packageName: String): Int {
        val intent = activity.packageManager.getLaunchIntentForPackage(packageName)
            ?: return R.string.resume_reader_unavailable
        return try {
            activity.startActivity(intent)
            R.string.reader_external_requested
        } catch (_: ActivityNotFoundException) {
            R.string.resume_reader_unavailable
        } catch (_: SecurityException) {
            R.string.reader_access_denied
        }
    }

    @Suppress("DEPRECATION")
    fun compatibleWith(context: Context, document: Uri, mime: String): List<Reader> {
        val packages = context.packageManager
        val order = Collator.getInstance().apply { strength = Collator.PRIMARY }
        return packages.queryIntentActivities(viewIntent(document, mime), PackageManager.MATCH_DEFAULT_ONLY)
            .asSequence()
            .filter { it.activityInfo.exported && it.activityInfo.packageName != context.packageName }
            .map { result ->
                val component = ComponentName(result.activityInfo.packageName, result.activityInfo.name)
                val label = when (component.packageName) {
                    "org.koreader.launcher" -> "KOReader"
                    "org.koreader.launcher.fdroid" -> "KOReader (F-Droid)"
                    "com.onyx.kreader" -> "NeoReader"
                    else -> result.loadLabel(packages).toString().ifBlank { component.packageName }
                }
                Reader(label, component)
            }
            .distinctBy { it.component.packageName }
            .sortedWith { a, b -> order.compare(a.name, b.name) }
            .toList()
    }

    fun launch(activity: Activity, document: Uri, mime: String, reader: Reader): Int = try {
        val file = when (reader.component.packageName) {
            "org.koreader.launcher", "org.koreader.launcher.fdroid" -> BookFolder.localFile(activity, document)
            else -> null
        }
        if (file == null) {
            activity.startActivity(viewIntent(document, mime).setComponent(reader.component))
        } else {
            // KOReader on BOOX can reopen a shared-storage path, but its resolved SAF path points at an internal mount.
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.fromFile(file), mime)
                .setComponent(reader.component)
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
