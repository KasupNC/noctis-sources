package nc.kasup.noctis.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import nc.kasup.noctis.KeepScreenOn
import nc.kasup.noctis.data.*
import nc.kasup.noctis.domain.*

val Outcome.color: Color
    get() = when (this) {
        Outcome.AWAKE -> Night.Moon
        Outcome.DOUBT -> Color(0xFFB9A9C6)
        Outcome.DREAMING -> Night.Lamp
    }

@Composable
fun PracticeScreen(nav: Nav, practices: List<Practice>) = TabList {
    item { Text("Pratiquer l’éveil", Modifier.padding(top = 12.dp, bottom = 20.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium) }
    items(PracticeKind.entries) { k ->
        Panel(Modifier.padding(bottom = 12.dp), { nav.open(Screen.Start(k)) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconDisc(k.icon, Night.Lamp, 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(k.label, style = MaterialTheme.typography.titleLarge)
                    Text(
                        when (k) {
                            PracticeKind.REALITY_TEST -> "Un geste qui échoue en rêve, pour savoir si vous êtes éveillé. Moins d’une minute."
                            PracticeKind.REALITY_ANALYSIS -> "Cinq questions sur le lieu, le moment et ce qui cloche. Trois à cinq minutes."
                            PracticeKind.BODY_PRESENCE -> "Une attention guidée, des pieds à la tête. De une à dix minutes."
                        },
                        Modifier.padding(top = 4.dp), color = Night.Dim, style = MaterialTheme.typography.bodyMedium,
                    )
                    practices.firstOrNull { it.kind == k }?.let {
                        val at = Instant.fromEpochMilliseconds(it.at).toLocalDateTime(nav.platform.zone)
                        Text(
                            "Dernière fois : ${dayTitle(at.date, nav.today()).lowercase()} à ${clock(at.hour * 60 + at.minute)}",
                            Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = Night.Dim,
                        )
                    }
                }
            }
        }
    }
    if (nav.platform.remindersSupported) item {
        SecondButton("Régler les rappels", Modifier.fillMaxWidth().padding(top = 8.dp)) { nav.open(Screen.Reminders) }
    }
}

private fun Nav.finish(p: Practice, message: String) {
    repo.launch { savePractice(p) }
    close()
    say(message)
}

@Composable
private fun OutcomeChoice(value: Outcome?, onChange: (Outcome) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Outcome.entries.forEach { o ->
            val on = value == o
            Panel(onClick = { onChange(o) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(on, null, colors = RadioButtonDefaults.colors(selectedColor = o.color))
                    Text(o.label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleMedium, color = if (on) o.color else Night.Moon)
                }
                if (on) Text(
                    when (o) {
                        Outcome.AWAKE -> "Gardez cette attention un instant : c’est elle que vous voulez retrouver en rêve."
                        Outcome.DOUBT -> "Faites tout de suite un deuxième test, différent. Tant que le doute reste, ne faites rien de risqué."
                        Outcome.DREAMING -> "Restez calme. Frottez-vous les mains, touchez ce qui vous entoure, puis choisissez ce que vous voulez vivre. Ne faites rien qui serait dangereux éveillé."
                    },
                    Modifier.padding(start = 36.dp, top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium, color = Night.Dim,
                )
            }
        }
    }
}

@Composable
fun RealityTestScreen(nav: Nav) {
    var used by remember { mutableStateOf(listOf<Technique>()) }
    var outcome by remember { mutableStateOf<Outcome?>(null) }
    var note by remember { mutableStateOf("") }
    Page(PracticeKind.REALITY_TEST.label, nav::back, bottom = {
        MainButton("Noter ce test", enabled = outcome != null) {
            nav.finish(
                Practice(kind = PracticeKind.REALITY_TEST, at = nav.now().toEpochMilliseconds(), techniques = used.map { it.name }, outcome = outcome, note = note.trim()),
                "Test noté",
            )
        }
    }) {
        Text("Et si c’était un rêve ?", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Posez-vous vraiment la question, puis choisissez un ou plusieurs gestes.",
            Modifier.padding(top = 6.dp, bottom = 16.dp), color = Night.Dim, style = MaterialTheme.typography.bodyLarge,
        )
        Wrap { TECHNIQUES.forEach { t -> Choice(t.name, t in used) { used = if (t in used) used - t else used + t } } }
        used.forEach { t ->
            Column(Modifier.padding(top = 20.dp)) {
                Text(t.name, style = MaterialTheme.typography.titleMedium, color = Night.Lamp)
                Text(t.instruction, style = MaterialTheme.typography.bodyLarge)
                Text(t.dreamHint, style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
            }
        }
        Section("Résultat")
        OutcomeChoice(outcome) { outcome = it }
        Section("Note", help = "Facultatif")
        Field(note, { note = it }, "Où étiez-vous, qu’est-ce qui a déclenché ce test ?", minLines = 3)
    }
}

@Composable
fun AnalysisScreen(nav: Nav) {
    var step by remember { mutableIntStateOf(0) }
    val answers = remember { mutableStateListOf(*Array(ANALYSIS.size) { "" }) }
    var outcome by remember { mutableStateOf<Outcome?>(null) }
    var note by remember { mutableStateOf("") }
    var leaving by remember { mutableStateOf(false) }
    val last = step == ANALYSIS.size
    BackGuard(nav, step > 0 || answers.any { it.isNotBlank() }) { if (step > 0) step-- else leaving = true }

    Page(PracticeKind.REALITY_ANALYSIS.label, nav::back, bottom = {
        if (last) MainButton("Noter cette analyse", enabled = outcome != null) {
            nav.finish(
                Practice(
                    kind = PracticeKind.REALITY_ANALYSIS, at = nav.now().toEpochMilliseconds(), outcome = outcome, note = note.trim(),
                    answers = ANALYSIS.mapIndexedNotNull { i, q -> answers[i].trim().takeIf { it.isNotEmpty() }?.let { Answer(q.title, it) } },
                ),
                "Analyse notée",
            )
        } else MainButton(if (answers[step].isBlank()) "Passer" else "Suivant") { step++ }
    }) {
        LinearProgressIndicator(
            { (step + 1f) / (ANALYSIS.size + 1) }, Modifier.fillMaxWidth().padding(bottom = 28.dp),
            trackColor = Night.Raised, drawStopIndicator = {},
        )
        if (last) {
            Text("Alors, rêve ou réalité ?", Modifier.padding(bottom = 20.dp), style = MaterialTheme.typography.headlineMedium)
            OutcomeChoice(outcome) { outcome = it }
            Section("Conclusion", help = "Facultatif")
            Field(note, { note = it }, "Ce qui vous a convaincu", minLines = 3)
        } else key(step) {
            val q = ANALYSIS[step]
            Text(q.title, style = MaterialTheme.typography.headlineMedium)
            Text(q.help, Modifier.padding(top = 6.dp, bottom = 20.dp), color = Night.Dim, style = MaterialTheme.typography.bodyLarge)
            Field(answers[step], { answers[step] = it }, "Votre réponse", minLines = 6)
        }
    }
    if (leaving) Confirm("Quitter cette analyse ?", "Vos réponses ne seront pas gardées.", "Quitter", "Continuer", { leaving = false }) { nav.close() }
}

@Composable
fun BodyPresenceScreen(nav: Nav) {
    var minutes by remember { mutableIntStateOf(3) }
    var before by remember { mutableIntStateOf(0) }
    var after by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    var elapsed by remember { mutableIntStateOf(0) }
    var phase by remember { mutableIntStateOf(0) } // 0 avant, 1 pendant, 2 après
    var leaving by remember { mutableStateOf(false) }
    BackGuard(nav, phase > 0) { leaving = true }

    when (phase) {
        0 -> Page(PracticeKind.BODY_PRESENCE.label, nav::back, bottom = { MainButton("Commencer") { phase = 1 } }) {
            Text("Revenir au corps", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Installez-vous assis ou allongé. L’attention passe d’une partie du corps à l’autre ; une vibration signale chaque changement, vous pouvez fermer les yeux.",
                Modifier.padding(top = 6.dp), color = Night.Dim, style = MaterialTheme.typography.bodyLarge,
            )
            Section("Durée")
            Wrap { listOf(1, 3, 5, 10).forEach { m -> Choice("$m min", minutes == m) { minutes = m } } }
            Rating("Votre présence en ce moment", "Ailleurs", "Pleinement là", before) { before = it }
        }
        1 -> BodySession(minutes * 60, nav::back) { seconds -> elapsed = seconds; phase = 2 }
        else -> Page(PracticeKind.BODY_PRESENCE.label, nav::back, bottom = {
            MainButton("Noter cette séance") {
                nav.finish(
                    Practice(kind = PracticeKind.BODY_PRESENCE, at = nav.now().toEpochMilliseconds(), before = before, after = after, durationSeconds = elapsed, note = note.trim()),
                    "Séance notée",
                )
            }
        }) {
            Text("Comment êtes-vous maintenant ?", style = MaterialTheme.typography.headlineMedium)
            Rating("Votre présence après la séance", "Ailleurs", "Pleinement là", after) { after = it }
            Section("Sensations", help = "Facultatif")
            Field(note, { note = it }, "Chaleur, picotements, tensions, calme", minLines = 4)
        }
    }
    if (leaving) Confirm("Quitter la séance ?", "Elle ne sera pas notée dans le journal des tests.", "Quitter", "Continuer", { leaving = false }) { nav.close() }
}

@Composable
private fun BodySession(total: Int, onBack: () -> Unit, onEnd: (Int) -> Unit) {
    KeepScreenOn()
    val haptics = LocalHapticFeedback.current
    var seconds by remember { mutableFloatStateOf(0f) }
    val end by rememberUpdatedState(onEnd)
    LaunchedEffect(Unit) {
        val start = TimeSource.Monotonic.markNow()
        while (seconds < total) {
            delay(200)
            seconds = start.elapsedNow().inWholeMilliseconds / 1000f
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        end(total)
    }
    val step = (seconds / total * BODY_STEPS.size).toInt().coerceIn(0, BODY_STEPS.lastIndex)
    LaunchedEffect(step) { if (step > 0) haptics.performHapticFeedback(HapticFeedbackType.LongPress) }
    val progress by animateFloatAsState((seconds / total).coerceIn(0f, 1f))

    Page("", onBack, bottom = {
        SecondButton("Terminer maintenant", Modifier.fillMaxWidth()) { onEnd(seconds.toInt()) }
    }) {
        BodyFigure(step, Modifier.fillMaxWidth().height(300.dp))
        Column(Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = 130.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(BODY_STEPS[step].name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(BODY_STEPS[step].instruction, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge, color = Night.Dim, textAlign = TextAlign.Center)
        }
        Box(Modifier.fillMaxWidth().padding(top = 20.dp).height(6.dp).clip(MaterialTheme.shapes.extraSmall).background(Night.Raised)) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Night.Lamp))
        }
        val left = (total - seconds.toInt()).coerceAtLeast(0)
        Text(
            "${left / 60}:${(left % 60).toString().padStart(2, '0')}", Modifier.fillMaxWidth().padding(top = 10.dp),
            textAlign = TextAlign.Center, color = Night.Dim, style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun TestsScreen(nav: Nav, practices: List<Practice>) {
    var kindName by rememberSaveable { mutableStateOf<String?>(null) }
    val kind = kindName?.let(PracticeKind::valueOf)
    val zone = nav.platform.zone
    val today = nav.today()
    val dated = remember(practices, zone) { practices.map { it to Instant.fromEpochMilliseconds(it.at).toLocalDateTime(zone) } }
    val counts = practices.groupingBy { it.kind }.eachCount()

    TabList {
        item { Text("Journal des tests", Modifier.padding(top = 12.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium) }
        if (practices.isEmpty()) {
            item {
                Text(
                    "Chaque test, analyse ou présence au corps s’ajoute ici, avec son résultat et vos notes.",
                    Modifier.padding(bottom = 20.dp), color = Night.Dim, style = MaterialTheme.typography.bodyLarge,
                )
                MainButton("Faire un test de la réalité") { nav.open(Screen.Start(PracticeKind.REALITY_TEST)) }
            }
            return@TabList
        }
        item {
            val week = dated.count { it.second.date > today.plus(-7, DateTimeUnit.DAY) }
            val dreaming = practices.count { it.outcome == Outcome.DREAMING }
            Text(
                (if (week <= 1) "$week pratique ces sept derniers jours" else "$week pratiques ces sept derniers jours") +
                    if (dreaming > 0) ", $dreaming en plein rêve depuis le début" else "",
                Modifier.padding(bottom = 16.dp), color = Night.Dim, style = MaterialTheme.typography.bodyMedium,
            )
            Wrap {
                PracticeKind.entries.filter { it in counts }.forEach { k ->
                    val n = counts[k] ?: 0
                    Choice("$n ${(if (n > 1) k.plural else k.label).lowercase()}", kind == k, icon = k.icon) { kindName = if (kind == k) null else k.name }
                }
            }
        }
        dated.filter { kind == null || it.first.kind == kind }.groupBy { it.second.date }.forEach { (day, list) ->
            item(key = day.toString()) { Section(dayTitle(day, today)) }
            items(list, key = { it.first.id }) { (p, at) ->
                Panel(Modifier.padding(bottom = 8.dp), { nav.open(Screen.ShowPractice(p.id)) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Icon(p.kind.icon, null, tint = Night.Lamp)
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(p.kind.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                Text(clock(at.hour * 60 + at.minute), style = MaterialTheme.typography.bodySmall, color = Night.Dim)
                            }
                            practiceResult(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = p.outcome?.color ?: Night.Moon) }
                            val detail = p.techniques.joinToString(", ").ifEmpty { p.answers.firstOrNull()?.answer.orEmpty() }
                            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = Night.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (p.note.isNotEmpty()) Text(p.note, style = MaterialTheme.typography.bodyMedium, color = Night.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

fun practiceResult(p: Practice): String? {
    p.outcome?.let { return it.label }
    if (p.kind != PracticeKind.BODY_PRESENCE) return null
    val time = if (p.durationSeconds < 60) "${p.durationSeconds} s" else duration(p.durationSeconds / 60)
    return time + if (p.before > 0 && p.after > 0) ", présence de ${p.before} à ${p.after} sur 5" else if (p.after > 0) ", présence ${p.after} sur 5" else ""
}

@Composable
fun PracticeDetail(nav: Nav, id: Long) {
    val loaded by produceState<Practice?>(null) { value = nav.repo.practice(id) }
    val p = loaded ?: return
    var note by remember(p) { mutableStateOf(p.note) }
    var deleting by remember { mutableStateOf(false) }
    val at = Instant.fromEpochMilliseconds(p.at).toLocalDateTime(nav.platform.zone)
    var deleted by remember { mutableStateOf(false) }
    DisposableEffect(p) { onDispose { if (!deleted && note.trim() != p.note) nav.repo.launch { savePractice(p.copy(note = note.trim())) } } }

    Page(
        p.kind.label, nav::back,
        actions = { IconButton({ deleting = true }) { Icon(Icons.Outlined.Delete, "Supprimer", tint = Night.Dim) } },
        bottom = { MainButton("Terminer") { nav.close() } },
    ) {
        Text("${dayTitle(at.date, nav.today())} à ${clock(at.hour * 60 + at.minute)}", color = Night.Dim)
        practiceResult(p)?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.headlineMedium, color = p.outcome?.color ?: Night.Moon) }
        if (p.techniques.isNotEmpty()) { Section("Gestes"); Text(p.techniques.joinToString(", "), style = MaterialTheme.typography.bodyLarge) }
        p.answers.forEach { Section(it.question); Text(it.answer, style = readingStyle()) }
        Section("Note")
        Field(note, { note = it }, "Ajouter une note", minLines = 3)
    }
    if (deleting) Confirm("Supprimer du journal ?", "Cette entrée sera effacée définitivement.", "Supprimer", onDismiss = { deleting = false }) {
        deleted = true
        nav.repo.launch { deletePractice(p.id) }
        nav.close()
        nav.say("Entrée supprimée")
    }
}
