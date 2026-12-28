package io.github.ducanhdz208.knock.ui.parts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import kotlinx.coroutines.launch

/** A button that has to be held for a second. The light fills it while the finger stays down. */
@Composable
fun HoldButton(text: String, modifier: Modifier = Modifier, onHeld: () -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val filled = remember { Animatable(0f) }
    val held by rememberUpdatedState(onHeld)
    Box(
        modifier.fillMaxWidth().heightIn(min = 54.dp)
            .graphicsLayer { val s = 1f - 0.02f * filled.value; scaleX = s; scaleY = s }
            .clip(Capsule()).background(palette.fill)
            .drawBehind { drawRect(palette.lampBrush, size = Size(size.width * filled.value, size.height)) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val filling = scope.launch {
                        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        filled.animateTo(1f, tween(1100, easing = LinearEasing))
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        held()
                    }
                    waitForUpOrCancellation()
                    filling.cancel()
                    scope.launch { filled.animateTo(0f, tween(220)) }
                }
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick { held(); true }
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        Alignment.Center,
    ) {
        Text(text, style = Type.headline, color = if (filled.value > 0.5f) palette.onLamp else palette.ink)
    }
}
