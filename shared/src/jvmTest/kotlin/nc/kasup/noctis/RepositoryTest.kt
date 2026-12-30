package nc.kasup.noctis

import java.nio.file.Files
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import nc.kasup.noctis.data.*
import nc.kasup.noctis.domain.ReminderSettings
import nc.kasup.noctis.ui.Draft

class RepositoryTest {
    private var clock = 1_000L
    private fun repo(scope: CoroutineScope) =
        openRepository(Files.createTempDirectory("noctis").resolve("t.db").toFile(), scope) { clock++ }

    private val dream = Dream(night = "2026-12-30", type = DreamType.LUCID_NIGHTMARE, title = "L’île", content = "Été, œil, 🌙", emotions = listOf("Peur"), signs = listOf("Mer"), createdAt = 5, updatedAt = 5)

    @Test fun `une sauvegarde rend tout, et la reprendre deux fois n'ajoute rien`() = runBlocking {
        val a = repo(this); val b = repo(this)
        a.saveDream(dream)
        a.saveNight(NightEntry("2026-12-30", 1380, 420, 4, 1, "Bien", 0))
        a.savePractice(Practice(kind = PracticeKind.REALITY_ANALYSIS, at = 9, outcome = Outcome.DOUBT, answers = listOf(Answer("Où ?", "Ici"))))
        val file = a.export()
        assertEquals(3, b.import(file).total)
        assertEquals(0, b.import(file).total)
        assertEquals(0, a.import(file).total)
        val d = b.dreams.first().single()
        assertEquals("Été, œil, 🌙", d.content); assertEquals(DreamType.LUCID_NIGHTMARE, d.type); assertEquals(listOf("Mer"), d.signs)
        assertEquals("Bien", b.nights.first().single().summary)
        assertEquals("Ici", b.practices.first().single().answers.single().answer)
    }

    @Test fun `un autre fichier est refusé clairement`() = runBlocking<Unit> {
        val r = repo(this)
        for (bad in listOf("", "bonjour", "{}", """{"format":"autre","exportedAt":1,"dreams":[],"nights":[],"practices":[]}"""))
            assertFailsWith<IllegalArgumentException> { r.import(bad) }
    }

    @Test fun `un résumé vidé disparaît`() = runBlocking {
        val r = repo(this)
        r.saveNight(NightEntry("2026-12-30", rest = 3, updatedAt = 0))
        r.saveNight(NightEntry("2026-12-30", updatedAt = 0))
        assertEquals(emptyList(), r.nights.first())
    }

    @Test fun `les réglages des rappels sont gardés`() = runBlocking {
        val r = repo(this)
        val s = ReminderSettings(practiceEnabled = true, perDay = 8, kinds = setOf(PracticeKind.BODY_PRESENCE))
        r.saveReminders(s)
        assertEquals(s, r.reminders())
    }

    @Test fun `une saisie rapide ne crée qu'un seul rêve, complet`() = runBlocking {
        val r = repo(this)
        val scope = CoroutineScope(SupervisorJob() + newSingleThreadContext("ui"))
        val draft = Draft(
            Dream(night = "2026-12-30", createdAt = 1, updatedAt = 1), scope, { it.id != 0L || it.content.isNotEmpty() },
            { mine, stored -> mine.copy(id = stored.id) },
        ) { it.copy(id = r.saveDream(it)) }
        withContext(scope.coroutineContext) {
            draft.flush()
            repeat(30) { draft.edit { copy(content = content + "a") }; if (it % 7 == 0) draft.flush(); delay(it * 5L) }
            draft.flush(); draft.flush(force = true)
        }
        delay(900)
        assertEquals("a".repeat(30), r.dreams.first().single().content)
        scope.cancel()
    }
}
