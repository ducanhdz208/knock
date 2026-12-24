package io.github.ducanhdz208.knock.core

/** True if any rule in this version lets the person do something that [old] does not. */
fun Settings.isLooserThan(old: Settings): Boolean {
    if (old.rulesLocked && !rulesLocked) return true
    if (keeper.strictness < old.keeper.strictness) return true
    if (old.night.on && (!night.on || night.length < old.night.length)) return true
    return old.doors.any { before ->
        val after = door(before.packageName) ?: return@any true
        when (before.rule) {
            Rule.EVERY_VISIT -> after.rule != Rule.EVERY_VISIT
            Rule.DAILY_LIMIT -> after.rule == Rule.DAILY_LIMIT && after.dailyMinutes > before.dailyMinutes
        }
    }
}

/** Minutes from the start of the night to its end, across midnight if need be. */
private val Night.length: Int get() = (until - from + 24 * 60) % (24 * 60)
