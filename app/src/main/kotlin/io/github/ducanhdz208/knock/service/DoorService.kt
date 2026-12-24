package io.github.ducanhdz208.knock.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import io.github.ducanhdz208.knock.BuildConfig
import io.github.ducanhdz208.knock.core.Answer
import io.github.ducanhdz208.knock.core.DoorPolicy
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.core.startOfDay
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.gate.GateActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * Notices which app comes to the front and, if it has a door that is shut, puts the gate in
 * front of it. Android runs it for as long as the person leaves it switched on.
 *
 * It asks Android for one thing only: the name of the app whose window just opened. Reading what
 * is on the screen is switched off in res/xml/door_service.xml.
 */
class DoorService : AccessibilityService() {

    private val scope = MainScope()
    private val pill by lazy { TimePill(this) }

    /** The app the person is in, as far as we know. */
    private var inside: String? = null
    private var watch: Job? = null

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> stopWatching()
                Intent.ACTION_USER_PRESENT -> lookAround()
            }
        }
    }

    override fun onServiceConnected() {
        connected.value = true
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) }
        ContextCompat.registerReceiver(this, screen, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        // A rule that changes while its app is open takes effect at once.
        scope.launch {
            combine(knock.house.settings.state, knock.house.doorway.state) { _, _ -> }
                .drop(1)
                .collect { inside?.let(::look) }
        }
        lookAround()
    }

    /** Finds out which app is in front without having seen it arrive, as after a restart. */
    private fun lookAround() {
        scope.launch {
            val app = withContext(Dispatchers.Default) { knock.usage.inFront() } ?: return@launch
            debug { "in front: $app" }
            arrived(app)
        }
    }

    private inline fun debug(message: () -> String) {
        if (BuildConfig.DEBUG) Log.d("KnockDoor", message())
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val app = event.packageName?.toString() ?: return
        if (app == "com.android.systemui" || app == "android" || app in keyboards()) return
        val window = event.className?.toString()
        debug { "window: $app $window" }
        scope.launch {
            // Bubbles and pop-ups of apps in the background open windows too. Those are not visits.
            val isVisit = app == inside || withContext(Dispatchers.Default) {
                isActivity(app, window) || knock.usage.inFront() == app
            }
            if (isVisit) arrived(app)
        }
    }

    private fun arrived(app: String) {
        if (app == inside && watch?.isActive == true) return
        inside = app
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
        startActivity(GateActivity.intent(this, app, why))
        // Should Android refuse to show the gate, the home screen will do.
        delay(1500)
        if (inside == app && !GateActivity.isShowing) performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun stopWatching() {
        watch?.cancel()
        watch = null
        pill.hide()
    }

    private fun isActivity(app: String, window: String?): Boolean {
        if (window == null) return false
        return try {
            packageManager.getActivityInfo(
                ComponentName(app, window), PackageManager.ComponentInfoFlags.of(0),
            )
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun keyboards(): Set<String> = getSystemService(InputMethodManager::class.java)
        .enabledInputMethodList.mapTo(HashSet()) { it.packageName }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        connected.value = false
        stopWatching()
        unregisterReceiver(screen)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private val connected = MutableStateFlow(false)

        /** True while Android keeps the service running. */
        val isRunning: StateFlow<Boolean> = connected.asStateFlow()

        /** True when the person has switched it on, even if Android has yet to start it. */
        fun isSwitchedOn(context: Context): Boolean {
            val me = ComponentName(context, DoorService::class.java)
            return Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty().split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
