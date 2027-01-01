package nc.kasup.noctis.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nc.kasup.noctis.data.DreamType
import nc.kasup.noctis.data.PracticeKind

val DreamType.icon: ImageVector
    get() = when (this) {
        DreamType.DREAM -> Icons.Outlined.Cloud
        DreamType.LUCID -> Icons.Outlined.Visibility
        DreamType.NIGHTMARE -> Icons.Outlined.Thunderstorm
        DreamType.LUCID_NIGHTMARE -> Icons.Outlined.Shield
        DreamType.ASTRAL -> Icons.Outlined.Air
        DreamType.PARALYSIS -> Icons.Outlined.Hotel
    }

val PracticeKind.icon: ImageVector
    get() = when (this) {
        PracticeKind.REALITY_TEST -> Icons.Outlined.PanTool
        PracticeKind.REALITY_ANALYSIS -> Icons.Outlined.TravelExplore
        PracticeKind.BODY_PRESENCE -> Icons.Outlined.SelfImprovement
    }

/** Sur un grand écran, le contenu reste à une largeur confortable à lire. */
val MaxContent = 640.dp
val Edge = 20.dp

/** Une page ouverte par-dessus les onglets : retour, titre, contenu, et un bouton toujours visible en bas. */
@Composable
fun Page(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Night.Ink).systemBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Retour") }
            Text(title, Modifier.weight(1f).padding(start = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            actions()
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxHeight().widthIn(max = MaxContent).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = Edge).padding(top = 8.dp, bottom = 32.dp),
                content = content,
            )
        }
        if (bottom != null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = MaxContent).fillMaxWidth().padding(horizontal = Edge, vertical = 12.dp)) { bottom() }
        }
    }
}

/** Assez serré pour que deux boutons tiennent côte à côte sur une ligne. */
private val ButtonPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = MaterialTheme.shapes.medium, contentPadding = ButtonPadding) {
        Text(text, textAlign = TextAlign.Center)
    }

@Composable
fun SecondButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    OutlinedButton(
        onClick, modifier.heightIn(min = 54.dp), shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, Night.Line), colors = ButtonDefaults.outlinedButtonColors(contentColor = Night.Moon), contentPadding = ButtonPadding,
    ) { Text(text, textAlign = TextAlign.Center) }

@Composable
fun Section(title: String, modifier: Modifier = Modifier, help: String? = null) {
    Column(modifier.padding(top = 28.dp, bottom = 12.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        if (help != null) Text(help, style = MaterialTheme.typography.bodyMedium, color = Night.Dim)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier.fillMaxWidth().clip(shape).background(Night.Surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp),
        content = content,
    )
}

/** Choix parmi des étiquettes courtes. */
@Composable
fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, color: Color = Night.Lamp, icon: ImageVector? = null, onClick: () -> Unit) {
    val shape = CircleShape
    Row(
        modifier.heightIn(min = 44.dp).clip(shape)
            .background(if (selected) color.copy(alpha = 0.18f) else Color.Transparent)
            .border(1.dp, if (selected) color else Night.Line, shape)
            .toggleable(selected, role = Role.Checkbox) { onClick() }
            .padding(horizontal = 15.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(19.dp), tint = color)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (selected) Night.Moon else Night.Dim)
    }
}

@Composable
fun Wrap(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) =
    FlowRow(modifier, Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp), content = content)

/** Une note de 1 à 5. Toucher la note choisie l'efface. */
@Composable
fun Rating(label: String, low: String, high: String, value: Int, color: Color = Night.Lamp, onChange: (Int) -> Unit) {
    Column(Modifier.padding(top = 18.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).selectableGroup(), Arrangement.spacedBy(6.dp)) {
            for (i in 1..5) Box(
                Modifier.weight(1f).height(48.dp)
                    .selectable(value == i, role = Role.RadioButton) { onChange(if (value == i) 0 else i) }
                    .semantics { contentDescription = "$label, $i sur 5" },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.fillMaxWidth().height((10 + i * 5).dp).clip(MaterialTheme.shapes.extraSmall)
                        .background(if (i <= value) color else Night.Raised)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(low, style = MaterialTheme.typography.bodySmall, color = Night.Dim)
            Text(high, style = MaterialTheme.typography.bodySmall, color = Night.Dim)
        }
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    singleLine: Boolean = false,
) = OutlinedTextField(
    value, onChange, modifier.fillMaxWidth(),
    placeholder = { Text(placeholder, color = Night.Dim) },
    minLines = minLines, singleLine = singleLine,
    shape = MaterialTheme.shapes.medium,
    textStyle = MaterialTheme.typography.bodyLarge,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    colors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = Night.Surface, focusedContainerColor = Night.Surface,
        unfocusedBorderColor = Color.Transparent, focusedBorderColor = Night.Lamp,
    ),
)

/** Des mots libres, avec ceux déjà employés en suggestion. */
@Composable
fun WordInput(words: List<String>, suggestions: List<String>, placeholder: String, onChange: (List<String>) -> Unit) {
    var text by remember { mutableStateOf("") }
    fun add(word: String) {
        val clean = word.trim()
        if (clean.isNotEmpty() && words.none { it.equals(clean, ignoreCase = true) }) onChange(words + clean)
        text = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (words.isNotEmpty()) Wrap {
            words.forEach { w ->
                Row(
                    Modifier.heightIn(min = 44.dp).clip(CircleShape).background(Night.Lamp.copy(alpha = 0.18f))
                        .clickable(onClickLabel = "Retirer") { onChange(words - w) }.padding(start = 15.dp, end = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(w, style = MaterialTheme.typography.bodyMedium)
                    Icon(Icons.Rounded.Close, null, Modifier.size(16.dp), tint = Night.Dim)
                }
            }
        }
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder, color = Night.Dim) },
            singleLine = true, shape = MaterialTheme.shapes.medium,
            trailingIcon = { if (text.isNotBlank()) IconButton({ add(text) }) { Icon(Icons.Rounded.Add, "Ajouter") } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add(text) }),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Night.Surface, focusedContainerColor = Night.Surface, unfocusedBorderColor = Color.Transparent,
            ),
        )
        val left = suggestions.filter { s -> words.none { it.equals(s, true) } && (text.isBlank() || s.contains(text.trim(), true)) }.take(8)
        if (left.isNotEmpty()) Wrap { left.forEach { Choice(it, false) { add(it) } } }
    }
}

@Composable
fun Confirm(title: String, text: String, yes: String, no: String = "Annuler", onDismiss: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = { Text(text, style = MaterialTheme.typography.bodyLarge) },
    confirmButton = { TextButton({ onDismiss(); onYes() }) { Text(yes, color = Night.Alert) } },
    dismissButton = { TextButton(onDismiss) { Text(no, color = Night.Moon) } },
    containerColor = Night.Raised,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(title: String, minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(minutes / 60, minutes % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Box(Modifier.fillMaxWidth(), Alignment.Center) { TimeInput(state) } },
        confirmButton = { TextButton({ onDismiss(); onPick(state.hour * 60 + state.minute) }) { Text("Choisir") } },
        dismissButton = { TextButton(onDismiss) { Text("Annuler", color = Night.Moon) } },
        containerColor = Night.Surface,
    )
}

@Composable
fun IconDisc(icon: ImageVector, color: Color, size: Dp = 40.dp) =
    Box(Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.16f)), Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.54f), tint = color)
    }
