package nc.kasup.noctis.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import nc.kasup.noctis.data.PracticeKind
import nc.kasup.noctis.domain.ReminderSettings
import nc.kasup.noctis.domain.clock

@Composable
private fun Toggle(title: String, help: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 16.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(help, style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
    }
    Switch(on, null)
}

@Composable
private fun HourRow(label: String, minutes: Int, onPick: (Int) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        TextButton({ editing = true }) { Text(clock(minutes)) }
    }
    if (editing) TimeDialog(label, minutes, { editing = false }, onPick)
}

@Composable
fun RemindersScreen(nav: Nav) {
    var settings by remember { mutableStateOf<ReminderSettings?>(null) }
    LaunchedEffect(Unit) { settings = nav.repo.reminders() }
    val allowed by nav.platform.notificationsAllowed.collectAsState()
    val exact by nav.platform.exactReminders.collectAsState()
    val s = settings ?: return

    fun update(new: ReminderSettings) {
        val turnedOn = new.anyEnabled && !s.anyEnabled
        settings = new
        nav.repo.launch {
            saveReminders(new)
            nav.platform.reschedule(new)
            if (turnedOn && !nav.platform.notificationsAllowed.value) nav.platform.requestNotifications()
        }
    }

    Page("Rappels", nav::back) {
        if (s.anyEnabled && !allowed) Panel(Modifier.padding(bottom = 16.dp)) {
            Text("Les notifications sont bloquées", style = MaterialTheme.typography.titleMedium, color = Night.Alert)
            Text("Aucun rappel ne s’affichera tant que Noctis n’a pas l’autorisation du téléphone.", Modifier.padding(top = 4.dp), color = Night.Dim)
            SecondButton("Ouvrir les réglages", Modifier.padding(top = 12.dp)) { nav.platform.openNotificationSettings() }
        }
        else if (s.anyEnabled && !exact) Panel(Modifier.padding(bottom = 16.dp)) {
            Text("Les rappels peuvent être en retard", style = MaterialTheme.typography.titleMedium)
            Text(
                "Android peut les décaler jusqu’à une heure. Autorisez Noctis dans «\u00A0Alarmes et rappels\u00A0» pour qu’ils arrivent à l’heure.",
                Modifier.padding(top = 4.dp), color = Night.Dim,
            )
            SecondButton("Autoriser", Modifier.padding(top = 12.dp)) { nav.platform.openExactSettings() }
        }
        Toggle("Dans la journée", "Pour tester la réalité ou revenir au corps", s.practiceEnabled) { update(s.copy(practiceEnabled = it)) }
        if (s.practiceEnabled) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Nombre par jour", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Stepper(s.perDay, 1..12, "rappel") { update(s.copy(perDay = it)) }
            }
            HourRow("À partir de", s.startMinutes) { update(s.copy(startMinutes = it)) }
            HourRow("Jusqu’à", s.endMinutes) { update(s.copy(endMinutes = it)) }
            Text("Pour faire", Modifier.padding(top = 8.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyLarge)
            Wrap {
                PracticeKind.entries.forEach { k ->
                    // Il en reste toujours un : sans aucun, le rappel n'aurait rien à proposer.
                    Choice(k.label, k in s.kinds, icon = k.icon) {
                        val kinds = if (k in s.kinds) s.kinds - k else s.kinds + k
                        if (kinds.isNotEmpty()) update(s.copy(kinds = kinds))
                    }
                }
            }
            Toggle("Par surprise", "Les heures changent chaque jour, pour que le test ne devienne pas un réflexe", s.surprise) { update(s.copy(surprise = it)) }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Night.Line)
        Toggle("Au réveil", "Pour noter la nuit avant qu’elle ne s’efface", s.morningEnabled) { update(s.copy(morningEnabled = it)) }
        if (s.morningEnabled) HourRow("Heure du matin", s.morningMinutes) { update(s.copy(morningMinutes = it)) }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Night.Line)
        Toggle("Au coucher", "Pour poser l’intention de se souvenir, ou d’être lucide", s.eveningEnabled) { update(s.copy(eveningEnabled = it)) }
        if (s.eveningEnabled) HourRow("Heure du soir", s.eveningMinutes) { update(s.copy(eveningMinutes = it)) }
    }
}

@Composable
fun DataScreen(nav: Nav) {
    fun run(failure: String, block: suspend () -> String?) {
        nav.repo.scope.launch {
            val message = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                e.message ?: failure
            } catch (e: Exception) {
                failure
            }
            if (message != null) nav.say(message)
        }
    }
    Page("Sauvegarde", nav::back) {
        Text("Votre journal reste sur cet appareil", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Noctis n’envoie jamais votre journal sur Internet. Si vous perdez l’appareil ou désinstallez l’application, seul un fichier de sauvegarde permet de tout retrouver.",
            Modifier.padding(top = 8.dp, bottom = 24.dp), style = MaterialTheme.typography.bodyLarge, color = Night.Dim,
        )
        MainButton("Enregistrer une sauvegarde") {
            run("La sauvegarde n’a pas pu être écrite. Essayez un autre dossier.") {
                if (nav.platform.exportFile("noctis-${nav.today()}.json", nav.repo.export())) "Sauvegarde enregistrée" else null
            }
        }
        Text("Le fichier se lit sans mot de passe : gardez-le dans un endroit privé.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
        SecondButton("Reprendre une sauvegarde", Modifier.fillMaxWidth().padding(top = 28.dp)) {
            run("Ce fichier n’a pas pu être lu.") {
                nav.platform.importFile()?.let { text ->
                    when (val n = nav.repo.import(text).total) {
                        0 -> "Tout était déjà dans votre journal"
                        1 -> "1 entrée ajoutée à votre journal"
                        else -> "$n entrées ajoutées à votre journal"
                    }
                }
            }
        }
        Text("Rien n’est effacé : le contenu du fichier s’ajoute à votre journal.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
        Panel(Modifier.padding(top = 32.dp), { nav.open(Screen.Licences) }) {
            Text("Noctis ${nav.platform.versionName}", style = MaterialTheme.typography.titleMedium)
            Text("Logiciel libre et gratuit : contact, code source et licences", style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
        }
    }
}
