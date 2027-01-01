package nc.kasup.noctis

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import nc.kasup.noctis.data.*
import nc.kasup.noctis.domain.*
import nc.kasup.noctis.ui.App

/** Parcourt l'application comme une personne, et garde une image de chaque écran dans build/captures. */
@OptIn(ExperimentalTestApi::class)
class ScreensTest {
    private class FakeUpdater : Updater {
        val calls = mutableListOf<String>()
        override val needsToken = true
        override val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
        override val hasToken = MutableStateFlow(false)
        override val tokenDaysLeft = MutableStateFlow<Int?>(null)
        override fun openTokenPage() { calls += "page" }
        override fun connect(token: String) { calls += "connect $token" }
        override fun disconnect() { calls += "disconnect" }
        override fun check() { calls += "check" }
        override fun install() { calls += "install" }
        override fun openInstallPermission() { calls += "permission" }
    }

    private class FakePlatform : Platform {
        override val updater = FakeUpdater()
        var exported: String? = null
        var toImport: String? = null
        var scheduled: ReminderSettings? = null
        override val versionName = "0.1.0.1"
        override var trial = true
        override val remindersSupported = true
        override val notificationsAllowed = MutableStateFlow(true)
        override val exactReminders = MutableStateFlow(true)
        override val zone = TimeZone.of("Pacific/Noumea")
        override suspend fun requestNotifications() = true
        override fun openNotificationSettings() = Unit
        override fun openExactSettings() = Unit
        override fun reschedule(settings: ReminderSettings) { scheduled = settings }
        override suspend fun exportFile(name: String, content: String): Boolean { exported = content; return true }
        override suspend fun importFile() = toImport
    }

    private val now = Instant.parse("2026-12-30T20:30:00Z") // 31 décembre, 7 h 30 à Nouméa
    private val clock = object : Clock { override fun now() = now }
    private val platform = FakePlatform()
    private val target = MutableStateFlow<ReminderTarget?>(null)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val repo = openRepository(Files.createTempDirectory("noctis").resolve("t.db").toFile(), scope) { now.toEpochMilliseconds() }

    private var folder = "captures"

