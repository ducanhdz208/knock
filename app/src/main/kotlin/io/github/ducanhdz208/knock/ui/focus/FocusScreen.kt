package io.github.ducanhdz208.knock.ui.focus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.Backdrop
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Focus
import io.github.ducanhdz208.knock.core.endsAt
import io.github.ducanhdz208.knock.core.phaseAt
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.glass.LiquidButton
import io.github.ducanhdz208.knock.ui.glass.LiquidToggle
import io.github.ducanhdz208.knock.ui.parts.AppIcon
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.HoldButton
import io.github.ducanhdz208.knock.ui.parts.Line
import io.github.ducanhdz208.knock.ui.parts.Ring
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.clock
import io.github.ducanhdz208.knock.ui.parts.countdown
import io.github.ducanhdz208.knock.ui.parts.rememberCardBackdrop
import io.github.ducanhdz208.knock.ui.parts.rememberNow
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type

private const val ROUNDS = 4

/** A break is a fifth of a round: 25 minutes of work, 5 of rest. */
private fun breakFor(minutes: Int) = (minutes / 5).coerceIn(3, 15)

@Composable
fun FocusScreen(backdrop: Backdrop) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val house = context.knock.house
    val settings by house.settings.state.collectAsStateWithLifecycle()
    val doorway by house.doorway.state.collectAsStateWithLifecycle()
    val now by rememberNow(1000)
    val focus = doorway.focus?.takeIf { it.phaseAt(now) != null }

    Text(stringResource(R.string.tab_focus), Modifier.semantics { heading() }, Type.largeTitle)
    AnimatedContent(
        focus, contentKey = { it != null }, label = "session", modifier = Modifier.fillMaxWidth(),
        transitionSpec = { fadeIn(tween(320, 90)) togetherWith fadeOut(tween(140)) },
    ) { session ->
        Column(
            Modifier.fillMaxWidth().padding(top = 26.dp), Arrangement.spacedBy(28.dp), Alignment.CenterHorizontally,
        ) {
            if (session == null) {
                Dial(
                    settings.focusMinutes, { minutes -> house.settings.update { it.copy(focusMinutes = minutes) } },
                    Modifier.widthIn(max = 340.dp).fillMaxWidth(0.84f),
                )
                Card {
                    Line(
                        stringResource(R.string.focus_rounds),
                        detail = stringResource(R.string.focus_rounds_detail, ROUNDS, breakFor(settings.focusMinutes)),
                        trailing = {
                            val label = stringResource(R.string.focus_rounds)
                            LiquidToggle(
                                { settings.focusInRounds },
                                { on -> house.settings.update { it.copy(focusInRounds = on) } },
                                rememberCardBackdrop(), Modifier.semantics { contentDescription = label },
                            )
                        },
                    )
                }
                LiquidButton(
                    {
                        val minutes = settings.focusMinutes
                        house.startFocus(
                            if (settings.focusInRounds) {
                                Focus(System.currentTimeMillis(), minutes, breakFor(minutes), ROUNDS)
                            } else {
                                Focus(System.currentTimeMillis(), minutes)
                            },
                        )
                    },
                    backdrop, Modifier.fillMaxWidth(), height = 54.dp, tint = palette.lamp,
                ) { Text(stringResource(R.string.focus_start), style = Type.headline, color = palette.onLamp) }
                Text(
                    stringResource(R.string.focus_idle), style = Type.footnote, color = palette.secondary,
                    align = TextAlign.Center,
                )
            } else {
                Session(session, now, settings.doors.map { it.packageName }) { house.endFocus() }
            }
        }
    }
}

@Composable
private fun Session(focus: Focus, now: Long, doors: List<String>, onEnd: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val phase = focus.phaseAt(now) ?: return
    Box(Modifier.widthIn(max = 340.dp).fillMaxWidth(0.84f), Alignment.Center) {
        Ring(
            { (phase.endsAt - now) / (phase.endsAt - phase.startedAt).toFloat() },
            Modifier.fillMaxWidth().aspect(), width = 14.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (focus.rounds > 1) {
                Text(
                    stringResource(if (phase.working) R.string.focus_working else R.string.focus_break),
                    style = Type.headline, color = palette.secondary,
                )
            }
            Text(countdown(phase.endsAt, now), style = Type.timer)
            Text(
                if (focus.rounds > 1) stringResource(R.string.focus_round, phase.round, focus.rounds)
                else stringResource(R.string.focus_until, context.clock(focus.endsAt)),
                style = Type.subhead, color = palette.secondary,
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (door in doors.take(7)) AppIcon(door, 36.dp, grey = phase.working)
    }
    HoldButton(stringResource(R.string.focus_hold_end), onHeld = onEnd)
}
