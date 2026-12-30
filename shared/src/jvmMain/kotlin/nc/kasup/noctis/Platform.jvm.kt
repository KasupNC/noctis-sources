package nc.kasup.noctis

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.room.Room
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import nc.kasup.noctis.data.NoctisDatabase
import nc.kasup.noctis.data.Repository
import nc.kasup.noctis.data.open

/** Sur un ordinateur, la touche Échap fait office de retour ; la fenêtre appelle [desktopBack]. */
var desktopBack: (() -> Unit)? = null
    private set

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val handler by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        if (enabled) desktopBack = { handler() }
        onDispose { desktopBack = null }
    }
}

@Composable
actual fun KeepScreenOn() = Unit

fun openRepository(file: File, scope: CoroutineScope, now: () -> Long = System::currentTimeMillis): Repository {
    file.absoluteFile.parentFile?.mkdirs()
    val database = Room.databaseBuilder<NoctisDatabase>(file.absolutePath).open(Dispatchers.IO)
    return Repository(database.dao(), scope, now)
}
