package nc.kasup.noctis.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import nc.kasup.noctis.Platform
import nc.kasup.noctis.desktopBack
import nc.kasup.noctis.domain.ReminderSettings
import nc.kasup.noctis.openRepository
import nc.kasup.noctis.ui.App

/** Ébauche pour Windows : tout le journal fonctionne, il manque les rappels et l'installateur. */
private object DesktopPlatform : Platform {
    override val versionName = "Windows, ébauche"
    override val trial = true
    override val remindersSupported = false
    override val notificationsAllowed = MutableStateFlow(true)
    override val exactReminders = MutableStateFlow(true)
    override suspend fun requestNotifications() = true
    override fun openNotificationSettings() = Unit
    override fun openExactSettings() = Unit
    override fun reschedule(settings: ReminderSettings) = Unit

    private fun choose(mode: Int, name: String?): File? {
        val dialog = FileDialog(null as Frame?, "Noctis", mode).apply { file = name; isVisible = true }
        return dialog.file?.let { File(dialog.directory, it) }
    }

    override suspend fun exportFile(name: String, content: String): Boolean {
        val file = choose(FileDialog.SAVE, name) ?: return false
        file.writeText(content)
        return true
    }

    override suspend fun importFile(): String? = choose(FileDialog.LOAD, null)?.readText()
}

fun main() {
    val folder = File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "Noctis Essai")
    val repo = openRepository(File(folder, "noctis.db"), CoroutineScope(SupervisorJob() + Dispatchers.Main))
    application {
        Window(
            onCloseRequest = ::exitApplication, title = "Noctis", state = rememberWindowState(size = DpSize(480.dp, 860.dp)),
            onKeyEvent = { e ->
                if (e.key == Key.Escape && e.type == KeyEventType.KeyDown) desktopBack?.invoke() != null else false
            },
        ) { App(repo, DesktopPlatform, MutableStateFlow(null)) }
    }
}
