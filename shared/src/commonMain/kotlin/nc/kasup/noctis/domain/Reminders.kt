package nc.kasup.noctis.domain

import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import nc.kasup.noctis.data.PracticeKind

/** Les heures sont en minutes depuis minuit. */
@Serializable
data class ReminderSettings(
    val practiceEnabled: Boolean = false,
    val perDay: Int = 5,
    val startMinutes: Int = 9 * 60,
    val endMinutes: Int = 21 * 60,
    /** Vrai : l'heure exacte change chaque jour, pour que le test ne devienne pas un réflexe. */
    val surprise: Boolean = true,
    val kinds: Set<PracticeKind> = setOf(PracticeKind.REALITY_TEST),
    val morningEnabled: Boolean = false,
    val morningMinutes: Int = 7 * 60,
    val eveningEnabled: Boolean = false,
    val eveningMinutes: Int = 22 * 60,
) {
    val anyEnabled get() = (practiceEnabled && kinds.isNotEmpty()) || morningEnabled || eveningEnabled
}

enum class ReminderTarget { REALITY_TEST, REALITY_ANALYSIS, BODY_PRESENCE, MORNING, EVENING }

data class Reminder(val at: Instant, val target: ReminderTarget)

private const val DAY = 24 * 60

/**
 * Calcule les rappels d'une journée. Le tirage dépend seulement de la date : recalculer donne
 * les mêmes heures, donc une seule alarme à la fois suffit et rien n'est à garder en mémoire.
 */
fun remindersOf(day: LocalDate, s: ReminderSettings, zone: TimeZone): List<Reminder> = buildList {
    fun at(minutes: Int): Instant {
        val date = day.plus(minutes / DAY, DateTimeUnit.DAY)
        return LocalDateTime(date, LocalTime(minutes % DAY / 60, minutes % 60)).toInstant(zone)
    }
    if (s.practiceEnabled && s.kinds.isNotEmpty()) {
        // Une plage qui finit avant de commencer passe minuit.
        val end = if (s.endMinutes <= s.startMinutes) s.endMinutes + DAY else s.endMinutes
        val n = s.perDay.coerceIn(1, 12)
        val slot = (end - s.startMinutes).toDouble() / n
        val random = Random(day.toEpochDays().toInt())
        val kinds = s.kinds.sorted()
        repeat(n) { i ->
            val share = random.nextDouble(0.1, 0.9)
            val minutes = s.startMinutes + (slot * (i + if (s.surprise) share else 0.5)).toInt()
            val kind = kinds[(day.toEpochDays().toInt() + i).mod(kinds.size)]
            add(Reminder(at(minutes), ReminderTarget.valueOf(kind.name)))
        }
    }
    if (s.morningEnabled) add(Reminder(at(s.morningMinutes), ReminderTarget.MORNING))
    if (s.eveningEnabled) add(Reminder(at(s.eveningMinutes), ReminderTarget.EVENING))
}

/** Le prochain rappel strictement après [now], ou rien si tout est éteint. */
fun nextReminder(now: Instant, s: ReminderSettings, zone: TimeZone): Reminder? {
    val today = now.toLocalDateTime(zone).date
    return (-1..2).flatMap { remindersOf(today.plus(it, DateTimeUnit.DAY), s, zone) }
        .filter { it.at > now }
        .minByOrNull { it.at }
}

/** Un rappel livré trop tard (téléphone éteint, veille profonde) n'a plus de sens. */
fun isStale(planned: Instant, now: Instant) = now - planned > 90.minutes