    private fun run(scale: Float = 1f, density: Float = 1f, block: suspend ComposeUiTest.() -> Unit) = runDesktopComposeUiTest((400 * density).toInt(), (860 * density).toInt()) {
        mainClock.autoAdvance = true
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density, scale)) { Box(Modifier.size(400.dp, 860.dp)) { App(repo, platform, target, clock) } }
        }
        waitText(if (platform.trial) "Noctis Essai" else "Raconter ma nuit")
        block()
    }

    private fun ComposeUiTest.waitText(t: String) = waitUntil("« $t » attendu", 8000) { onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    private fun ComposeUiTest.shot(name: String) {
        waitForIdle()
        val f = File("build/$folder/$name.png").apply { parentFile.mkdirs() }
        ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", f)
    }
    /** Sans attendre la fin des animations : pendant une séance, elles ne s'arrêtent pas. */
    private fun ComposeUiTest.shotNow(name: String) {
        val f = File("build/$folder/$name.png").apply { parentFile.mkdirs() }
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", f)
    }
    private fun ComposeUiTest.tap(t: String) { onAllNodes(hasText(t) and hasClickAction()).onFirst().apply { runCatching { performScrollTo() } }.performClick(); waitForIdle() }
    private fun ComposeUiTest.until(what: String, check: suspend () -> Boolean) = waitUntil(what, 8000) { runBlocking { check() } }

    private suspend fun seed() {
        val day = 86_400_000L
        val t = now.toEpochMilliseconds()
        repo.saveNight(NightEntry("2026-12-30", 23 * 60 + 10, 7 * 60 + 5, 4, 1, "Endormi vite, réveillé une fois par la pluie.", 0))
        repo.saveNight(NightEntry("2026-12-27", 0, 6 * 60 + 30, 2, 0, "", 0))
        listOf(
            Dream(night = "2026-12-30", type = DreamType.LUCID, title = "La maison sous le lagon", content = "Je marche dans la maison de mon enfance, mais les fenêtres donnent sur le lagon. Je compte mes doigts : il y en a sept. Je comprends que je rêve et je traverse la vitre.", signs = listOf("Maison d’enfance", "Lagon"), createdAt = t - 5, updatedAt = 0),
            Dream(night = "2026-12-30", type = DreamType.NIGHTMARE, title = "Le couloir", content = "Un couloir trop long, quelqu’un marche derrière moi.", createdAt = t - 4, updatedAt = 0),
            Dream(night = "2026-12-28", type = DreamType.PARALYSIS, content = "Sur le dos, impossible de bouger, une présence près de la porte.", createdAt = t - 2 * day, updatedAt = 0),
            Dream(night = "2026-12-27", type = DreamType.DREAM, title = "Train sans gare", content = "Un train qui traverse la mer.", signs = listOf("Lagon", "Train"), createdAt = t - 3 * day, updatedAt = 0),
        ).forEach { repo.saveDream(it) }
        repo.savePractice(Practice(kind = PracticeKind.REALITY_TEST, at = t - 600_000, techniques = listOf("Compter ses doigts", "Relire un texte"), outcome = Outcome.AWAKE, note = "Devant la machine à café"))
        repo.savePractice(Practice(kind = PracticeKind.BODY_PRESENCE, at = t - 3_600_000, before = 2, after = 4, durationSeconds = 180))
        repo.savePractice(Practice(kind = PracticeKind.REALITY_ANALYSIS, at = t - day, outcome = Outcome.DOUBT, answers = listOf(Answer("Où suis-je ?", "Dans une gare que je ne connais pas"))))
        repo.savePractice(Practice(kind = PracticeKind.REALITY_TEST, at = t - 2 * day, techniques = listOf("Se pincer le nez"), outcome = Outcome.DREAMING))
    }

    @AfterTest fun end() = scope.cancel()

    /** Les images du site, avec la version publique : NOCTIS_IMAGES=1 ./gradlew :shared:jvmTest --tests '*images du site*' */
    @Test fun `images du site`() {
        if (System.getenv("NOCTIS_IMAGES") == null) return
        folder = "images-site"
        platform.trial = false
        run(density = 3f) {
            seed(); waitText("Endormi vite"); shot("10-accueil")
            tap("Rêve lucide"); waitText("Émotions")
            onNode(hasContentDescription("Titre")).performTextInput("La maison sous le lagon")
            onNode(hasContentDescription("À quel moment", substring = true)).performTextInput("Je marche dans la maison de mon enfance, mais les fenêtres donnent sur le lagon. Je compte mes doigts : il y en a sept. Je comprends que je rêve et je traverse la vitre.")
            shot("20-recit")
            waitUntil("récit enregistré", 8000) { onAllNodes(hasContentDescription("Supprimer")).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasContentDescription("Supprimer")).performClick(); tap("Supprimer"); waitText("Endormi vite")
            waitUntil("message parti", 20_000) { onAllNodes(hasText("Expérience supprimée")).fetchSemanticsNodes().isEmpty() }
            tap("Journal"); waitText("Journal de la vie nocturne"); shot("11-journal")
            tap("Tests"); waitText("Journal des tests"); shot("12-tests")
            tap("Pratiquer"); tap("Test de la réalité"); waitText("Et si c’était un rêve ?"); tap("Compter ses doigts"); tap("Je suis éveillé"); shot("30-test")
            onNode(hasContentDescription("Retour")).performClick(); waitText("Pratiquer l’éveil")
            tap("Analyse de la réalité"); waitText("Où suis-je ?"); onNode(hasSetTextAction()).performTextInput("Sur la terrasse. Il fait encore chaud, j’entends les vagues et un chien au loin."); shot("40-analyse")
            tap("Suivant"); onNode(hasContentDescription("Retour")).performClick(); onNode(hasContentDescription("Retour")).performClick(); tap("Quitter"); waitText("Pratiquer l’éveil")
            tap("Régler les rappels"); waitText("Dans la journée"); tap("Dans la journée"); waitText("Nombre par jour"); tap("Présence au corps"); tap("Au réveil"); shot("70-rappels")
            onNode(hasContentDescription("Retour")).performClick(); waitText("Pratiquer l’éveil")
            tap("Présence au corps"); waitText("Revenir au corps"); tap("1 min")
            mainClock.autoAdvance = false
            onNode(hasText("Commencer")).performClick(); mainClock.advanceTimeBy(500); Thread.sleep(24_000); mainClock.advanceTimeBy(300); mainClock.advanceTimeBy(1500)
            shotNow("51-seance")
        }
    }

    @Test fun `écrans vides`() = run {
        shot("01-accueil-vide")
        tap("Journal"); waitText("Raconter un rêve"); shot("02-journal-vide")
        tap("Tests"); shot("03-tests-vide")
        tap("Pratiquer"); shot("04-pratiquer")
    }

    @Test fun `écrans remplis`() = run {
        seed()
        waitText("La maison sous le lagon"); shot("10-accueil")
        tap("Journal"); waitText("Journal de la vie nocturne"); waitText("Raconter un rêve"); shot("11-journal")
        tap("1 cauchemar"); assertTrue(onAllNodes(hasText("Train sans gare")).fetchSemanticsNodes().isEmpty())
        tap("1 cauchemar")
        tap("Tests"); waitText("Journal des tests"); shot("12-tests")
        onAllNodes(hasText("J’ai un doute") and hasClickAction()).onFirst().performClick(); waitText("Où suis-je ?"); shot("13-detail")
    }

    @Test fun `raconter un cauchemar lucide`() = run {
        tap("Cauchemar lucide"); waitText("Émotions")
        onNode(hasContentDescription("Titre")).performTextInput("La tempête")
        onNode(hasContentDescription("Qu’avez-vous fait", substring = true)).performTextInput("Je me retourne et je lui parle.")
        shot("20-recit")
        tap("Pendant le cauchemar"); tap("Peur")
        onNode(hasContentDescription("Degré de lucidité, 4 sur 5")).performScrollTo().performClick()
        shot("21-recit-bas")
        tap("Terminer")
        until("rêve enregistré") { repo.dreams.first().singleOrNull()?.lucidity == 4 }
        val d = repo.dreams.first().single()
        assertEquals("La tempête", d.title); assertEquals(DreamType.LUCID_NIGHTMARE, d.type)
        assertEquals("Pendant le cauchemar", d.trigger); assertEquals(listOf("Peur"), d.emotions); assertEquals("2026-12-30", d.night)
    }

    @Test fun `quitter par le retour garde le récit, ouvrir sans écrire ne crée rien`() = run {
        tap("Rêve"); waitText("Émotions"); onNode(hasContentDescription("Retour")).performClick()
        waitText("Raconter une expérience")
        tap("Rêve"); waitText("Émotions")
        onNode(hasContentDescription("Racontez", substring = true)).performTextInput("Une plage")
        onNode(hasContentDescription("Retour")).performClick()
        waitText("Une plage")
        assertEquals(1, repo.dreams.first().size)
        tap("Une plage"); waitText("Émotions"); onNode(hasContentDescription("Supprimer")).performClick(); shot("22-supprimer"); tap("Supprimer")
        until("rêve supprimé") { repo.dreams.first().isEmpty() }
        mainClock.advanceTimeBy(1000); assertEquals(0, repo.dreams.first().size)
    }

    @Test fun `test de la réalité depuis un rappel`() = run {
        target.value = ReminderTarget.REALITY_TEST
        waitText("Et si c’était un rêve ?")
        tap("Compter ses doigts"); shot("30-test"); tap("J’ai un doute"); shot("31-test-doute")
        tap("Noter ce test")
        until("test noté") { repo.practices.first().singleOrNull()?.outcome == Outcome.DOUBT }
        assertEquals(listOf("Compter ses doigts"), repo.practices.first().single().techniques)
    }

    @Test fun `analyse de la réalité`() = run {
        tap("Pratiquer"); tap("Analyse de la réalité"); waitText("Où suis-je ?")
        onNode(hasSetTextAction()).performTextInput("Au bureau"); shot("40-analyse")
        tap("Suivant"); waitText("Comment suis-je arrivé ici ?")
        onNode(hasContentDescription("Retour")).performClick(); waitText("Au bureau")
        tap("Suivant"); repeat(4) { tap("Passer") }
        waitText("Alors, rêve ou réalité ?"); tap("Je suis éveillé"); shot("41-conclusion"); tap("Noter cette analyse")
        until("analyse notée") { repo.practices.first().size == 1 }
        assertEquals(listOf(Answer("Où suis-je ?", "Au bureau")), repo.practices.first().single().answers)
    }

    @Test fun `présence au corps`() = run {
        tap("Pratiquer"); tap("Présence au corps"); waitText("Revenir au corps")
        onNode(hasContentDescription("Votre présence en ce moment, 2 sur 5")).performScrollTo().performClick()
        shot("50-presence")
        mainClock.autoAdvance = false
        onNode(hasText("Commencer")).performClick(); mainClock.advanceTimeBy(1500); 
        shotNow("51-seance")
        onNode(hasText("Terminer maintenant")).performClick(); mainClock.autoAdvance = true
        waitText("Comment êtes-vous maintenant ?")
        onNode(hasContentDescription("Votre présence après la séance, 5 sur 5")).performClick(); shot("52-apres")
        tap("Noter cette séance")
        until("séance notée") { repo.practices.first().singleOrNull()?.after == 5 }
    }

    @Test fun `résumé de la nuit`() = run {
        tap("Raconter ma nuit"); waitText("Réveils nocturnes")
        tap("Coucher"); waitText("Heure du coucher"); shot("60-heure"); onAllNodes(hasText("Choisir") and hasClickAction()).onLast().performClick()
        waitText(clock(23 * 60))
        onNode(hasSetTextAction()).performTextInput("Calme"); shot("61-resume"); tap("Terminer")
        until("résumé enregistré") { repo.nights.first().singleOrNull()?.let { it.bedMinutes == 1380 && it.summary == "Calme" } == true }
    }

    @Test fun `écrire encore quand la nuit a déjà ses récits`() = run {
        seed(); tap("Journal"); waitText("La maison sous le lagon")
        tap("Raconter un rêve"); waitText("Émotions")
        onNode(hasContentDescription("Titre")).performTextInput("Deuxième rêve"); tap("Terminer")
        waitText("Journal de la vie nocturne")
        until("deux rêves la même nuit") { repo.dreams.first().count { it.night == "2026-12-30" } == 3 }
        tap("Raconter ma nuit"); waitText("Endormi vite"); shot("62-ma-nuit")
        // Changer de nuit garde chaque récit à sa place.
        onNode(hasSetTextAction()).performTextInput("Ajout. ")
        onNode(hasContentDescription("Nuit précédente")).performClick(); waitText("Nuit du 29 au 30")
        waitUntil("récit vide", 8000) { onAllNodes(hasText("Endormi vite", substring = true)).fetchSemanticsNodes().isEmpty() }
        waitUntil("formulaire prêt", 8000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size == 1 }
        onNode(hasSetTextAction()).performTextInput("Orage"); tap("Terminer")
        until("deux récits") {
            val n = repo.nights.first().associate { it.night to it.summary }
            n["2026-12-29"] == "Orage" && n["2026-12-30"].let { it != null && "Ajout." in it && "Endormi vite" in it }
        }
    }

    @Test fun rappels() = run {
        onNode(hasContentDescription("Rappels")).performClick(); waitText("Dans la journée")
        tap("Dans la journée"); waitText("Nombre par jour"); tap("Présence au corps"); tap("Au réveil")
        shot("70-rappels")
        until("alarme posée") { platform.scheduled?.let { it.practiceEnabled && it.morningEnabled && it.kinds.size == 2 } == true }
        platform.exactReminders.value = false; waitText("Les rappels peuvent être en retard"); shot("72-retard")
        platform.notificationsAllowed.value = false; waitText("Les notifications sont bloquées"); shot("71-bloquees")
    }

    @Test fun `mises à jour`() = run {
        val u = platform.updater
        val release = Release("0.1.0.3", 10003, "a.apk", 7_060_926, "0".repeat(64), listOf("Cherchez un rêve par émotion.", "Des rappels plus ponctuels."))
        onNode(hasContentDescription("Mises à jour")).performClick(); waitText("Relier Noctis à GitHub"); shot("100-relier")
        tap("Ouvrir GitHub"); onNode(hasSetTextAction()).performScrollTo().performTextInput(" github_pat_x\n"); tap("Relier")
        assertEquals(listOf("page", "connect github_pat_x"), u.calls)
        u.state.value = UpdateState.Failed("GitHub refuse cet accès : il est mal copié, expiré ou supprimé."); waitText("mal copié"); shot("101-refus")
        u.hasToken.value = true; u.state.value = UpdateState.UpToDate; waitText("Noctis est à jour"); shot("102-a-jour"); tap("Chercher maintenant")
        u.state.value = UpdateState.Available(release); waitText("0.1.0.3 est disponible"); shot("103-disponible"); tap("Mettre à jour")
        u.state.value = UpdateState.NeedsPermission(release); waitText("Une autorisation est nécessaire"); shot("104-autorisation"); tap("Ouvrir le réglage")
        u.state.value = UpdateState.Downloading(release, 0.4f); waitText("40 %"); shot("105-telechargement")
        assertEquals(listOf("check", "install", "permission"), u.calls.drop(2))
        u.state.value = UpdateState.Available(release); u.tokenDaysLeft.value = 5
        onNode(hasContentDescription("Retour")).performClick(); waitText("0.1.0.3 est disponible"); waitText("expire bientôt"); shot("106-accueil")
    }

    @Test fun sauvegarde() = run {
        seed()
        onNode(hasContentDescription("Sauvegarde")).performClick(); waitText("Votre journal reste"); shot("80-sauvegarde")
        tap("Enregistrer une sauvegarde"); until("fichier écrit") { platform.exported != null }
        platform.toImport = "n’importe quoi"; tap("Reprendre une sauvegarde"); waitText("n’est pas une sauvegarde")
        shot("81-refus")
        tap("Logiciel libre et gratuit : contact, code source et licences"); waitText("Noctis est libre et gratuit"); waitText("support@kasup.nc"); waitText("contact@kasup.nc"); shot("82-licences")
        tap("GNU AGPL, version 3"); waitText("GNU AFFERO GENERAL PUBLIC LICENSE"); tap("Police Literata"); waitText("The Literata Project Authors")
    }

    @Test fun `très grand texte`() = run(1.6f) {
        seed(); waitText("Endormi vite"); shot("90-grand-accueil")
        tap("Cauchemar lucide"); waitText("Émotions"); shot("91-grand-recit")
        onNode(hasContentDescription("Retour")).performClick(); waitText("Endormi vite"); tap("Journal"); waitText("Raconter un rêve"); shot("92-grand-journal")
    }
}
