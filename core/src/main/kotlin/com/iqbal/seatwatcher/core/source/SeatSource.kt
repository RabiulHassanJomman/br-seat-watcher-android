package com.iqbal.seatwatcher.core.source

import com.iqbal.seatwatcher.core.model.ClassSeats
import com.iqbal.seatwatcher.core.model.TrainSnapshot
import com.iqbal.seatwatcher.core.model.Watch
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface SourceResult {
    data class Success(val snapshot: List<TrainSnapshot>) : SourceResult
    /** The site answered normally but lists no trains, e.g. tickets for that date are not on sale yet. */
    data class NoTrains(val rawSample: String) : SourceResult
    data object LoginRequired : SourceResult
    data class Blocked(val reason: String) : SourceResult
    data object Offline : SourceResult
    data class ParseFailed(val rawSample: String) : SourceResult
}

/** Gets a snapshot for a watch. Implementations: WebView (default), API (later), Fake (debug). */
interface SeatSource {
    suspend fun fetch(watch: Watch): SourceResult
}

object SiteUrls {
    const val BASE = "https://eticket.railway.gov.bd"
    /** The exact login route is unverified, so the login screen opens the home page. */
    const val LOGIN = BASE
    private val SITE_DATE = DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH)

    fun siteDate(dateIso: String): String = LocalDate.parse(dateIso).format(SITE_DATE)

    private fun enc(s: String) = URLEncoder.encode(s.trim(), "UTF-8").replace("+", "%20")

    /** Search API the site's own page calls (verified with DevTools, Oct 2026). Needs the user's bearer token. */
    const val API_SEARCH = "https://railspaapi.shohoz.com/v1.0/web/bookings/search-trips-v2"

    /** The site always sends a class; the response still lists every class. */
    fun seatClassOrDefault(watch: Watch): String = watch.seatClass?.takeIf { it.isNotBlank() } ?: "S_CHAIR"

    /** Results page. The site's own form adds `class`, and the page may not search without it. */
    fun search(from: String, to: String, dateIso: String, seatClass: String = "S_CHAIR"): String =
        "$BASE/booking/train/search?fromcity=${enc(from)}&tocity=${enc(to)}&doj=${siteDate(dateIso)}&class=${enc(seatClass)}"

    fun search(watch: Watch) = search(watch.from, watch.to, watch.dateIso, seatClassOrDefault(watch))

    fun api(from: String, to: String, dateIso: String, seatClass: String = "S_CHAIR"): String =
        "$API_SEARCH?from_city=${enc(from)}&to_city=${enc(to)}&date_of_journey=${siteDate(dateIso)}&seat_class=${enc(seatClass)}"

    fun api(watch: Watch) = api(watch.from, watch.to, watch.dateIso, seatClassOrDefault(watch))
}

/** Compact text encoding for storing a snapshot (no JSON dependency in core). */
object SnapshotCodec {
    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ')

    fun encode(snapshot: List<TrainSnapshot>): String = buildString {
        for (t in snapshot) {
            append("T")
            for (f in listOf(t.name, t.departure, t.arrival, t.duration)) append('\t').append(clean(f))
            append('\n')
            for (c in t.classes) {
                append("C\t").append(c.label).append('\t').append(c.count).append('\t').append(c.fare ?: "").append('\n')
            }
        }
    }

    fun decode(text: String?): List<TrainSnapshot> {
        if (text.isNullOrBlank()) return emptyList()
        val out = mutableListOf<TrainSnapshot>()
        var train: TrainSnapshot? = null
        var classes = mutableListOf<ClassSeats>()
        fun flush() { train?.let { out += it.copy(classes = classes.toList()) } }
        for (line in text.split('\n')) {
            val p = line.split('\t')
            when (p.firstOrNull()) {
                "T" -> {
                    flush()
                    // Rows saved by v1.0 have only the name.
                    train = p.getOrNull(1)?.let {
                        TrainSnapshot(it, emptyList(), p.getOrElse(2) { "" }, p.getOrElse(3) { "" }, p.getOrElse(4) { "" })
                    }
                    classes = mutableListOf()
                }
                "C" -> if (p.size >= 3) classes += ClassSeats(p[1], p[2].toIntOrNull() ?: 0, p.getOrNull(3)?.toIntOrNull())
            }
        }
        flush()
        return out
    }
}
