package io.github.ducanhdz208.knock.service

import androidx.compose.ui.graphics.toArgb
import io.github.ducanhdz208.knock.ui.theme.paletteOf
import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.ducanhdz208.knock.MainActivity
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Focus
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Phase
import io.github.ducanhdz208.knock.core.phaseAt
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.parts.clock

/** Everything Knock says in notifications: the timer of a focus session, its calls, and what it needs. */
object Notices {

    private const val TIMER = "timer"
    private const val TURNS = "turns"
    private const val TIMER_ID = 1
    private const val TURN_ID = 2
    private const val UPDATES = "updates"
    private const val UPDATE_ID = 3
    private const val WATCH = "watch"
    const val WATCH_ID = 4
    private const val NEEDS_ID = 5

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(TIMER, context.getString(R.string.channel_timer), NotificationManager.IMPORTANCE_LOW),
        )
        manager.createNotificationChannel(
            NotificationChannel(TURNS, context.getString(R.string.channel_turns), NotificationManager.IMPORTANCE_HIGH),
        )
        manager.createNotificationChannel(
            NotificationChannel(WATCH, context.getString(R.string.channel_watch), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) },
        )
        manager.createNotificationChannel(
            NotificationChannel(UPDATES, context.getString(R.string.updates), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    /** Stands for as long as the doors are watched. Android asks for that. */
    fun watching(context: Context): Notification =
        build(context, WATCH, context.getString(R.string.watching), context.getString(R.string.watching_text))
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()

    /** The doors stand open until the person allows something. */
    fun needsPermission(context: Context) {
        val open = PendingIntent.getActivity(
            context, NEEDS_ID, MainActivity.aboutPermissions(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        show(
            context, NEEDS_ID,
            build(context, UPDATES, context.getString(R.string.needs_title), context.getString(R.string.needs_text))
                .setContentIntent(open).setAutoCancel(true),
        )
    }

    fun hideNeedsPermission(context: Context) = NotificationManagerCompat.from(context).cancel(NEEDS_ID)

    /** A new version waits for a tap: on Android's own question, or on the page about updates. */
    fun updateReady(context: Context, version: String, install: Intent?) {
        val open = PendingIntent.getActivity(
            context, UPDATE_ID, install ?: MainActivity.aboutUpdates(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = context.getString(R.string.update_ready, version)
        show(
            context, UPDATE_ID,
            build(context, UPDATES, title, context.getString(R.string.update_ready_text)).setContentIntent(open).setAutoCancel(true),
        )
    }

    fun updated(context: Context, version: String) = show(
        context, UPDATE_ID,
        build(context, UPDATES, context.getString(R.string.update_done, version), context.getString(R.string.update_done_text))
            .setAutoCancel(true),
    )

    fun hideUpdate(context: Context) = NotificationManagerCompat.from(context).cancel(UPDATE_ID)

    fun mayShow(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun showTimer(context: Context, phase: Phase) {
        val title = context.getString(if (phase.working) R.string.focus_working else R.string.focus_break)
        show(
            context, TIMER_ID,
            build(context, TIMER, title, context.getString(R.string.focus_until, context.clock(phase.endsAt)))
                .setOngoing(true)
                .setSilent(true)
                .setWhen(phase.endsAt)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setRequestPromotedOngoing(true)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH),
        )
    }

    fun hideTimer(context: Context) = NotificationManagerCompat.from(context).cancel(TIMER_ID)

    fun announce(context: Context, title: String, text: String) =
        show(context, TURN_ID, build(context, TURNS, title, text).setAutoCancel(true).setTimeoutAfter(10 * MINUTE))

    private fun build(context: Context, channel: String, title: String, text: String): NotificationCompat.Builder {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_eye)
            .setColor(paletteOf(context.knock.house.settings.value.look, dark = false).lampMark.toArgb())
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
    }

    @SuppressLint("MissingPermission") // checked in mayShow
    private fun show(context: Context, id: Int, notice: NotificationCompat.Builder) {
        if (mayShow(context)) NotificationManagerCompat.from(context).notify(id, notice.build())
    }
}

/** Keeps the timer notification and the next alarm in step with the focus session. */
object FocusAlarm {

    fun follow(context: Context, focus: Focus?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val phase = focus?.phaseAt(System.currentTimeMillis())
        if (phase == null) {
            alarms.cancel(ring(context))
            Notices.hideTimer(context)
            if (focus != null) context.knock.house.endFocus() // it ran out while the phone was off
        } else {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, phase.endsAt, ring(context))
            Notices.showTimer(context, phase)
        }
    }

    private fun ring(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, FocusReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Runs when a round or a break is over. */
class FocusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val focus = context.knock.house.doorway.value.focus ?: return
        // Alarms may come a moment early.
        val phase = focus.phaseAt(System.currentTimeMillis() + 500)
        val (title, text) = when {
            phase == null -> R.string.focus_done_title to context.getString(R.string.focus_done_text)
            phase.working ->
                R.string.focus_back_title to context.getString(R.string.focus_back_text, focus.workMinutes)
            else ->
                R.string.focus_break_title to context.getString(R.string.focus_break_text, focus.breakMinutes)
        }
        Notices.announce(context, context.getString(title), text)
        if (phase == null) context.knock.house.endFocus() else FocusAlarm.follow(context, focus)
    }
}
