package com.iqbal.seatwatcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iqbal.seatwatcher.core.engine.AlertEngine
import com.iqbal.seatwatcher.core.engine.AvailableSeat
import com.iqbal.seatwatcher.core.model.WatchMode
import com.iqbal.seatwatcher.core.source.SiteUrls
import com.iqbal.seatwatcher.data.CheckStatus
import com.iqbal.seatwatcher.domain.GlobalState
import com.iqbal.seatwatcher.domain.ServiceStatus
import com.iqbal.seatwatcher.domain.WatchLabels
import com.iqbal.seatwatcher.ui.theme.LocalStatusColors
import com.iqbal.seatwatcher.ui.theme.TicketColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, nav: Navigator, snackbar: SnackbarHostState) {
    val watches by vm.watches.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val alarm by vm.alarmPlaying.collectAsStateWithLifecycle()
    val watching = settings?.watching == true

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My tickets to find") },
                actions = {
                    IconButton(onClick = { nav.push(Screen.History) }) {
                        Icon(Icons.Default.Notifications, contentDescription = "Alert history")
                    }
                    IconButton(onClick = { nav.push(Screen.Settings) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = TicketColors.Ground),
            )
        },
        bottomBar = {
            Button(
                onClick = { nav.push(Screen.Edit(null)) },
                colors = ButtonDefaults.buttonColors(containerColor = TicketColors.Ink),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .heightIn(min = 56.dp),
            ) { Text("Add a watch", fontSize = 18.sp) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val list = watches
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                StatusHeader(
                    watching = watching, status = status, alarmPlaying = alarm,
                    onToggle = { vm.setWatching(it) },
                    onLogin = { nav.push(Screen.Web(SiteUrls.LOGIN, login = true)) },
                    onOpenSite = { nav.push(Screen.Web(SiteUrls.BASE, login = false)) },
                    onStopAlarm = { vm.stopAlarm() },
                )
            }
            when {
                list == null -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                list.isEmpty() -> item { EmptyState() }
                else -> items(list, key = { it.watch.id }) { item ->
                    WatchTicket(
                        item = item,
                        onClick = { nav.push(Screen.Results(item.watch.id)) },
                        onToggle = { vm.setEnabled(item.watch.id, it) },
                        onEdit = { nav.push(Screen.Edit(item.watch.id)) },
                        onDelete = { vm.delete(item.watch.id) },
                        onOpenSite = { nav.push(Screen.Web(SiteUrls.search(item.watch), login = false)) },
                    )
                }
            }
        }
    }
}

/** What the watcher is doing now, a pause button, and a way out of anything that stops the checks. */
@Composable
private fun StatusHeader(
    watching: Boolean, status: ServiceStatus, alarmPlaying: Boolean,
    onToggle: (Boolean) -> Unit, onLogin: () -> Unit, onOpenSite: () -> Unit, onStopAlarm: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(1000); now = System.currentTimeMillis() }
    }
    val text = when {
        !watching -> "Paused"
        status.state == GlobalState.LOGIN_NEEDED -> "Login needed"
        status.state == GlobalState.BLOCKED -> "The site asked for a check"
        status.state == GlobalState.OFFLINE -> "Offline, retrying"
        status.state == GlobalState.SITE_PROBLEM && !status.checking -> "Can't read seats, retrying"
        status.state == GlobalState.NO_WATCHES -> "No watches are on"
        status.checking -> "Watching, checking now"
        status.nextCheckAt > now -> "Watching, next check in ${(status.nextCheckAt - now + 999) / 1000} s"
        else -> "Watching, checking soon"
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(text, fontWeight = FontWeight.Bold)
                if (status.lastCheckAt > 0 && watching) {
                    Text("Last check ${WatchLabels.clock(status.lastCheckAt)}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            OutlinedButton(
                onClick = { onToggle(!watching) },
                border = BorderStroke(1.5.dp, TicketColors.Ink),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TicketColors.Ink),
                modifier = Modifier.heightIn(min = 44.dp)
                    .semantics { contentDescription = if (watching) "Pause watching" else "Start watching" },
            ) { Text(if (watching) "Pause" else "Start") }
        }
        if (alarmPlaying) Button(onClick = onStopAlarm, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Stop alarm") }
        if (watching) when (status.state) {
            GlobalState.LOGIN_NEEDED ->
                Notice("Seat checks have stopped until you log in to the railway site.", "Log in", onLogin)
            GlobalState.BLOCKED ->
                Notice("Open the site and complete its check to carry on.", "Open site", onOpenSite)
            GlobalState.SITE_PROBLEM ->
                Notice("The site isn't answering as expected. The app keeps trying.", "Open site", onOpenSite)
            else -> Unit
        }
    }
}

