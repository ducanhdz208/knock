package io.github.ducanhdz208.knock.data

import io.github.ducanhdz208.knock.core.Door
import io.github.ducanhdz208.knock.core.Doorway
import io.github.ducanhdz208.knock.core.Focus
import io.github.ducanhdz208.knock.core.Knock
import io.github.ducanhdz208.knock.core.MINUTE
import io.github.ducanhdz208.knock.core.Outcome
import io.github.ducanhdz208.knock.core.Promise
import io.github.ducanhdz208.knock.core.Settings
import io.github.ducanhdz208.knock.core.Visit
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** Everything the app remembers. It all stays in this app's private folder on the phone. */
class House(folder: File, scope: CoroutineScope) {

    val settings = JsonStore(File(folder, "settings.json"), Settings.serializer(), Settings(), scope)
    val doorway = JsonStore(File(folder, "doorway.json"), Doorway.serializer(), Doorway(), scope)
    val knocks = JsonStore(
        File(folder, "knocks.json"), ListSerializer(Knock.serializer()), emptyList(), scope,
    )

    fun putDoor(door: Door) = settings.update { s ->
        val known = s.doors.any { it.packageName == door.packageName }
        s.copy(
            doors = if (known) s.doors.map { if (it.packageName == door.packageName) door else it }
            else s.doors + door,
        )
    }

    fun removeDoor(packageName: String) {
        settings.update { s -> s.copy(doors = s.doors.filter { it.packageName != packageName }) }
        doorway.update {
            it.copy(
                visits = it.visits - packageName,
                promises = it.promises - packageName,
                shutUntil = it.shutUntil - packageName,
            )
        }
    }

    /** The door opens now, for [minutes]. */
    fun letIn(packageName: String, minutes: Int, now: Long = System.currentTimeMillis()) =
        doorway.update {
            it.copy(
                visits = it.visits.filterValues { v -> v.until > now } +
                    (packageName to Visit(now, now + minutes * MINUTE)),
                promises = it.promises - packageName,
                shutUntil = it.shutUntil - packageName,
            )
        }

    /** The door may be opened after [wait] minutes. The offer stands for half an hour. */
    fun promise(packageName: String, wait: Int, minutes: Int, now: Long = System.currentTimeMillis()) =
        doorway.update {
            val opensAt = now + wait * MINUTE
            it.copy(promises = it.promises + (packageName to Promise(opensAt, minutes, opensAt + 30 * MINUTE)))
        }

    /** No more talking about this door for [minutes]. */
    fun shut(packageName: String, minutes: Int, now: Long = System.currentTimeMillis()) =
        doorway.update {
            it.copy(
                shutUntil = it.shutUntil + (packageName to now + minutes * MINUTE),
                promises = it.promises - packageName,
            )
        }

    fun openSideDoor(until: Long) = doorway.update { it.copy(sideDoorUntil = until) }

    /** Doors that are open now are shut, or a session could start with a visit under way. */
    fun startFocus(focus: Focus) = doorway.update {
        it.copy(focus = focus, visits = emptyMap(), promises = emptyMap(), sideDoorUntil = 0)
    }

    fun endFocus() = doorway.update { it.copy(focus = null) }

    fun record(knock: Knock) = knocks.update { (listOf(knock) + it).take(KEPT_KNOCKS) }

    fun opensSince(packageName: String, since: Long): Int = knocks.value.count {
        it.packageName == packageName && it.at >= since && it.outcome == Outcome.OPENED
    }

    private companion object {
        const val KEPT_KNOCKS = 1000
    }
}
