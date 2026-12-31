package nc.kasup.noctis.android

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import nc.kasup.noctis.domain.ReminderSettings
import nc.kasup.noctis.domain.ReminderTarget
import nc.kasup.noctis.domain.isStale
import nc.kasup.noctis.domain.nextReminder

/** Une seule alarme est posée à la fois ; celle qui sonne pose la suivante. */
object Reminders {
    const val EXTRA_TARGET = "nc.kasup.noctis.TARGET"
    const val EXTRA_AT = "nc.kasup.noctis.AT"
    private const val PRACTICE = "practice"
    private const val NIGHT = "night"
    private const val UPDATES = "updates"

    fun createChannels(context: Context) {
        context.getSystemService<NotificationManager>()!!.createNotificationChannels(
            listOf(
                NotificationChannel(PRACTICE, "Tests et présence", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(NIGHT, "Réveil et coucher", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(UPDATES, "Mises à jour", NotificationManager.IMPORTANCE_LOW),
            ),
        )
    }

    fun schedule(context: Context, settings: ReminderSettings) {
        val alarms = context.getSystemService<AlarmManager>()!!
        val next = nextReminder(Clock.System.now(), settings, TimeZone.currentSystemDefault())
        val intent = Intent(context, ReminderReceiver::class.java)
        if (next != null) intent.putExtra(EXTRA_TARGET, next.target.name).putExtra(EXTRA_AT, next.at.toEpochMilliseconds())
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (next == null) alarms.cancel(pending)
        else if (exact(context)) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at.toEpochMilliseconds(), pending)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.at.toEpochMilliseconds(), pending)
    }

    /** Avant Android 12, l'heure exacte ne demande rien ; ensuite, la personne l'accorde. */
    fun exact(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService<AlarmManager>()!!.canScheduleExactAlarms()

    fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun mayNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun showUpdated(context: Context) {
        if (!mayNotify(context)) return
        val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val notification = NotificationCompat.Builder(context, UPDATES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Noctis est à jour").setContentText("Version ${BuildConfig.VERSION_NAME}. Touchez pour l’ouvrir.")
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .build()
        NotificationManagerCompat.from(context).notify(3, notification)
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, target: ReminderTarget) {
        if (!mayNotify(context)) return
        val (title, text) = when (target) {
            ReminderTarget.REALITY_TEST -> "Êtes-vous en train de rêver ?" to "Prenez une minute pour un test de la réalité."
            ReminderTarget.REALITY_ANALYSIS -> "Regardez autour de vous" to "Qu’est-ce qui est inhabituel ? Faites une analyse de la réalité."
            ReminderTarget.BODY_PRESENCE -> "Revenez à votre corps" to "Quelques minutes de présence au corps."
            ReminderTarget.MORNING -> "Que reste-t-il de votre nuit ?" to "Notez une image ou une émotion avant qu’elle ne s’efface."
            ReminderTarget.EVENING -> "Avant de dormir" to "Dites-vous : «\u00A0Cette nuit, je me souviendrai de mes rêves.\u00A0»"
        }
        val open = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_TARGET, target.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val night = target == ReminderTarget.MORNING || target == ReminderTarget.EVENING
        val notification = NotificationCompat.Builder(context, if (night) NIGHT else PRACTICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            // Rien d'intime sur l'écran verrouillé.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, target.ordinal + 1, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .build()
        NotificationManagerCompat.from(context).notify(if (night) 2 else 1, notification)
    }
}

private fun BroadcastReceiver.reschedule(context: Context) {
    val app = context.applicationContext as NoctisApplication
    val result = goAsync()
    app.scope.launch {
        try {
            Reminders.schedule(app, app.repository.reminders())
        } finally {
            result.finish()
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val target = intent.getStringExtra(Reminders.EXTRA_TARGET)?.let { runCatching { ReminderTarget.valueOf(it) }.getOrNull() }
        val planned = Instant.fromEpochMilliseconds(intent.getLongExtra(Reminders.EXTRA_AT, 0))
        if (target != null && !isStale(planned, Clock.System.now())) Reminders.show(context, target)
        reschedule(context)
    }
}

class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Android ferme l'application pour la mettre à jour : dire que c'est fini, et comment revenir.
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) Reminders.showUpdated(context)
        reschedule(context)
    }
}
