package io.github.ducanhdz208.knock.ui.gate

import android.accessibilityservice.AccessibilityService
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Insets
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.BackHandler
import androidx.activity.setViewTreeOnBackPressedDispatcherOwner
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.theme.KnockTheme
import kotlin.math.abs

/**
 * The gate as a window of the door service.
 *
 * Some phones keep apps from opening a screen from the background, and drop [GateActivity] without
 * a word. A window like this one they allow. It stops nothing behind it, though. So as soon as it
 * hides the app, the home screen takes the app's place, and the app comes back when the door opens.
 */
class GateWindow(
    private val service: AccessibilityService,
    val target: String,
    why: Why,
    private val goHome: () -> Unit,
    private val bringBack: suspend () -> Unit,
    private val onGone: (wentIn: Boolean) -> Unit,
) : SavedStateRegistryOwner, OnBackPressedDispatcherOwner {

    private val windows = service.getSystemService(WindowManager::class.java)
    private val audio = service.getSystemService(AudioManager::class.java)

    // What an activity would bring along for the screen inside it.
    private val models = ViewModelStore()
    private val model = ViewModelProvider(
        models, viewModelFactory { initializer { GateModel(service.knock, target, why) } },
    )[GateModel::class]
    private val stages = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = stages
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry
    override val onBackPressedDispatcher = OnBackPressedDispatcher { leave() }

    private val view = Frame()
    private val calls = AudioManager.OnModeChangedListener { if (it != AudioManager.MODE_NORMAL) giveWay() }
    private var hidesApp = false
    private var home: String? = null
    private var leaving = false
    private var quietUntil = SystemClock.uptimeMillis() + QUIET

    init {
        saved.performRestore(null)
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
        view.setViewTreeOnBackPressedDispatcherOwner(this)
        view.addView(
            ComposeView(service).apply {
                setContent {
                    KnockTheme {
                        BackHandler { leave() }
                        GateScreen(
                            model,
                            onSettled = {
                                hidesApp = true
                                sendAppHome()
                            },
                            onOpening = bringBack,
                            onOpened = { remove(wentIn = true) },
                            onLeave = { leave() },
                        )
                    }
                }
            },
        )
        windows.addView(view, place())
        stages.currentState = Lifecycle.State.RESUMED
        isShowing = true
        // This window lies above everything, a ringing phone included.
        audio.addOnModeChangedListener(service.mainExecutor, calls)
    }

    private fun sendAppHome() {
        quietUntil = SystemClock.uptimeMillis() + QUIET
        goHome()
    }

    /** The [target] is in front again, though its door is shut. Some apps bring themselves back while they start. */
    fun keepOut() {
        if (hidesApp) sendAppHome()
    }

    /** Android says that Home or Recents was pressed. At first that is about the way here, or about the trip home. */
    fun goneElsewhere() {
        if (!isMakingWay()) leave()
    }

    private fun isMakingWay() = SystemClock.uptimeMillis() < quietUntil

    /** An app came to the front. Whatever comes while the [target] makes way is on the way home, the home screen last. */
    fun arrived(app: String) {
        if (app == target) return
        if (home == null || isMakingWay()) home = app else if (app != home) giveWay()
    }

    /** They turn around. */
    fun leave() {
        if (leaving) return
        leaving = true
        turnAway()
        view.animate().alpha(0f).setDuration(180).withEndAction { remove() }
    }

    /** Something else needs the screen, now. */
    fun giveWay() {
        turnAway()
        remove()
    }

    private fun turnAway() {
        model.leave()
        if (!hidesApp) sendAppHome() // so soon that the app is still there
    }

    private fun remove(wentIn: Boolean = false) {
        if (stages.currentState == Lifecycle.State.DESTROYED) return
        stages.currentState = Lifecycle.State.DESTROYED
        isShowing = false
        audio.removeOnModeChangedListener(calls)
        models.clear()
        windows.removeViewImmediate(view)
        onGone(wentIn)
    }

    /** The whole screen, except for a phone's buttons at the bottom: those stay in reach. */
    private fun place(): LayoutParams {
        val screen = windows.currentWindowMetrics
        val buttons = screen.windowInsets.getInsets(WindowInsets.Type.tappableElement()).bottom
        return LayoutParams(
            LayoutParams.MATCH_PARENT, screen.bounds.height() - buttons,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Watching outside also makes it leave the touches there to others.
            LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = service.getString(R.string.app_name)
            gravity = Gravity.TOP
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            softInputMode = LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            screenOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    /** Holds the screen and does what a phone does by itself for an activity. */
    private inner class Frame : FrameLayout(service) {

        private var startX = 0f
        private var startY = 0f

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            findOnBackInvokedDispatcher()?.let(onBackPressedDispatcher::setOnBackInvokedDispatcher)
        }

        override fun onConfigurationChanged(newConfig: Configuration) {
            super.onConfigurationChanged(newConfig)
            if (isAttachedToWindow) windows.updateViewLayout(this, place())
        }

        /** Android has handled a Back that arrives here as cancelled. */
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode != KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
            return true
        }

        /**
         * Nobody reports a trip home from the home screen, so this looks for it.
         *
         * A touch outside this window is one of the phone's buttons. All of them lead away from here,
         * unless Back has something to close first. Swipes from the edge are taken away half-way, or,
         * where this window lies above the phone's own gesture areas, end up here as a whole.
         */
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                }
                MotionEvent.ACTION_OUTSIDE ->
                    if (!hasSomethingToClose()) leave() else postDelayed({ if (hasSomethingToClose()) leave() }, 500)
                MotionEvent.ACTION_CANCEL -> if (startY > height - edge()) leave()
                MotionEvent.ACTION_UP -> {
                    val far = 56 * resources.displayMetrics.density
                    val aside = abs(event.x - startX)
                    if (startY > height - edge()) {
                        if (startY - event.y > far) leave()
                    } else if (startX < edge() || startX > width - edge()) {
                        if (aside > far && aside > abs(event.y - startY)) onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
            return super.dispatchTouchEvent(event)
        }

        private fun hasSomethingToClose(): Boolean =
            model.sideDoorOpen || rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true

        /** How far the phone's own swipes reach into the screen. With buttons there are none. */
        private fun edge(): Float {
            val insets = windows.currentWindowMetrics.windowInsets
            if (insets.getInsets(WindowInsets.Type.tappableElement()).bottom > 0) return 0f
            return 20 * resources.displayMetrics.density
        }

        /** Android tells a window nothing about the bars that it lies above. */
        private fun WindowInsets.withBars(): WindowInsets {
            val screen = windows.currentWindowMetrics.windowInsets
            val buttons = screen.getInsets(WindowInsets.Type.tappableElement()).bottom
            val below = if (buttons > 0) 0 else screen.getInsets(WindowInsets.Type.navigationBars()).bottom
            return WindowInsets.Builder(this)
                .setInsets(WindowInsets.Type.statusBars(), screen.getInsets(WindowInsets.Type.statusBars()))
                .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, below))
                .build()
        }

        override fun dispatchApplyWindowInsets(insets: WindowInsets): WindowInsets =
            super.dispatchApplyWindowInsets(insets.withBars())

        override fun dispatchWindowInsetsAnimationProgress(
            insets: WindowInsets, runningAnimations: List<WindowInsetsAnimation>,
        ): WindowInsets = super.dispatchWindowInsetsAnimationProgress(insets.withBars(), runningAnimations)
    }

    companion object {
        /** Android tells the news of a pressed button half a second late, a busy phone even later. */
        private const val QUIET = 2_500L

        /** True while the gate stands as a window. */
        var isShowing = false
            private set
    }
}
