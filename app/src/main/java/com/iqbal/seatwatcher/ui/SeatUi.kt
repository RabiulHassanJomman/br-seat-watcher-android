package com.iqbal.seatwatcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.iqbal.seatwatcher.domain.WatchLabels
import com.iqbal.seatwatcher.ui.theme.LocalStatusColors

/** Small rounded label, e.g. "In 5 days". */
@Composable
fun Pill(text: String, background: Color, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** How long until the journey; stands out when it is today, tomorrow or over. */
@Composable
fun DaysLeftPill(dateIso: String, daysLeft: Int?) {
    val scheme = MaterialTheme.colorScheme
    val status = LocalStatusColors.current
    val text = WatchLabels.daysLeft(dateIso)
    when {
        text.isEmpty() || daysLeft == null -> Unit
        daysLeft < 0 -> Pill(text, scheme.surfaceVariant, scheme.onSurfaceVariant)
        daysLeft <= 1 -> Pill(text, status.warnContainer, scheme.onSurface)
        else -> Pill(text, scheme.secondaryContainer, scheme.onSecondaryContainer)
    }
}

/** One class: label, a large seat count and the fare. Outlined when it is what the watch looks for. */
@Composable
fun SeatTile(label: String, count: Int, fare: Int? = null, highlighted: Boolean = false) {
    val status = LocalStatusColors.current
    val shape = RoundedCornerShape(12.dp)
    val open = count > 0
    val fg = if (open) status.onGood else MaterialTheme.colorScheme.onSurfaceVariant
    val spoken = "$label: " + (if (open) "$count seats" else "no seats") +
        (fare?.let { ", $it taka" } ?: "") + if (highlighted) ", matches your watch" else ""
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(shape)
            .background(if (open) status.good else status.muted.copy(alpha = 0.16f))
            .then(if (highlighted) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .widthIn(min = 76.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Text(label, color = fg, style = MaterialTheme.typography.labelMedium)
        Text(count.toString(), color = fg, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        fare?.let { Text(WatchLabels.fare(it), color = fg, style = MaterialTheme.typography.labelSmall) }
    }
}
