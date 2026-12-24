package io.github.ducanhdz208.knock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ducanhdz208.knock.ui.MainScreen
import io.github.ducanhdz208.knock.ui.setup.SetupScreen
import io.github.ducanhdz208.knock.ui.theme.KnockTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by knock.house.settings.state.collectAsStateWithLifecycle()
            KnockTheme {
                if (settings.setupDone) MainScreen()
                else SetupScreen { knock.house.settings.update { it.copy(setupDone = true) } }
            }
        }
    }
}
