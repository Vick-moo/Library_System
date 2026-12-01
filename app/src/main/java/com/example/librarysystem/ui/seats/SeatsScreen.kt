package com.example.librarysystem.ui.seats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.data.DynamicCode
import com.example.librarysystem.data.model.DueDateText
import com.example.librarysystem.data.model.SeatBooking
import com.example.librarysystem.data.model.Space
import com.example.librarysystem.ui.components.LibraryTopAppBar
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * M6 student screen (SYSTEM-SPEC §5.7): spaces → date → 1-hour slot → book,
 * plus My bookings with self check-in via the rotating kiosk code.
 */
@Composable
fun SeatsScreen(
    onOpenCalendar: () -> Unit = {},
    vm: SeatsViewModel = viewModel()
) {
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 spaces, 1 my bookings
    Scaffold(
        topBar = {
            LibraryTopAppBar(
                title = "Seats",
                actions = {
                    IconButton(onClick = onOpenCalendar) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = "Open calendar",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        when (val s = vm.state) {
            is SeatsUiState.Loading -> Box(
                Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }

            is SeatsUiState.Error -> Box(
                Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center
            ) { Text(s.message) }

            is SeatsUiState.Ready -> {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    SecondaryTabRow(selectedTabIndex = tab) {
                        Tab(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            text = { Text("Spaces") }
                        )
                        Tab(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            text = { Text("My bookings") }
                        )
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (tab == 0) SpacesTab(vm, s.spaces) else BookingsTab(vm, s.myBookings)
                    }
                    vm.notice?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpacesTab(vm: SeatsViewModel, spaces: List<Space>) {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item {
            DatePickerStrip(
                days = vm.days,
                selectedDate = vm.selectedDate,
                onSelect = { date -> vm.pickSpaceDate(vm.selectedSpaceId, date) }
            )
        }
        item {
            Text(
                "Select a Space",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (spaces.isEmpty()) {
            item { Text("No spaces available.") }
        }
        items(spaces, key = { it.id }) { space ->
            SpaceCard(
                space = space,
                expanded = vm.selectedSpaceId == space.id,
                selectedDate = vm.selectedDate,
                slots = vm.slots,
                occupied = vm.occupied,
                busy = vm.busy,
                onToggle = { vm.toggleSpace(space.id) },
                onBook = { slot -> vm.book(space.id, vm.selectedDate, slot) }
            )
        }
    }
}

@Composable
private fun DatePickerStrip(
    days: List<String>,
    selectedDate: String,
    onSelect: (String) -> Unit
) {
    Column {
        Text(
            "Select Date",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(days, key = { it }) { date ->
                val parsed = runCatching { LocalDate.parse(date) }.getOrNull()
                val selected = date == selectedDate
                val tileColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
                val textColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier
                        .width(62.dp)
                        .height(86.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tileColor)
                        .clickable { onSelect(date) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        parsed?.dayOfWeek?.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                            ?.uppercase() ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor
                    )
                    Text(
                        parsed?.dayOfMonth?.toString() ?: date.takeLast(2),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Text(
                        parsed?.month?.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceCard(
    space: Space,
    expanded: Boolean,
    selectedDate: String,
    slots: List<String>,
    occupied: Map<String, Int>,
    busy: Boolean,
    onToggle: () -> Unit,
    onBook: (String) -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    Modifier
                        .width(88.dp)
                        .height(116.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.EventSeat,
                        contentDescription = null,
                        modifier = Modifier.height(42.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        space.typeLabel,
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        space.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${space.typeLabel} · seats ${space.capacity}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (expanded) "Hide times" else "Select times",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (expanded) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "Available times · ${formatSeatDate(selectedDate)}",
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    slots.forEach { slot ->
                        val full = (occupied[slot] ?: 0) >= space.capacity
                        OutlinedButton(
                            enabled = !full && !busy,
                            onClick = { onBook(slot) },
                            modifier = Modifier.width(96.dp).height(66.dp),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    formatSeatTime(slot),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    if (full) "Full" else "1 hour",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Student books directly — no approval. 15 min late = auto release.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatSeatDate(date: String): String =
    runCatching { DueDateText.format(LocalDate.parse(date)) }.getOrDefault(date)

private fun formatSeatTime(time: String): String =
    runCatching {
        LocalTime.parse(time).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
    }.getOrDefault(time)

@Composable
private fun BookingsTab(vm: SeatsViewModel, bookings: List<SeatBooking>) {
    var checkInTarget by remember { mutableStateOf<SeatBooking?>(null) }
    val active = bookings.filter { it.status in listOf("booked", "checked_in") }
    val past = bookings.filter { it.status !in listOf("booked", "checked_in") }
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (active.isEmpty() && past.isEmpty()) {
            item { Text("No bookings yet. Pick a space to start.") }
        }
        items(active, key = { it.id }) { b ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (b.status == "checked_in")
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(b.spaceName ?: b.spaceId, fontWeight = FontWeight.SemiBold)
                    Text("${b.date} ${b.startTime}–${b.endTime} · ${b.status.replace('_', ' ')}")
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (b.status == "booked") {
                            Button(onClick = { checkInTarget = b }, enabled = !vm.busy) {
                                Text("Check in")
                            }
                            OutlinedButton(onClick = { vm.cancel(b.id) }, enabled = !vm.busy) {
                                Text("Cancel", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        if (past.isNotEmpty()) {
            item { Text("History", fontWeight = FontWeight.SemiBold) }
            items(past.take(20), key = { it.id }) { b ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(b.spaceName ?: b.spaceId, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${b.date} ${b.startTime} · ${b.status.replace('_', ' ')}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
    checkInTarget?.let { b ->
        CheckInDialog(
            booking = b,
            busy = vm.busy,
            onDismiss = { checkInTarget = null },
            onConfirm = { code ->
                checkInTarget = null
                vm.checkIn(b, code)
            }
        )
    }
}

/**
 * Self check-in: the kiosk tablet in the room shows the same rotating code.
 * Prototype shows the code + countdown; the student types it (scan = same).
 */
@Composable
private fun CheckInDialog(
    booking: SeatBooking,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var kiosk by remember { mutableStateOf(DynamicCode.current(booking.spaceId)) }
    var left by remember { mutableStateOf(DynamicCode.secondsLeft()) }
    LaunchedEffect(booking.spaceId) {
        while (true) {
            kiosk = DynamicCode.current(booking.spaceId)
            left = DynamicCode.secondsLeft()
            delay(1000)
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scan kiosk to check in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${booking.spaceName ?: booking.spaceId} · ${booking.date} ${booking.startTime}")
                Text(
                    "Kiosk code (rotates every 3 min):",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(kiosk, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Refreshes in ${left}s — screenshots expire.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 6) code = it.filter(Char::isDigit) },
                    label = { Text("Enter kiosk code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(if (code.isBlank()) kiosk else code) }, enabled = !busy) {
                Text("Check in")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") } }
    )
}
