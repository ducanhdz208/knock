package io.github.ducanhdz208.knock.ui.gate

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.theme.KnockTheme

/** The gate that stands in front of an app whose door is shut. */
class GateActivity : ComponentActivity() {

    private val model: GateModel by viewModels {
        viewModelFactory {
            initializer {
                GateModel(
                    knock,
                    intent.getStringExtra(TARGET) ?: packageName,
                    Why.entries[intent.getIntExtra(WHY, 0)],
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // It took so long that the gate already stands as a window. One is enough.
        if (GateWindow.isShowing) return finish()
        enableEdgeToEdge()
        setContent {
            KnockTheme {
                BackHandler { leave() }
                GateScreen(
                    model,
                    // Opaque as long as the gate stands, so that the app behind it really stops.
                    onSettled = { setTranslucent(false) },
                    onOpening = { setTranslucent(true) },
                    onOpened = { close() },
                    onLeave = { leave() },
                )
            }
        }
    }

    /** One gate at a time: a knock on another door starts a new talk. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val same = intent.getStringExtra(TARGET) == model.target && intent.getIntExtra(WHY, 0) == model.why.ordinal
        if (!same) {
            finish()
            startActivity(intent)
        }
    }

    override fun onStart() {
        super.onStart()
        isShowing = true
    }

    override fun onStop() {
        super.onStop()
        isShowing = false
        // Whoever goes away from the gate has left. Coming back means knocking again.
        if (!isChangingConfigurations && !isFinishing) {
            model.leave()
            finish()
        }
    }

    private fun close() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun leave() {
        model.leave()
        if (model.why != Why.RULES) {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        finish()
    }

    companion object {
        private const val TARGET = "target"
        private const val WHY = "why"

        /** True while the gate is on screen. */
        @Volatile
        var isShowing = false
            private set

        /** Right after the order to open it: did Android take that order? Some phones drop it without a word. */
        fun isComing(context: Context): Boolean =
            context.getSystemService(ActivityManager::class.java).appTasks.any { task ->
                // A task that ends at this moment has nothing more to tell.
                val info = runCatching { task.taskInfo }.getOrNull()
                info?.isRunning == true && info.baseIntent.component?.className == GateActivity::class.java.name
            }

        fun intent(context: Context, target: String, why: Why): Intent =
            Intent(context, GateActivity::class.java)
                .putExtra(TARGET, target)
                .putExtra(WHY, why.ordinal)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }
}
