
package org.openboox.app.update

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import org.openboox.app.R
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal class UpdateUi(private val activity: Activity, private val status: ((Int) -> Unit)? = null) {
    private val context = activity.applicationContext
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private var active = false
    private var busy = false
    private var awaitingInstallPermission = false

    var autoCheck: Boolean
        get() = prefs.getBoolean("auto_check", false)
        set(value) { prefs.edit().putBoolean("auto_check", value).apply() }

    fun onResume(checkAutomatically: Boolean = false) {
        active = true
        if (awaitingInstallPermission) {
            awaitingInstallPermission = false
            if (activity.packageManager.canRequestPackageInstalls()) openInstaller()
        }
        if (checkAutomatically && autoCheck) {
            val age = System.currentTimeMillis() - prefs.getLong("last_check", 0L)
            val network = context.getSystemService(ConnectivityManager::class.java).activeNetwork
            if (age !in 0 until CHECK_INTERVAL && network != null) check(manual = false)
        }
    }

    fun onPause() {
        active = false
    }

    fun check(manual: Boolean = true) {
        if (busy) return
        busy = true
        prefs.edit().putLong("last_check", System.currentTimeMillis()).apply()
        if (manual) message(R.string.update_checking)
        worker.execute {
            val result = runCatching { GitHubUpdates.check() }
            activity.runOnUiThread {
                busy = false
                if (!visible()) return@runOnUiThread
                result.fold(
                    onSuccess = { release ->
                        if (release != null) {
                            status?.invoke(0)
                            offer(release)
                        } else if (manual) message(R.string.update_current)
                    },
                    onFailure = { if (manual) message(R.string.update_check_failed) },
                )
            }
        }
    }

    private fun offer(release: GitHubUpdates.Release) {
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.update_available, release.label))
            .setMessage(R.string.update_offer)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.update_download) { _, _ -> download(release) }
            .show()
    }

    private fun download(release: GitHubUpdates.Release) {
        if (busy) return
        busy = true
        message(R.string.update_downloading)
        worker.execute {
            val result = runCatching { GitHubUpdates.downloadAndVerify(context, release) }
            activity.runOnUiThread {
                busy = false
                if (!visible()) return@runOnUiThread
                if (result.isSuccess) requestInstallation() else message(R.string.update_download_failed)
            }
        }
    }

    private fun requestInstallation() {
        if (activity.packageManager.canRequestPackageInstalls()) {
            openInstaller()
            return
        }
        AlertDialog.Builder(activity)
            .setMessage(R.string.update_permission)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.update_settings) { _, _ ->
                awaitingInstallPermission = launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                    .setData(Uri.fromParts("package", activity.packageName, null)))
            }
            .show()
    }

    private fun openInstaller() {
        if (!GitHubUpdates.verifiedApk(context).isFile) {
            message(R.string.update_download_failed)
            return
        }
        launch(Intent(Intent.ACTION_VIEW).setDataAndType(UpdateApkProvider.updateUri(context), UpdateApkProvider.APK_MIME)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }

    private fun launch(intent: Intent): Boolean = try {
        activity.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        message(R.string.update_installer_unavailable)
        false
    } catch (_: SecurityException) {
        message(R.string.update_installer_unavailable)
        false
    }

    private fun visible() = active && !activity.isDestroyed && !activity.isFinishing

    private fun message(id: Int) {
        if (status != null) status.invoke(id) else Toast.makeText(activity, id, Toast.LENGTH_LONG).show()
    }

    private companion object {
        val CHECK_INTERVAL = TimeUnit.DAYS.toMillis(1)
        val worker = Executors.newSingleThreadExecutor()
    }
}
