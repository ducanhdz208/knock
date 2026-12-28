package io.github.ducanhdz208.knock.ui.gate

import io.github.ducanhdz208.knock.ui.theme.ground
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.core.endsAt
import io.github.ducanhdz208.knock.core.phaseAt
import io.github.ducanhdz208.knock.core.startOfDay
import io.github.ducanhdz208.knock.knock
import io.github.ducanhdz208.knock.ui.glass.LiquidButton
import io.github.ducanhdz208.knock.ui.parts.AppIcon
import io.github.ducanhdz208.knock.ui.parts.Icon
import io.github.ducanhdz208.knock.ui.parts.Icons
import io.github.ducanhdz208.knock.ui.parts.KeeperEye
import io.github.ducanhdz208.knock.ui.parts.Mood
import io.github.ducanhdz208.knock.ui.parts.PUPIL
import io.github.ducanhdz208.knock.ui.parts.Ring
import io.github.ducanhdz208.knock.ui.parts.Sheet
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.clickableRound
import io.github.ducanhdz208.knock.ui.parts.clock
import io.github.ducanhdz208.knock.ui.parts.countdown
import io.github.ducanhdz208.knock.ui.parts.duration
import io.github.ducanhdz208.knock.ui.parts.minutesUntil
import io.github.ducanhdz208.knock.ui.parts.rememberAppIcon
import io.github.ducanhdz208.knock.ui.parts.rememberAppName
import io.github.ducanhdz208.knock.ui.parts.rememberNow
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import kotlin.math.hypot

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GateScreen(
    model: GateModel, onSettled: () -> Unit, onOpening: suspend () -> Unit, onOpened: () -> Unit, onLeave: () -> Unit,
) {
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val softKeyboard = LocalSoftwareKeyboardController.current
    val state by model.state.collectAsStateWithLifecycle()
    val now by rememberNow(1000)
    val backdrop = rememberLayerBackdrop()

    var typing by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.isImeVisible

    // The gate fades in over the app, and then turns opaque.
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        shown.animateTo(1f, tween(220))
        onSettled()
    }
    // On a yes, the pupil grows until the app is all there is.
    val hole = remember { Animatable(0f) }
    var pupil by remember { mutableStateOf(Offset.Zero) }
    var pupilRadius by remember { mutableFloatStateOf(0f) }
    var opening by remember { mutableStateOf(false) }
    fun open() {
        if (opening) return
        opening = true
        focus.clearFocus()
        scope.launch {
            onOpening()
            // First the eye opens wide, then the pupil.
            hole.animateTo(1f, tween(600, delayMillis = 240, easing = CubicBezierEasing(0.6f, 0f, 0.25f, 1f)))
            onOpened()
        }
    }

    // With a verdict on the table, the keyboard makes room for what to do next.
    LaunchedEffect(state.stage) {
        if (state.stage != GateState.Stage.TALKING && state.stage != GateState.Stage.THINKING) {
            focus.clearFocus()
            softKeyboard?.hide()
        }
    }
    LaunchedEffect(state.until, now) {
        if (state.until in 1..now) model.waitIsOver()
    }

    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } } // puts the keyboard away
            .graphicsLayer {
                alpha = shown.value
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                if (hole.value > 0f) {
                    val far = hypot(maxOf(pupil.x, size.width - pupil.x), maxOf(pupil.y, size.height - pupil.y))
                    val radius = pupilRadius + (far - pupilRadius) * hole.value
                    drawCircle(Color.Black, radius, pupil, blendMode = BlendMode.Clear)
                }
            },
    ) {
        GateBackground(model, Modifier.layerBackdrop(backdrop))

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GateHeader(model, now, Modifier.padding(top = 18.dp))

            Column(
                Modifier.weight(1f).widthIn(max = 460.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                val eyeSize by animateDpAsState(if (keyboard) 116.dp else 216.dp, spring(0.85f, 380f), label = "eye")
                Box(Modifier.padding(vertical = 16.dp).size(eyeSize + 30.dp), Alignment.Center) {
                    if (state.until > 0) {
                        val total = remember(state.until) { (state.until - System.currentTimeMillis()).coerceAtLeast(1) }
                        val smooth by rememberNow(250)
                        Ring({ (state.until - smooth) / total.toFloat() }, Modifier.fillMaxSize(), width = 5.dp)
                    }
                    KeeperEye(
                        mood = when {
                            opening -> Mood.OPENING
                            state.mood == Mood.WATCHING && typing -> Mood.LISTENING
                            else -> state.mood
                        },
                        tone = model.keeper.tone,
                        modifier = Modifier.size(eyeSize).onGloballyPositioned {
                            val bounds = it.boundsInRoot()
                            pupil = bounds.center
                            pupilRadius = bounds.width / 2 * PUPIL
                        },
                    )
                }
                Conversation(state, model.keeper.name)
            }

            Column(
                Modifier.widthIn(max = 460.dp).padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MainAction(state, model, now, backdrop) { model.goIn(); open() }
                if (state.stage != GateState.Stage.SHUT || state.until == 0L) {
                    ReasonField(state, backdrop, chips = model.why != Why.RULES, onTyping = { typing = it }, onSend = { model.knock(it) })
                }
                if (!keyboard) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                        LiquidButton(onLeave, backdrop, Modifier.weight(1f)) {
                            Text(stringResource(R.string.gate_leave), style = Type.headline)
                        }
                        if (model.why != Why.RULES) {
                            LiquidButton({ model.sideDoorOpen = true }, backdrop, Modifier.weight(1f)) {
                                Text(stringResource(R.string.side_door), style = Type.headline)
                            }
                        }
                    }
                }
            }
        }
    }

    Sheet(if (model.sideDoorOpen) Unit else null, stringResource(R.string.side_door), { model.sideDoorOpen = false }) {
        SideDoor { until, minutes ->
            model.sideDoorOpen = false
            model.openSideDoor(until, minutes)
            open()
        }
    }
}

