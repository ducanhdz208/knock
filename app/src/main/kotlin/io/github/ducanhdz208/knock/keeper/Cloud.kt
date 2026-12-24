package io.github.ducanhdz208.knock.keeper

import androidx.annotation.StringRes
import io.github.ducanhdz208.knock.BuildConfig
import io.github.ducanhdz208.knock.R
import io.github.ducanhdz208.knock.core.Brain
import io.github.ducanhdz208.knock.core.Settings

/** Why a model could not decide. The phone then decides by itself. */
class NoVerdict(message: String, cause: Throwable? = null) : Exception(message, cause)

/** How a check of an API key went. */
enum class KeyCheck { WORKS, REJECTED, NO_MODEL, BUSY, OFFLINE, FAILED }

data class CloudModel(val id: String, val title: String, @StringRes val detail: Int)

internal const val CLAUDE_HAIKU = "claude-haiku-5-5"
internal const val GEMINI_FLASH = "gemini-3.8-flash"

/** The companies whose models can decide, each with the person's own key. */
enum class Cloud(val title: String, val brain: Brain, val models: List<CloudModel>) {
    CLAUDE(
        "Claude", Brain.CLAUDE,
        listOf(
            CloudModel(Settings.DEFAULT_MODEL, "Claude Opus 5.6", R.string.model_best),
            CloudModel("claude-sonnet-5-6", "Claude Sonnet 5.6", R.string.model_middle),
            CloudModel(CLAUDE_HAIKU, "Claude Haiku 5.5", R.string.model_cheapest),
        ),
    ),
    GEMINI(
        "Gemini", Brain.GEMINI,
        listOf(
            CloudModel(Settings.DEFAULT_GEMINI_MODEL, "Gemini 3.5 Flash-Lite", R.string.model_fastest),
            CloudModel(GEMINI_FLASH, "Gemini 3.8 Flash", R.string.model_better),
        ),
    );

    fun judge(apiKey: String, model: String): Judge = when (this) {
        CLAUDE -> ClaudeJudge(apiKey, model)
        GEMINI -> GeminiJudge(apiKey, model)
    }

    /** Asks for the model's details, which costs nothing, to see whether the key is good. */
    suspend fun check(apiKey: String, model: String): KeyCheck = when (this) {
        CLAUDE -> checkClaudeKey(apiKey, model)
        GEMINI -> checkGeminiKey(apiKey, model)
    }

    companion object {
        fun of(brain: Brain): Cloud? = entries.firstOrNull { it.brain == brain }
    }
}

/** Test builds can talk to a stand-in server, so tests need neither a key nor money. */
var debugServer: String? = null

/** The stand-in server, or null in a release. */
internal val testServer: String? get() = debugServer.takeIf { BuildConfig.BUILD_TYPE != "release" }
