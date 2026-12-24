package io.github.ducanhdz208.knock

import io.github.ducanhdz208.knock.keeper.debugServer
import io.github.ducanhdz208.knock.update.Release
import io.github.ducanhdz208.knock.update.Releases
import io.github.ducanhdz208.knock.update.isNewer
import io.github.ducanhdz208.knock.update.whatIsNew
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.security.MessageDigest

/** Talks to a server that plays GitHub's part. */
class ReleaseTest {

    @get:Rule val server = StandInServer()
    @get:Rule val folder = TemporaryFolder()

    private val apk = "This is the new version."
    private val sha256 = MessageDigest.getInstance("SHA-256").digest(apk.encodeToByteArray())
        .joinToString("") { "%02x".format(it) }

    private fun answer(
        tag: String = "v1.4.0", name: String = "Knock-1.4.0.apk", digest: String? = "sha256:$sha256", size: Int = apk.length,
    ) = """{"tag_name":"$tag","draft":false,"body":"## English\n\n- One\n\n## Tiếng Việt\n\n- Một","assets":[
        {"name":"notes.txt","size":3,"browser_download_url":"https://example.com/notes.txt"},
        {"name":"$name","size":$size,"digest":${digest?.let { "\"$it\"" }},"browser_download_url":"$debugServer/file"}]}"""

    private fun latest() = runBlocking { Releases.latest() }

    @Test fun `the newest release is read from GitHub's answer`() {
        server.answers(200 to answer())
        val release = latest()!!
        assertEquals("1.4.0", release.version)
        assertEquals(sha256, release.sha256)
        assertTrue(release.apk.endsWith("/file"))
        val request = server.requests.single()
        assertEquals("/repos/ducanhdz208/knock/releases/latest", request.path)
    }

    @Test fun `the question tells GitHub nothing about the phone or the person`() {
        server.answers(200 to answer())
        latest()
        val headers = server.requests.single().headers
        assertEquals("Knock", headers["user-agent"])
        assertFalse("authorization" in headers || "cookie" in headers)
    }

    @Test fun `a release that a phone can't check or install does not count`() {
        val useless = listOf(
            answer(name = "Knock.zip"), answer(digest = null), answer(digest = "md5:123"), answer(size = 0),
            answer(size = 2_000_000_000),
        )
        for (text in useless) {
            server.answers(200 to text)
            assertNull(latest())
        }
        server.answers(404 to "{}")
        assertNull("no release yet", latest())
    }

    @Test fun `trouble on the line is an IOException, never a crash`() {
        for (reply in listOf(200 to "<html>Sign in to the Wi-Fi</html>", 403 to "{}", 500 to "", 200 to "[]")) {
            server.answers(reply)
            assertThrows("$reply", IOException::class.java) { latest() }
        }
        server.goOffline()
        assertThrows(IOException::class.java) { latest() }
    }

    @Test fun `the file is kept only if it is the one that was announced`() {
        val file = folder.newFile()
        val good = Release("1.4.0", "$debugServer/file", apk.length.toLong(), sha256, "")
        fun download(release: Release, body: String): Float {
            var share = 0f
            server.answers(200 to body)
            runBlocking { Releases.download(release, file) { share = it } }
            return share
        }
        assertEquals(1f, download(good, apk))
        assertEquals(apk, file.readText())

        assertThrows("changed", IOException::class.java) { download(good, apk.replace("new", "bad")) }
        assertFalse("nothing is left to install", file.exists())
        assertThrows("too long", IOException::class.java) { download(good, "$apk And more.") }
        assertThrows("cut off", IOException::class.java) { download(good, apk.dropLast(3)) }
        assertFalse(file.exists())
    }

    @Test fun `versions are compared by number, not by letter`() {
        assertTrue(isNewer("1.10.0", than = "1.9.2"))
        assertTrue(isNewer("2.0", than = "1.99.99"))
        assertTrue(isNewer("1.3.1", than = "1.3"))
        assertFalse(isNewer("1.3.0", than = "1.3.0"))
        assertFalse(isNewer("1.3", than = "1.3.0"))
        assertFalse(isNewer("1.2.9", than = "1.3.0"))
        assertFalse(isNewer("1.4.0-beta", than = "1.3.0"))
        assertFalse(isNewer("", than = "1.3.0"))
    }

    @Test fun `each language sees its own part of the notes`() {
        val notes = "Intro\n\n## Tiếng Việt\n\n- Tự **cập nhật**\n- Chọn `ngôn ngữ`\n\n## English\r\n\r\n- Updates itself\r\n\r\n## Install\n\n- Tap"
        assertEquals(listOf("Tự cập nhật", "Chọn ngôn ngữ"), whatIsNew(notes, vietnamese = true))
        assertEquals(listOf("Updates itself"), whatIsNew(notes, vietnamese = false))
        assertEquals(emptyList<String>(), whatIsNew("Just text", vietnamese = false))
    }
}
