package nc.kasup.noctis

import android.content.Context
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import nc.kasup.noctis.data.NoctisDatabase
import nc.kasup.noctis.data.Repository
import nc.kasup.noctis.data.open

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

@Composable
actual fun KeepScreenOn() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}

fun openRepository(context: Context, scope: CoroutineScope): Repository {
    val database = Room.databaseBuilder<NoctisDatabase>(context, context.getDatabasePath("noctis.db").absolutePath).open(Dispatchers.IO)
    return Repository(database.dao(), scope, System::currentTimeMillis)
}
