package nc.kasup.noctis.android

import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.security.MessageDigest
import java.time.LocalDateTime
import kotlin.concurrent.thread
import nc.kasup.noctis.domain.Release
import nc.kasup.noctis.domain.toText
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class GitHubTest {
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val requests = mutableListOf<List<String>>()
    private var answer: (String) -> Triple<String, String, ByteArray> = { Triple("404 Not Found", "", ByteArray(0)) }
    private val apk = ByteArray(300_000) { (it * 31).toByte() }
    private val release = Release("0.1.0.3", 10003, "n.apk", apk.size.toLong(), MessageDigest.getInstance("SHA-256").digest(apk).joinToString("") { "%02x".format(it) })
    private val gitHub = GitHub(true, "http://127.0.0.1:${server.localPort}")
    private val target = File(Files.createTempDirectory("maj").toFile(), "n.apk")

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) runCatching {
                server.accept().use { s ->
                    val lines = s.getInputStream().bufferedReader().readHeaders()
                    synchronized(requests) { requests += lines }
                    val (status, headers, body) = answer(lines.first().split(" ")[1])
                    s.getOutputStream().run {
                        write("HTTP/1.1 $status\r\nContent-Length: ${body.size}\r\nConnection: close\r\n$headers\r\n".toByteArray())
                        write(body); flush()
                    }
                }
            }
        }
    }

    private fun java.io.BufferedReader.readHeaders() = generateSequence { readLine()?.takeIf { it.isNotEmpty() } }.toList()

    @After fun close() = server.close()

    private fun failure(block: () -> Unit) = try { block(); null } catch (e: UpdateException) { e }

    @Test fun `la version est lue avec l'accès`() {
        answer = { Triple("200 OK", "GitHub-Authentication-Token-Expiration: 2027-12-31 03:59:32 UTC\r\n", release.toText().toByteArray()) }
        val found = gitHub.latest("github_pat_x")
        assertEquals(release, found.release)
        assertEquals("2027-12-31 03:59:32 UTC", found.expires)
        assertTrue(requests.single().first().startsWith("GET /repos/KasupNC/noctis-test/contents/version.json?ref=main "))
        assertTrue("Authorization: Bearer github_pat_x" in requests.single())
    }

    @Test fun `chaque refus a son explication`() {
        for ((code, bad) in listOf("401 X" to true, "404 X" to true, "403 X" to false, "500 X" to false)) {
            answer = { Triple(code, "", ByteArray(0)) }
            assertEquals(code, bad, failure { gitHub.latest("t") }!!.badToken)
        }
        answer = { Triple("200 OK", "", "<html>".toByteArray()) }
        assertNotNull(failure { gitHub.latest("t") })
    }

    @Test fun `l'accès ne suit pas une redirection`() {
        answer = { Triple("302 Found", "Location: http://127.0.0.1:${server.localPort}/ailleurs\r\n", ByteArray(0)) }
        assertNotNull(failure { gitHub.latest("t") })
        assertEquals(1, requests.size)
    }

    @Test fun `le fichier est vérifié, puis réutilisé`() {
        answer = { Triple("200 OK", "", apk) }
        var last = 0f
        gitHub.download(release, "t", target) { last = it }
        assertArrayEquals(apk, target.readBytes())
        assertEquals(1f, last)
        gitHub.download(release, "t", target) {}
        assertEquals(1, requests.size)
    }

    @Test fun `un fichier abîmé, court ou trop long n'est jamais gardé`() {
        for (body in listOf(apk.copyOf().also { it[5] = 99 }, apk.copyOf(1000), apk + apk)) {
            answer = { Triple("200 OK", "", body) }
            assertNotNull(failure { gitHub.download(release, "t", target) {} })
            assertEquals(emptyList<String>(), target.parentFile!!.list()!!.toList())
        }
    }

    /** À lancer après une publication : NOCTIS_EN_LIGNE=1 ./gradlew :androidApp:testPubliqueDebugUnitTest --tests '*en ligne*' */
    @Test fun `la version publique en ligne se télécharge sans accès`() {
        if (System.getenv("NOCTIS_EN_LIGNE") == null) return
        val public = GitHub(trial = false)
        val found = public.latest(null).release!!
        public.download(found, null, target) {}
        assertEquals(found.size, target.length())
        println("En ligne : ${found.versionName}, ${found.file}")
    }

    @Test fun `la fin de l'accès`() {
        val now = LocalDateTime.of(2026, 12, 31, 0, 0)
        assertEquals(1, AndroidUpdater.daysLeft("2027-01-01 03:59:32 UTC", now))
        assertEquals(-1, AndroidUpdater.daysLeft("2026-12-30 23:00:00 +0000", now))
        assertNull(AndroidUpdater.daysLeft(null, now)); assertNull(AndroidUpdater.daysLeft("bientôt", now))
    }
}
