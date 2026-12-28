package io.github.ducanhdz208.knock.service

import androidx.compose.ui.graphics.toArgb
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.theme.paletteOf
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.input.InputManager
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.PathInterpolator
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.MINUTE
import kotlin.math.ceil

/**
 * A small black capsule at the top of the screen that says how much time is left.
 * It lies over the open app, so it is a plain view: touches go through it.
 */
class TimePill(private val context: Context) {

    private val windows = context.getSystemService(WindowManager::class.java)
    private var view: Capsule? = null

    /** "1 min left", for a few seconds. */
    fun showLastMinute(end: Long) = show(end, visibleFor = 5_000L)

    /** The last seconds, counted down. */
    fun showCountdown(end: Long) = show(end, visibleFor = 11_000L)

    /** "TikTok is open", for a person who has to walk in by themselves. */
    fun showOpen(app: String) {
        val name = if (app.length > 18) app.take(17).trimEnd() + "…" else app
        show(Long.MAX_VALUE, visibleFor = 5_000L, context.getString(R.string.pill_open, name))
    }

    private fun show(end: Long, visibleFor: Long, text: String? = null) {
        hide()
        val capsule = Capsule(end, SystemClock.uptimeMillis() + visibleFor, text)
        val density = context.resources.displayMetrics.density
        val top = windows.currentWindowMetrics.windowInsets
            .getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()).top
        val params = WindowManager.LayoutParams(
            capsule.neededWidth(), (40 * density).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = top + (6 * density).toInt()
            title = "Knock"
            // Android lets touches through to the app below only if that shines through a little.
            alpha = context.getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
        }
        windows.addView(capsule, params)
        view = capsule
    }

    fun hide() {
        view?.let(windows::removeViewImmediate)
        view = null
    }

    private inner class Capsule(private val end: Long, private val goneAt: Long, private val text: String?) : View(context) {

        private val density = resources.displayMetrics.density
        private val shownAt = SystemClock.uptimeMillis()
        private val ease = PathInterpolator(0.2f, 0.9f, 0.25f, 1f)
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF2000000.toInt() }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
            strokeCap = Paint.Cap.ROUND
        }
        private val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 15 * resources.configuration.fontScale.coerceAtMost(1.3f) * density
            typeface = Typeface.create(context.resources.getFont(R.font.inter), 600, false)
        }
        private val light = paletteOf(context.knock.house.settings.value.look, dark = true).lampMark.toArgb()
        private val oval = RectF()

        private fun label(): String {
            if (text != null) return text
            val seconds = ceil((end - System.currentTimeMillis()) / 1000.0).toInt().coerceAtLeast(0)
            return if (seconds > 30) context.getString(R.string.pill_last_minute)
            else context.getString(R.string.pill_seconds, seconds)
        }

        fun neededWidth(): Int {
            val labels = if (text != null) listOf(text) else listOf(
                context.getString(R.string.pill_last_minute), context.getString(R.string.pill_seconds, 10),
            )
            return (labels.maxOf(words::measureText) + 62 * density).toInt()
        }

        override fun onDraw(canvas: Canvas) {
            val now = SystemClock.uptimeMillis()
            val arriving = ease.getInterpolation(((now - shownAt) / 420f).coerceIn(0f, 1f))
            val leaving = ((goneAt - now) / 220f).coerceIn(0f, 1f)
            val shown = minOf(arriving, leaving)
            alpha = shown
            canvas.save()
            canvas.scale(0.6f + 0.4f * shown, 0.6f + 0.4f * shown, width / 2f, 0f)
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), height / 2f, height / 2f, fill)
            val radius = 7.5f * density
            val cx = 21 * density
            val cy = height / 2f
            oval.set(cx - radius, cy - radius, cx + radius, cy + radius)
            ring.color = 0x40FFFFFF
            canvas.drawOval(oval, ring)
            ring.color = light
            val left = ((end - System.currentTimeMillis()) / MINUTE.toFloat()).coerceIn(0f, 1f)
            canvas.drawArc(oval, -90f, 360f * left, false, ring)
            canvas.drawText(label(), 38 * density, cy - (words.ascent() + words.descent()) / 2, words)
            canvas.restore()
            if (now < goneAt) {
                val moving = arriving < 1f || leaving < 1f
                postInvalidateDelayed(if (moving) 0 else minOf(100, goneAt - now - 220).coerceAtLeast(0))
            }
        }
    }
}
