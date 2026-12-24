package io.github.ducanhdz208.knock

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ducanhdz208.knock.ui.MainScreen
import io.github.ducanhdz208.knock.ui.setup.SetupScreen
import io.github.ducanhdz208.knock.ui.theme.KnockTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val updatesWanted = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) updatesWanted.value = intent.action == ABOUT_UPDATES
        lifecycleScope.launch {
            // Android wants to ask something before it installs a new version.
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                knock.updates.question.filterNotNull().collect {
                    knock.updates.questionShown()
                    startActivity(it)
                }
            }
        }
        setContent {
            val settings by knock.house.settings.state.collectAsStateWithLifecycle()
            val updates by updatesWanted.collectAsStateWithLifecycle()
            KnockTheme {
                if (settings.setupDone) MainScreen(updates) { updatesWanted.value = false }
                else SetupScreen { knock.house.settings.update { it.copy(setupDone = true) } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ABOUT_UPDATES) updatesWanted.value = true
    }

    companion object {
        private const val ABOUT_UPDATES = "io.github.ducanhdz208.knock.UPDATES"

        fun aboutUpdates(context: Context): Intent =
            Intent(context, MainActivity::class.java).setAction(ABOUT_UPDATES).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
