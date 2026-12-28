package io.github.ducanhdz208.knock.core

import kotlinx.serialization.Serializable

/** When a door asks for a reason. */
@Serializable
enum class Rule { DAILY_LIMIT, EVERY_VISIT }

/** An app the person has put a door in front of. */
@Serializable
data class Door(
    val packageName: String,
    val rule: Rule = Rule.DAILY_LIMIT,
    val dailyMinutes: Int = 45,
)

@Serializable
enum class Tone { WARM, DIRECT, CHEEKY, DEADPAN }

/** The doorkeeper: who decides, and how. */
@Serializable
data class Keeper(
    val name: String = "Otto",
    val tone: Tone = Tone.WARM,
    val strictness: Int = 3, // 1 (easygoing) to 5 (iron)
    val notes: String = "",
)

/** Hours in which every door is shut. Minutes are counted from midnight. */
@Serializable
data class Night(
    val on: Boolean = false,
    val from: Int = 23 * 60,
    val until: Int = 6 * 60 + 30,
)

/** Where the decision is made. */
@Serializable
enum class Brain { PHONE, CLAUDE, GEMINI }

/** The colours of the app. */
@Serializable
enum class Look { LAMP, DUSK, SEA, AURORA }

/** Everything the person chose. */
@Serializable
data class Settings(
    val setupDone: Boolean = false,
    val doors: List<Door> = emptyList(),
    val keeper: Keeper = Keeper(),
    val night: Night = Night(),
    val brain: Brain = Brain.PHONE,
    val model: String = DEFAULT_MODEL, // Claude's
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val rulesLocked: Boolean = false,
    val focusMinutes: Int = 25,
    val focusInRounds: Boolean = false,
    val autoUpdate: Boolean = true,
    val look: Look = Look.LAMP,
) {
    fun door(packageName: String): Door? = doors.firstOrNull { it.packageName == packageName }

    /** With a door for exactly these apps. One that had a door before keeps its rule. */
    fun withDoors(packageNames: List<String>): Settings = copy(doors = packageNames.map { door(it) ?: Door(it) })

    fun modelOf(brain: Brain): String = if (brain == Brain.GEMINI) geminiModel else model

    fun withModel(brain: Brain, id: String): Settings =
        if (brain == Brain.GEMINI) copy(geminiModel = id) else copy(model = id)

    companion object {
        const val DEFAULT_MODEL = "claude-opus-5-6"
        const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
    }
}

/** A visit that is under way: the door is open between these two times (epoch milliseconds). */
@Serializable
data class Visit(val from: Long, val until: Long)

/** "Wait a little": from [opensAt] on, the person may walk in for [minutes]. */
@Serializable
data class Promise(val opensAt: Long, val minutes: Int, val expiresAt: Long)

/** A focus session. Rounds are separated by breaks; there is none after the last one. */
@Serializable
data class Focus(
    val startedAt: Long,
    val workMinutes: Int,
    val breakMinutes: Int = 0,
    val rounds: Int = 1,
)

/** What is open and what is shut right now. It is saved, so a restart changes nothing. */
@Serializable
data class Doorway(
    val visits: Map<String, Visit> = emptyMap(),
    val promises: Map<String, Promise> = emptyMap(),
    val shutUntil: Map<String, Long> = emptyMap(),
    val sideDoorUntil: Long = 0,
    val focus: Focus? = null,
)

@Serializable
enum class Outcome { OPENED, WAIT, SHUT, SIDE_DOOR, WALKED_AWAY }

/** One line in the log of knocks. */
@Serializable
data class Knock(
    val at: Long,
    val packageName: String,
    val outcome: Outcome,
    val minutes: Int = 0,
    val reason: String = "",
    val words: String = "",
)

const val MINUTE = 60_000L