@Composable
private fun Notice(text: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFFFFE7C7), TicketShape)
            .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Button(onClick = onClick) { Text(action) }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp).dashedOutline().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No tickets to find yet", style = MaterialTheme.typography.titleLarge)
        Text(
            "Add a route and date. You'll get an alert the moment a seat opens.",
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun WatchTicket(
    item: WatchItem,
    onClick: () -> Unit, onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit, onDelete: () -> Unit, onOpenSite: () -> Unit,
) {
    val w = item.watch
    var confirmDelete by remember { mutableStateOf(false) }

    if (w.isExpired()) {
        Row(
            Modifier.fillMaxWidth().dashedOutline().padding(start = 18.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("${w.from} to ${w.to}", fontWeight = FontWeight.SemiBold)
                Text("${WatchLabels.shortDate(w.dateIso)} has passed", style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = onEdit) { Text("New date", textDecoration = TextDecoration.Underline) }
            TicketMenu(w.enabled, expired = true, onToggle, onEdit, onOpenSite) { confirmDelete = true }
        }
    } else {
        val dim = if (w.enabled) 1f else 0.6f
        val open = if (item.state?.lastStatus == CheckStatus.OK.name) AlertEngine.available(w, item.snapshot) else emptyList()
        Column(
            Modifier.fillMaxWidth().clip(TicketShape).background(TicketColors.Paper).clickable(onClick = onClick),
        ) {
            Column(Modifier.padding(start = 18.dp, bottom = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(WatchLabels.longDate(w.dateIso), style = TypedStyle, modifier = Modifier.weight(1f).alpha(dim))
                    Text(WatchLabels.daysLeft(w.dateIso).replaceFirstChar { it.lowercase() }, style = TypedStyle, modifier = Modifier.alpha(dim))
                    TicketMenu(w.enabled, expired = false, onToggle, onEdit, onOpenSite) { confirmDelete = true }
                }
                Column(Modifier.padding(end = 18.dp).alpha(dim)) {
                    RouteLine(w.from, w.to)
                    TrainLines(item, open)
                }
            }
            Perforation()
            TicketStub(item, open, dim, onTurnOn = { onToggle(true) }, onBook = onOpenSite)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete watch?") },
            text = { Text("${WatchLabels.route(w)}, ${WatchLabels.longDate(w.dateIso)}") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TicketMenu(
    enabled: Boolean, expired: Boolean,
    onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onOpenSite: () -> Unit, onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, contentDescription = "More options") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (!expired) DropdownMenuItem(
                text = { Text(if (enabled) "Turn off" else "Turn on") }, onClick = { open = false; onToggle(!enabled) },
            )
            DropdownMenuItem(text = { Text("Edit") }, onClick = { open = false; onEdit() })
            if (!expired) DropdownMenuItem(text = { Text("Open on site") }, onClick = { open = false; onOpenSite() })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { open = false; onDelete() })
        }
    }
}

/** The watched train with its times, or each train that has a matching seat. */
@Composable
private fun TrainLines(item: WatchItem, open: List<AvailableSeat>) {
    val w = item.watch
    if (w.mode == WatchMode.ONE && !w.trainName.isNullOrBlank()) {
        val times = item.snapshot.firstOrNull { it.name == w.trainName }?.let { WatchLabels.times(it) }.orEmpty()
        if (times.isNotEmpty()) Text(times, style = TypedStyle, modifier = Modifier.padding(top = 2.dp))
        Text(w.trainName.orEmpty(), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        return
    }
    val byTrain = open.groupBy { it.train }.entries.toList()
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (byTrain.isEmpty()) Text("Any train", fontWeight = FontWeight.SemiBold)
        byTrain.take(MAX_TRAINS_ON_TICKET).forEach { (train, seats) ->
            Row {
                Text(train, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(end = 8.dp))
                Text(seats.sumOf { it.count }.toString(), fontWeight = FontWeight.Bold, color = TicketColors.Green)
            }
        }
        val more = byTrain.size - MAX_TRAINS_ON_TICKET
        if (more > 0) Text("and $more more, tap to see all", style = MaterialTheme.typography.bodyMedium)
    }
}

/** Below the tear line: the seat count and a Book button, a "Sold out" stamp, or why there is no answer. */
@Composable
private fun TicketStub(item: WatchItem, open: List<AvailableSeat>, dim: Float, onTurnOn: () -> Unit, onBook: () -> Unit) {
    val w = item.watch
    val status = LocalStatusColors.current
    val cls = w.seatClass?.takeIf { it.isNotBlank() } ?: "Any class"
    val checked = item.state?.lastCheckedAt ?: 0
    val snoozed = item.state?.snoozeUntil ?: 0
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (open.isNotEmpty()) Text(
            open.sumOf { it.count }.toString(),
            color = TicketColors.Green, fontWeight = FontWeight.ExtraBold, fontSize = 52.sp, lineHeight = 54.sp,
            modifier = Modifier.padding(end = 12.dp).alpha(dim),
        )
        Column(Modifier.weight(1f).padding(end = 8.dp).alpha(dim)) {
            if (open.isNotEmpty()) {
                val fares = item.snapshot.flatMap { t ->
                    t.classes.filter { c -> open.any { it.train == t.name && it.label == c.label } }.mapNotNull { it.fare }
                }.distinct()
                val fare = fares.minOrNull()?.let { (if (fares.size > 1) ", from " else ", ") + WatchLabels.fare(it) }.orEmpty()
                Text(if (open.sumOf { it.count } == 1) "seat open" else "seats open", fontWeight = FontWeight.SemiBold)
                Text(cls + fare, fontWeight = FontWeight.SemiBold)
            } else {
                Text(cls, fontWeight = FontWeight.SemiBold)
                if (item.state?.lastStatus != CheckStatus.OK.name) {
                    val (text, color) = liveLine(item, status.good, status.bad, status.warn, status.muted)
                    Text(text, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
            if (checked > 0) Text(
                "Checked ${WatchLabels.clock(checked)}",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (snoozed > System.currentTimeMillis()) Text(
                "Snoozed until ${WatchLabels.clock(snoozed)}", style = MaterialTheme.typography.bodySmall, color = status.warn,
            )
        }
        when {
            !w.enabled -> OutlinedButton(onClick = onTurnOn) { Text("Turn on") }
            open.isNotEmpty() -> Button(onClick = onBook, modifier = Modifier.heightIn(min = 48.dp)) { Text("Book", fontSize = 16.sp) }
            item.state?.lastStatus == CheckStatus.OK.name -> Stamp("Sold out")
        }
    }
}

private const val MAX_TRAINS_ON_TICKET = 3

/** "✓ Seats now: SUBORNO (701) AC_S 1 · F_SEAT 14" or "✗ No seats". */
fun liveLine(item: WatchItem, good: Color, bad: Color, warn: Color, muted: Color): Pair<String, Color> {
    val st = item.state
    return when (st?.lastStatus) {
        null, CheckStatus.NEVER.name -> "Not checked yet" to muted
        CheckStatus.LOGIN_REQUIRED.name -> "Login needed" to warn
        CheckStatus.BLOCKED.name -> "Site asked for a check" to warn
        CheckStatus.OFFLINE.name -> "Offline at last check" to muted
        CheckStatus.NO_TRAINS.name -> "The site lists no trains for this date" to muted
        CheckStatus.PARSE_FAILED.name -> "Couldn't read the page at last check" to warn
        else -> {
            val seats = AlertEngine.available(item.watch.copy(enabled = true), item.snapshot)
            if (seats.isEmpty()) "✗ No seats" to bad
            else {
                val byTrain = seats.groupBy { it.train }.entries.joinToString("; ") { (train, cs) ->
                    WatchLabels.shortTrain(train) + " " + cs.joinToString(" · ") { "${it.label} ${it.count}" }
                }
                "✓ Seats now: $byTrain" to good
            }
        }
    }
}
