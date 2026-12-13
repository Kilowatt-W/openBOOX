package org.openboox.app.reader

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import org.openboox.app.R
import kotlin.math.roundToInt

internal class KindleBookWidget(private val activity: Activity) {
    private val manager = activity.getSystemService(AppWidgetManager::class.java)
    private val host = AppWidgetHost(activity, HOST_ID)
    private val storage = activity.getSharedPreferences("kindle_widget", Context.MODE_PRIVATE)
    private var requestInFlight = false

    val available: Boolean get() = provider() != null
    val isBound: Boolean get() = info(storedId(WIDGET_ID)) != null

    fun startListening() {
        if (manager != null) host.startListening()
    }

    fun stopListening() {
        if (manager != null) host.stopListening()
    }

    @Suppress("DEPRECATION")
    fun createView(): View? {
        val id = storedId(WIDGET_ID)
        val info = info(id) ?: return null
        val height = heightDp(info)
        val density = activity.resources.displayMetrics.density
        return host.createView(activity, id, info).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (height * density).roundToInt())
            addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                val width = right - left
                val viewHeight = bottom - top
                if (width > 0 && viewHeight > 0 && (width != oldRight - oldLeft || viewHeight != oldBottom - oldTop)) {
                    val widthDp = width / density
                    val heightDp = viewHeight / density
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
                    } else {
                        updateAppWidgetSize(Bundle(), widthDp.roundToInt(), heightDp.roundToInt(),
                            widthDp.roundToInt(), heightDp.roundToInt())
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    fun add() {
        if (requestInFlight) return
        val provider = provider() ?: return showUnavailable()
        if (info(storedId(WIDGET_ID)) != null) return
        remove()
        val id = host.allocateAppWidgetId()
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return showUnavailable()
        requestInFlight = true
        storage.edit().putInt(PENDING_ID, id).apply()
        val options = options(provider)
        try {
            if (manager?.bindAppWidgetIdIfAllowed(id, provider.profile, provider.provider, options) == true) {
                confirmBinding(id)
            } else {
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options)
                activity.startActivityForResult(intent, REQUEST_BIND)
            }
        } catch (_: ActivityNotFoundException) {
            rejectPending()
            showUnavailable()
        } catch (_: SecurityException) {
            rejectPending()
            showUnavailable()
        }
    }

    fun remove() {
        delete(storedId(WIDGET_ID))
        rejectPending()
        storage.edit().remove(WIDGET_ID).apply()
    }

    fun handleActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != REQUEST_BIND && requestCode != REQUEST_CONFIGURE) return false
        val id = storedId(PENDING_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return true
        val returnedId = data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id) ?: id
        if (returnedId != id && returnedId != AppWidgetManager.INVALID_APPWIDGET_ID) return true
        if (resultCode != Activity.RESULT_OK) {
            rejectPending()
        } else if (requestCode == REQUEST_BIND) {
            confirmBinding(id)
        } else if (info(id) != null) {
            finishBinding(id)
        } else {
            rejectPending()
            showUnavailable()
        }
        return true
    }

    private fun confirmBinding(id: Int) {
        val bound = info(id)
        if (bound == null) {
            rejectPending()
            showUnavailable()
            return
        }
        val optionalConfiguration = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            bound.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        if (bound.configure == null || optionalConfiguration) {
            finishBinding(id)
        } else {
            try {
                host.startAppWidgetConfigureActivityForResult(activity, id, 0, REQUEST_CONFIGURE, null)
            } catch (_: ActivityNotFoundException) {
                rejectPending()
                showUnavailable()
            } catch (_: SecurityException) {
                rejectPending()
                showUnavailable()
            }
        }
    }

    private fun finishBinding(id: Int) {
        requestInFlight = false
        storage.edit().putInt(WIDGET_ID, id).remove(PENDING_ID).apply()
    }

    private fun rejectPending() {
        requestInFlight = false
        delete(storedId(PENDING_ID))
        storage.edit().remove(PENDING_ID).apply()
    }

    private fun delete(id: Int) {
        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) host.deleteAppWidgetId(id)
    }

    private fun options(info: AppWidgetProviderInfo): Bundle {
        val width = (activity.resources.configuration.screenWidthDp - 36).coerceAtLeast(1)
        val height = heightDp(info)
        return Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, width)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, height)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height)
        }
    }

    private fun heightDp(info: AppWidgetProviderInfo): Int =
        (info.minHeight / activity.resources.displayMetrics.density).roundToInt().coerceIn(168, 240)

    private fun provider(): AppWidgetProviderInfo? =
        manager?.getInstalledProvidersForPackage(ReadingApps.KINDLE_PACKAGE, Process.myUserHandle())
            ?.firstOrNull { it.provider == LAST_BOOK }

    private fun info(id: Int): AppWidgetProviderInfo? =
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) null
        else manager?.getAppWidgetInfo(id)?.takeIf { it.provider == LAST_BOOK }

    private fun storedId(key: String): Int = storage.getInt(key, AppWidgetManager.INVALID_APPWIDGET_ID)

    private fun showUnavailable() {
        Toast.makeText(activity, R.string.reading_kindle_widget_unavailable, Toast.LENGTH_LONG).show()
    }

    private companion object {
        const val HOST_ID = 0x4F42
        const val REQUEST_BIND = 22
        const val REQUEST_CONFIGURE = 23
        const val WIDGET_ID = "widget_id"
        const val PENDING_ID = "pending_id"
        val LAST_BOOK = ComponentName(ReadingApps.KINDLE_PACKAGE,
            "com.amazon.kindle.appwidget.lastreadbook.LastReadBookWidgetReceiver")
    }
}
