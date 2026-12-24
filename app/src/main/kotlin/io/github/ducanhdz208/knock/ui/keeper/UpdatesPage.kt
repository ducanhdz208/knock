package io.github.ducanhdz208.knock.ui.keeper

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ducanhdz208.knock.BuildConfig
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.glass.LiquidButton
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.Divider
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.KeeperEye
import io.github.ducanhdz208.knock.ui.parts.Line
import io.github.ducanhdz208.knock.ui.parts.Mood
import io.github.ducanhdz208.knock.ui.parts.Page
import io.github.ducanhdz208.knock.ui.parts.Pill
import io.github.ducanhdz208.knock.ui.parts.Ring
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.rememberCardBackdrop
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import io.github.ducanhdz208.knock.update.UpdateState
import io.github.ducanhdz208.knock.update.whatIsNew
import kotlin.math.roundToInt

/** Which version this is, whether there is a newer one, and how it gets here. */
@Composable
fun UpdatesPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val app = context.knock
    val updates = app.updates
    val state by updates.state.collectAsStateWithLifecycle()
    val settings by app.house.settings.state.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(updates.mayInstall()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = updates.mayInstall() }

    // Whoever opens this page wants to know, so it looks at once.
    LaunchedEffect(Unit) { if (state !is UpdateState.Available) updates.look() }

    Page(stringResource(R.string.updates), onBack) {
        Column(
            Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 26.dp), Arrangement.spacedBy(4.dp),
            Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(150.dp), Alignment.Center) {
                (state as? UpdateState.Downloading)?.let { Ring({ it.share }, Modifier.fillMaxSize(), width = 4.dp) }
                KeeperEye(
                    when (state) {
                        is UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Installing -> Mood.THINKING
                        is UpdateState.Available, is UpdateState.Current -> Mood.HAPPY
                        is UpdateState.Failed -> Mood.WAITING
                        is UpdateState.Idle -> Mood.WATCHING
                    },
                    settings.keeper.tone, Modifier.size(124.dp),
                )
            }
            Text("Knock ${BuildConfig.VERSION_NAME}", Modifier.padding(top = 10.dp), Type.title2)
            Text(
                when (val now = state) {
                    is UpdateState.Idle, is UpdateState.Checking -> stringResource(R.string.update_checking)
                    is UpdateState.Current -> stringResource(R.string.update_current)
                    is UpdateState.Available -> stringResource(R.string.update_available, now.release.version)
                    is UpdateState.Downloading ->
                        stringResource(R.string.update_downloading, (now.share * 100).roundToInt())
                    is UpdateState.Installing -> stringResource(R.string.update_installing)
                    is UpdateState.Failed -> stringResource(
                        when (now.at) {
                            UpdateState.Step.LOOKING -> R.string.update_offline
                            UpdateState.Step.LOADING -> R.string.update_not_loaded
                            UpdateState.Step.INSTALLING -> R.string.update_failed
                        },
                    )
                },
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Type.subhead, palette.secondary, TextAlign.Center,
            )
            if (state is UpdateState.Failed) Pill(stringResource(R.string.update_again), updates::look, Modifier.padding(top = 10.dp))
        }

        (state as? UpdateState.Available)?.release?.let { release ->
            val vietnamese = LocalConfiguration.current.locales[0].language == "vi"
            val lines = remember(release, vietnamese) { whatIsNew(release.notes, vietnamese) }
            if (lines.isNotEmpty()) {
                Card(Modifier.padding(bottom = 16.dp)) {
                    Column(Modifier.padding(18.dp), Arrangement.spacedBy(8.dp)) {
                        for (line in lines) Text(line, style = Type.subhead)
                    }
                }
            }
            LiquidButton(
                { updates.installNow(release) }, rememberCardBackdrop(palette.ground), Modifier.fillMaxWidth().padding(bottom = 26.dp),
                height = 54.dp, tint = palette.lamp,
            ) { Text(stringResource(R.string.update_button), style = Type.headline, color = palette.onLamp) }
        }

        Card {
            SwitchLine(
                stringResource(R.string.update_auto), stringResource(R.string.update_auto_detail), Icons.Moon, settings.autoUpdate,
            ) { on -> app.house.settings.update { it.copy(autoUpdate = on) } }
            if (!allowed) {
                Divider(54.dp)
                Line(
                    stringResource(R.string.update_allow), icon = Icons.Shield, detail = stringResource(R.string.update_allow_detail),
                    trailing = {
                        Pill(
                            stringResource(R.string.turn_on),
                            {
                                val me = Uri.fromParts("package", context.packageName, null)
                                context.openSettings(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, me))
                            },
                        )
                    },
                )
            }
        }
    }
}
