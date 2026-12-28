package io.github.ducanhdz208.knock.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.KeyguardManager
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.ducanhdz208.knock.BuildConfig
import io.github.ducanhdz208.knock.core.Answer
import io.github.ducanhdz208.knock.core.DoorPolicy
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.core.startOfDay
import io.github.ducanhdz208.knock.data.Arrivals
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.gate.GateActivity
import io.github.ducanhdz208.knock.ui.gate.GateWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId

/**
 * Notices which app comes to the front and, if it has a door that is shut, puts the gate in
 * front of it. It runs for as long as there are doors, with a notification that says so.
 *
 * It looks into Android's usage log a few times a second while the screen is on. An accessibility
 * service would be told at once, but some banking apps refuse to run next to one.
 */
class DoorService : Service() {

    private val scope = MainScope()

    /** Where the windows of this service live: they follow the screen's size, a service doesn't. */
    private val screen: Context by lazy {
        val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
    }
    private val pill by lazy { TimePill(screen) }
    private var lastStart = 0
    private var lookout: Job? = null

    /** The app the person is in, as far as we know. */
    private val inside = MutableStateFlow<String?>(null)
    private var watch: Job? = null

    /** The gate as a window, on phones that don't show it as a screen. */
    private var window: GateWindow? = null
    private var screensWork = true

