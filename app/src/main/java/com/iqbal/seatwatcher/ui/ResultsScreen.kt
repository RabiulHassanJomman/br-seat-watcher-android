package com.iqbal.seatwatcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iqbal.seatwatcher.core.model.WatchMode
import com.iqbal.seatwatcher.core.source.SiteUrls
import com.iqbal.seatwatcher.data.CheckStatus
import com.iqbal.seatwatcher.domain.WatchLabels
import com.iqbal.seatwatcher.ui.theme.LocalStatusColors
import com.iqbal.seatwatcher.ui.theme.TicketColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(vm: AppViewModel, id: Long, nav: Navigator, snackbar: SnackbarHostState) {
    val watches by vm.watches.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val item = watches?.firstOrNull { it.watch.id == id }
    val colors = LocalStatusColors.current

    LaunchedEffect(id) { if (item != null && item.snapshot.isEmpty() && !item.watch.isExpired()) vm.refresh(id) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(item?.let { "${it.watch.from} to ${it.watch.to}" } ?: "Results", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        item?.let {
                            Text(WatchLabels.longDate(it.watch.dateIso), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = { vm.refresh(id) }) { Icon(Icons.Default.Refresh, contentDescription = "Refresh") }
                },
                colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = TicketColors.Ground),
            )
        },
        bottomBar = {
            if (item != null && !item.watch.isExpired()) Button(
                onClick = { nav.push(Screen.Web(SiteUrls.search(item.watch), login = false)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .heightIn(min = 56.dp),
            ) { Text("Open booking page", fontSize = 18.sp) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (item == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(24.dp)) { Text("This watch no longer exists.") }
            return@Scaffold
        }
        val w = item.watch
        val snapshot = item.snapshot
        val wantClass = w.seatClass?.takeIf { it.isNotBlank() }
        PullToRefreshBox(
            isRefreshing = id in refreshing,
            onRefresh = { vm.refresh(id) },
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    val checked = item.state?.lastCheckedAt ?: 0
                    val (line, color) = liveLine(item, colors.good, colors.bad, colors.warn, colors.muted)
                    Column {
                        Text(line, color = color, fontWeight = FontWeight.Medium)
                        Text(
                            WatchLabels.filter(w) + if (checked > 0) " · checked ${WatchLabels.clock(checked)}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (snapshot.isNotEmpty() && item.state?.lastStatus != CheckStatus.OK.name) Text(
                            "Seats below are from an earlier check and may have changed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.warn,
                        )
                        if (snapshot.any { t -> t.classes.any { it.fare != null } }) Text(
                            "Fares include VAT, not the site's service charge.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (snapshot.isEmpty()) {
                    item {
                        Text(
                            if (id in refreshing) "Loading trains…" else "No trains to show yet. Pull down to refresh.",
                            modifier = Modifier.padding(vertical = 24.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (snapshot.isNotEmpty()) item {
                    // The watched train goes first, so it is visible without scrolling.
                    val trains = if (w.mode == WatchMode.ONE) snapshot.sortedByDescending { it.name == w.trainName } else snapshot
                    Column(Modifier.fillMaxWidth().clip(TicketShape).background(TicketColors.Paper).padding(horizontal = 18.dp)) {
                        trains.forEachIndexed { i, t ->
                            if (i > 0) DashedDivider()
                            val yours = w.mode == WatchMode.ONE && t.name == w.trainName
                            val trainMatches = w.mode != WatchMode.ONE || yours
                            Column(Modifier.padding(vertical = 13.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(t.name, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                    if (yours) Text(
                                        "Your train",
                                        color = TicketColors.Green, fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                val times = WatchLabels.times(t)
                                if (times.isNotEmpty()) Text(times, style = TypedStyle)
                                Column(Modifier.padding(top = 5.dp)) {
                                    t.classes.forEach { c ->
                                        // Outline only when the watch is narrower than "anything on this route".
                                        SeatRow(
                                            c,
                                            wanted = trainMatches && (wantClass == null || c.label == wantClass) &&
                                                (wantClass != null || w.mode == WatchMode.ONE),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
