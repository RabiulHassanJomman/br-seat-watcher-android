package com.iqbal.seatwatcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iqbal.seatwatcher.core.model.JourneyDates
import com.iqbal.seatwatcher.core.model.TrainSnapshot
import com.iqbal.seatwatcher.core.model.WatchMode
import com.iqbal.seatwatcher.data.WatchEntity
import com.iqbal.seatwatcher.domain.WatchLabels
import com.iqbal.seatwatcher.ui.theme.TicketColors
import com.iqbal.seatwatcher.ui.theme.TicketFonts
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val REPEAT_CHOICES = listOf(0.0, 5.0, 15.0, 30.0)
private const val DAYS_ON_STRIP = 10
private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

private enum class Picker { FROM, TO, TRAIN, DATE }

private fun minutes(m: Double) = if (m == m.toLong().toDouble()) m.toLong().toString() else m.toString()

/** Add or edit a watch by filling in a blank ticket: journey above the tear line, train and class below it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditWatchScreen(vm: AppViewModel, id: Long?, onDone: () -> Unit, snackbar: SnackbarHostState) {
    val today = remember { JourneyDates.today() }
    var existing by remember { mutableStateOf<WatchEntity?>(null) }
    var loaded by remember { mutableStateOf(id == null) }

    var from by remember { mutableStateOf("Chattogram") }
    var to by remember { mutableStateOf("Dhaka") }
    var date by remember { mutableStateOf(today.plusDays(1)) }
    var train by remember { mutableStateOf("") } // blank = any train
    var seatClass by remember { mutableStateOf("") } // blank = any class
    var repeat by remember { mutableStateOf(0.0) }
    var alertOnIncrease by remember { mutableStateOf(false) }

    /** Trains the site listed for the current route and date; emptied when either changes. */
    var trains by remember { mutableStateOf<List<TrainSnapshot>>(emptyList()) }
    var picker by remember { mutableStateOf<Picker?>(null) }

    LaunchedEffect(id) {
        if (id != null) {
            vm.getWatch(id)?.let { e ->
                existing = e
                from = e.fromCity; to = e.toCity
                date = runCatching { LocalDate.parse(e.dateIso) }.getOrDefault(today.plusDays(1))
                train = if (e.mode == WatchMode.ONE.name) e.trainName.orEmpty() else ""
                seatClass = e.seatClass.orEmpty()
                alertOnIncrease = e.alertOnIncrease
                repeat = e.repeatMinutes
                if (date.isBefore(today)) picker = Picker.DATE // came here to pick a new date
            }
            loaded = true
        }
    }

    fun setRoute(newFrom: String, newTo: String) {
        if (newFrom == from && newTo == to) return
        from = newFrom; to = newTo
        // A train belongs to one route and direction, so it can't carry over.
        trains = emptyList(); train = ""
    }

    fun changeDate(d: LocalDate) {
        if (d != date) { date = d; trains = emptyList() }
    }

    val routeError = when {
        from.isBlank() || to.isBlank() -> "Choose both stations"
        from.trim().equals(to.trim(), ignoreCase = true) -> "From and To must differ"
        else -> null
    }
    val datePassed = date.isBefore(today)
    val offered = (if (train.isBlank()) trains else trains.filter { it.name == train })
        .flatMap { t -> t.classes.map { it.label } }.distinct().ifEmpty { KNOWN_CLASSES }
    // The chosen class stays visible even when the site doesn't list it for this day.
    val classes = listOf("") + if (seatClass.isBlank() || seatClass in offered) offered else offered + seatClass

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id == null) "Add watch" else "Edit watch") },
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = TicketColors.Ground),
            )
        },
        bottomBar = {
            Button(
                onClick = {
                    val e = WatchEntity(
                        id = existing?.id ?: 0,
                        fromCity = from.trim(), toCity = to.trim(), dateIso = date.toString(),
                        mode = (if (train.isBlank()) WatchMode.ANY else WatchMode.ONE).name,
                        trainName = train.trim().ifBlank { null },
                        seatClass = seatClass.ifBlank { null },
                        repeatMinutes = repeat,
                        alertOnIncrease = alertOnIncrease,
                        // A watch switched off because its date passed comes back on with the new date.
                        enabled = existing?.let { it.enabled || it.toModel().isExpired(today) } ?: true,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    )
                    vm.save(e, onDone)
                },
                enabled = loaded && routeError == null && !datePassed,
                colors = ButtonDefaults.buttonColors(containerColor = TicketColors.Ink),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .heightIn(min = 56.dp),
            ) { Text(if (id == null) "Save watch" else "Save changes", fontSize = 18.sp) }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (!loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        ) {
            Column(Modifier.fillMaxWidth().clip(TicketShape).background(TicketColors.Paper)) {
                Row(Modifier.padding(end = 14.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        StationLine("From", from) { picker = Picker.FROM }
                        StationLine("To", to) { picker = Picker.TO }
                    }
                    OutlinedIconButton(
                        onClick = { setRoute(to, from) },
                        border = BorderStroke(1.5.dp, TicketColors.Green),
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "Swap from and to" },
                    ) { Text("⇅", color = TicketColors.Green, fontSize = 22.sp, modifier = Modifier.clearAndSetSemantics { }) }
                }
                routeError?.let { Problem(it) }

                Row(
                    Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Journey date")
                        Text(WatchLabels.longDate(date.toString()), style = TypedStyle)
                    }
                    TextButton(onClick = { picker = Picker.DATE }) {
                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                        Text("Calendar")
                    }
                }
                if (datePassed) Problem("This date has passed")
                DayStrip(today, date) { changeDate(it) }

                Perforation(Modifier.padding(vertical = 4.dp))

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = routeError == null && !datePassed, onClickLabel = "Choose a train", role = Role.Button) {
                            picker = Picker.TRAIN
                        }
                        .heightIn(min = 56.dp)
                        .padding(start = 18.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        FieldLabel("Train")
                        Text(train.ifBlank { "Any train" }, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        val times = trains.firstOrNull { it.name == train }?.let { WatchLabels.times(it) }.orEmpty()
                        if (times.isNotEmpty()) Text(times, style = TypedStyle)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TicketColors.Green)
                }

                Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 18.dp)) {
                    FieldLabel("Seat class")
                    FlowRow(
                        Modifier.padding(top = 6.dp).selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        classes.forEach { c -> Choice(c.ifBlank { "Any class" }, selected = seatClass == c) { seatClass = c } }
                    }
                }
            }

            Text(
                "Alerts",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp).semantics { heading() },
            )
            Text("While seats stay open, remind me", Modifier.padding(horizontal = 4.dp))
            FlowRow(
                Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // A value set in an older version stays selectable.
                (REPEAT_CHOICES + repeat).distinct().sorted().forEach { m ->
                    Choice(if (m == 0.0) "Only once" else "Every ${minutes(m)} min", selected = repeat == m) { repeat = m }
                }
            }
            Row(
                Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .toggleable(value = alertOnIncrease, role = Role.Switch, onValueChange = { alertOnIncrease = it })
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Also alert when more seats open")
                    Text(
                        "For example 3 → 5 after a cancellation. Off: only when a sold-out class opens.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = alertOnIncrease, onCheckedChange = null)
            }
        }
    }

    when (picker) {
        // Picking the station already at the other end means the opposite direction, so the two trade places.
        Picker.FROM -> StationSheet("From", from, onClose = { picker = null }) {
            setRoute(it, if (it.equals(to, ignoreCase = true)) from else to)
        }
        Picker.TO -> StationSheet("To", to, onClose = { picker = null }) {
            setRoute(if (it.equals(from, ignoreCase = true)) to else from, it)
        }
        Picker.TRAIN -> TrainSheet(
            vm, from.trim(), to.trim(), date.toString(),
            trains = trains, selected = train,
            onLoaded = { trains = it },
            onClose = { picker = null },
            onPick = { name ->
                train = name
                // Keep the class unless the new train is known not to have it.
                val has = trains.firstOrNull { it.name == name }?.classes?.map { it.label }
                if (has != null && seatClass !in has) seatClass = ""
            },
        )
        Picker.DATE -> CalendarDialog(today, date, onClose = { picker = null }) { changeDate(it) }
        null -> Unit
    }
}

