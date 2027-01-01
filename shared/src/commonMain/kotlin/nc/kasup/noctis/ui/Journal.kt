package nc.kasup.noctis.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import nc.kasup.noctis.data.*
import nc.kasup.noctis.domain.*
import nc.kasup.noctis.domain.isSouthern

/** Signes de rêve notés au moins deux fois, les plus fréquents d'abord. */
fun recurringSigns(dreams: List<Dream>): List<Pair<String, Int>> =
    dreams.flatMap { d -> d.signs.distinctBy { it.lowercase() } }
        .groupBy { it.lowercase() }.values
        .filter { it.size > 1 }.map { it.first() to it.size }
        .sortedByDescending { it.second }

@Composable
fun HomeScreen(nav: Nav, dreams: List<Dream>, nights: List<NightEntry>, practices: List<Practice>) {
    val zone = nav.platform.zone
    val today = nav.today()
    val night = nav.currentNight()
    val key = night.toString()
    val summary = nights.find { it.night == key }
    val mine = dreams.filter { it.night == key }
    val reminders by produceState<ReminderSettings?>(null) { value = nav.repo.reminders() }
    val update = nav.platform.updater?.state?.collectAsState()?.value
    val signs = remember(dreams) { recurringSigns(dreams).take(8) }

    TabList {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (nav.platform.trial) "Noctis Essai" else "Noctis", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, color = Night.Dim,
                )
                if (nav.platform.remindersSupported) IconButton({ nav.open(Screen.Reminders) }) { Icon(Icons.Outlined.Notifications, "Rappels", tint = Night.Dim) }
                if (nav.platform.updater != null) IconButton({ nav.open(Screen.Updates) }) { Icon(Icons.Outlined.SystemUpdate, "Mises à jour", tint = Night.Dim) }
                IconButton({ nav.open(Screen.Data) }) { Icon(Icons.Outlined.Save, "Sauvegarde", tint = Night.Dim) }
            }
            val daysLeft = nav.platform.updater?.tokenDaysLeft?.collectAsState()?.value
            if (daysLeft != null && daysLeft <= 14) Panel(Modifier.padding(top = 8.dp), { nav.open(Screen.Updates) }) {
                Text(if (daysLeft < 0) "L’accès à GitHub a expiré" else "L’accès à GitHub expire bientôt", style = MaterialTheme.typography.titleMedium)
                Text("Le renouveler pour garder les mises à jour", color = Night.Lamp, style = MaterialTheme.typography.labelLarge)
            }
            update?.release?.let { r ->
                Panel(Modifier.padding(top = 8.dp), { nav.open(Screen.Updates) }) {
                    Text("Noctis ${r.versionName} est disponible", style = MaterialTheme.typography.titleMedium)
                    Text("Mettre à jour", color = Night.Lamp, style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(Modifier.padding(top = 12.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    nightTitle(night, today), Modifier.weight(1f).padding(end = 16.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineLarge,
                )
                NightMoon(night, zone, Modifier.size(76.dp))
            }
        }
        item { SummaryPanel(summary) { nav.open(Screen.EditNight(key)) } }
        item { Section("Raconter une expérience") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DreamType.entries.chunked(2).forEach { pair ->
                    Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                        pair.forEach { t ->
                            Panel(Modifier.weight(1f).fillMaxHeight(), { nav.open(Screen.EditDream(0, key, t)) }) {
                                Icon(t.icon, null, tint = t.color)
                                Text(t.label, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
        }
        if (mine.isNotEmpty()) {
            item { Section("Cette nuit") }
            items(mine, key = { it.id }) { DreamRow(it) { nav.open(Screen.EditDream(it.id, it.night)) } }
        }
        item { Section("Aujourd’hui") }
        item {
            val counts = practices.filter { Instant.fromEpochMilliseconds(it.at).toLocalDateTime(zone).date == today }.groupingBy { it.kind }.eachCount()
            Panel {
                PracticeKind.entries.forEach { k ->
                    TextButton({ nav.open(Screen.Start(k)) }, Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
                        Icon(k.icon, null, tint = Night.Lamp)
                        Text(k.label, Modifier.weight(1f).padding(horizontal = 12.dp), color = Night.Moon)
                        Text(when (val n = counts[k] ?: 0) { 0 -> "Commencer"; 1 -> "1 fois"; else -> "$n fois" }, color = if (k in counts) Night.Dim else Night.Lamp)
                    }
                }
                reminders?.let { r ->
                    if (nav.platform.remindersSupported) TextButton({ nav.open(Screen.Reminders) }, contentPadding = PaddingValues(vertical = 8.dp)) {
                        Text(
                            if (r.practiceEnabled) "Rappels : ${r.perDay} par jour, de ${clock(r.startMinutes)} à ${clock(r.endMinutes)}" else "Programmer des rappels",
                            style = MaterialTheme.typography.bodyMedium, color = Night.Dim,
                        )
                    }
                }
            }
        }
        if (signs.isNotEmpty()) {
            item { Section("Vos signes de rêve", help = "Ils reviennent dans vos nuits. En croiser un dans la journée est un bon moment pour un test.") }
            item { Wrap { signs.forEach { (s, n) -> Choice("$s · $n", false) { nav.open(Screen.Start(PracticeKind.REALITY_TEST)) } } } }
        }
    }
}

@Composable
fun NightMoon(night: LocalDate, zone: TimeZone, modifier: Modifier) {
    val phase = moonPhase(night, zone)
    Moon(phase, isSouthern(zone), modifier.semantics { contentDescription = "Lune éclairée à ${(moonLight(phase) * 100).toInt()} %" })
}

@Composable
private fun SummaryPanel(n: NightEntry?, onClick: () -> Unit) = Panel(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (n == null) "Raconter ma nuit" else "Ma nuit", style = MaterialTheme.typography.titleMedium)
            Text(
                n?.let(::nightFacts)?.ifEmpty { null } ?: if (n == null) "Votre récit, le coucher, le réveil et le repos" else "",
                style = MaterialTheme.typography.bodyMedium, color = Night.Dim,
            )
        }
        Icon(if (n == null) Icons.Outlined.Add else Icons.Outlined.Edit, null, tint = Night.Lamp)
    }
    if (!n?.summary.isNullOrBlank()) Text(n!!.summary, Modifier.padding(top = 10.dp), style = readingStyle())
}

fun nightFacts(n: NightEntry): String = buildList {
    val bed = n.bedMinutes; val wake = n.wakeMinutes
    if (bed != null && wake != null) add("${duration(sleepMinutes(bed, wake))} au lit, de ${clock(bed)} à ${clock(wake)}")
    else if (bed != null) add("Coucher à ${clock(bed)}")
    else if (wake != null) add("Réveil à ${clock(wake)}")
    if (n.rest > 0) add("repos ${n.rest} sur 5")
    if (n.awakenings > 0) add(if (n.awakenings == 1) "1 réveil nocturne" else "${n.awakenings} réveils nocturnes")
}.joinToString(", ").replaceFirstChar { it.uppercase() }

@Composable
fun DreamRow(d: Dream, onClick: () -> Unit) = Panel(Modifier.padding(bottom = 8.dp), onClick) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconDisc(d.type.icon, d.type.color)
        Column(Modifier.weight(1f)) {
            Text(d.type.label, style = MaterialTheme.typography.labelMedium, color = d.type.color)
            if (d.title.isNotBlank()) Text(d.title, style = MaterialTheme.typography.titleMedium)
            if (d.content.isNotBlank()) Text(
                d.content, Modifier.padding(top = 2.dp), maxLines = 3, overflow = TextOverflow.Ellipsis,
                style = readingStyle().merge(MaterialTheme.typography.bodyMedium.copy(fontFamily = readingStyle().fontFamily)), color = Night.Dim,
            )
            if (d.title.isBlank() && d.content.isBlank()) Text("Sans récit", style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
        }
    }
}

@Composable
fun NightsScreen(nav: Nav, dreams: List<Dream>, nights: List<NightEntry>) {
    var query by rememberSaveable { mutableStateOf("") }
    var typeName by rememberSaveable { mutableStateOf<String?>(null) }
    val type = typeName?.let(DreamType::valueOf)
    val today = nav.today()
    val zone = nav.platform.zone

    fun match(d: Dream): Boolean {
        val q = query.trim()
        return (type == null || d.type == type) && (q.isEmpty() || d.title.contains(q, true) || d.content.contains(q, true) ||
            (d.signs + d.emotions).any { it.contains(q, true) })
    }
    val filtering = type != null || query.isNotBlank()
    val byNight = dreams.filter(::match).groupBy { it.night }
    val summaries = nights.filter { !filtering || (type == null && it.summary.contains(query.trim(), true)) }.associateBy { it.night }
    val keys = (byNight.keys + summaries.keys).sortedDescending()
    val counts = dreams.groupingBy { it.type }.eachCount()

    TabList(
        // Toujours là, même quand la nuit a déjà ses récits : on fait plusieurs rêves par nuit.
        bottom = {
            val night = nav.currentNight().toString()
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                MainButton("Raconter un rêve", Modifier.weight(1f).fillMaxHeight()) { nav.open(Screen.EditDream(0, night)) }
                SecondButton("Raconter ma nuit", Modifier.weight(1f).fillMaxHeight()) { nav.open(Screen.EditNight(night)) }
            }
        },
    ) {
        item { Text("Journal de la vie nocturne", Modifier.padding(top = 12.dp, bottom = 16.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium) }
        if (dreams.isEmpty() && nights.isEmpty()) {
            item {
                Text(
                    "Vos nuits s’écriront ici. Au réveil, notez d’abord une image ou une émotion : le reste revient souvent ensuite.",
                    color = Night.Dim, style = MaterialTheme.typography.bodyLarge,
                )
            }
            return@TabList
        }
        item {
            Field(query, { query = it }, "Chercher un mot, un lieu, une émotion", singleLine = true)
            Wrap(Modifier.padding(top = 12.dp)) {
                DreamType.entries.filter { it in counts }.forEach { t ->
                    val n = counts[t] ?: 0
                    Choice("$n ${(if (n > 1) t.plural else t.label).lowercase()}", type == t, color = t.color, icon = t.icon) { typeName = if (type == t) null else t.name }
                }
            }
        }
        if (keys.isEmpty()) item { Text("Rien ne correspond à cette recherche.", Modifier.padding(top = 28.dp), color = Night.Dim) }
        keys.forEach { k ->
            item(key = "n$k") {
                val date = LocalDate.parse(k)
                Row(Modifier.padding(top = 28.dp, bottom = 12.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    NightMoon(date, zone, Modifier.size(26.dp))
                    Text(nightTitle(date, today), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    IconButton({ nav.open(Screen.EditNight(k)) }) { Icon(Icons.Outlined.EditNote, "Raconter cette nuit", tint = Night.Dim) }
                }
                summaries[k]?.let { n ->
                    nightFacts(n).takeIf { it.isNotEmpty() }?.let { Text(it, Modifier.padding(bottom = 10.dp), color = Night.Dim, style = MaterialTheme.typography.bodyMedium) }
                    if (n.summary.isNotBlank()) Text(n.summary, Modifier.padding(bottom = 14.dp), style = readingStyle())
                }
            }
            items(byNight[k].orEmpty(), key = { it.id }) { d -> DreamRow(d) { nav.open(Screen.EditDream(d.id, d.night)) } }
        }
    }
}

@Composable
fun DreamEditor(nav: Nav, screen: Screen.EditDream, all: List<Dream>) {
    val draft by produceState<Draft<Dream>?>(null) {
        val now = nav.now().toEpochMilliseconds()
        val initial = (if (screen.id != 0L) nav.repo.dream(screen.id) else null)
            ?: Dream(night = screen.night, type = screen.type, createdAt = now, updatedAt = now)
        value = Draft(
            initial, nav.repo.scope,
            worthSaving = {
                it.id != 0L || it.title.isNotBlank() || it.content.isNotBlank() || it.trigger.isNotEmpty() ||
                    it.emotions.isNotEmpty() || it.signs.isNotEmpty() || it.clarity + it.intensity + it.lucidity > 0
            },
            rebase = { mine, stored -> mine.copy(id = stored.id, updatedAt = stored.updatedAt) },
            save = { it.copy(id = nav.repo.saveDream(it)) },
        )
    }
    val current = draft ?: return
    DisposableEffect(current) { onDispose { current.flush() } }
    val d = current.value
    var deleting by remember { mutableStateOf(false) }
    val signs = remember(all) { all.flatMap { it.signs }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key } }
    val date = LocalDate.parse(d.night)

    Page(
        d.type.label, nav::back,
        actions = { if (d.id != 0L) IconButton({ deleting = true }) { Icon(Icons.Outlined.Delete, "Supprimer", tint = Night.Dim) } },
        bottom = { MainButton("Terminer") { current.flush(force = true); nav.close() } },
    ) {
        NightPicker(date, nav.today()) { current.edit { copy(night = it.toString()) } }
        Wrap(Modifier.padding(top = 12.dp)) {
            DreamType.entries.forEach { t -> Choice(t.label, d.type == t, color = t.color, icon = t.icon) { current.edit { copy(type = t) } } }
        }
        Spacer(Modifier.height(24.dp))
        PlainField(d.title, "Titre", MaterialTheme.typography.headlineSmall.copy(color = Night.Moon), single = true) { current.edit { copy(title = it) } }
        Spacer(Modifier.height(14.dp))
        PlainField(d.content, storyHint(d.type), readingStyle(), minLines = 7) { current.edit { copy(content = it) } }

        if (d.type.isLucid) {
            Section("La lucidité", help = "Ce qui vous a fait comprendre que vous rêviez")
            Wrap { TRIGGERS.forEach { t -> Choice(t, d.trigger == t, color = d.type.color) { current.edit { copy(trigger = if (trigger == t) "" else t) } } } }
            Rating("Degré de lucidité", "Un éclair", "Totale", d.lucidity, d.type.color) { current.edit { copy(lucidity = it) } }
        }
        Section("Émotions")
        Wrap {
            EMOTIONS.forEach { e -> Choice(e, e in d.emotions, color = d.type.color) { current.edit { copy(emotions = if (e in emotions) emotions - e else emotions + e) } } }
        }
        Rating("Intensité", "Légère", "Bouleversante", d.intensity, d.type.color) { current.edit { copy(intensity = it) } }
        Rating("Netteté du souvenir", "Floue", "Très nette", d.clarity, d.type.color) { current.edit { copy(clarity = it) } }
        Section("Signes de rêve", help = "Lieux, personnes ou situations étranges, à reconnaître la prochaine fois")
        WordInput(d.signs, signs, "Ajouter un signe") { words -> current.edit { copy(signs = words) } }
    }
    if (deleting) Confirm("Supprimer cette expérience ?", "Son récit et ses notes seront effacés définitivement.", "Supprimer", onDismiss = { deleting = false }) {
        current.discard()
        nav.repo.launch { deleteDream(d.id) }
        nav.close()
        nav.say("Expérience supprimée")
    }
}

private fun storyHint(t: DreamType) = when (t) {
    DreamType.DREAM -> "Racontez au présent : où êtes-vous, qui est là, que se passe-t-il ?"
    DreamType.LUCID -> "À quel moment avez-vous compris ? Qu’avez-vous choisi de faire ?"
    DreamType.NIGHTMARE -> "Racontez ce que vous voulez en garder, à votre rythme."
    DreamType.LUCID_NIGHTMARE -> "Qu’avez-vous fait en comprenant que c’était un rêve ?"
    DreamType.ASTRAL -> "La sortie, ce que vous avez perçu, puis le retour."
    DreamType.PARALYSIS -> "Votre position, les sensations, les présences, et ce qui y a mis fin."
}

@Composable
private fun PlainField(
    value: String, hint: String, style: androidx.compose.ui.text.TextStyle, single: Boolean = false, minLines: Int = 1, onChange: (String) -> Unit,
) = BasicTextField(
    value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = hint },
    textStyle = style, singleLine = single, minLines = minLines, cursorBrush = SolidColor(Night.Lamp),
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    decorationBox = { field -> Box { if (value.isEmpty()) Text(hint, style = style, color = Night.Dim); field() } },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NightPicker(night: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onPick(night.plus(-1, DateTimeUnit.DAY)) }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Nuit précédente") }
        TextButton({ picking = true }, Modifier.weight(1f)) { Text(nightTitle(night, today), color = Night.Moon) }
        IconButton({ onPick(night.plus(1, DateTimeUnit.DAY)) }, enabled = night < today) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Nuit suivante") }
    }
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = night.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = Instant.fromEpochMilliseconds(utcTimeMillis).toLocalDateTime(TimeZone.UTC).date <= today
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { onPick(Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date) }
                    picking = false
                }) { Text("Choisir") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Annuler", color = Night.Moon) } },
        ) {
            DatePicker(state, title = { Text("Soir où la nuit commence", Modifier.padding(start = 24.dp, top = 16.dp)) }, showModeToggle = false)
        }
    }
}

