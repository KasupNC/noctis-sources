package nc.kasup.noctis

import kotlin.test.*
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.*
import nc.kasup.noctis.data.PracticeKind
import nc.kasup.noctis.domain.*

class DomainTest {
    private val noumea = TimeZone.of("Pacific/Noumea")
    private val day = LocalDate(2026, 12, 31)

    @Test fun `la nuit racontée le matin est celle de la veille`() {
        assertEquals(LocalDate(2026, 12, 30), nightFor(LocalDateTime(2026, 12, 31, 7, 0)))
        assertEquals(LocalDate(2026, 12, 30), nightFor(LocalDateTime(2026, 12, 31, 2, 0)))
        assertEquals(day, nightFor(LocalDateTime(2026, 12, 31, 22, 0)))
    }

    @Test fun `titres de nuit`() {
        assertEquals("Nuit du 30 au 31 décembre", nightTitle(LocalDate(2026, 12, 30), day))
        assertEquals("Nuit du 31 décembre au 1er janvier", nightTitle(day, day))
        assertEquals("Nuit du 4 au 5 mars 2025", nightTitle(LocalDate(2025, 3, 4), day))
    }

    @Test fun `le sommeil passe minuit`() {
        assertEquals(8 * 60, sleepMinutes(23 * 60, 7 * 60))
        assertEquals(6 * 60, sleepMinutes(60, 7 * 60))
    }

    @Test fun `la lune suit le ciel`() {
        // Pleine lune du 24 décembre 2026 (01:28 UTC), nouvelle lune du 9 décembre 2026 (00:52 UTC).
        assertTrue(moonLight(moonPhase(LocalDate(2026, 12, 23), TimeZone.UTC)) > 0.97)
        assertTrue(moonLight(moonPhase(LocalDate(2026, 12, 8), TimeZone.UTC)) < 0.03)
        assertTrue(isSouthern(noumea))
        assertFalse(isSouthern(TimeZone.of("Europe/Paris")))
    }

    @Test fun `les rappels du jour restent dans la plage et gardent leurs heures`() {
        val s = ReminderSettings(practiceEnabled = true, perDay = 6, startMinutes = 9 * 60, endMinutes = 21 * 60, kinds = PracticeKind.entries.toSet())
        repeat(400) { i ->
            val d = day.plus(i, DateTimeUnit.DAY)
            val list = remindersOf(d, s, noumea)
            assertEquals(6, list.size)
            assertEquals(list, remindersOf(d, s, noumea))
            assertEquals(list.sortedBy { it.at }, list)
            list.forEach { r ->
                val t = r.at.toLocalDateTime(noumea)
                assertEquals(d, t.date)
                assertTrue(t.hour in 9..20)
            }
            assertEquals(3, list.map { it.target }.toSet().size)
        }
        assertNotEquals(remindersOf(day, s, noumea).map { it.at.toLocalDateTime(noumea).time }, remindersOf(day.plus(1, DateTimeUnit.DAY), s, noumea).map { it.at.toLocalDateTime(noumea).time })
    }

    @Test fun `une plage peut passer minuit`() {
        val s = ReminderSettings(practiceEnabled = true, perDay = 3, startMinutes = 20 * 60, endMinutes = 2 * 60, surprise = false)
        assertEquals(listOf(21, 23, 1), remindersOf(day, s, noumea).map { it.at.toLocalDateTime(noumea).hour })
        // À 0 h 30, le rappel de 1 h appartient à la journée de la veille.
        val now = LocalDateTime(2027, 1, 1, 0, 30).toInstant(noumea)
        assertEquals(LocalDateTime(2027, 1, 1, 1, 0), nextReminder(now, s, noumea)!!.at.toLocalDateTime(noumea))
    }

    @Test fun `de rappel en rappel, rien n'est sauté ni répété`() {
        val s = ReminderSettings(practiceEnabled = true, perDay = 5, morningEnabled = true, eveningEnabled = true)
        for (zone in listOf(noumea, TimeZone.of("Europe/Paris"))) {
            var now = LocalDateTime(2027, 3, 20, 0, 0).toInstant(zone)
            val end = now + (24 * 14).hours
            var n = 0
            while (true) {
                val next = nextReminder(now, s, zone)!!
                assertTrue(next.at > now)
                if (next.at >= end) break
                now = next.at; n++
            }
            assertTrue(n in 14 * 7 - 1..14 * 7 + 1, "$zone $n")
        }
    }

    @Test fun `une description de version douteuse est refusée`() {
        val good = Release("0.1.0.3", 10003, "Noctis-0.1.0.3-essai.apk", 7, "a".repeat(64), listOf("Été"))
        assertEquals(good, parseRelease(good.toText()))
        for (bad in listOf(good.copy(file = "../x.apk"), good.copy(file = "a/b.apk"), good.copy(file = "x.exe"), good.copy(sha256 = "abc"), good.copy(size = 0)))
            assertNull(parseRelease(bad.toText()))
        assertNull(parseRelease("<html>"))
    }

    @Test fun `tout éteint, aucun rappel`() {
        assertNull(nextReminder(Instant.fromEpochSeconds(0), ReminderSettings(), noumea))
        assertNull(nextReminder(Instant.fromEpochSeconds(0), ReminderSettings(practiceEnabled = true, kinds = emptySet()), noumea))
    }
}
