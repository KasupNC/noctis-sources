package nc.kasup.noctis.android

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import nc.kasup.noctis.Platform
import nc.kasup.noctis.domain.ReminderSettings
import nc.kasup.noctis.domain.ReminderTarget
import nc.kasup.noctis.ui.App

class MainActivity : ComponentActivity(), Platform {
    private val app get() = application as NoctisApplication
    override val versionName: String = BuildConfig.VERSION_NAME
    override val trial = BuildConfig.TRIAL
    override val remindersSupported = true
    override val notificationsAllowed = MutableStateFlow(true)

    override val updater get() = app.updater
    override val exactReminders = MutableStateFlow(true)

    private var permission: CompletableDeferred<Boolean>? = null
    private var created: CompletableDeferred<Uri?>? = null
    private var opened: CompletableDeferred<Uri?>? = null

    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed.value = Reminders.allowed(this)
        permission?.complete(it)
    }
    private val create = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { created?.complete(it) }

    // Certains gestionnaires de fichiers ne reconnaissent pas le JSON : tout proposer, l'import vérifie.
    private val open = registerForActivityResult(ActivityResultContracts.OpenDocument()) { opened?.complete(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) follow(intent)
        setContent { App(app.repository, this, app.target) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        follow(intent)
    }

    override fun onResume() {
        super.onResume()
        notificationsAllowed.value = Reminders.allowed(this)
        exactReminders.value = Reminders.exact(this)
        app.updater.onResume()
    }

    private fun follow(intent: Intent) {
        // Rouvrir depuis les applications récentes ne rejoue pas un ancien rappel.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.getStringExtra(Reminders.EXTRA_TARGET)?.let { name -> app.target.value = ReminderTarget.entries.find { it.name == name } }
    }

    override suspend fun requestNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return Reminders.allowed(this)
        val answer = CompletableDeferred<Boolean>().also { permission = it }
        askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        return answer.await()
    }

    override fun openNotificationSettings() =
        startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

    override fun openExactSettings() {
        if (Build.VERSION.SDK_INT >= 31) startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
    }

    override fun reschedule(settings: ReminderSettings) = Reminders.schedule(this, settings)

    override suspend fun exportFile(name: String, content: String): Boolean {
        val answer = CompletableDeferred<Uri?>().also { created = it }
        create.launch(name)
        val uri = answer.await() ?: return false
        withContext(Dispatchers.IO) {
            checkNotNull(contentResolver.openOutputStream(uri, "wt")).use { it.write(content.encodeToByteArray()) }
        }
        return true
    }

    override suspend fun importFile(): String? {
        val answer = CompletableDeferred<Uri?>().also { opened = it }
        open.launch(arrayOf("*/*"))
        val uri = answer.await() ?: return null
        return withContext(Dispatchers.IO) { checkNotNull(contentResolver.openInputStream(uri)).use { it.readBytes().decodeToString() } }
    }
}
