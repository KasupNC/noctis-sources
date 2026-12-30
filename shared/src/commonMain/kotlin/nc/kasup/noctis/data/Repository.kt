package nc.kasup.noctis.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nc.kasup.noctis.domain.ReminderSettings

@Serializable
data class Backup(
    val format: String = FORMAT,
    val version: Int = 1,
    val exportedAt: Long,
    val dreams: List<Dream>,
    val nights: List<NightEntry>,
    val practices: List<Practice>,
) {
    companion object { const val FORMAT = "noctis" }
}

data class ImportResult(val dreams: Int, val nights: Int, val practices: Int) {
    val total get() = dreams + nights + practices
}

/**
 * L'accès aux données. [scope] vit aussi longtemps que l'application : une écriture lancée
 * en quittant un écran se termine donc toujours.
 */
class Repository(private val dao: NoctisDao, val scope: CoroutineScope, private val now: () -> Long) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val writes = Mutex()

    val dreams: Flow<List<Dream>> = dao.dreams()
    val nights: Flow<List<NightEntry>> = dao.nights()
    val practices: Flow<List<Practice>> = dao.practices()

    suspend fun dream(id: Long) = dao.dream(id)
    suspend fun night(night: String) = dao.night(night)
    suspend fun practice(id: Long) = dao.practice(id)

    /** Enregistre et rend l'identifiant du rêve. */
    suspend fun saveDream(d: Dream): Long = writes.withLock {
        val stamped = d.copy(updatedAt = now())
        if (d.id == 0L) dao.insertDream(stamped) else { dao.upsertDream(stamped); d.id }
    }

    suspend fun deleteDream(id: Long) = writes.withLock { dao.deleteDream(id) }

    suspend fun saveNight(n: NightEntry) = writes.withLock {
        val empty = n.bedMinutes == null && n.wakeMinutes == null && n.rest == 0 && n.awakenings == 0 && n.summary.isBlank()
        if (empty) dao.deleteNight(n.night) else dao.upsertNight(n.copy(updatedAt = now()))
    }

    suspend fun savePractice(p: Practice) = writes.withLock {
        if (p.id == 0L) dao.insertPractice(p) else { dao.upsertPractice(p); p.id }
    }

    suspend fun deletePractice(id: Long) = writes.withLock { dao.deletePractice(id) }

    suspend fun reminders(): ReminderSettings =
        dao.setting(REMINDERS)?.let { runCatching { json.decodeFromString<ReminderSettings>(it) }.getOrNull() }
            ?: ReminderSettings()

    suspend fun saveReminders(r: ReminderSettings) = dao.setSetting(Setting(REMINDERS, json.encodeToString(r)))

    suspend fun export(): String =
        json.encodeToString(Backup(exportedAt = now(), dreams = dao.allDreams(), nights = dao.allNights(), practices = dao.allPractices()))

    /**
     * Ajoute une sauvegarde au journal sans rien effacer. Ce qui est déjà là n'est pas ajouté
     * une seconde fois, et le résumé d'une nuit n'est remplacé que par un plus récent.
     */
    suspend fun import(text: String): ImportResult {
        val b = runCatching { json.decodeFromString<Backup>(text) }.getOrNull()
        require(b != null && b.format == Backup.FORMAT) { "Ce fichier n’est pas une sauvegarde de Noctis." }
        require(b.version <= 1) { "Cette sauvegarde vient d’une version plus récente de Noctis. Mettez l’application à jour." }
        return writes.withLock {
            val dreams = dao.allDreams().associateBy { it.createdAt }
            val nights = dao.allNights().associateBy { it.night }
            val practices = dao.allPractices().map { it.at to it.kind }.toSet()
            val newDreams = b.dreams.filter { it.createdAt !in dreams }.map { it.copy(id = 0) }
            val newNights = b.nights.filter { n -> nights[n.night].let { it == null || it.updatedAt < n.updatedAt } }
            val newPractices = b.practices.filter { (it.at to it.kind) !in practices }.map { it.copy(id = 0) }
            dao.merge(newDreams, newNights, newPractices)
            ImportResult(newDreams.size, newNights.size, newPractices.size)
        }
    }

    fun launch(block: suspend Repository.() -> Unit) { scope.launch { block() } }

    private companion object { const val REMINDERS = "reminders" }
}