/** The colours of the app that is being opened, as if its light fell on the door. */
@Composable
private fun GateBackground(model: GateModel, modifier: Modifier) {
    val palette = LocalPalette.current
    val icon = rememberAppIcon(model.target)
    Box(modifier.fillMaxSize().ground(palette)) {
        if (icon != null && model.why != Why.RULES) {
            Image(
                icon, null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }
                    .blur(120.dp).alpha((if (palette.dark) 0.30f else 0.15f) * if (palette.glows) 0.5f else 1f),
            )
        }
    }
}

@Composable
private fun GateHeader(model: GateModel, now: Long, modifier: Modifier) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val house = context.knock.house
    val rules = model.why == Why.RULES
    val name = if (rules) stringResource(R.string.gate_rules_name) else rememberAppName(model.target)
    var used by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        if (model.why == Why.LIMIT) {
            used = withContext(Dispatchers.Default) {
                val time = System.currentTimeMillis()
                val today = context.knock.usage.between(startOfDay(time, ZoneId.systemDefault()), time)
                ((today[model.target] ?: 0L) / MINUTE).toInt()
            }
        }
    }
    val reason = when (model.why) {
        Why.LIMIT -> stringResource(
            R.string.gate_limit, context.duration(used),
            context.duration(house.settings.value.door(model.target)?.dailyMinutes ?: 0),
        )
        Why.EVERY_VISIT -> stringResource(R.string.gate_visit)
        Why.FOCUS -> {
            val end = house.doorway.value.focus?.phaseAt(now)?.endsAt ?: now
            stringResource(R.string.gate_focus, context.duration(minutesUntil(end, now)))
        }
        Why.NIGHT -> stringResource(
            R.string.gate_night, context.clock(house.settings.value.night.endsAt(now, ZoneId.systemDefault())),
        )
        Why.RULES -> stringResource(R.string.gate_rules)
    }
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        if (rules) Icon(Icons.Lock, 26.dp) else AppIcon(model.target, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(name, Modifier.semantics { heading() }, Type.headline, maxLines = 1)
            Text(reason, style = Type.footnote, color = palette.secondary)
        }
    }
}

