package com.iqbal.seatwatcher.core.parser

import com.iqbal.seatwatcher.core.model.ClassSeats
import com.iqbal.seatwatcher.core.model.TrainSnapshot
import kotlin.math.roundToInt

/**
 * Reads trains from the search API response the e-ticket page itself downloads.
 * Expected shape (searched anywhere in the document):
 *   { "trip_number": "SUBORNO EXPRESS (701)",
 *     "seat_types": [ { "type": "AC_S", "seat_counts": { "online": 1, "offline": 0 } } ] }
 * The seat count is online + offline, matching the page's "Available Tickets (Counter + Online)".
 * Returns empty if the shape doesn't match, so a wrong guess can never invent seats.
 */
object TripJsonParser {
    private val LABEL = Regex("""^[A-Z_]{2,12}$""")

    fun parse(json: String): List<TrainSnapshot> {
        val root = runCatching { JsonLite.parse(json) }.getOrNull() ?: return emptyList()
        val out = LinkedHashMap<String, TrainSnapshot>()
        walk(root) { m ->
            val name = (m["trip_number"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@walk
            val types = m["seat_types"] as? List<*> ?: return@walk
            val classes = types.mapNotNull { t ->
                val st = t as? Map<*, *> ?: return@mapNotNull null
                val label = (st["type"] as? String)?.trim()?.takeIf { LABEL.matches(it) } ?: return@mapNotNull null
                val count = seatCount(st["seat_counts"]) ?: return@mapNotNull null
                ClassSeats(label, count, fare(st))
            }
            if (classes.isNotEmpty() && name !in out) {
                out[name] = TrainSnapshot(
                    name, classes,
                    departure = text(m["departure_date_time"]),
                    arrival = text(m["arrival_date_time"]),
                    duration = text(m["travel_time"]),
                )
            }
        }
        return out.values.toList()
    }

    /**
     * True only for a response that really has an empty "trains" list. A response in a shape the app
     * doesn't know is not "no trains": it must be reported as unreadable.
     */
    fun isEmptyTrainList(json: String): Boolean {
        val root = runCatching { JsonLite.parse(json) }.getOrNull() ?: return false
        var empty = false
        walk(root) { m -> if ((m["trains"] as? List<*>)?.isEmpty() == true) empty = true }
        return empty
    }

    private fun text(v: Any?): String = (v as? String)?.trim().orEmpty()

    private fun amount(v: Any?): Double? = when (v) {
        is Number -> v.toDouble()
        is String -> v.trim().toDoubleOrNull()
        else -> null
    }

    /** The site sends the fare without VAT and the VAT separately. */
    private fun fare(st: Map<*, *>): Int? {
        val base = amount(st["fare"])?.takeIf { it > 0 } ?: return null
        return (base + (amount(st["vat_amount"]) ?: 0.0)).roundToInt()
    }

    private fun seatCount(v: Any?): Int? = when (v) {
        is Number -> v.toInt()
        is Map<*, *> -> {
            val online = (v["online"] as? Number)?.toInt()
            val offline = (v["offline"] as? Number)?.toInt()
            if (online == null && offline == null) null else (online ?: 0) + (offline ?: 0)
        }
        else -> null
    }

    private fun walk(node: Any?, visit: (Map<*, *>) -> Unit) {
        when (node) {
            is Map<*, *> -> { visit(node); node.values.forEach { walk(it, visit) } }
            is List<*> -> node.forEach { walk(it, visit) }
        }
    }
}
