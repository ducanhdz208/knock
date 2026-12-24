package io.github.ducanhdz208.knock.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.startOfDay
import io.github.ducanhdz208.knock.knock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** Time on screen today, per app, in minutes. Read again each time the screen comes into view. */
@Composable
fun rememberUsedToday(): Map<String, Int> {
    val usage = LocalContext.current.knock.usage
    val owner = LocalLifecycleOwner.current
    var used by remember { mutableStateOf(emptyMap<String, Int>()) }
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                used = withContext(Dispatchers.Default) {
                    val now = System.currentTimeMillis()
                    usage.between(startOfDay(now, ZoneId.systemDefault()), now).mapValues { (it.value / MINUTE).toInt() }
                }
                delay(30_000)
            }
        }
    }
    return used
}

/** Minutes behind the doors for each of the last seven days, or null while they are being read. */
@Composable
fun rememberWeek(packageNames: Set<String>): List<Pair<LocalDate, Int>>? {
    val usage = LocalContext.current.knock.usage
    var week by remember { mutableStateOf<List<Pair<LocalDate, Int>>?>(null) }
    LaunchedEffect(packageNames) {
        week = withContext(Dispatchers.Default) {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            (6L downTo 0L).map { ago ->
                val day = today.minusDays(ago)
                val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
                val until = minOf(
                    day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), System.currentTimeMillis(),
                )
                val used = usage.between(from, until).filterKeys { it in packageNames }.values.sum()
                day to (used / MINUTE).toInt()
            }
        }
    }
    return week
}
