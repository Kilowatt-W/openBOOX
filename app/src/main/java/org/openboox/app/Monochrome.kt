package org.openboox.app

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.util.TypedValue
import android.view.View
import android.widget.ImageView

private val grayscale = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })

private fun Context.usesMonochrome(): Boolean {
    val value = TypedValue()
    return theme.resolveAttribute(R.attr.booxMonochrome, value, true) && value.data != 0
}

internal fun ImageView.applyThemeImageColors() {
    colorFilter = grayscale.takeIf { context.usesMonochrome() }
}

internal fun View.applyThemeWidgetColors() {
    if (context.usesMonochrome()) {
        setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = grayscale })
    }
}
