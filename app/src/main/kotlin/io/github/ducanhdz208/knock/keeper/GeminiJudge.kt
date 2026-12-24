package io.github.ducanhdz208.knock.keeper

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val GOOGLE = "https://generativelanguage.googleapis.com"

/** Lets Gemini decide, with the person's own API key. A free one from Google AI Studio is enough. */
class GeminiJudge(private val apiKey: String, private val model: String) : Judge {

    override suspend fun judge(hearing: Hearing): Verdict {
        val request = request(hearing, model).toString()
        val reply = try {
            var reply = call("$model:generateContent", apiKey, request)
            if (reply.status >= 500) { // overloaded, as a rule for a moment
                delay(500)
                reply = call("$model:generateContent", apiKey, request)
            }
            reply
        } catch (e: IOException) {
            throw NoVerdict("no connection", e)
        }
        if (reply.status != HttpURLConnection.HTTP_OK) throw NoVerdict("HTTP ${reply.status}")
        return Limits.apply(CloudAnswer.read(textIn(reply.body)), hearing)
    }

    private fun textIn(body: String): String = try {
        val root = Json.parseToJsonElement(body).jsonObject
        val answer = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw NoVerdict("blocked: ${root["promptFeedback"]?.jsonObject?.get("blockReason")}")
        val end = answer["finishReason"]?.jsonPrimitive?.content
        if (end != "STOP") throw NoVerdict("stopped: $end")
        answer["content"]?.jsonObject?.get("parts")?.jsonArray.orEmpty()
            .map(JsonElement::jsonObject)
            .filter { it["thought"]?.jsonPrimitive?.booleanOrNull != true }
            .joinToString("") { it["text"]?.jsonPrimitive?.content.orEmpty() }
    } catch (e: SerializationException) {
        throw NoVerdict("unreadable reply", e)
    } catch (e: IllegalArgumentException) {
        throw NoVerdict("unexpected reply", e)
    }

    internal companion object {

        fun request(hearing: Hearing, model: String): JsonObject = buildJsonObject {
            putJsonObject("systemInstruction") { says(Briefing.houseRules(hearing)) }
            putJsonArray("contents") {
                for (turn in Briefing.talk(hearing)) addJsonObject {
                    put("role", if (turn.fromPerson) "user" else "model")
                    says(turn.text)
                }
            }
            putJsonObject("generationConfig") {
                put("maxOutputTokens", 4000) // includes the thinking; the answer itself is a line or two
                put("responseMimeType", "application/json")
                putJsonObject("responseSchema") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("ruling") {
                            put("type", "STRING")
                            putJsonArray("enum") { Ruling.entries.forEach { add(it.name) } }
                        }
                        putJsonObject("minutes") { put("type", "INTEGER") }
                        putJsonObject("wait_minutes") { put("type", "INTEGER") }
                        putJsonObject("words") { put("type", "STRING") }
                    }
                    putJsonArray("required") { CloudAnswer.FIELDS.forEach { add(it) } }
                    putJsonArray("propertyOrdering") { CloudAnswer.FIELDS.forEach { add(it) } }
                }
                // Flash thinks for a while unless it is told otherwise. Flash-Lite hardly does.
                if (model == GEMINI_FLASH) putJsonObject("thinkingConfig") { put("thinkingLevel", "LOW") }
            }
        }

        private fun JsonObjectBuilder.says(text: String) = putJsonArray("parts") { addJsonObject { put("text", text) } }
    }
}

internal suspend fun checkGeminiKey(apiKey: String, model: String): KeyCheck {
    val reply = try {
        call(model, apiKey)
    } catch (_: IOException) {
        return KeyCheck.OFFLINE
    }
    return when (reply.status) {
        200 -> if ("generateContent" in reply.body) KeyCheck.WORKS else KeyCheck.NO_MODEL
        400, 401, 403 -> KeyCheck.REJECTED // Google says 400 to a key it doesn't know
        404 -> KeyCheck.NO_MODEL
        429 -> KeyCheck.BUSY
        else -> KeyCheck.FAILED
    }
}

private class Reply(val status: Int, val body: String)

private suspend fun call(path: String, apiKey: String, body: String? = null): Reply = withContext(Dispatchers.IO) {
    val url = URL("${testServer ?: GOOGLE}/v1beta/models/$path")
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 8_000
        connection.readTimeout = 20_000 // somebody is standing at the door
        connection.instanceFollowRedirects = false // the key goes to this address and to no other
        connection.setRequestProperty("x-goog-api-key", apiKey)
        if (body != null) {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(body.encodeToByteArray()) }
        }
        val status = connection.responseCode
        val stream = if (status < 400) connection.inputStream else connection.errorStream
        Reply(status, stream?.use { it.readBytes().decodeToString() }.orEmpty())
    } finally {
        connection.disconnect()
    }
}
