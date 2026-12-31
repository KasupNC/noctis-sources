package nc.kasup.noctis.android

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import nc.kasup.noctis.domain.ReminderTarget
import nc.kasup.noctis.openRepository

class NoctisApplication : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val repository by lazy { openRepository(this, scope) }

    val updater by lazy { AndroidUpdater(this, scope) }

    /** Le rappel que la personne vient de toucher, jusqu'à ce que l'écran l'ait suivi. */
    val target = MutableStateFlow<ReminderTarget?>(null)

    override fun onCreate() {
        super.onCreate()
        Reminders.createChannels(this)
        // Une alarme peut disparaître (arrêt forcé) : chaque lancement la remet.
        scope.launch { Reminders.schedule(this@NoctisApplication, repository.reminders()) }
    }
}
