package org.openboox.app.boox

import android.util.Log
import android.view.View

internal object BooxScreenRefresh {
    private const val TAG = "BooxScreenRefresh"
    private const val UPDATE_FULL = 32
    private const val WAVEFORM_GC16 = 2

    private val refreshScreen by lazy {
        try {
            // BOOX adds this refresh API to the platform View class.
            View::class.java.getMethod("refreshScreen", *Array(5) { Int::class.javaPrimitiveType!! })
        } catch (_: ReflectiveOperationException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    fun full(view: View) {
        if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return
        val refresh = refreshScreen ?: return
        try {
            refresh.invoke(view, 0, 0, view.width, view.height, UPDATE_FULL or WAVEFORM_GC16)
            Log.d(TAG, "Requested full E-Ink refresh")
        } catch (error: ReflectiveOperationException) {
            Log.w(TAG, "Full E-Ink refresh failed", error)
        } catch (error: SecurityException) {
            Log.w(TAG, "Full E-Ink refresh is unavailable", error)
        }
    }
}
