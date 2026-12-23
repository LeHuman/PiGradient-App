package com.example.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import kotlin.math.ceil

internal data class OutlinedTextBitmap(
    val bitmap: Bitmap,
    val widthDp: Float,
    val heightDp: Float,
)

/**
 * Renders crisp light text with a thin dark stroke border into a compact ARGB_8888 Bitmap
 * for Jetpack Glance RemoteViews, which does not natively expose DrawStyle.Stroke on TextView.
 */
internal object OutlinedTextRenderer {

    private const val MIN_RENDER_SCALE = 1.5f
    private const val MAX_RENDER_SCALE = 2.25f

    fun render(
        text: String,
        fillColor: Color,
        strokeColor: Color,
        fontSizeSp: Float,
        bold: Boolean,
        density: Float,
        fontScale: Float,
        maxWidthDp: Float? = null,
    ): OutlinedTextBitmap {
        val safeText = text.ifEmpty { " " }
        val effectiveFontScale = fontScale.coerceIn(0.85f, 1.35f)
        val textSizeDp = fontSizeSp * effectiveFontScale
        val strokeWidthDp = when {
            fontSizeSp >= 22f -> 2.1f
            fontSizeSp >= 15f -> 1.75f
            else -> 1.35f
        }
        val padDp = (strokeWidthDp * 0.75f).coerceAtLeast(1.2f)

        val renderScale = density.coerceIn(MIN_RENDER_SCALE, MAX_RENDER_SCALE)
        val textPx = textSizeDp * renderScale
        val strokePx = strokeWidthDp * renderScale
        val padPx = padDp * renderScale

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isSubpixelText = true
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textSize = textPx
            style = Paint.Style.FILL
            color = fillColor.toArgb()
        }

        val displayText = if (maxWidthDp != null) {
            val availTextPx = ((maxWidthDp - padDp * 2f) * renderScale).coerceAtLeast(12f)
            TextUtils.ellipsize(safeText, TextPaint(fillPaint), availTextPx, TextUtils.TruncateAt.END).toString()
        } else {
            safeText
        }

        val textWidthPx = fillPaint.measureText(displayText).coerceAtLeast(1f)
        val fm = fillPaint.fontMetrics
        val textHeightPx = (fm.descent - fm.ascent).coerceAtLeast(1f)

        val bmpWidthPx = ceil((textWidthPx + padPx * 2f).toDouble()).toInt().coerceAtLeast(2)
        val bmpHeightPx = ceil((textHeightPx + padPx * 2f).toDouble()).toInt().coerceAtLeast(2)

        val bitmap = createBitmap(bmpWidthPx, bmpHeightPx)
        val canvas = Canvas(bitmap)

        val strokePaint = Paint(fillPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = strokeColor.toArgb()
        }

        val baselineY = padPx - fm.ascent
        canvas.drawText(displayText, padPx, baselineY, strokePaint)
        canvas.drawText(displayText, padPx, baselineY, fillPaint)

        return OutlinedTextBitmap(
            bitmap = bitmap,
            widthDp = bmpWidthPx / renderScale,
            heightDp = bmpHeightPx / renderScale,
        )
    }
}
