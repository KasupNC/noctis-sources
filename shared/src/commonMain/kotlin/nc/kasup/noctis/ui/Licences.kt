package nc.kasup.noctis.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import nc.kasup.noctis.resources.Res

const val SOURCE_URL = "https://github.com/KasupNC/noctis-sources"
const val SUPPORT_EMAIL = "support@kasup.nc"
const val CONTACT_EMAIL = "contact@kasup.nc"

private class Licence(val title: String, val detail: String, val file: String)

private val LICENCES = listOf(
    Licence("Noctis", "GNU AGPL, version 3", "agpl-3.0.txt"),
    Licence("Kotlin, Compose Multiplatform, AndroidX et icônes Material", "Apache, version 2.0", "apache-2.0.txt"),
    Licence("Police Bricolage Grotesque", "SIL Open Font License 1.1", "ofl-bricolage.txt"),
    Licence("Police Literata", "SIL Open Font License 1.1", "ofl-literata.txt"),
)

@Composable
fun LicencesScreen(nav: Nav) {
    val links = LocalUriHandler.current
    var open by remember { mutableStateOf<Licence?>(null) }
    val text by produceState("", open) { value = open?.let { Res.readBytes("files/licences/${it.file}").decodeToString() }.orEmpty() }

    Page("Logiciel libre", nav::back) {
        Text("Noctis est libre et gratuit", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Vous pouvez lire son code, le modifier et le partager, aux conditions de la licence GNU AGPL, version 3. Il est fourni sans aucune garantie.",
            Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge, color = Night.Dim,
        )
        Text("© 2026-2027 Équipe Kasup.nc", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
        SecondButton("Voir le code source", Modifier.fillMaxWidth().padding(top = 16.dp)) {
            runCatching { links.openUri(SOURCE_URL) }.onFailure { nav.say("Aucun navigateur n’a pu s’ouvrir.") }
        }
        Section("Nous écrire", help = "Touchez une adresse pour ouvrir votre messagerie")
        listOf("Support technique" to SUPPORT_EMAIL, "Toute autre question" to CONTACT_EMAIL).forEach { (subject, address) ->
            Panel(Modifier.padding(bottom = 8.dp), {
                runCatching { links.openUri("mailto:$address") }.onFailure { nav.say("Aucune messagerie n’a pu s’ouvrir. Écrivez à $address.") }
            }) {
                Text(subject, style = MaterialTheme.typography.titleMedium)
                Text(address, style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
            }
        }
        Section("Licences", help = "Noctis, et ce qu’il contient d’autres logiciels libres")
        LICENCES.forEach { l ->
            Panel(Modifier.padding(bottom = 8.dp), { open = if (open == l) null else l }) {
                Text(l.title, style = MaterialTheme.typography.titleMedium)
                Text(l.detail, style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
                if (open == l) Text(text, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
