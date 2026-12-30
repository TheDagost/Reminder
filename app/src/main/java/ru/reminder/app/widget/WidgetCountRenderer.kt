package ru.reminder.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import ru.reminder.app.R
import kotlin.math.max

object WidgetCountRenderer {

    private fun createBoldPaint(context: Context, textSizeSp: Float): Paint {
        val density = context.resources.displayMetrics.density
        val textSizePx = textSizeSp * density
        val typeface = ResourcesCompat.getFont(context, R.font.inter_display_bold)
            ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        return Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSizePx
            this.color = Color.WHITE
            this.style = Paint.Style.FILL
        }
    }

    /**
     * Renders the active reminder count in large Inter Display Bold (weight 700).
     * Drawn in pure white so ImageView android:tint adapts cleanly to light/dark themes.
     */
    fun renderCountBitmap(
        context: Context,
        count: Int,
        textSizeSp: Float = 54f
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val text = count.toString()
        val paint = createBoldPaint(context, textSizeSp)

        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)

        val padX = (2f * density).toInt()
        val padY = (1.5f * density).toInt()
        val width = (bounds.width() + padX * 2).coerceAtLeast(1)
        val height = (bounds.height() + padY * 2).coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val drawX = padX - bounds.left.toFloat()
        val drawY = padY - bounds.top.toFloat()
        canvas.drawText(text, drawX, drawY, paint)
        return bitmap
    }

    /**
     * Renders an intermediate odometer-roll frame transitioning between [fromCount] and [toCount]
     * at normalized [progress] in [0f, 1f].
     */
    fun renderRollFrame(
        context: Context,
        fromCount: Int,
        toCount: Int,
        progress: Float,
        textSizeSp: Float = 54f
    ): Bitmap {
        val p = progress.coerceIn(0f, 1f)
        if (p >= 1f || fromCount == toCount) {
            return renderCountBitmap(context, toCount, textSizeSp)
        }

        val density = context.resources.displayMetrics.density
        val paint = createBoldPaint(context, textSizeSp)

        val fromText = fromCount.toString()
        val toText = toCount.toString()
        val fromBounds = Rect()
        val toBounds = Rect()
        paint.getTextBounds(fromText, 0, fromText.length, fromBounds)
        paint.getTextBounds(toText, 0, toText.length, toBounds)

        val padX = (2f * density).toInt()
        val padY = (1.5f * density).toInt()
        val width = (max(fromBounds.width(), toBounds.width()) + padX * 2).coerceAtLeast(1)
        val height = (max(fromBounds.height(), toBounds.height()) + padY * 2).coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Ease-out cubic for smooth mechanical deceleration
        val eased = 1f - (1f - p) * (1f - p) * (1f - p)
        // Increasing rolls upward (old goes up, new comes from bottom); decreasing rolls downward
        val direction = if (toCount > fromCount) -1f else 1f
        val travel = height.toFloat() * 1.1f

        val fromBaseY = padY - fromBounds.top.toFloat()
        val toBaseY = padY - toBounds.top.toFloat()

        // Draw outgoing numeral
        paint.alpha = ((1f - eased) * 255f).toInt().coerceIn(0, 255)
        canvas.drawText(
            fromText,
            padX - fromBounds.left.toFloat(),
            fromBaseY + direction * travel * eased,
            paint
        )

        // Draw incoming numeral
        paint.alpha = (eased * 255f).toInt().coerceIn(0, 255)
        canvas.drawText(
            toText,
            padX - toBounds.left.toFloat(),
            toBaseY - direction * travel * (1f - eased),
            paint
        )

        return bitmap
    }
}
