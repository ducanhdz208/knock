package io.github.ducanhdz208.knock.ui.gate

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.ducanhdz208.knock.KnockApp
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Knock
import io.github.ducanhdz208.knock.core.Outcome
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.core.startOfDay
import io.github.ducanhdz208.knock.keeper.Cloud
import io.github.ducanhdz208.knock.keeper.Hearing
import io.github.ducanhdz208.knock.keeper.Limits
import io.github.ducanhdz208.knock.keeper.Lines
import io.github.ducanhdz208.knock.keeper.LocalJudge
import io.github.ducanhdz208.knock.keeper.Moment
import io.github.ducanhdz208.knock.keeper.NoVerdict
import io.github.ducanhdz208.knock.keeper.Ruling
import io.github.ducanhdz208.knock.keeper.Turn
import io.github.ducanhdz208.knock.keeper.Verdict
import io.github.ducanhdz208.knock.ui.parts.Mood
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZoneId

/** Where the talk at the door stands. */
data class GateState(
    val words: String, // what the keeper says
    val said: String? = null, // what the person said last
    val stage: Stage = Stage.TALKING,
    val minutes: Int = 0, // how long the visit may last
    val until: Long = 0, // when the door opens (WAITING), or when they may knock again (SHUT)
    val silent: String? = null, // who was asked but did not answer, so that the phone decided
) {
    enum class Stage { TALKING, THINKING, OPEN, WAITING, SHUT }

    val mood: Mood
        get() = when (stage) {
            Stage.TALKING -> Mood.WATCHING
            Stage.THINKING -> Mood.THINKING
            Stage.OPEN -> Mood.HAPPY
            Stage.WAITING -> Mood.WAITING
            Stage.SHUT -> Mood.SHUT
        }
}

/** Runs one talk at one door. It outlives a turn of the phone, but not the gate. */
class GateModel(private val app: KnockApp, val target: String, val why: Why) : ViewModel() {

    private val house = app.house
    val keeper = house.settings.value.keeper
    private val vietnamese = app.resources.configuration.locales[0].language == "vi"
    private val turns = mutableListOf<Turn>()
    private var shuts = 0
    private var decided = false

    private val current = MutableStateFlow(firstWords())
    val state: StateFlow<GateState> = current.asStateFlow()

    /** The card of the side door is up. */
    var sideDoorOpen by mutableStateOf(false)

    /** What came before still counts: a promise to wait for, or a door that was just shut. */
    private fun firstWords(): GateState {
        val now = System.currentTimeMillis()
        val promise = house.doorway.value.promises[target]
        val shutUntil = house.doorway.value.shutUntil[target] ?: 0L
        return when {
            promise != null && promise.expiresAt > now -> if (promise.opensAt > now) {
                GateState(
                    app.getString(R.string.gate_still_shut), stage = GateState.Stage.WAITING,
                    minutes = promise.minutes, until = promise.opensAt,
                )
            } else {
                GateState(
                    app.getString(R.string.gate_ready), stage = GateState.Stage.OPEN, minutes = promise.minutes,
                )
            }
            shutUntil > now -> GateState(
                app.getString(R.string.gate_still_shut), stage = GateState.Stage.SHUT, until = shutUntil,
            )
            // The visit that brings them here has only just ended.
            now - (house.doorway.value.visits[target]?.until ?: 0L) in 0..20_000L ->
                GateState(Lines.say(Moment.TIME_UP, keeper.tone, vietnamese, seed = 0))
            else -> GateState(Lines.hello(why, keeper.tone, vietnamese, seed = (now / 1000).toInt()))
        }
    }

    fun knock(text: String) {
        val reason = text.trim()
        if (reason.isEmpty() || current.value.stage == GateState.Stage.THINKING) return
        turns += Turn(fromPerson = true, reason)
        current.update { it.copy(said = reason, stage = GateState.Stage.THINKING, silent = null) }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val hearing = Hearing(
                appName = if (why == Why.RULES) "Knock" else app.apps.name(target),
                why = why,
                turns = turns.toList(),
                keeper = keeper,
                opensToday = house.opensSince(target, startOfDay(now, ZoneId.systemDefault())),
                time = LocalTime.now(),
                vietnamese = vietnamese,
            )
            val settings = house.settings.value
            val cloud = Cloud.of(settings.brain)
            val key = cloud?.let { app.secret(it).read() }
            val fromCloud = if (cloud == null || key == null) null else try {
                cloud.judge(key, settings.modelOf(cloud.brain)).judge(hearing)
            } catch (e: NoVerdict) {
                Log.w("Knock", "No verdict from ${cloud.title}", e)
                null
            }
            val verdict = fromCloud ?: LocalJudge().judge(hearing).also {
                // On the phone the answer is there at once. A beat of thought makes it an answer.
                if (key == null) delay(650)
            }
            announce(verdict, reason, silent = cloud?.title.takeIf { fromCloud == null })
        }
    }

    private fun announce(verdict: Verdict, reason: String, silent: String?) {
        turns += Turn(fromPerson = false, verdict.words, verdict)
        val now = System.currentTimeMillis()
        val outcome = when (verdict.ruling) {
            Ruling.OPEN -> Outcome.OPENED
            Ruling.WAIT -> Outcome.WAIT
            Ruling.SHUT -> Outcome.SHUT
            Ruling.ASK -> null
        }
        if (outcome != null) {
            decided = true
            house.record(Knock(now, target, outcome, verdict.minutes, reason, verdict.words))
        }
        val waitEnds = now + verdict.wait * 60_000L
        val stage = when (verdict.ruling) {
            Ruling.OPEN -> GateState.Stage.OPEN
            Ruling.WAIT -> GateState.Stage.WAITING.also { house.promise(target, verdict.wait, verdict.minutes, now) }
            Ruling.ASK -> GateState.Stage.TALKING
            // One no can be argued with. The second one stands for a while.
            Ruling.SHUT -> if (++shuts > 1) {
                house.shut(target, verdict.wait, now)
                GateState.Stage.SHUT
            } else {
                GateState.Stage.SHUT
            }
        }
        val mayArgue = verdict.ruling == Ruling.SHUT && shuts == 1
        current.update {
            it.copy(
                words = verdict.words, stage = stage, minutes = verdict.minutes,
                until = if (verdict.ruling == Ruling.WAIT || (verdict.ruling == Ruling.SHUT && !mayArgue)) waitEnds else 0,
                silent = silent,
            )
        }
    }

    /** The wait is over and the person is still here. */
    fun waitIsOver() = current.update {
        if (it.stage == GateState.Stage.WAITING) {
            it.copy(words = app.getString(R.string.gate_ready), stage = GateState.Stage.OPEN, until = 0)
        } else {
            GateState(Lines.hello(why, keeper.tone, vietnamese, seed = 1))
        }
    }

    fun goIn() = house.letIn(target, current.value.minutes.coerceAtLeast(1))

    fun openSideDoor(until: Long, minutes: Int) {
        decided = true
        house.record(Knock(System.currentTimeMillis(), target, Outcome.SIDE_DOOR, minutes))
        house.openSideDoor(until)
    }

    /** They turned around without a yes or a no. That is worth remembering too. */
    fun leave() {
        val state = current.value
        // A no they did not argue with stands, or the next visit could simply start over.
        if (state.stage == GateState.Stage.SHUT && state.until == 0L) {
            house.shut(target, turns.last().verdict?.wait ?: Limits.shut(keeper.strictness))
        }
        if (!decided) {
            decided = true
            house.record(Knock(System.currentTimeMillis(), target, Outcome.WALKED_AWAY, reason = state.said.orEmpty()))
        }
    }
}