@Composable
fun NightEditor(nav: Nav, initial: String) {
    var night by remember { mutableStateOf(initial) }
    // Changer de nuit ouvre le récit de l'autre nuit ; celui-ci est enregistré en partant.
    key(night) { NightForm(nav, night) { night = it } }
}

@Composable
private fun NightForm(nav: Nav, night: String, onNight: (String) -> Unit) {
    val draft by produceState<Draft<NightEntry>?>(null) {
        value = Draft(
            nav.repo.night(night) ?: NightEntry(night, updatedAt = 0), nav.repo.scope,
            worthSaving = { true }, rebase = { mine, _ -> mine }, save = { nav.repo.saveNight(it); it },
        )
    }
    val current = draft ?: return
    DisposableEffect(current) { onDispose { current.flush() } }
    val n = current.value
    var editingBed by remember { mutableStateOf(false) }
    var editingWake by remember { mutableStateOf(false) }

    Page("Raconter ma nuit", nav::back, bottom = { MainButton("Terminer") { current.flush(); nav.close() } }) {
        NightPicker(LocalDate.parse(night), nav.today()) { onNight(it.toString()) }
        Field(
            n.summary, { current.edit { copy(summary = it) } }, "Comment s’est passée cette nuit ? L’endormissement, les réveils, l’ambiance…",
            Modifier.padding(top = 12.dp, bottom = 16.dp), minLines = 6,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimePanel("Coucher", n.bedMinutes, Modifier.weight(1f)) { editingBed = true }
            TimePanel("Réveil", n.wakeMinutes, Modifier.weight(1f)) { editingWake = true }
        }
        val bed = n.bedMinutes; val wake = n.wakeMinutes
        if (bed != null && wake != null) Text(
            "${duration(sleepMinutes(bed, wake))} au lit", Modifier.padding(top = 10.dp), color = Night.Dim, style = MaterialTheme.typography.bodyMedium,
        )
        Rating("Repos ressenti", "Épuisé", "Reposé", n.rest) { current.edit { copy(rest = it) } }
        Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Réveils nocturnes", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Stepper(n.awakenings, 0..20, "réveil") { current.edit { copy(awakenings = it) } }
        }
    }
    if (editingBed) TimeDialog("Heure du coucher", n.bedMinutes ?: (23 * 60), { editingBed = false }) { current.edit { copy(bedMinutes = it) } }
    if (editingWake) TimeDialog("Heure du réveil", n.wakeMinutes ?: (7 * 60), { editingWake = false }) { current.edit { copy(wakeMinutes = it) } }
}

@Composable
private fun TimePanel(label: String, minutes: Int?, modifier: Modifier, onClick: () -> Unit) = Panel(modifier, onClick) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
    Text(minutes?.let(::clock) ?: "Choisir", style = MaterialTheme.typography.headlineSmall, color = if (minutes == null) Night.Lamp else Night.Moon)
}

@Composable
fun Stepper(value: Int, range: IntRange, noun: String, onChange: (Int) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    IconButton({ onChange(value - 1) }, enabled = value > range.first) { Icon(Icons.Outlined.Remove, "Un $noun de moins") }
    Text("$value", Modifier.widthIn(min = 28.dp), style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    IconButton({ onChange(value + 1) }, enabled = value < range.last) { Icon(Icons.Outlined.Add, "Un $noun de plus") }
}