    private val signals = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    lookout?.cancel()
                    stopWatching()
                    window?.giveWay()
                }
                // Without a lock there is nothing to unlock, and only this is reported.
                Intent.ACTION_SCREEN_ON -> if (!getSystemService(KeyguardManager::class.java).isKeyguardLocked) keepLookout()
                Intent.ACTION_USER_PRESENT -> keepLookout()
                CLOSE_DIALOGS -> when (intent.getStringExtra("reason")) {
                    "homekey", "recentapps" -> window?.goneElsewhere()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(CLOSE_DIALOGS)
        }
        ContextCompat.registerReceiver(this, signals, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        // A rule that changes while its app is open takes effect at once.
        scope.launch {
            combine(knock.house.settings.state, knock.house.doorway.state) { _, _ -> }
                .drop(1)
                .collect { inside.value?.let(::look) }
        }
        scope.launch {
            // Only the last start may be taken back. Android closes an app that leaves a newer one unanswered.
            knock.house.settings.state.collect { if (it.doors.isEmpty()) stopSelf(lastStart) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStart = startId
        if (!stayInView()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (knock.house.settings.value.doors.isEmpty()) stopSelf(startId) else keepLookout()
        return START_STICKY
    }

    /** Android lets a service run on only while a notification tells about it. */
    private fun stayInView(): Boolean = try {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, Notices.WATCH_ID, Notices.watching(this), type)
        true
    } catch (e: ForegroundServiceStartNotAllowedException) { // started again by Android, at a bad moment
        Log.w("Knock", "May not run now", e)
        false
    }

    /** The notification follows the language. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        stayInView()
    }

    /** Looks who comes to the front, again and again, until the screen goes off. */
    private fun keepLookout() {
        if (lookout?.isActive == true) return
        if (!getSystemService(PowerManager::class.java).isInteractive) return
        lookout = scope.launch {
            val arrivals = Arrivals(System.currentTimeMillis())
            lookAround()
            while (true) {
                delay(LOOK_EVERY)
                val app = withContext(Dispatchers.Default) { knock.usage.newInFront(arrivals) } ?: continue
                debug { "arrived: $app" }
                if (app != "android" && app != "com.android.systemui") arrived(app)
            }
        }
    }

    /** Finds out which app is in front without having seen it arrive, as after a restart. */
    private suspend fun lookAround() {
        val app = withContext(Dispatchers.Default) { knock.usage.inFront() } ?: return
        debug { "in front: $app" }
        arrived(app)
    }

    private inline fun debug(message: () -> String) {
        if (BuildConfig.DEBUG) Log.d("KnockDoor", message())
    }

    private fun arrived(app: String) {
        // Nothing new: it is being watched already, or it has no door to watch.
        if (app == inside.value && (watch?.isActive == true || knock.house.settings.value.door(app) == null)) return
        inside.value = app
        window?.arrived(app)
        look(app)
    }

    /** Asks the house rules about [app], acts on the answer, and comes back when it may change. */
    private fun look(app: String) {
        stopWatching()
        val house = knock.house
        if (house.settings.value.door(app) == null) return
        watch = scope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val answer = withContext(Dispatchers.Default) {
                    val zone = ZoneId.systemDefault()
                    DoorPolicy.answer(app, house.settings.value, house.doorway.value, now, zone) {
                        knock.usage.between(startOfDay(now, zone), now)[app] ?: 0L
                    }
                }
                debug { "$app: $answer" }
                when (answer) {
                    is Answer.Stop -> {
                        pill.hide()
                        stopAtDoor(app, answer.why)
                        return@launch
                    }
                    is Answer.Pass -> stayUntil(answer.checkAgainAt ?: return@launch)
                }
            }
        }
    }

    /** Waits while the person is inside, and tells them before the time is over. */
    private suspend fun stayUntil(end: Long) {
        delay(end - MINUTE - System.currentTimeMillis())
        if (end - System.currentTimeMillis() > 30_000L) pill.showLastMinute(end)
        delay(end - 10_000L - System.currentTimeMillis())
        pill.showCountdown(end)
        delay(end - System.currentTimeMillis())
        pill.hide()
    }

    private suspend fun stopAtDoor(app: String, why: Why) {
        if (!getSystemService(PowerManager::class.java).isInteractive) return
        window?.let { if (it.target == app) return it.keepOut() else it.giveWay() }
        if (screensWork) {
            startActivity(GateActivity.intent(this, app, why))
            if (GateActivity.isComing(this)) {
                delay(1500) // ends early: when the gate arrives, the watch on this app is over
                if (inside.value != app || GateActivity.isShowing) return
                screensWork = false
            }
        }
        window = try {
            GateWindow(
                screen, app, why, goHome = ::goHome, bringBack = { bringBack(app) },
                onGone = { wentIn ->
                    window = null
                    if (!wentIn) makeSureItLeft() else if (inside.value != app) pill.showOpen(knock.apps.name(app))
                },
            )
        } catch (e: RuntimeException) { // Android refuses windows in many ways. The home screen will do.
            Log.w("Knock", "Could not show the gate", e)
            goHome()
            null
        }
    }

    private fun goHome() {
        inside.value = null // until the home screen has arrived
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /** Where the phone drops the order to go home, the app still stands there once the gate is gone. */
    private fun makeSureItLeft() {
        scope.launch {
            delay(1500)
            if (window == null && !GateActivity.isShowing && lookout?.isActive == true) lookAround()
        }
    }

    /** Opens [app] behind the gate. Where the phone drops that order too, the person walks in by themselves. */
    private suspend fun bringBack(app: String) {
        packageManager.getLaunchIntentForPackage(app)?.let(::startActivity)
        withTimeoutOrNull(700 + LOOK_EVERY) { inside.first { it == app } }
    }

    override fun startActivity(intent: Intent) {
        if (!isDropped(windowInView = window != null)) super.startActivity(intent)
    }

    private fun stopWatching() {
        watch?.cancel()
        watch = null
        pill.hide()
    }

    override fun onDestroy() {
        stopWatching()
        window?.giveWay()
        unregisterReceiver(signals)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        /** Milliseconds between two looks. The gate comes that much later at most. */
        private const val LOOK_EVERY = 300L

        /** How Android says that Home or Recents was pressed. Only sending it is a thing of the past. */
        @Suppress("DEPRECATION")
        private const val CLOSE_DIALOGS = Intent.ACTION_CLOSE_SYSTEM_DIALOGS

        /** Knock may lie over other apps, which it needs for the gate. */
        fun mayStandInFront(context: Context): Boolean = Settings.canDrawOverlays(context)

        /** Starts it, if there is a door to watch and the person has allowed it. It ends by itself. */
        fun start(context: Context) {
            val knock = context.knock
            if (knock.house.settings.value.doors.isEmpty() || !mayStandInFront(context) || !knock.usage.isAllowed()) return
            try {
                context.startForegroundService(Intent(context, DoorService::class.java))
            } catch (e: ForegroundServiceStartNotAllowedException) { // the next occasion will do
                Log.w("Knock", "May not start now", e)
            }
        }
    }
}

/** Starts the service after the phone was switched on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) DoorService.start(context)
    }
}

/** Some phones end the service to save power. This brings it back within a quarter of an hour. */
class DoorCheck : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        DoorService.start(this)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        private const val ID = 2

        fun follow(context: Context, on: Boolean) {
            val jobs = context.getSystemService(JobScheduler::class.java)
            if (!on) return jobs.cancel(ID)
            if (jobs.getPendingJob(ID) != null) return
            jobs.schedule(
                JobInfo.Builder(ID, ComponentName(context, DoorCheck::class.java))
                    .setPeriodic(JobInfo.getMinPeriodMillis()).setPersisted(true).build(),
            )
        }
    }
}

/** Which orders to open a screen a phone drops: none, those of apps that show no window, or all. */
enum class Dropping { NOTHING, OUT_OF_VIEW, EVERYTHING }

/** Test builds can play such a phone. */
var debugDropping = Dropping.NOTHING

private fun isDropped(windowInView: Boolean): Boolean = BuildConfig.BUILD_TYPE != "release" &&
    (debugDropping == Dropping.EVERYTHING || debugDropping == Dropping.OUT_OF_VIEW && !windowInView)
