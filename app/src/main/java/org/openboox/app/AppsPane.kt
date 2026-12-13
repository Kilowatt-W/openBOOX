package org.openboox.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.Collator

internal class AppsPane(private val activity: Activity, private val onAppOpened: (String) -> Unit) {
    private val packages = activity.packageManager
    private val adapter = AppAdapter()
    private val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    fun create(): View {
        refresh()
        val grid = GridView(activity).apply {
            id = R.id.apps_grid
            numColumns = GridView.AUTO_FIT
            columnWidth = activity.dp(124)
            horizontalSpacing = activity.dp(8)
            verticalSpacing = activity.dp(8)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            adapter = this@AppsPane.adapter
            onItemClickListener = AdapterView.OnItemClickListener { _, _, index, _ ->
                val app = this@AppsPane.adapter.getItem(index)
                val intent = if (app.enabled) {
                    Intent.makeMainActivity(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                } else {
                    val packageUri = Uri.fromParts("package", app.component.packageName, null)
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                }
                if (start(intent) && app.enabled) onAppOpened(app.component.packageName)
            }
        }
        return LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            if (packages.resolveActivity(nativeHome(), 0) != null) {
                addView(activity.action(activity.getString(R.string.boxy_library)) { start(nativeHome()) })
            }
            val empty = activity.label(activity.getString(R.string.apps_empty)).apply {
                setPadding(0, activity.dp(16), 0, 0)
            }
            addView(empty, LinearLayout.LayoutParams(-1, -2))
            addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
            grid.emptyView = empty
        }
    }

    @Suppress("DEPRECATION")
    fun refresh() {
        val active = packages.queryIntentActivities(launcherIntent, 0)
            .filter(::isExternalLauncher)
            .map { App(it, true) }
        val visible = active.map { it.component.packageName }.toSet()
        val inactive = packages.queryIntentActivities(launcherIntent, PackageManager.MATCH_DISABLED_COMPONENTS)
            .asSequence()
            .filter(::isExternalLauncher)
            .filter { resolve ->
                val packageName = resolve.activityInfo.packageName
                packageName !in visible && isDisabledLauncher(resolve)
            }
            .map { App(it, false) }
            .toList()
        val order = Collator.getInstance().apply { strength = Collator.PRIMARY }
        adapter.replace((active + inactive)
            .distinctBy { it.component.packageName }
            .sortedWith { a, b -> order.compare(a.label, b.label) })
    }

    private fun isExternalLauncher(resolve: ResolveInfo): Boolean =
        resolve.activityInfo.exported && resolve.activityInfo.packageName != activity.packageName

    private fun isDisabledLauncher(resolve: ResolveInfo): Boolean =
        try {
            isAppDisabled(resolve) && isLauncherEnabled(resolve)
        } catch (_: IllegalArgumentException) {
            false
        }

    private fun isAppDisabled(resolve: ResolveInfo): Boolean =
        when (packages.getApplicationEnabledSetting(resolve.activityInfo.packageName)) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> !resolve.activityInfo.applicationInfo.enabled
            else -> false
        }

    private fun isLauncherEnabled(resolve: ResolveInfo): Boolean {
        val component = ComponentName(resolve.activityInfo.packageName, resolve.activityInfo.name)
        return when (packages.getComponentEnabledSetting(component)) {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> resolve.activityInfo.enabled
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            else -> false
        }
    }

    private fun nativeHome(): Intent =
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage("com.onyx")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun start(intent: Intent): Boolean =
        try {
            activity.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.app_launch_failed, Toast.LENGTH_SHORT).show()
            refresh()
            false
        } catch (_: SecurityException) {
            Toast.makeText(activity, R.string.app_launch_failed, Toast.LENGTH_SHORT).show()
            refresh()
            false
        }

    private inner class App(val resolve: ResolveInfo, val enabled: Boolean) {
        val component = ComponentName(resolve.activityInfo.packageName, resolve.activityInfo.name)
        val label = (if (enabled) resolve.loadLabel(packages) else resolve.activityInfo.applicationInfo.loadLabel(packages))
            .toString().ifBlank { component.packageName }

        fun icon() = if (enabled) resolve.loadIcon(packages) else resolve.activityInfo.applicationInfo.loadIcon(packages)
    }

    private inner class AppAdapter : BaseAdapter() {
        private var entries = emptyList<App>()

        fun replace(apps: List<App>) {
            entries = apps
            notifyDataSetChanged()
        }

        override fun getCount(): Int = entries.size
        override fun getItem(position: Int): App = entries[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
            val tile = recycled ?: LayoutInflater.from(activity).inflate(R.layout.app_tile, parent, false)
            val app = getItem(position)
            tile.findViewById<ImageView>(R.id.app_icon).setImageDrawable(app.icon())
            tile.findViewById<TextView>(R.id.app_name_label).text = app.label
            tile.findViewById<TextView>(R.id.app_disabled).visibility =
                if (app.enabled) View.INVISIBLE else View.VISIBLE
            return tile
        }
    }
}
