package io.github.ducanhdz208.knock.keeper

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.NotFoundException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaJsonOutputFormat
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.time.Duration

private fun claudeClient(apiKey: String): AnthropicClient = AnthropicOkHttpClient.builder()
    .apiKey(apiKey)
    .timeout(Duration.ofSeconds(20)) // somebody is standing at the door
    .maxRetries(1)
    .apply { testServer?.let(::baseUrl) }
    .build()

/** Lets Claude decide, with the person's own API key. */
class ClaudeJudge(apiKey: String, private val model: String) : Judge {

    private val client by lazy { claudeClient(apiKey) }

    override suspend fun judge(hearing: Hearing): Verdict {
        val params = MessageCreateParams.builder()
            .model(model)
            .maxTokens(4000L) // includes the thinking; the answer itself is a line or two
            .system(Briefing.houseRules(hearing))
            .outputConfig(
                BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.LOW).format(ANSWER_FORMAT).build(),
            )
        if (model != CLAUDE_HAIKU) {
            // If a safety check turns a request down, Anthropic hands it to another model.
            params.fallbacksDefault().addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
        }
        for (turn in Briefing.talk(hearing)) {
            if (turn.fromPerson) params.addUserMessage(turn.text) else params.addAssistantMessage(turn.text)
        }
        val message = try {
            runInterruptible(Dispatchers.IO) { client.beta().messages().create(params.build()) }
        } catch (e: AnthropicException) {
            throw NoVerdict(e.javaClass.simpleName, e)
        }
        val stop = message.stopReason().orElse(null)
        if (stop != BetaStopReason.END_TURN) throw NoVerdict("stopped: $stop")
        val text = message.content().lastOrNull { it.isText() }?.asText()?.text()
            ?: throw NoVerdict("no text")
        return Limits.apply(CloudAnswer.read(text), hearing)
    }

    private companion object {
        val ANSWER_FORMAT: BetaJsonOutputFormat = BetaJsonOutputFormat.builder()
            .schema(
                BetaJsonOutputFormat.Schema.builder()
                    .putAdditionalProperty("type", JsonValue.from("object"))
                    .putAdditionalProperty(
                        "properties",
                        JsonValue.from(
                            mapOf(
                                "ruling" to mapOf("type" to "string", "enum" to Ruling.entries.map { it.name }),
                                "minutes" to mapOf("type" to "integer"),
                                "wait_minutes" to mapOf("type" to "integer"),
                                "words" to mapOf("type" to "string"),
                            ),
                        ),
                    )
                    .putAdditionalProperty("required", JsonValue.from(CloudAnswer.FIELDS))
                    .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                    .build(),
            )
            .build()
    }
}

internal suspend fun checkClaudeKey(apiKey: String, model: String): KeyCheck = try {
    runInterruptible(Dispatchers.IO) { claudeClient(apiKey).models().retrieve(model) }
    KeyCheck.WORKS
} catch (_: UnauthorizedException) {
    KeyCheck.REJECTED
} catch (_: PermissionDeniedException) {
    KeyCheck.REJECTED
} catch (_: NotFoundException) {
    KeyCheck.NO_MODEL
} catch (_: RateLimitException) {
    KeyCheck.BUSY
} catch (_: AnthropicIoException) {
    KeyCheck.OFFLINE
} catch (_: AnthropicException) {
    KeyCheck.FAILED
}
