package nc.kasup.noctis.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Ce qui peut arriver pendant une nuit. Le nom de chaque valeur est écrit dans la base : ne pas le changer. */
enum class DreamType(val label: String, val plural: String) {
    DREAM("Rêve", "Rêves"),
    LUCID("Rêve lucide", "Rêves lucides"),
    NIGHTMARE("Cauchemar", "Cauchemars"),
    LUCID_NIGHTMARE("Cauchemar lucide", "Cauchemars lucides"),
    ASTRAL("Sortie astrale", "Sorties astrales"),
    PARALYSIS("Paralysie du sommeil", "Paralysies du sommeil");

    val isLucid get() = this == LUCID || this == LUCID_NIGHTMARE
}

enum class PracticeKind(val label: String, val plural: String) {
    REALITY_TEST("Test de la réalité", "Tests de la réalité"),
    REALITY_ANALYSIS("Analyse de la réalité", "Analyses de la réalité"),
    BODY_PRESENCE("Présence au corps", "Présences au corps"),
}

enum class Outcome(val label: String) {
    AWAKE("Je suis éveillé"),
    DOUBT("J’ai un doute"),
    DREAMING("Je rêve"),
}

/** Une expérience de la nuit. [night] est la date du soir où la nuit commence (AAAA-MM-JJ). */
@Serializable
@Entity(tableName = "dreams", indices = [Index("night")])
data class Dream(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val night: String,
    val type: DreamType = DreamType.DREAM,
    val title: String = "",
    val content: String = "",
    /** Netteté du souvenir, de 1 à 5 ; 0 : non noté. */
    val clarity: Int = 0,
    /** Force de l'expérience, de 1 à 5 ; 0 : non notée. */
    val intensity: Int = 0,
    /** Degré de lucidité, de 1 à 5 ; 0 : non noté. */
    val lucidity: Int = 0,
    /** Ce qui a déclenché la lucidité. */
    val trigger: String = "",
    val emotions: List<String> = emptyList(),
    /** Signes de rêve : lieux, personnes ou situations qui reviennent. */
    val signs: List<String> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
)

/** Le résumé d'une nuit. Les heures sont en minutes depuis minuit. */
@Serializable
@Entity(tableName = "nights")
data class NightEntry(
    @PrimaryKey val night: String,
    val bedMinutes: Int? = null,
    val wakeMinutes: Int? = null,
    /** Repos ressenti, de 1 à 5 ; 0 : non noté. */
    val rest: Int = 0,
    val awakenings: Int = 0,
    val summary: String = "",
    val updatedAt: Long,
)

@Serializable
data class Answer(val question: String, val answer: String)

/** Un test, une analyse ou une présence au corps. */
@Serializable
@Entity(tableName = "practices", indices = [Index("at")])
data class Practice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: PracticeKind,
    val at: Long,
    val techniques: List<String> = emptyList(),
    val outcome: Outcome? = null,
    val answers: List<Answer> = emptyList(),
    val note: String = "",
    /** Présence ressentie avant et après, de 1 à 5 ; 0 : non notée. */
    val before: Int = 0,
    val after: Int = 0,
    val durationSeconds: Int = 0,
)

@Entity(tableName = "settings")
data class Setting(@PrimaryKey val key: String, val value: String)
