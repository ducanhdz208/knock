package io.github.ducanhdz208.knock

import com.sun.net.httpserver.HttpServer
import io.github.ducanhdz208.knock.core.Keeper
import io.github.ducanhdz208.knock.core.Tone
import io.github.ducanhdz208.knock.core.Why
import io.github.ducanhdz208.knock.keeper.Hearing
import io.github.ducanhdz208.knock.keeper.Turn
import io.github.ducanhdz208.knock.keeper.debugServer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.rules.ExternalResource
import java.net.InetSocketAddress
import java.time.LocalTime

/** A small server on this computer that plays Anthropic's or Google's part in a test. */
class StandInServer : ExternalResource() {

    class Request(val method: String, val path: String, val headers: Map<String, String>, val body: String) {
        val json: JsonObject get() = Json.parseToJsonElement(body).jsonObject
    }

    private lateinit var server: HttpServer
    private val answers = ArrayDeque<Pair<Int, String>>()
    val requests = mutableListOf<Request>()

    /** What it says from now on: one answer after the other, and the last one again and again. */
    fun answers(vararg next: Pair<Int, String>) {
        answers.clear()
        answers += next
        requests.clear()
    }

    override fun before() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests += Request(
                exchange.requestMethod, exchange.requestURI.path,
                exchange.requestHeaders.entries.associate { it.key.lowercase() to it.value.first() },
                exchange.requestBody.readBytes().decodeToString(),
            )
            val (status, text) = if (answers.size > 1) answers.removeFirst() else answers.first()
            val body = text.encodeToByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        debugServer = "http://127.0.0.1:${server.address.port}"
    }

    fun goOffline() = server.stop(0)

    override fun after() {
        server.stop(0)
        debugServer = null
    }
}

/** Somebody at the door of an app called Chat, and what was said so far. */
fun hearing(vararg turns: Turn, notes: String = "") = Hearing(
    "Chat", Why.LIMIT, turns.toList(), Keeper("Mia", Tone.DEADPAN, 3, notes), 2, LocalTime.of(9, 5), vietnamese = false,
)
