package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.keeper.Cloud
import io.github.ducanhdz208.knock.keeper.GEMINI_FLASH
import io.github.ducanhdz208.knock.keeper.GeminiJudge
import io.github.ducanhdz208.knock.keeper.Hearing
import io.github.ducanhdz208.knock.keeper.KeyCheck
import io.github.ducanhdz208.knock.keeper.NoVerdict
import io.github.ducanhdz208.knock.keeper.Ruling
import io.github.ducanhdz208.knock.keeper.Turn
import io.github.ducanhdz208.knock.keeper.Verdict
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Talks to a server that plays Google's part. */
class GeminiJudgeTest {

    @get:Rule val server = StandInServer()

    private val lite = Cloud.GEMINI.models.first().id
    private val good = """{"ruling":"OPEN","minutes":5,"wait_minutes":0,"words":"Ok."}"""

    /** An answer the way generateContent gives it, with the thinking that must not be read out. */
    private fun answer(text: String, end: String = "STOP") = buildJsonObject {
        putJsonArray("candidates") {
            addJsonObject {
                putJsonObject("content") {
                    put("role", "model")
                    putJsonArray("parts") {
                        addJsonObject { put("text", "Hmm, let me see."); put("thought", true) }
                        addJsonObject { put("text", text) }
                    }
                }
                put("finishReason", end)
            }
        }
    }.toString()

    private fun judge(hearing: Hearing = hearing(Turn(true, "answer Linh")), model: String = lite) =
        runBlocking { GeminiJudge("not-a-real-key", model).judge(hearing) }

    @Test fun `a verdict is read, and capped by the house limits`() {
        server.answers(200 to answer("""{"ruling":"OPEN","minutes":300,"wait_minutes":0,"words":"Go ahead."}"""))
        assertEquals(Verdict(Ruling.OPEN, "Go ahead.", 20, 0), judge())
    }

    @Test fun `the key travels in a header, never in the address`() {
        server.answers(200 to answer(good))
        judge()
        val request = server.requests.single()
        assertEquals("POST", request.method)
        assertEquals("/v1beta/models/gemini-3.5-flash-lite:generateContent", request.path)
        assertEquals("not-a-real-key", request.headers["x-goog-api-key"])
        assertFalse("not-a-real-key" in request.path || "not-a-real-key" in request.body)
    }

    @Test fun `the request carries the reason and nothing about screen time`() {
        server.answers(200 to answer(good))
        judge(hearing(Turn(true, "trả lời Linh"), notes = "Chat is for my club"))
        val request = server.requests.single()
        val said = request.json["contents"]!!.jsonArray.single().toString()
        assertTrue("trả lời Linh" in said && "Chat is for my club" in said && "09:05" in said)
        assertTrue("Mia" in request.json["systemInstruction"].toString())
        assertFalse("used today" in request.body)
    }

    @Test fun `the talk so far is sent along, turn by turn`() {
        server.answers(200 to answer(good))
        val first = Verdict(Ruling.OPEN, "Ten.", 10)
        judge(hearing(Turn(true, "a break"), Turn(false, "Ten.", first), Turn(true, "make it 15")))
        val roles = server.requests.single().json["contents"]!!.jsonArray
            .map { it.jsonObject["role"]!!.jsonPrimitive.content }
        assertEquals(listOf("user", "model", "user"), roles)
    }

    @Test fun `only the model that likes to think long is told to be quick`() {
        server.answers(200 to answer(good))
        judge(model = lite)
        judge(model = GEMINI_FLASH)
        val thinking = server.requests.map { "thinkingConfig" in it.json["generationConfig"]!!.jsonObject }
        assertEquals(listOf(false, true), thinking)
    }

    @Test fun `a busy moment gets a second try`() {
        server.answers(503 to """{"error":{"code":503,"status":"UNAVAILABLE"}}""", 200 to answer(good))
        assertEquals(Ruling.OPEN, judge().ruling)
        assertEquals(2, server.requests.size)
    }

    @Test fun `whatever goes wrong ends in NoVerdict, so the phone can decide`() {
        val failures = mapOf(
            "blocked prompt" to (200 to """{"promptFeedback":{"blockReason":"PROHIBITED_CONTENT"}}"""),
            "blocked answer" to (200 to answer(good, end = "SAFETY")),
            "cut off" to (200 to answer(good.take(20), end = "MAX_TOKENS")),
            "not JSON" to (200 to answer("Sure, come in!")),
            "unknown ruling" to (200 to answer(good.replace("OPEN", "MAYBE"))),
            "no words" to (200 to answer(good.replace("Ok.", " "))),
            "a web page" to (200 to "<html>Sign in to the Wi-Fi</html>"),
            "another shape" to (200 to """{"candidates":"none"}"""),
            "bad key" to (400 to """{"error":{"code":400,"status":"INVALID_ARGUMENT"}}"""),
            "used up" to (429 to """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED"}}"""),
            "overloaded" to (503 to """{"error":{"code":503,"status":"UNAVAILABLE"}}"""),
            "sent elsewhere" to (302 to ""),
        )
        for ((name, answer) in failures) {
            server.answers(answer)
            assertThrows(name, NoVerdict::class.java) { judge() }
        }
        server.goOffline()
        assertThrows("no connection", NoVerdict::class.java) { judge() }
    }

    @Test fun `a key check knows why a key does not work`() = runBlocking {
        val able = """{"name":"models/$lite","supportedGenerationMethods":["generateContent"]}"""
        val expected = mapOf(
            (200 to able) to KeyCheck.WORKS,
            (200 to able.replace("generateContent", "embedContent")) to KeyCheck.NO_MODEL,
            // This is what Google really answers to a key it doesn't know.
            (400 to """{"error":{"code":400,"details":[{"reason":"API_KEY_INVALID"}]}}""") to KeyCheck.REJECTED,
            (403 to "{}") to KeyCheck.REJECTED,
            (404 to "{}") to KeyCheck.NO_MODEL,
            (429 to "{}") to KeyCheck.BUSY,
            (500 to "{}") to KeyCheck.FAILED,
        )
        for ((answer, result) in expected) {
            server.answers(answer)
            assertEquals("$answer", result, Cloud.GEMINI.check("not-a-real-key", lite))
        }
        server.goOffline()
        assertEquals(KeyCheck.OFFLINE, Cloud.GEMINI.check("not-a-real-key", lite))
    }
}
