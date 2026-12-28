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
import io.github.ducanhdz208.knock.service.DoorService
import io.github.ducanhdz208.knock.service.Notices
import io.github.ducanhdz208.knock.ui.MainScreen
import io.github.ducanhdz208.knock.ui.Wanted
import io.github.ducanhdz208.knock.ui.setup.SetupScreen
import io.github.ducanhdz208.knock.ui.theme.KnockTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** The page that a tapped notification is about. */
    private val wanted = MutableStateFlow<Wanted?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) wanted.value = pageOf(intent)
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
            val page by wanted.collectAsStateWithLifecycle()
            KnockTheme {
                if (settings.setupDone) MainScreen(page) { wanted.value = null }
                else SetupScreen { knock.house.settings.update { it.copy(setupDone = true) } }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pageOf(intent)?.let { wanted.value = it }
    }

    /** The person comes from Android's settings, or opens Knock because its doors stand open. */
    override fun onResume() {
        super.onResume()
        DoorService.start(this)
        if (DoorService.mayStandInFront(this)) Notices.hideNeedsPermission(this)
    }

    private fun pageOf(intent: Intent): Wanted? = when (intent.action) {
        ABOUT_UPDATES -> Wanted.UPDATES
        ABOUT_PERMISSIONS -> Wanted.PERMISSIONS
        else -> null
    }

    companion object {
        private const val ABOUT_UPDATES = "io.github.ducanhdz208.knock.UPDATES"

        private const val ABOUT_PERMISSIONS = "io.github.ducanhdz208.knock.PERMISSIONS"

        fun aboutUpdates(context: Context): Intent = about(context, ABOUT_UPDATES)

        fun aboutPermissions(context: Context): Intent = about(context, ABOUT_PERMISSIONS)

        private fun about(context: Context, page: String): Intent =
            Intent(context, MainActivity::class.java).setAction(page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
