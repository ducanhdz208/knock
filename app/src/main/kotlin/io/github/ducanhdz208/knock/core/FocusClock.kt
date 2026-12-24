package io.github.ducanhdz208.knock.core

/** The part of a focus session that a moment falls into. */
data class Phase(val working: Boolean, val round: Int, val startedAt: Long, val endsAt: Long)

val Focus.endsAt: Long
    get() = startedAt + (rounds * workMinutes + (rounds - 1) * breakMinutes) * MINUTE

/** The phase at [now], or null before the start and after the end. */
fun Focus.phaseAt(now: Long): Phase? {
    if (now < startedAt || now >= endsAt) return null
    val work = workMinutes * MINUTE
    val pause = breakMinutes * MINUTE
    val round = ((now - startedAt) / (work + pause)).toInt()
    val roundStart = startedAt + round * (work + pause)
    val workEnd = roundStart + work
    return if (now < workEnd) {
        Phase(working = true, round = round + 1, startedAt = roundStart, endsAt = workEnd)
    } else {
        Phase(working = false, round = round + 1, startedAt = workEnd, endsAt = workEnd + pause)
    }
}
