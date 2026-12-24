package io.github.ducanhdz208.knock.update

import io.github.ducanhdz208.knock.keeper.testServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** A version of Knock that is out. */
data class Release(val version: String, val apk: String, val size: Long, val sha256: String, val notes: String)

/** Knock's public releases on GitHub. They are read without an account, a key or a token. */
object Releases {

    private const val LATEST = "/repos/ducanhdz208/knock/releases/latest"
    private const val LARGEST = 100_000_000L
    private val json = Json { ignoreUnknownKeys = true }

    /** The newest release, or null when there is none that a phone could install. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val connection = open((testServer ?: "https://api.github.com") + LATEST)
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            when (val status = connection.responseCode) {
                200 -> read(connection.inputStream.use { it.readBytes().decodeToString() })
                404 -> null
                else -> throw IOException("GitHub said $status")
            }
        } finally {
            connection.disconnect()
        }
    }

    /** Fetches the APK and makes sure that it is, byte for byte, the one GitHub speaks of. */
    suspend fun download(release: Release, to: File, onShare: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val connection = open(release.apk)
        try {
            if (connection.responseCode != 200) throw IOException("GitHub said ${connection.responseCode}")
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            connection.inputStream.use { from ->
                to.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val count = from.read(buffer)
                        if (count < 0) break
                        done += count
                        if (done > release.size) throw IOException("Longer than announced")
                        digest.update(buffer, 0, count)
                        out.write(buffer, 0, count)
                        onShare(done / release.size.toFloat())
                    }
                }
            }
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (sha256 != release.sha256) throw IOException("Not the file that was announced")
        } catch (e: IOException) {
            to.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    internal fun read(text: String): Release? {
        val answer = try {
            json.decodeFromString(Answer.serializer(), text)
        } catch (e: SerializationException) {
            throw IOException("Unreadable answer", e)
        }
        val apk = answer.assets.firstOrNull { it.name.endsWith(".apk") } ?: return null
        val sha256 = apk.digest?.removePrefix("sha256:")?.takeIf { it.length == 64 } ?: return null
        if (apk.size !in 1..LARGEST) return null
        return Release(answer.tag.removePrefix("v"), apk.url, apk.size, sha256.lowercase(), answer.notes.orEmpty())
    }

    private fun open(address: String) = (URL(address).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        // Android would put the model of the phone here.
        setRequestProperty("User-Agent", "Knock")
    }

    @Serializable
    private data class Answer(
        @SerialName("tag_name") val tag: String,
        @SerialName("body") val notes: String? = null,
        val assets: List<Asset> = emptyList(),
    )

    @Serializable
    private data class Asset(
        val name: String,
        val size: Long,
        val digest: String? = null,
        @SerialName("browser_download_url") val url: String,
    )
}

/** Compares "1.10.0" with "1.9.2" number by number. Anything else counts as not newer. */
fun isNewer(version: String, than: String): Boolean {
    fun numbers(text: String): List<Int>? = text.split('.').map { it.toIntOrNull() }.takeIf { null !in it }?.filterNotNull()
    val a = numbers(version) ?: return false
    val b = numbers(than) ?: return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val difference = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (difference != 0) return difference > 0
    }
    return false
}

/** The part of the release notes under "## English" or "## Tiếng Việt", as plain lines. */
fun whatIsNew(notes: String, vietnamese: Boolean): List<String> {
    val heading = if (vietnamese) "Tiếng Việt" else "English"
    return notes.lines()
        .dropWhile { it.trim() != "## $heading" }.drop(1)
        .takeWhile { !it.startsWith("## ") }
        .map { it.trim().removePrefix("- ").replace("**", "").replace("`", "") }
        .filter { it.isNotEmpty() }
}
