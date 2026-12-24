package io.github.ducanhdz208.knock.keeper

import io.github.ducanhdz208.knock.core.Keeper
import io.github.ducanhdz208.knock.core.Why
import java.time.LocalTime

enum class Ruling { OPEN, WAIT, SHUT, ASK }

/**
 * What the keeper decided.
 * [minutes] is how long the visit may last. [wait] is how long until the door opens (WAIT)
 * or until the person may knock again (SHUT).
 */
data class Verdict(
    val ruling: Ruling,
    val words: String,
    val minutes: Int = 0,
    val wait: Int = 0,
)

/** One thing that was said at the door, with the ruling if the keeper said it. */
data class Turn(val fromPerson: Boolean, val text: String, val verdict: Verdict? = null)

/** All that a judge gets to know. Screen time is not in here, so it cannot leave the phone. */
data class Hearing(
    val appName: String,
    val why: Why,
    val turns: List<Turn>, // the last one is what the person just said
    val keeper: Keeper,
    val opensToday: Int,
    val time: LocalTime,
    val vietnamese: Boolean, // the app's language, for when theirs can't be told from the text
) {
    val reason: String get() = turns.last { it.fromPerson }.text
    val lastVerdict: Verdict? get() = turns.lastOrNull { !it.fromPerson }?.verdict
    val isLate: Boolean get() = time.hour >= 23 || time.hour < 5
}

interface Judge {
    suspend fun judge(hearing: Hearing): Verdict
}

/** The house limits for each strictness, 1 to 5. No judge can go beyond them. */
object Limits {
    private val longestVisit = intArrayOf(45, 30, 20, 15, 10)
    private val waits = intArrayOf(1, 2, 3, 5, 10)
    private val shuts = intArrayOf(5, 10, 20, 30, 60)

    /** Changing the rules is a short visit, whatever the reason. */
    const val RULES_MINUTES = 5

    fun longestVisit(strictness: Int) = longestVisit[strictness.coerceIn(1, 5) - 1]
    fun wait(strictness: Int) = waits[strictness.coerceIn(1, 5) - 1]
    fun shut(strictness: Int) = shuts[strictness.coerceIn(1, 5) - 1]

    fun apply(verdict: Verdict, hearing: Hearing): Verdict {
        val strictness = hearing.keeper.strictness
        val longest = if (hearing.why == Why.RULES) RULES_MINUTES else longestVisit(strictness)
        return when (verdict.ruling) {
            Ruling.OPEN -> verdict.copy(minutes = verdict.minutes.coerceIn(1, longest), wait = 0)
            Ruling.WAIT -> verdict.copy(
                minutes = verdict.minutes.coerceIn(1, longest),
                wait = verdict.wait.coerceIn(1, 15),
            )
            Ruling.SHUT -> verdict.copy(minutes = 0, wait = verdict.wait.coerceIn(1, 120))
            Ruling.ASK -> verdict.copy(minutes = 0, wait = 0)
        }
    }
}
