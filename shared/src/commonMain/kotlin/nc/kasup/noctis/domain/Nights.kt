package nc.kasup.noctis.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

/** Avant 18 h, on raconte la nuit passée ; après, la nuit qui commence. */
fun nightFor(now: LocalDateTime): LocalDate =
    if (now.hour < 18) now.date.plus(-1, DateTimeUnit.DAY) else now.date

private val MONTHS = listOf(
    "janvier", "février", "mars", "avril", "mai", "juin",
    "juillet", "août", "septembre", "octobre", "novembre", "décembre",
)
private val DAYS = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")

private fun LocalDate.dayText() = if (day == 1) "1er" else "$day"
private fun LocalDate.monthText() = MONTHS[month.ordinal]

/** « Nuit du 30 au 31 décembre », avec l'année si ce n'est pas celle de [today]. */
fun nightTitle(night: LocalDate, today: LocalDate): String {
    val morning = night.plus(1, DateTimeUnit.DAY)
    val year = if (morning.year != today.year && night.year != today.year) " ${morning.year}" else ""
    return if (night.month == morning.month) "Nuit du ${night.dayText()} au ${morning.dayText()} ${morning.monthText()}$year"
    else "Nuit du ${night.dayText()} ${night.monthText()} au ${morning.dayText()} ${morning.monthText()}$year"
}

fun dayTitle(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Aujourd’hui"
    today.plus(-1, DateTimeUnit.DAY) -> "Hier"
    else -> DAYS[day.dayOfWeek.ordinal].replaceFirstChar { it.uppercase() } + " ${day.dayText()} ${day.monthText()}" +
        if (day.year != today.year) " ${day.year}" else ""
}

/** Avec des espaces insécables : une heure ne se coupe pas en fin de ligne. */
fun clock(minutes: Int): String = "${minutes / 60}\u00A0h\u00A0${(minutes % 60).toString().padStart(2, '0')}"

/** Durée au lit ; un réveil avant le coucher est le lendemain. */
fun sleepMinutes(bed: Int, wake: Int): Int = (wake - bed).mod(24 * 60)

fun duration(minutes: Int): String = when {
    minutes < 60 -> "$minutes\u00A0min"
    minutes % 60 == 0 -> "${minutes / 60}\u00A0h"
    else -> clock(minutes)
}

private const val SYNODIC_DAYS = 29.530588853
private val NEW_MOON = Instant.parse("2000-01-06T18:14:00Z")

/** Âge de la lune au milieu de la nuit, de 0 (nouvelle) à 1 ; 0,5 : pleine lune. */
fun moonPhase(night: LocalDate, zone: TimeZone): Double {
    val midnight = LocalDateTime(night.plus(1, DateTimeUnit.DAY), kotlinx.datetime.LocalTime(0, 0)).toInstant(zone)
    val days = (midnight - NEW_MOON).inWholeMinutes / 1440.0
    return (days / SYNODIC_DAYS).mod(1.0)
}

/** Part éclairée du disque, de 0 à 1. */
fun moonLight(phase: Double): Double = (1 - cos(2 * PI * phase)) / 2

private val SOUTH = listOf(
    "Pacific/Noumea", "Pacific/Tahiti", "Pacific/Marquesas", "Pacific/Gambier", "Pacific/Wallis", "Pacific/Efate", "Pacific/Fiji",
    "Pacific/Auckland", "Pacific/Chatham", "Pacific/Apia", "Pacific/Tongatapu", "Pacific/Port_Moresby", "Pacific/Guadalcanal",
    "Australia/", "Antarctica/", "Indian/Reunion", "Indian/Mauritius", "Indian/Mayotte", "Indian/Antananarivo", "Indian/Comoro",
    "Africa/Johannesburg", "Africa/Maputo", "Africa/Harare", "Africa/Windhoek", "Africa/Luanda", "Africa/Kinshasa",
    "America/Argentina", "America/Buenos_Aires", "America/Sao_Paulo", "America/Santiago", "America/Montevideo",
    "America/Asuncion", "America/La_Paz", "America/Lima",
)

/** Dans l'hémisphère sud, la lune se voit retournée : elle grandit par la gauche. */
fun isSouthern(zone: TimeZone): Boolean = SOUTH.any { zone.id.startsWith(it) }
