package io.github.ducanhdz208.knock.ui.parts

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import kotlinx.coroutines.launch

/**
 * A card that comes up from the bottom, a little in from the edges. It goes away with a swipe
 * down, a tap beside it, or Back. [item] is what it is about; null means there is no sheet.
 */
@Composable
fun <T : Any> Sheet(item: T?, title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.(T) -> Unit) {
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf<T?>(null) }
    var height by remember { mutableFloatStateOf(0f) }
    val hidden = remember { Animatable(1f) } // 0 when it is up, 1 when it is out of sight

    LaunchedEffect(item) {
        if (item != null) {
            shown = item
            hidden.animateTo(0f, spring(0.86f, 420f))
        } else if (shown != null) {
            hidden.animateTo(1f, spring(1f, 520f))
            shown = null
        }
    }
    val current = shown ?: return
    BackHandler { onDismiss() }

    val closeLabel = stringResource(R.string.close)
    Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawRect(Color.Black.copy(alpha = 0.38f * (1 - hidden.value))) }
                .pointerInput(Unit) { detectTapGestures { onDismiss() } }
                .semantics { dismiss(closeLabel) { onDismiss(); true } },
        )
        Column(
            Modifier.imePadding().navigationBarsPadding().padding(8.dp)
                .widthIn(max = 520.dp).fillMaxWidth()
                .onSizeChanged { height = it.height.toFloat() }
                .graphicsLayer { translationY = hidden.value * (height + 120f) }
                .clip(RoundedRectangle(38.dp)).background(if (palette.dark) palette.card else palette.ground)
                .pointerInput(Unit) { detectTapGestures { } } // taps on the card stay on the card
                .semantics { paneTitle = title }
                .draggable(
                    rememberDraggableState { delta ->
                        if (height > 0) scope.launch { hidden.snapTo((hidden.value + delta / height).coerceAtLeast(0f)) }
                    },
                    Orientation.Vertical,
                    onDragStopped = { velocity ->
                        if (hidden.value > 0.3f || velocity > 1400f) onDismiss()
                        else scope.launch { hidden.animateTo(0f, spring(0.86f, 420f)) }
                    },
                )
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.padding(top = 8.dp).size(38.dp, 5.dp).clip(Capsule()).background(palette.faint))
            Column(Modifier.fillMaxWidth().padding(16.dp)) { content(current) }
        }
    }
}
