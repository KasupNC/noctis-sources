package nc.kasup.noctis.android

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nc.kasup.noctis.domain.Release
import nc.kasup.noctis.domain.UpdateState
import nc.kasup.noctis.domain.Updater
import nc.kasup.noctis.domain.parseRelease
import nc.kasup.noctis.domain.release
import nc.kasup.noctis.domain.toText

class AndroidUpdater(private val context: Context, private val scope: CoroutineScope) : Updater {
    private val gitHub = GitHub(BuildConfig.TRIAL, BuildConfig.UPDATE_HOST)
    private val tokens = TokenStore(context)
    private val prefs = context.getSharedPreferences("mises-a-jour", Context.MODE_PRIVATE)
    private val folder = File(context.cacheDir, "mises-a-jour")
    private var job: Job? = null

    override val needsToken = BuildConfig.TRIAL
    override val state = MutableStateFlow<UpdateState>(
        prefs.getString(KNOWN, null)?.let(::parseRelease)?.takeIf(::isNewer)?.let { UpdateState.Available(it) } ?: UpdateState.Idle,
    )
    override val hasToken = MutableStateFlow(false)
    override val tokenDaysLeft = MutableStateFlow(daysLeft(prefs.getString(EXPIRES, null)))

    init {
        scope.launch { hasToken.value = withContext(Dispatchers.IO) { tokens.read() } != null }
        // Rien à garder de la mise à jour précédente, une fois installée.
        if (state.value == UpdateState.Idle) scope.launch(Dispatchers.IO) { folder.deleteRecursively() }
    }

    private fun isNewer(r: Release) = r.versionCode > BuildConfig.VERSION_CODE
    private val busy get() = job?.isActive == true || state.value is UpdateState.Installing

    /** Au retour dans l'application : deux recherches par jour au plus, et sans rien dire si elle échoue. */
    fun onResume() {
        val s = state.value
        if (s is UpdateState.NeedsPermission && context.packageManager.canRequestPackageInstalls()) return install()
        val age = System.currentTimeMillis() - prefs.getLong(CHECKED, 0)
        if (age in 0..TWELVE_HOURS || (s != UpdateState.Idle && s != UpdateState.UpToDate && s !is UpdateState.Available)) return
        search(quiet = true) { tokens.read() }
    }

    override fun check() = search(quiet = false) { tokens.read() }

    override fun connect(token: String) {
        if (!token.matches(Regex("[A-Za-z0-9_]{20,255}"))) {
            state.value = UpdateState.Failed("Ce code n’a pas la forme attendue. Il commence par «\u00A0github_pat_\u00A0».")
            return
        }
        search(quiet = false, keep = true) { token }
    }

    override fun disconnect() {
        job?.cancel()
        tokens.clear()
        prefs.edit().clear().apply()
        hasToken.value = false
        tokenDaysLeft.value = null
        state.value = UpdateState.Idle
    }

    private fun search(quiet: Boolean, keep: Boolean = false, token: () -> String?) {
        if (busy) return
        job = scope.launch {
            val before = state.value
            if (!quiet) state.value = UpdateState.Checking
            try {
                val found = withContext(Dispatchers.IO) {
                    val access = if (needsToken) token() ?: return@withContext null else null
                    gitHub.latest(access).also { if (keep && access != null) tokens.write(access) }
                }
                if (found == null) { hasToken.value = false; state.value = before.takeIf { it != UpdateState.Checking } ?: UpdateState.Idle; return@launch }
                if (keep) hasToken.value = true
                tokenDaysLeft.value = daysLeft(found.expires)
                val newer = found.release?.takeIf(::isNewer)
                prefs.edit().putLong(CHECKED, System.currentTimeMillis()).putString(EXPIRES, found.expires).putString(KNOWN, newer?.toText()).apply()
                state.value = if (newer != null) UpdateState.Available(newer) else UpdateState.UpToDate
            } catch (e: IOException) {
                state.value = if (quiet) before else failure(e, before.release)
            }
        }
    }

    private fun failure(e: IOException, release: Release?) =
        UpdateState.Failed((e as? UpdateException)?.message ?: "Pas de réponse de GitHub. Vérifiez votre connexion Internet.", release)

    override fun install() {
        val release = state.value.release ?: return
        // Une confirmation laissée de côté peut être relancée : seul un téléchargement en cours l'empêche.
        if (job?.isActive == true) return
        if (!context.packageManager.canRequestPackageInstalls()) {
            state.value = UpdateState.NeedsPermission(release)
            return
        }
        state.value = UpdateState.Downloading(release, 0f)
        job = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    folder.mkdirs()
                    val apk = File(folder, release.file)
                    folder.listFiles()?.filter { it != apk }?.forEach { it.delete() }
                    gitHub.download(release, if (needsToken) tokens.read() else null, apk) { state.value = UpdateState.Downloading(release, it) }
                    commit(apk)
                }
                if (state.value is UpdateState.Downloading) state.value = UpdateState.Installing(release)
            } catch (e: IOException) {
                state.value = failure(e, release)
            }
        }
    }

    private fun commit(apk: File) {
        val installer = context.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            // Android refuse alors tout fichier qui ne serait pas Noctis ; il vérifie aussi la signature.
            setAppPackageName(context.packageName)
            setSize(apk.length())
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("noctis", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            session.commit(PendingIntent.getBroadcast(context, id, Intent(context, InstallReceiver::class.java), flags).intentSender)
        }
    }

    fun onInstallStatus(status: Int) {
        val release = state.value.release ?: return
        state.value = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> UpdateState.Installing(release)
            // La personne a refusé : proposer à nouveau, sans parler d'erreur.
            PackageInstaller.STATUS_FAILURE_ABORTED -> UpdateState.Available(release)
            PackageInstaller.STATUS_FAILURE_STORAGE -> UpdateState.Failed("Il manque de la place sur le téléphone pour installer la mise à jour.", release)
            PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                UpdateState.Failed("Cette version ne peut pas remplacer celle du téléphone. Votre journal n’a pas changé.", release)
            else -> UpdateState.Failed("Android a refusé l’installation. Votre journal n’a pas changé.", release)
        }
    }

    override fun openTokenPage() = view(
        "https://github.com/settings/personal-access-tokens/new?name=Noctis%20Essai" +
            "&description=Mises%20%C3%A0%20jour%20de%20Noctis%20sur%20mon%20t%C3%A9l%C3%A9phone&target_name=KasupNC&expires_in=366&contents=read",
    )

    private fun view(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { state.value = UpdateState.Failed("Aucun navigateur n’a pu s’ouvrir sur ce téléphone.") }
    }

    override fun openInstallPermission() = context.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    companion object {
        private const val CHECKED = "checked"
        private const val KNOWN = "known"
        private const val EXPIRES = "expires"
        private const val TWELVE_HOURS = 12 * 3_600_000L

        /** [text] : « 2027-12-31 03:59:32 UTC », ou un décalage comme « +1100 ». */
        fun daysLeft(text: String?, now: LocalDateTime = LocalDateTime.now(ZoneOffset.UTC)): Int? = runCatching {
            val end = LocalDateTime.parse(text!!.take(19), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
            Math.floorDiv(ChronoUnit.MINUTES.between(now, end), 1440L).toInt()
        }.getOrNull()
    }
}

/** Android répond ici pendant l'installation : d'abord pour faire confirmer, ensuite pour dire le résultat. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        (context.applicationContext as NoctisApplication).updater.onInstallStatus(status)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                ?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