@Composable
private fun Conversation(state: GateState, keeper: String) {
    val palette = LocalPalette.current
    val thinking = stringResource(R.string.gate_thinking, keeper)
    Column(
        Modifier.fillMaxWidth().heightIn(min = 120.dp)
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                if (state.stage == GateState.Stage.THINKING) contentDescription = thinking
            },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.said != null) {
            Text(
                "“${state.said}”", style = Type.subhead, color = palette.secondary, align = TextAlign.Center,
                maxLines = 2,
            )
        }
        AnimatedContent(
            if (state.stage == GateState.Stage.THINKING) "" else state.words,
            transitionSpec = {
                (fadeIn(tween(260, 60)) + slideInVertically(tween(260, 60)) { it / 5 }) togetherWith fadeOut(tween(110))
            },
            label = "words",
        ) { words ->
            Text(words, Modifier.fillMaxWidth(), Type.title2, align = TextAlign.Center)
        }
        AnimatedVisibility(state.silent != null) {
            Text(
                stringResource(R.string.gate_phone_decided, state.silent.orEmpty()), style = Type.footnote, color = palette.secondary,
                align = TextAlign.Center,
            )
        }
    }
}

/** The way in, once there is one: open now, or counting down to it. */
@Composable
private fun MainAction(state: GateState, model: GateModel, now: Long, backdrop: Backdrop, onGoIn: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val open = state.stage == GateState.Stage.OPEN
    val text = when {
        open && model.why == Why.RULES -> stringResource(R.string.gate_edit_rules)
        open -> stringResource(R.string.gate_go_in, context.duration(state.minutes))
        state.stage == GateState.Stage.WAITING -> stringResource(R.string.gate_opens_in, countdown(state.until, now))
        state.stage == GateState.Stage.SHUT && state.until > 0 -> {
            Text(
                stringResource(R.string.gate_shut_for, context.duration(minutesUntil(state.until, now))),
                style = Type.subhead, color = palette.secondary, align = TextAlign.Center,
            )
            return
        }
        else -> return
    }
    LiquidButton(
        onGoIn, backdrop, Modifier.fillMaxWidth(), enabled = open, height = 54.dp,
        lit = open,
    ) { Text(text, style = Type.headline, color = if (open) palette.onLamp else palette.secondary) }
}

@Composable
private fun ReasonField(
    state: GateState, backdrop: Backdrop, chips: Boolean, onTyping: (Boolean) -> Unit, onSend: (String) -> Unit,
) {
    val palette = LocalPalette.current
    var text by rememberSaveable { mutableStateOf("") }
    val hint = stringResource(if (state.said == null) R.string.gate_hint else R.string.gate_hint_more)
    val busy = state.stage == GateState.Stage.THINKING
    fun send(words: String) {
        if (words.isBlank() || busy) return
        onSend(words)
        text = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (chips && state.said == null && state.stage == GateState.Stage.TALKING) {
            Row(
                Modifier.fullBleed(20.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                for (chip in listOf(R.string.chip_reply, R.string.chip_look_up, R.string.chip_break, R.string.chip_bored)) {
                    val words = stringResource(chip)
                    LiquidButton({ send(words) }, backdrop, height = 40.dp, floats = false) { Text(words, style = Type.subhead) }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .drawBackdrop(
                    backdrop, { RoundedRectangle(26.dp) },
                    effects = { vibrancy(); blur(6.dp.toPx()); lens(12.dp.toPx(), 20.dp.toPx()) },
                    onDrawSurface = { drawRect(palette.glass) },
                )
                .padding(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            BasicTextField(
                text, { text = it.take(300) },
                Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 9.dp).onFocusChanged { onTyping(it.isFocused) }
                    .onPreviewKeyEvent { event ->
                        // On a real keyboard, Enter sends and Shift+Enter starts a new line.
                        val enter = event.key == Key.Enter && !event.isShiftPressed
                        if (enter && event.type == KeyEventType.KeyDown) send(text)
                        enter
                    },
                textStyle = Type.body.copy(color = palette.ink), cursorBrush = SolidColor(palette.lampMark), maxLines = 4,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(text) }),
                decorationBox = { field ->
                    Box {
                        if (text.isEmpty()) Text(hint, color = palette.secondary, maxLines = 1)
                        field()
                    }
                },
            )
            val ready = text.isNotBlank() && !busy
            val label = stringResource(R.string.gate_send)
            Box(
                Modifier.size(40.dp).clip(Capsule()).background(if (ready) palette.lampBrush else SolidColor(palette.fill))
                    .clickableRound(ready, label) { send(text) },
                Alignment.Center,
            ) { Icon(Icons.ArrowUp, 20.dp, if (ready) palette.onLamp else palette.secondary) }
        }
    }
}

/** Lets a row reach the edges of the screen, past the [margin] of the column it is in. */
private fun Modifier.fullBleed(margin: Dp) = layout { measurable, constraints ->
    val extra = margin.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}
