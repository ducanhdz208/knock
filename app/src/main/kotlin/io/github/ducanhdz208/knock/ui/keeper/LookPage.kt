package io.github.ducanhdz208.knock.ui.keeper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Look
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.KeeperEye
import io.github.ducanhdz208.knock.ui.parts.Mood
import io.github.ducanhdz208.knock.ui.parts.Page
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import io.github.ducanhdz208.knock.ui.theme.ground
import io.github.ducanhdz208.knock.ui.theme.paletteOf

val Look.title: Int
    get() = when (this) {
        Look.LAMP -> R.string.look_lamp
        Look.DUSK -> R.string.look_dusk
        Look.SEA -> R.string.look_sea
        Look.AURORA -> R.string.look_aurora
    }

/** Every look as a small door of its own. A tap puts it on at once. */
@Composable
fun LookPage(onBack: () -> Unit) {
    val house = LocalContext.current.knock.house
    val settings by house.settings.state.collectAsStateWithLifecycle()
    Page(stringResource(R.string.look), onBack) {
        Column(Modifier.padding(top = 12.dp).selectableGroup(), Arrangement.spacedBy(12.dp)) {
            for (pair in Look.entries.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (look in pair) {
                        Sample(look, look == settings.look, Modifier.weight(1f)) { house.settings.update { it.copy(look = look) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Sample(look: Look, chosen: Boolean, modifier: Modifier, onChoose: () -> Unit) {
    val around = LocalPalette.current
    val palette = paletteOf(look, around.dark)
    val tone = LocalContext.current.knock.house.settings.value.keeper.tone
    val shape = RoundedRectangle(28.dp)
    CompositionLocalProvider(LocalPalette provides palette) {
        Column(
            modifier.clip(shape).ground(palette)
                .border(if (chosen) 2.5.dp else 1.dp, if (chosen) around.ink else around.rule, shape)
                .selectable(chosen, role = Role.RadioButton, onClick = onChoose)
                .padding(horizontal = 16.dp).padding(top = 26.dp, bottom = 16.dp),
            Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally,
        ) {
            KeeperEye(Mood.WATCHING, tone, Modifier.size(84.dp))
            Box(Modifier.fillMaxWidth().height(10.dp).clip(Capsule()).background(palette.lampBrush))
            Row(Modifier.fillMaxWidth().height(24.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(stringResource(look.title), style = Type.subheadStrong)
                if (chosen) Icon(Icons.Check, 20.dp)
            }
        }
    }
}
