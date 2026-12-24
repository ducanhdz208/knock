package io.github.ducanhdz208.knock.ui.parts

import android.content.Context
import android.text.format.DateFormat
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.MINUTE
import java.util.Date
import kotlin.math.ceil

/** "45 min", "2 h", "1 h 12 min". */
fun Context.duration(minutes: Int): String = when {
    minutes < 60 -> getString(R.string.duration_min, minutes)
    minutes % 60 == 0 -> getString(R.string.duration_h, minutes / 60)
    else -> getString(R.string.duration_h_min, minutes / 60, minutes % 60)
}

/** Whole minutes, rounded up, so that "1 min left" is never shown as 0. */
fun minutesUntil(end: Long, now: Long): Int = ceil((end - now).coerceAtLeast(0) / MINUTE.toDouble()).toInt()

/** The time of day, the way the phone is set to show it. */
fun Context.clock(time: Long): String = DateFormat.getTimeFormat(this).format(Date(time))

fun Context.clockOfDay(minute: Int): String {
    val calendar = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, minute / 60)
        set(java.util.Calendar.MINUTE, minute % 60)
    }
    return DateFormat.getTimeFormat(this).format(calendar.time)
}

/** "2:59", or "1:02:59" from an hour on. */
fun countdown(end: Long, now: Long): String {
    val seconds = ceil((end - now).coerceAtLeast(0) / 1000.0).toLong()
    val (h, m, s) = Triple(seconds / 3600, seconds / 60 % 60, seconds % 60)
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
