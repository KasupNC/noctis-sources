package nc.kasup.noctis

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.TimeZone
import nc.kasup.noctis.domain.ReminderSettings
import nc.kasup.noctis.domain.Updater

/** Ce que chaque système fait à sa manière. */
interface Platform {
    val versionName: String

    /** Vrai pour la version d'essai, qui s'installe à côté de la version publique. */
    val trial: Boolean

    /** Faux sur Windows pour l'instant : l'écran des rappels n'est alors pas proposé. */
    val remindersSupported: Boolean

    /** Change au retour des réglages du téléphone. */
    val notificationsAllowed: StateFlow<Boolean>

    /** Faux tant qu'Android garde le droit de retarder les rappels, parfois d'une heure. */
    val exactReminders: StateFlow<Boolean>
    val zone: TimeZone get() = TimeZone.currentSystemDefault()

    /** Rien là où Noctis ne sait pas encore se mettre à jour (Windows). */
    val updater: Updater? get() = null

    suspend fun requestNotifications(): Boolean
    fun openNotificationSettings()
    fun openExactSettings()
    fun reschedule(settings: ReminderSettings)

    /** Rend faux si la personne a annulé. */
    suspend fun exportFile(name: String, content: String): Boolean

    /** Rend rien si la personne a annulé. */
    suspend fun importFile(): String?
}

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Garde l'écran allumé tant que ce composant est affiché. */
@Composable
expect fun KeepScreenOn()
