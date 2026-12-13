package org.openboox.app.boox

import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import android.os.OperationCanceledException
import org.openboox.app.BuildConfig
import org.openboox.app.R

internal class BooxDiagnostics(private val context: Context) {
    fun run(cancellation: CancellationSignal): String = buildString {
        appendLine("${context.getString(R.string.app_name)} ${BuildConfig.VERSION_NAME}")
        appendLine(context.getString(R.string.report_device, Build.MANUFACTURER, Build.MODEL))
        appendLine(context.getString(R.string.report_android, Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
        appendLine(context.getString(R.string.report_build, Build.DISPLAY))
        appendLine(context.getString(R.string.report_reader, NeoReader.PACKAGE_NAME, readerStatus()))
        append(providerStatus(cancellation))
    }

    private fun readerStatus(): String {
        @Suppress("DEPRECATION")
        val version = try {
            context.packageManager.getPackageInfo(NeoReader.PACKAGE_NAME, 0).versionName
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            return context.getString(R.string.reader_not_found)
        }
        return context.getString(
            R.string.reader_found,
            version ?: context.getString(R.string.unknown),
        )
    }

    private fun providerStatus(cancellation: CancellationSignal): String {
        val packages = context.packageManager
        if (packages.resolveContentProvider(BooxLibrary.AUTHORITY, 0) == null) {
            return providerLine(R.string.provider_missing)
        }

        return try {
            context.contentResolver.query(BooxLibrary.METADATA, null, null, null, null, cancellation)
                ?.use { cursor ->
                    val status = if (cursor.moveToFirst()) {
                        R.string.provider_readable
                    } else {
                        R.string.provider_empty
                    }
                    val columns = cursor.columnNames.sorted().joinToString()
                    "${providerLine(status)}\n${context.getString(R.string.report_columns, columns)}"
                } ?: providerLine(R.string.provider_no_cursor)
        } catch (cancelled: OperationCanceledException) {
            throw cancelled
        } catch (_: SecurityException) {
            providerLine(R.string.provider_denied)
        } catch (_: IllegalArgumentException) {
            providerLine(R.string.provider_unsupported)
        } catch (error: RuntimeException) {
            context.getString(
                R.string.report_provider,
                context.getString(R.string.provider_error, error.javaClass.simpleName),
            )
        }
    }

    private fun providerLine(status: Int): String =
        context.getString(R.string.report_provider, context.getString(status))
}
