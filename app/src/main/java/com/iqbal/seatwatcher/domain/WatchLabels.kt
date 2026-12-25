package com.iqbal.seatwatcher.domain

import com.iqbal.seatwatcher.core.model.JourneyDates
import com.iqbal.seatwatcher.core.model.TrainSnapshot
import com.iqbal.seatwatcher.core.model.Watch
import com.iqbal.seatwatcher.core.model.WatchMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object WatchLabels {
    private val LONG = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)
    private val SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ENGLISH)
    private val DAY_CLOCK = DateTimeFormatter.ofPattern("d MMM, HH:mm:ss", Locale.ENGLISH)

    fun route(w: Watch) = "${w.from} → ${w.to}"

    fun longDate(iso: String): String = runCatching { LocalDate.parse(iso).format(LONG) }.getOrDefault(iso)
    fun shortDate(iso: String): String = runCatching { LocalDate.parse(iso).format(SHORT) }.getOrDefault(iso)

    /** "Today", "Tomorrow", "In 5 days" or "Date passed". */
    fun daysLeft(iso: String): String = when (val d = JourneyDates.daysUntil(iso)) {
        null -> ""
        0 -> "Today"
        1 -> "Tomorrow"
        else -> if (d < 0) "Date passed" else "In $d days"
    }

    /** "06:15 am → 11:20 am · 05h 05m", with the date added when the train arrives on another day. */
    fun times(t: TrainSnapshot): String {
        if (t.departure.isBlank() || t.arrival.isBlank()) return ""
        fun day(s: String) = s.substringBefore(", ", "")
        fun time(s: String) = s.substringAfter(", ")
        val arrival = time(t.arrival) + if (day(t.arrival) != day(t.departure)) " (${day(t.arrival)})" else ""
        return "${time(t.departure)} → $arrival" + if (t.duration.isNotBlank()) " · ${t.duration}" else ""
    }

    fun fare(taka: Int): String = "৳" + String.format(Locale.ENGLISH, "%,d", taka)

    fun filter(w: Watch): String {
        val train = if (w.mode == WatchMode.ONE && !w.trainName.isNullOrBlank()) w.trainName else "Any train"
        val cls = w.seatClass?.takeIf { it.isNotBlank() } ?: "Any class"
        return "$train · $cls" + if (w.alertOnIncrease) " · +increases" else ""
    }

    fun clock(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(CLOCK)

    fun dayClock(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DAY_CLOCK)

    /** "SUBORNO EXPRESS (701)" -> "SUBORNO (701)" for compact lines. */
    fun shortTrain(name: String): String {
        val code = Regex("""\((\d+)\)$""").find(name)?.value ?: return name
        val first = name.substringBefore(' ')
        return "$first $code"
    }
}