@Composable
private fun FieldLabel(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = TicketColors.SoldOut)

@Composable
private fun Problem(text: String) = Text(
    text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
    fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp),
)

/** A station printed as large as on a finished ticket. Tap to change it. */
@Composable
private fun StationLine(label: String, station: String, onClick: () -> Unit) {
    val size = when (station.length) { in 0..13 -> 29.sp; in 14..18 -> 24.sp; else -> 20.sp }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Change station", role = Role.Button, onClick = onClick)
            .padding(start = 18.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
    ) {
        FieldLabel(label)
        Text(
            station.ifBlank { "Choose a station" },
            style = TextStyle(
                fontFamily = TicketFonts.Condensed, fontWeight = FontWeight.Bold, fontSize = size, lineHeight = size * 1.2f,
            ),
        )
    }
}

/** The next days as tiles. Later dates come from the calendar. */
@Composable
private fun DayStrip(today: LocalDate, selected: LocalDate, onPick: (LocalDate) -> Unit) {
    val list = rememberLazyListState()
    LaunchedEffect(selected) {
        val i = (selected.toEpochDay() - today.toEpochDay()).toInt()
        val shown = list.layoutInfo.visibleItemsInfo.dropLast(1).any { it.index == i }
        if (i in 0 until DAYS_ON_STRIP && !shown) list.animateScrollToItem(i)
    }
    LazyRow(
        state = list,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).selectableGroup(),
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(DAYS_ON_STRIP) { i ->
            val d = today.plusDays(i.toLong())
            val on = d == selected
            val spoken = WatchLabels.longDate(d.toString())
            Choice(selected = on, spoken = spoken, onClick = { onPick(d) }) {
                Column(
                    Modifier.widthIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(if (i == 0) "Today" else d.format(WEEKDAY), fontSize = 13.sp, lineHeight = 16.sp)
                    Text(d.dayOfMonth.toString(), fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit) =
    Choice(selected = selected, spoken = null, onClick = onClick) {
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 13.dp))
    }

/** One option of a set: solid green when chosen, like an open seat on a ticket. */
@Composable
private fun Choice(selected: Boolean, spoken: String?, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Surface(
        color = if (selected) TicketColors.Green else TicketColors.Paper,
        contentColor = if (selected) Color.White else TicketColors.Ink,
        border = BorderStroke(1.5.dp, if (selected) TicketColors.Green else TicketColors.Stub),
        shape = shape,
        modifier = Modifier
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier),
    ) {
        Box(Modifier.heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
            if (spoken != null) Box(Modifier.clearAndSetSemantics { }) { content() } else content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarDialog(today: LocalDate, date: LocalDate, onClose: () -> Unit, onPick: (LocalDate) -> Unit) {
    val todayUtc = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = maxOf(date, today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtc
            override fun isSelectableYear(year: Int) = year >= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onClose()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    ) { DatePicker(state = state) }
}
