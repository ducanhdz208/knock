package io.github.ducanhdz208.knock.core

import java.time.Instant
import java.time.ZoneId

/** Why a door is shut. */
enum class Why { LIMIT, EVERY_VISIT, FOCUS, NIGHT, RULES }

/** What to do with someone who is standing in a doorway. */
sealed interface Answer {
    /** Let them be. If they are still inside at [checkAgainAt], ask again. */
    data class Pass(val checkAgainAt: Long? = null) : Answer

    /** Stop them at the door. */
    data class Stop(val why: Why) : Answer
}

/**
 * The house rules, and nothing else: no Android, no clock of its own, no storage.
 * Everything it needs comes in as an argument, which is what makes it easy to test.
 */
object DoorPolicy {

    fun answer(
        packageName: String,
        settings: Settings,
        doorway: Doorway,
        now: Long,
        zone: ZoneId,
        usedToday: () -> Long,
    ): Answer {
        val door = settings.door(packageName) ?: return Answer.Pass()

        if (doorway.sideDoorUntil > now) return Answer.Pass(doorway.sideDoorUntil)

        val visit = doorway.visits[packageName]
        if (visit != null && now >= visit.from && now < visit.until) return Answer.Pass(visit.until)

        val phase = doorway.focus?.phaseAt(now)
        if (phase != null && phase.working) return Answer.Stop(Why.FOCUS)

        val night = settings.night
        if (night.contains(now, zone)) return Answer.Stop(Why.NIGHT)

        // From here on they may be let in, but not past the next moment at which that changes.
        val nextChange = listOfNotNull(phase?.endsAt, night.nextStart(now, zone)).minOrNull()

        return when (door.rule) {
            Rule.EVERY_VISIT -> Answer.Stop(Why.EVERY_VISIT)
            Rule.DAILY_LIMIT -> {
                val left = door.dailyMinutes * MINUTE - usedToday()
                if (left <= 0) {
                    Answer.Stop(Why.LIMIT)
                } else {
                    Answer.Pass(minOf(now + left, nextChange ?: Long.MAX_VALUE))
                }
            }
        }
    }
}

private fun minuteOfDay(time: Long, zone: ZoneId): Int {
    val local = Instant.ofEpochMilli(time).atZone(zone)
    return local.hour * 60 + local.minute
}

/** True during night hours, which may run past midnight. */
fun Night.contains(now: Long, zone: ZoneId): Boolean {
    if (!on || from == until) return false
    val minute = minuteOfDay(now, zone)
    return if (from < until) minute in from until until else minute >= from || minute < until
}

/** The next time night hours begin, or null when they are off. */
fun Night.nextStart(now: Long, zone: ZoneId): Long? {
    if (!on || from == until) return null
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return listOf(today, today.plusDays(1))
        .map { it.atTime(from / 60, from % 60).atZone(zone).toInstant().toEpochMilli() }
        .first { it > now }
}

/** When the current night ends. Only meaningful while [contains] is true. */
fun Night.endsAt(now: Long, zone: ZoneId): Long {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return listOf(today, today.plusDays(1))
        .map { it.atTime(until / 60, until % 60).atZone(zone).toInstant().toEpochMilli() }
        .first { it > now }
}

/** Midnight at the start of the day that [now] falls on. */
fun startOfDay(now: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

/** Midnight at the end of the day that [now] falls on. */
fun endOfDay(now: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
        .toEpochMilli()
