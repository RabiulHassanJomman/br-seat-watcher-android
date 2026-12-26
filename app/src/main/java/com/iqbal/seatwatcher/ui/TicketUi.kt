package com.iqbal.seatwatcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iqbal.seatwatcher.core.model.ClassSeats
import com.iqbal.seatwatcher.domain.WatchLabels
import com.iqbal.seatwatcher.ui.theme.TicketColors
import com.iqbal.seatwatcher.ui.theme.TicketFonts

val TicketShape = RoundedCornerShape(10.dp)

/** Dates and times, as if typed onto the ticket. */
val TypedStyle = TextStyle(fontFamily = TicketFonts.Typewriter, fontSize = 15.sp, lineHeight = 20.sp)

/** The tear line between a ticket and its stub, with a notch cut into each edge. */
@Composable
fun Perforation(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(18.dp)) {
        val r = 9.dp.toPx()
        val y = size.height / 2
        drawLine(
            TicketColors.Perforation, Offset(r * 1.6f, y), Offset(size.width - r * 1.6f, y), 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
        )
        drawCircle(TicketColors.Ground, r, Offset(0f, y))
        drawCircle(TicketColors.Ground, r, Offset(size.width, y))
    }
}

/** Dashed line between trains on the results sheet. */
@Composable
fun DashedDivider() {
    Canvas(Modifier.fillMaxWidth().height(2.dp)) {
        drawLine(
            TicketColors.Perforation, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())),
        )
    }
}

/** Dashed outline for a ticket that can no longer be used. */
fun Modifier.dashedOutline(): Modifier = drawBehind {
    val w = 2.dp.toPx()
    drawRoundRect(
        TicketColors.Stub,
        topLeft = Offset(w / 2, w / 2),
        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(10.dp.toPx()),
        style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))),
    )
}

/** "Dhaka ———— Chattogram". Long station names get smaller type instead of being cut off. */
@Composable
fun RouteLine(from: String, to: String, modifier: Modifier = Modifier) {
    val size = when (from.length + to.length) { in 0..18 -> 27.sp; in 19..24 -> 22.sp; else -> 18.sp }
    val style = TextStyle(fontFamily = TicketFonts.Condensed, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size * 1.2f)
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$from to $to" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(from, style = style)
        Spacer(
            Modifier.padding(horizontal = 10.dp).weight(1f).height(2.dp).background(TicketColors.Green),
        )
        Text(to, style = style)
    }
}

/** Red rubber stamp, slightly crooked. */
@Composable
fun Stamp(text: String) {
    Text(
        text,
        color = TicketColors.Stamp,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 17.sp,
        modifier = Modifier
            .padding(vertical = 6.dp)
            .rotate(-5f)
            .border(2.5.dp, TicketColors.Stamp, RoundedCornerShape(4.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

/** One class of a train: solid green when seats are open, outlined when it is what the watch looks for. */
@Composable
fun SeatRow(seat: ClassSeats, wanted: Boolean) {
    val open = seat.count > 0
    val fg = if (open) Color.White else TicketColors.SoldOut
    val weight = if (open) FontWeight.Bold else FontWeight.Medium
    val shape = RoundedCornerShape(5.dp)
    val seats = when { !open -> "Sold out"; seat.count == 1 -> "1 seat"; else -> "${seat.count} seats" }
    val spoken = "${seat.label}: $seats" + (seat.fare?.let { ", $it taka" } ?: "") + if (wanted) ", matches your watch" else ""
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp)
            .clip(shape)
            .background(if (open) TicketColors.Green else Color.Transparent)
            .then(if (wanted && !open) Modifier.border(1.5.dp, TicketColors.Stub, shape) else Modifier)
            .heightIn(min = 28.dp)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(seat.label, color = fg, fontWeight = weight, modifier = Modifier.width(96.dp))
        Text(seats, color = fg, fontWeight = weight, modifier = Modifier.weight(1f))
        seat.fare?.let { Text(WatchLabels.fare(it), color = fg, style = TypedStyle) }
    }
}
