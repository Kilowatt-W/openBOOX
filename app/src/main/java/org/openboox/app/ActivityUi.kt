package org.openboox.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.widget.Toast

internal fun applySystemInsets(screen: View) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    screen.setOnApplyWindowInsetsListener { view, insets ->
        val safeArea = insets.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        view.setPadding(safeArea.left, safeArea.top, safeArea.right, safeArea.bottom)
        insets
    }
}

internal fun Activity.openUsageAccess() {
    try {
        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            .setData(android.net.Uri.fromParts("package", packageName, null)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.resume_usage_unavailable, Toast.LENGTH_LONG).show()
    }
}

internal fun Activity.openHomeSettings() {
    try {
        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.resume_home_settings_unavailable, Toast.LENGTH_LONG).show()
    }
}
