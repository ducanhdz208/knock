package io.github.ducanhdz208.knock.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.glass.LiquidButton
import io.github.ducanhdz208.knock.ui.parts.KeeperEye
import io.github.ducanhdz208.knock.ui.parts.Mood
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import io.github.ducanhdz208.knock.ui.today.AddDoorsPage

/** The first start: what this is, which apps, and the two permissions it needs. */
@Composable
fun SetupScreen(onDone: () -> Unit) {
    val house = LocalContext.current.knock.house
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(step > 0) { step-- }
    AnimatedContent(
        step, label = "setup",
        transitionSpec = {
            val forward = if (targetState > initialState) 1 else -1
            (slideInHorizontally(tween(340)) { it / 3 * forward } + fadeIn(tween(260, 60))) togetherWith
                (slideOutHorizontally(tween(340)) { -it / 5 * forward } + fadeOut(tween(160)))
        },
    ) { at ->
        when (at) {
            0 -> Welcome { step = 1 }
            1 -> AddDoorsPage(
                onBack = { step = 0 },
                onAdd = { doors ->
                    doors.forEach(house::putDoor)
                    step = 2
                },
            )
            else -> Allow(onDone)
        }
    }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    val palette = LocalPalette.current
    val keeper = LocalContext.current.knock.house.settings.value.keeper
    Frame(stringResource(R.string.setup_start), onNext) {
        Spacer(Modifier.weight(1f))
        KeeperEye(Mood.WATCHING, keeper.tone, Modifier.size(224.dp))
        Text(
            stringResource(R.string.setup_title), Modifier.padding(top = 44.dp).semantics { heading() }, Type.largeTitle,
            align = TextAlign.Center,
        )
        Text(
            stringResource(R.string.setup_detail, keeper.name), Modifier.padding(top = 12.dp), Type.body, palette.secondary,
            TextAlign.Center,
        )
        Spacer(Modifier.weight(1.2f))
    }
}

@Composable
private fun Allow(onDone: () -> Unit) {
    val keeper = LocalContext.current.knock.house.settings.value.keeper
    val allowed = rememberAllowed()
    Frame(stringResource(if (allowed.enough) R.string.done else R.string.later), onDone, prominent = allowed.enough) {
        KeeperEye(if (allowed.enough) Mood.HAPPY else Mood.SHUT, keeper.tone, Modifier.padding(top = 28.dp).size(120.dp))
        Text(
            stringResource(R.string.allow_title, keeper.name), Modifier.padding(top = 22.dp, bottom = 20.dp).semantics { heading() },
            Type.title, align = TextAlign.Center,
        )
        PermissionList(allowed)
    }
}

/** A full screen with one button at the bottom. */
@Composable
private fun Frame(
    button: String, onButton: () -> Unit, prominent: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val palette = LocalPalette.current
    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize().background(palette.ground), Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(palette.ground), Alignment.TopCenter) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding(), Alignment.TopCenter) {
                val height = maxHeight
                Column(
                    Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp).padding(bottom = 110.dp)
                        .heightIn(min = height - 110.dp),
                    Arrangement.Top, Alignment.CenterHorizontally, content,
                )
            }
        }
        LiquidButton(
            onButton, backdrop,
            Modifier.widthIn(max = 520.dp).fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 14.dp),
            height = 54.dp, tint = if (prominent) palette.lamp else Color.Unspecified,
        ) { Text(button, style = Type.headline, color = if (prominent) palette.onLamp else palette.ink) }
    }
}
