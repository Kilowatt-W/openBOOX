package org.openboox.app.resume

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

internal class ResumeSettings(private val context: Context) {
    private val preferences = context.getSharedPreferences("auto_resume", Context.MODE_PRIVATE)
    private val resolver = context.contentResolver

    private val savedFolder: Uri?
        get() = preferences.getString(FOLDER, null)?.let(Uri::parse)

    val folder: Uri?
        get() = savedFolder?.takeIf { tree ->
            resolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }
        }

    val enabled: Boolean
        get() = preferences.getBoolean(ENABLED, false)

    var useLastReader: Boolean
        get() = preferences.getBoolean(USE_LAST_READER, false)
        set(value) { preferences.edit().putBoolean(USE_LAST_READER, value).apply() }

    var selectedReaderPackages: Set<String>?
        get() = preferences.getStringSet(READER_PACKAGES, null)?.toSet()
        set(value) { preferences.edit().putStringSet(READER_PACKAGES, value?.toSet()).apply() }

    val isDefaultHome: Boolean
        get() = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    val writableFolder: Uri?
        get() = folder?.takeIf { tree ->
            resolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission }
        }

    fun saveFolder(tree: Uri, grantedFlags: Int): Boolean {
        if (!BookFolder.isSupported(tree)) return false
        val previous = savedFolder
        try {
            val modes = grantedFlags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            if (modes and Intent.FLAG_GRANT_READ_URI_PERMISSION == 0) return false
            resolver.takePersistableUriPermission(tree, modes)
        } catch (_: SecurityException) {
            return false
        }
        preferences.edit().putString(FOLDER, tree.toString()).apply()
        if (previous != null && previous != tree) {
            try {
                val grant = resolver.persistedUriPermissions.firstOrNull { it.uri == previous }
                if (grant != null) {
                    var modes = 0
                    if (grant.isReadPermission) modes = modes or Intent.FLAG_GRANT_READ_URI_PERMISSION
                    if (grant.isWritePermission) modes = modes or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    if (modes != 0) resolver.releasePersistableUriPermission(previous, modes)
                }
            } catch (_: SecurityException) {
                // Android may already have revoked access to the previous folder.
            }
        }
        return true
    }

    fun setEnabled(enabled: Boolean): Boolean {
        val change = preferences.edit().putBoolean(ENABLED, enabled)
        if (enabled) {
            val boot = bootCount() ?: return false
            change.putInt(HANDLED_BOOT, boot)
        }
        change.apply()
        return true
    }

    val hasPendingBoot: Boolean
        get() = pendingBoot() != null

    fun claimBoot(): Boolean {
        val boot = pendingBoot() ?: return false
        return preferences.edit().putInt(HANDLED_BOOT, boot).commit()
    }

    private fun pendingBoot(): Int? {
        if (!enabled || !isDefaultHome) return null
        val boot = bootCount() ?: return null
        return boot.takeIf { it > preferences.getInt(HANDLED_BOOT, it) }
    }

    private fun bootCount(): Int? =
        Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, -1).takeIf { it >= 0 }

    private companion object {
        const val ENABLED = "enabled"
        const val USE_LAST_READER = "use_last_reader"
        const val READER_PACKAGES = "selected_reader_packages"
        const val FOLDER = "folder"
        const val HANDLED_BOOT = "handled_boot"
    }
}
