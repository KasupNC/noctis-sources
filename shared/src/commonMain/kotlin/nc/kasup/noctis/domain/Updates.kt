package nc.kasup.noctis.domain

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Le fichier version.json, déposé à côté de l'APK par scripts/publier-essai.sh. */
@Serializable
data class Release(
    val versionName: String,
    val versionCode: Int,
    val file: String,
    val size: Long,
    val sha256: String,
    val notes: List<String> = emptyList(),
)

private val releaseJson = Json { ignoreUnknownKeys = true }
private val FILE = Regex("[A-Za-z0-9][A-Za-z0-9._-]*\\.apk")
private val SHA = Regex("[0-9a-f]{64}")

/** Rend rien si le fichier est abîmé ou n'a pas la forme attendue. */
fun parseRelease(text: String): Release? =
    runCatching { releaseJson.decodeFromString<Release>(text) }.getOrNull()
        ?.takeIf { FILE.matches(it.file) && SHA.matches(it.sha256) && it.size in 1..200_000_000 && it.versionCode > 0 }

fun Release.toText(): String = releaseJson.encodeToString(this)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState

    /** Le téléphone n'autorise pas encore Noctis à installer sa mise à jour. */
    data class NeedsPermission(val release: Release) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val message: String, val release: Release? = null) : UpdateState
}

val UpdateState.release: Release?
    get() = when (this) {
        is UpdateState.Available -> release
        is UpdateState.Downloading -> release
        is UpdateState.NeedsPermission -> release
        is UpdateState.Installing -> release
        is UpdateState.Failed -> release
        else -> null
    }

interface Updater {
    /** Vrai pour la version d'essai : son dépôt est privé. */
    val needsToken: Boolean
    val state: StateFlow<UpdateState>
    val hasToken: StateFlow<Boolean>

    /** Jours avant la fin de l'accès GitHub ; rien s'il n'expire pas ou n'est pas connu. */
    val tokenDaysLeft: StateFlow<Int?>

    /** Ouvre la page de GitHub où créer l'accès, déjà remplie. */
    fun openTokenPage()

    /** Essaie l'accès, et ne le garde que s'il fonctionne. */
    fun connect(token: String)
    fun disconnect()
    fun check()
    fun install()
    fun openInstallPermission()
}
