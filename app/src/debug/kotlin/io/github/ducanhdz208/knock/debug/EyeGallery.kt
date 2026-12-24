package io.github.ducanhdz208.knock.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.ducanhdz208.knock.core.Tone
import io.github.ducanhdz208.knock.ui.parts.Card
import io.github.ducanhdz208.knock.ui.parts.KeeperEye
import io.github.ducanhdz208.knock.ui.parts.Mood
import io.github.ducanhdz208.knock.ui.parts.Text
import io.github.ducanhdz208.knock.ui.parts.WeekChart
import io.github.ducanhdz208.knock.ui.theme.KnockTheme
import io.github.ducanhdz208.knock.ui.theme.LocalPalette
import io.github.ducanhdz208.knock.ui.theme.Type
import java.time.LocalDate

/** Moods from top to bottom, manners from left to right. */
class EyeGallery : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KnockTheme {
                Column(
                    Modifier.fillMaxSize().background(LocalPalette.current.ground).systemBarsPadding(),
                    Arrangement.SpaceEvenly, Alignment.CenterHorizontally,
                ) {
                    if (intent.hasExtra("chart")) {
                        val today = LocalDate.now()
                        val minutes = listOf(95, 142, 61, 0, 187, 74, 38)
                        Card(Modifier.padding(16.dp)) {
                            WeekChart(minutes.mapIndexed { i, m -> today.minusDays(6L - i) to m }, Modifier.padding(18.dp))
                        }
                        return@Column
                    }
                    for (mood in Mood.entries) {
                        Text(mood.name.lowercase(), style = Type.caption)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (tone in Tone.entries) KeeperEye(mood, tone, Modifier.size(84.dp))
                        }
                    }
                }
            }
        }
    }
}
