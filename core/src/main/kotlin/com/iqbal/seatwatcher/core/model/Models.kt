package com.iqbal.seatwatcher.core.model

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Journey dates are days in Bangladesh, whatever time zone the phone is set to. */
object JourneyDates {
    private val ZONE = ZoneId.of("Asia/Dhaka")

    fun today(): LocalDate = LocalDate.now(ZONE)

    /** Days from [today] to the journey date; negative once it has passed, null if unreadable. */
    fun daysUntil(dateIso: String, today: LocalDate = today()): Int? =
        runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(dateIso)).toInt() }.getOrNull()
}

/** [fare] is taka including VAT, without the site's service charge. Null when the site didn't send it. */
data class ClassSeats(val label: String, val count: Int, val fare: Int? = null)

/** Times are the site's own text, e.g. "25 Oct, 06:15 am" and "05h 05m"; empty when unknown. */
data class TrainSnapshot(
    val name: String,
    val classes: List<ClassSeats>,
    val departure: String = "",
    val arrival: String = "",
    val duration: String = "",
)

enum class WatchMode { ANY, ONE }

/**
 * One route + date the user wants watched.
 * [dateIso] is yyyy-MM-dd. [trainName] is used only when [mode] is ONE.
 * [seatClass] null or blank means "any class".
 */
data class Watch(
    val id: Long,
    val from: String,
    val to: String,
    val dateIso: String,
    val mode: WatchMode,
    val trainName: String?,
    val seatClass: String?,
    val repeatMinutes: Double,
    val enabled: Boolean,
    /** Also alert when a class that already had seats gets more (e.g. a cancellation, 3 -> 5). */
    val alertOnIncrease: Boolean = false,
) {
    val searchKey: String get() = "$from|$to|$dateIso"

    /** The journey day is over, so there is nothing left to watch. An unreadable date never expires. */
    fun isExpired(today: LocalDate = JourneyDates.today()): Boolean =
        JourneyDates.daysUntil(dateIso, today)?.let { it < 0 } ?: false
}

/** Engine state for one watch. Never shared between watches. */
data class WatchState(
    val searchKey: String = "",
    val counts: Map<String, Int> = emptyMap(),
    val lastNotifiedAt: Long = 0L,
    val baselineSet: Boolean = false,
) {
    companion object {
        val EMPTY = WatchState()
    }
}
