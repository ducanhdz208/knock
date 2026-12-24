package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.keeper.CLAUDE_HAIKU
import io.github.ducanhdz208.knock.keeper.ClaudeJudge
import io.github.ducanhdz208.knock.keeper.Cloud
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

/** Runs the real SDK against a server that plays Anthropic's part. */
class ClaudeJudgeTest {

    @get:Rule val server = StandInServer()

    private fun message(text: String, stop: String = "end_turn") = buildJsonObject {
        put("id", "msg_1")
        put("type", "message")
        put("role", "assistant")
        put("model", "claude-opus-5-6")
        putJsonArray("content") { addJsonObject { put("type", "text"); put("text", text) } }
        put("stop_reason", stop)
        putJsonObject("usage") { put("input_tokens", 1); put("output_tokens", 1) }
    }.toString()

    private fun judge(hearing: Hearing = hearing(Turn(true, "answer Linh")), model: String = "claude-opus-5-6") =
        runBlocking { ClaudeJudge("not-a-real-key", model).judge(hearing) }

    @Test fun `a verdict is read, and capped by the house limits`() {
        server.answers(200 to message("""{"ruling":"OPEN","minutes":300,"wait_minutes":0,"words":"Go ahead."}"""))
        assertEquals(Verdict(Ruling.OPEN, "Go ahead.", 20, 0), judge())
    }

    @Test fun `the request carries the reason and nothing about screen time`() {
        server.answers(200 to message("""{"ruling":"SHUT","minutes":0,"wait_minutes":15,"words":"No."}"""))
        judge(hearing(Turn(true, "answer Linh"), notes = "Chat is for my club"))
        val request = server.requests.single()
        val said = request.json["messages"]!!.jsonArray.single().jsonObject["content"].toString()
        assertTrue("answer Linh" in said && "Chat is for my club" in said && "09:05" in said)
        assertTrue("Mia" in request.json["system"].toString())
        assertFalse("used today" in request.body)
        assertEquals("low", request.json["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
        assertEquals("default", request.json["fallbacks"]!!.jsonPrimitive.content)
    }

    @Test fun `the talk so far is sent along, turn by turn`() {
        server.answers(200 to message("""{"ruling":"OPEN","minutes":15,"wait_minutes":0,"words":"Fifteen."}"""))
        val first = Verdict(Ruling.OPEN, "Ten.", 10)
        judge(hearing(Turn(true, "a break"), Turn(false, "Ten.", first), Turn(true, "make it 15")))
        val roles = server.requests.single().json["messages"]!!.jsonArray
            .map { it.jsonObject["role"]!!.jsonPrimitive.content }
        assertEquals(listOf("user", "assistant", "user"), roles)
    }

    @Test fun `no fallback model is asked for with Haiku, which has none`() {
        server.answers(200 to message("""{"ruling":"ASK","minutes":0,"wait_minutes":0,"words":"Why?"}"""))
        judge(model = CLAUDE_HAIKU)
        assertFalse("fallbacks" in server.requests.single().json)
    }

    @Test fun `whatever goes wrong ends in NoVerdict, so the phone can decide`() {
        val good = """{"ruling":"OPEN","minutes":5,"wait_minutes":0,"words":"Ok."}"""
        val failures = mapOf(
            "refused" to (200 to message(good, stop = "refusal")),
            "cut off" to (200 to message(good.take(20), stop = "max_tokens")),
            "schema failed" to (200 to message(good, stop = "schema_enforcement_failed")),
            "not JSON" to (200 to message("Sure, come in!")),
            "unknown ruling" to (200 to message(good.replace("OPEN", "MAYBE"))),
            "no words" to (200 to message(good.replace("Ok.", " "))),
            "bad key" to (401 to """{"type":"error","error":{"type":"authentication_error","message":"no"}}"""),
            "overloaded" to (529 to """{"type":"error","error":{"type":"overloaded_error","message":"busy"}}"""),
        )
        for ((name, answer) in failures) {
            server.answers(answer)
            assertThrows(name, NoVerdict::class.java) { judge() }
        }
        server.goOffline()
        assertThrows("no connection", NoVerdict::class.java) { judge() }
    }

    @Test fun `a key check tells a bad key from a bad line`() = runBlocking {
        server.answers(401 to """{"type":"error","error":{"type":"authentication_error","message":"no"}}""")
        assertEquals(KeyCheck.REJECTED, Cloud.CLAUDE.check("not-a-real-key", "claude-opus-5-6"))
        server.goOffline()
        assertEquals(KeyCheck.OFFLINE, Cloud.CLAUDE.check("not-a-real-key", "claude-opus-5-6"))
    }
}
