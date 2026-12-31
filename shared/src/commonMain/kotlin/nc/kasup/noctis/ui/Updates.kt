package nc.kasup.noctis.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import nc.kasup.noctis.domain.UpdateState
import nc.kasup.noctis.domain.Updater
import nc.kasup.noctis.domain.release

@Composable
fun UpdatesScreen(nav: Nav, updater: Updater) {
    val state by updater.state.collectAsState()
    val hasToken by updater.hasToken.collectAsState()
    val daysLeft by updater.tokenDaysLeft.collectAsState()
    var renewing by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    LaunchedEffect(hasToken, state) { if (hasToken && state !is UpdateState.Failed && state != UpdateState.Checking) renewing = false }
    val connecting = updater.needsToken && (!hasToken || renewing)

    Page("Mises à jour", nav::back) {
        Text("Version installée : ${nav.platform.versionName}", color = Night.Dim)
        val failure = (state as? UpdateState.Failed)?.message
        if (connecting) ConnectSection(updater, state == UpdateState.Checking, failure)
        else {
            if (failure != null) FailureText(failure)
            ReleaseSection(updater, state)
            if (updater.needsToken) {
                Section("Accès à GitHub")
                daysLeft?.takeIf { it <= 14 }?.let {
                    Text(
                        when { it < 0 -> "Votre accès a expiré."; it == 0 -> "Votre accès expire aujourd’hui."; it == 1 -> "Votre accès expire demain."; else -> "Votre accès expire dans $it jours." },
                        Modifier.padding(bottom = 8.dp), color = Night.Alert,
                    )
                }
                Text(
                    "Il est chiffré sur ce téléphone et n’est jamais ajouté à vos sauvegardes.",
                    style = MaterialTheme.typography.bodyMedium, color = Night.Dim,
                )
                Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                    SecondButton("Remplacer") { renewing = true }
                    SecondButton("Retirer") { removing = true }
                }
            }
        }
        Text(
            "Noctis va sur Internet seulement pour chercher ses mises à jour sur GitHub. Votre journal n’est jamais envoyé.",
            Modifier.padding(top = 32.dp), style = MaterialTheme.typography.bodyMedium, color = Night.Dim,
        )
    }
    if (removing) Confirm(
        "Retirer l’accès à GitHub ?", "Noctis ne cherchera plus de mises à jour. Pour le supprimer aussi chez GitHub, passez par les réglages de votre compte.",
        "Retirer", onDismiss = { removing = false },
    ) { updater.disconnect() }
}

@Composable
private fun FailureText(message: String) = Text(
    message, Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    style = MaterialTheme.typography.bodyLarge, color = Night.Alert,
)

@Composable
private fun ReleaseSection(updater: Updater, state: UpdateState) {
    val release = state.release
    if (release == null) {
        Text(
            when (state) {
                UpdateState.Checking -> "Recherche en cours…"
                UpdateState.UpToDate -> "Noctis est à jour"
                else -> "Chercher une nouvelle version"
            },
            Modifier.padding(top = 12.dp, bottom = 16.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineSmall,
        )
        MainButton("Chercher maintenant", enabled = state != UpdateState.Checking) { updater.check() }
        return
    }
    Text("Noctis ${release.versionName} est disponible", Modifier.padding(top = 12.dp, bottom = 12.dp), style = MaterialTheme.typography.headlineSmall)
    release.notes.forEach {
        Row(Modifier.padding(bottom = 6.dp), Arrangement.spacedBy(10.dp)) { Text("•", color = Night.Lamp); Text(it) }
    }
    Spacer(Modifier.height(14.dp))
    when (state) {
        is UpdateState.Downloading -> {
            LinearProgressIndicator({ state.progress }, Modifier.fillMaxWidth(), trackColor = Night.Raised, drawStopIndicator = {})
            Text("Téléchargement, ${(state.progress * 100).toInt()} %", Modifier.padding(top = 8.dp), color = Night.Dim)
        }
        is UpdateState.Installing -> {
            Text("Confirmez l’installation quand Android le demande. Noctis se ferme, puis vous pouvez le rouvrir.", color = Night.Dim)
            SecondButton("Redemander", Modifier.padding(top = 12.dp)) { updater.install() }
        }
        is UpdateState.NeedsPermission -> Panel {
            Text("Une autorisation est nécessaire", style = MaterialTheme.typography.titleMedium)
            Text(
                "Android demande votre accord, une seule fois, pour que Noctis installe ses mises à jour. Activez-le, puis revenez ici.",
                Modifier.padding(top = 4.dp, bottom = 12.dp), color = Night.Dim,
            )
            MainButton("Ouvrir le réglage") { updater.openInstallPermission() }
        }
        else -> {
            MainButton("Mettre à jour") { updater.install() }
            Text("${(release.size + 999_999) / 1_000_000} Mo. Votre journal est conservé.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
        }
    }
}

@Composable
private fun ConnectSection(updater: Updater, busy: Boolean, failure: String?) {
    var token by remember { mutableStateOf("") }
    Text("Relier Noctis à GitHub", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmall)
    Text(
        "Les versions d’essai sont dans un dépôt privé. Il faut un accès en lecture seule, à créer une fois.",
        Modifier.padding(top = 6.dp, bottom = 16.dp), color = Night.Dim,
    )
    listOf(
        "Ouvrez GitHub avec le bouton ci-dessous. Le nom, la durée et la permission sont déjà remplis.",
        "Dans «\u00A0Repository access\u00A0», choisissez «\u00A0Only select repositories\u00A0», puis «\u00A0noctis-test\u00A0».",
        "Touchez «\u00A0Generate token\u00A0», puis copiez le code affiché. GitHub ne le montre qu’une fois.",
        "Revenez ici et collez-le.",
    ).forEachIndexed { i, step ->
        Row(Modifier.padding(bottom = 10.dp), Arrangement.spacedBy(12.dp)) {
            Text("${i + 1}", style = MaterialTheme.typography.titleMedium, color = Night.Lamp)
            Text(step)
        }
    }
    SecondButton("Ouvrir GitHub", Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 16.dp)) { updater.openTokenPage() }
    OutlinedTextField(
        token, { token = it.trim() }, Modifier.fillMaxWidth(), placeholder = { Text("Coller le code", color = Night.Dim) },
        singleLine = true, shape = MaterialTheme.shapes.medium, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (token.isNotEmpty() && !busy) updater.connect(token) }),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Night.Surface, focusedContainerColor = Night.Surface, unfocusedBorderColor = Color.Transparent),
    )
    // Près du champ : c'est là que l'on regarde après avoir touché « Relier ».
    if (failure != null) FailureText(failure)
    MainButton(if (busy) "Vérification…" else "Relier", Modifier.padding(top = 12.dp), enabled = token.isNotEmpty() && !busy) { updater.connect(token) }
}
