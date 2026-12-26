package com.iqbal.seatwatcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iqbal.seatwatcher.core.model.TrainSnapshot
import com.iqbal.seatwatcher.core.source.SourceResult
import com.iqbal.seatwatcher.domain.WatchLabels
import com.iqbal.seatwatcher.ui.theme.TicketColors
import kotlinx.coroutines.launch

private val TRAIN_NAME = Regex("""^[A-Z0-9 ,.'&\-]+\(\d{2,5}\)$""")

/** Tall paper sheet. [content] gets a function that slides the sheet away before closing it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerSheet(title: String, onClose: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val scope = rememberCoroutineScope()
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state, containerColor = TicketColors.Paper) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.9f).imePadding()) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp).semantics { heading() },
            )
            content { scope.launch { state.hide() }.invokeOnCompletion { onClose() } }
        }
    }
}

@Composable
private fun PickRow(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) { content() }
        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = TicketColors.Green)
    }
}

/** Search the known stations, or use any other name exactly as typed. */
@Composable
fun StationSheet(title: String, current: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val matches = STATION_SUGGESTIONS.filter { it.contains(q, ignoreCase = true) }
        .sortedByDescending { it.startsWith(q, ignoreCase = true) }
    PickerSheet(title, onClose) { close ->
        fun pick(s: String) { onPick(s); close() }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search stations") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (q.isNotEmpty()) pick(matches.firstOrNull() ?: q) }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(matches, key = { it }) { s ->
                PickRow(selected = s.equals(current, ignoreCase = true), onClick = { pick(s) }) { Text(s, fontSize = 17.sp) }
            }
            if (q.isNotEmpty() && matches.none { it.equals(q, ignoreCase = true) }) item(key = "typed") {
                PickRow(selected = false, onClick = { pick(q) }) {
                    Text("Use \"$q\"", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("Spell it exactly as on the railway site", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** "Any train", then the trains the site lists for this route and date. Loads them on opening. */
@Composable
fun TrainSheet(
    vm: AppViewModel, from: String, to: String, dateIso: String,
    trains: List<TrainSnapshot>, selected: String,
    onLoaded: (List<TrainSnapshot>) -> Unit, onClose: () -> Unit, onPick: (String) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(trains.isEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var typing by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf(selected) }

    LaunchedEffect(attempt) {
        if (trains.isNotEmpty()) return@LaunchedEffect
        loading = true; error = null
        val r = vm.loadTrains(from, to, dateIso)
        if (r is SourceResult.Success) onLoaded(r.snapshot) else error = vm.describe(r)
        loading = false
    }

    PickerSheet("Which train?", onClose) { close ->
        fun pick(name: String) { onPick(name); close() }
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                PickRow(selected = selected.isBlank(), onClick = { pick("") }) {
                    Text("Any train", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("Alert me about every train on this route", style = MaterialTheme.typography.bodyMedium)
                }
            }
            // Keep the current choice in view when the site's list doesn't include it.
            if (selected.isNotBlank() && trains.none { it.name == selected }) item {
                DashedDivider()
                PickRow(selected = true, onClick = { pick(selected) }) {
                    Text(selected, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (trains.isNotEmpty()) Text(
                        "Not listed for this date", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            items(trains) { t ->
                DashedDivider()
                PickRow(selected = t.name == selected, onClick = { pick(t.name) }) {
                    Text(t.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    val times = WatchLabels.times(t)
                    if (times.isNotEmpty()) Text(times, style = TypedStyle)
                    val open = t.classes.filter { it.count > 0 }
                    Text(
                        if (open.isEmpty()) "Sold out now" else "Open now: " + open.joinToString(" · ") { "${it.label} ${it.count}" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (open.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                        color = if (open.isEmpty()) TicketColors.SoldOut else TicketColors.Green,
                    )
                }
            }
            item {
                DashedDivider()
                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (loading) Row(
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Getting trains from the railway site…")
                    }
                    error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                        Button(onClick = { attempt++ }) { Text("Try again") }
                    }
                    if (!typing) TextButton(onClick = { typing = true }, contentPadding = PaddingValues(0.dp)) {
                        Text("Type the train instead")
                    } else {
                        val name = typed.trim()
                        val ok = TRAIN_NAME.matches(name)
                        OutlinedTextField(
                            value = typed,
                            onValueChange = { typed = it.uppercase() },
                            label = { Text("Train name and code") },
                            supportingText = { Text("Exactly as on the site, e.g. SUBORNO EXPRESS (701)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(onDone = { if (ok) pick(name) }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(onClick = { pick(name) }, enabled = ok) { Text("Use this train") }
                    }
                }
            }
        }
    }
}
