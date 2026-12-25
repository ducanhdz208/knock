package io.github.ducanhdz208.knock.ui.keeper

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Night
import io.github.ducanhdz208.knock.core.length
import io.github.ducanhdz208.knock.ui.glass.LiquidButton
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.Segments
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.Wheel
import io.github.ducanhdz208.knock.ui.parts.Wheels
import io.github.ducanhdz208.knock.ui.parts.clockOfDay
import io.github.ducanhdz208.knock.ui.parts.duration
import io.github.ducanhdz208.knock.ui.parts.rememberCardBackdrop
import io.github.ducanhdz208.knock.ui.parts.rememberWheelState
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import java.text.DateFormatSymbols

/** When the night begins and when it ends. [atStart]: which of the two the wheels show first. */
@Composable
fun NightSheet(night: Night, atStart: Boolean, onChange: (Night) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val locale = LocalConfiguration.current.locales[0]
    var start by remember { mutableStateOf(atStart) }
    // Steps of five are quicker to set. A time in between, from an older version, still shows.
    val step = remember { if (night.from % 5 == 0 && night.until % 5 == 0) 5 else 1 }
    val whole = remember { DateFormat.is24HourFormat(context) } // or two halves, a.m. and p.m.
    val span = if (whole) 24 else 12

    val first = if (start) night.from else night.until
    val hours = rememberWheelState(span, first / 60 % span)
    val minutes = rememberWheelState(60 / step, first % 60 / step)
    val half = rememberWheelState(2, first / 60 / 12, endless = false)

    fun edit(begin: Boolean) {
        start = begin
        val minute = if (begin) night.from else night.until
        hours.turnTo(minute / 60 % span)
        minutes.turnTo(minute % 60 / step)
        half.turnTo(minute / 60 / 12)
    }
    val turned = {
        val hour = if (whole) hours.value else hours.value + 12 * half.value
        val minute = hour * 60 + minutes.value * step
        onChange(if (start) night.copy(from = minute) else night.copy(until = minute))
    }

    Column(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.night), style = Type.title2)
            Text(context.duration(night.length), style = Type.subhead, color = palette.secondary)
        }
        Segments(2, if (start) 0 else 1, { edit(it == 0) }, height = 64.dp) { index ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(if (index == 0) R.string.night_from else R.string.night_until), style = Type.caption, color = palette.secondary)
                Text(context.clockOfDay(if (index == 0) night.from else night.until), style = Type.title3)
            }
        }
        Card {
            Wheels(*if (whole) arrayOf(hours, minutes) else arrayOf(hours, minutes, half)) {
                Wheel(
                    hours, stringResource(R.string.wheel_hour),
                    remember { List(span) { if (whole) "%02d".format(it) else "${if (it == 0) 12 else it}" } }, turned,
                )
                Text(":", style = Type.wheel)
                Wheel(minutes, stringResource(R.string.wheel_minute), remember { List(60 / step) { "%02d".format(it * step) } }, turned)
                if (!whole) {
                    Wheel(half, stringResource(R.string.wheel_half), remember(locale) { DateFormatSymbols(locale).amPmStrings.take(2) }, turned)
                }
            }
        }
        LiquidButton(
            onDone, rememberCardBackdrop(if (palette.dark) palette.card else palette.ground), Modifier.fillMaxWidth(),
            height = 54.dp, tint = palette.lamp,
        ) { Text(stringResource(R.string.done), style = Type.headline, color = palette.onLamp) }
    }
}
