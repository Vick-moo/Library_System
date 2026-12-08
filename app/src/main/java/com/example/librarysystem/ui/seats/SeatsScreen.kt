package com.example.librarysystem.ui.seats

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.data.model.DueDateText
import com.example.librarysystem.data.model.SeatBooking
import com.example.librarysystem.data.model.Space
import com.example.librarysystem.ui.components.LibraryTopAppBar
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private data class SeatTimeSelection(
    val space: Space,
    val date: String,
    val slot: String
)

/**
 * M6 student screen (SYSTEM-SPEC §5.7): spaces → date → 1-hour slot → book,
 * plus My bookings with self check-in via the rotating kiosk code.
 */
@Composable
fun SeatsScreen(
    onOpenCalendar: () -> Unit = {},
    onNeedLogin: () -> Unit = {},
    vm: SeatsViewModel = viewModel()
) {
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 spaces, 1 my bookings
    var pendingSelection by remember { mutableStateOf<SeatTimeSelection?>(null) }
    var selectedSeatId by remember { mutableStateOf<String?>(null) }

    // Activity-scoped ViewModel: every entry re-reads the signed-in student and
    // drops the previous space/date/notice.
    LaunchedEffect(Unit) {
        if (vm.state !is SeatsUiState.Loading) vm.startFresh()
    }
    LaunchedEffect(pendingSelection) {
        pendingSelection?.let { selection ->
            vm.loadSeatOptions(selection.space.id, selection.date, selection.slot)
        }
    }
    BackHandler(enabled = pendingSelection != null) {
        pendingSelection = null
        selectedSeatId = null
    }
    Scaffold(
        topBar = {
            if (pendingSelection == null) {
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
            } else {
                LibraryTopAppBar(
                    title = "Select Seat",
                    onBack = {
                        pendingSelection = null
                        selectedSeatId = null
                    }
                )
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        val selection = pendingSelection
        if (selection != null) {
            SeatSelectionScreen(
                selection = selection,
                seats = vm.seatOptions,
                loading = vm.loadingSeatOptions,
                busy = vm.busy,
                notice = vm.notice,
                selectedSeatId = selectedSeatId,
                onSelectSeat = { selectedSeatId = it },
                onConfirm = {
                    selectedSeatId?.let { seatId ->
                        vm.book(
                            selection.space.id,
                            selection.date,
                            selection.slot,
                            seatId
                        ) {
                            pendingSelection = null
                            selectedSeatId = null
                            tab = 1
                        }
                    }
                },
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        } else {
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
                            if (tab == 0) {
                                SpacesTab(vm, s.spaces) { space, date, slot ->
                                    if (vm.studentNo == null) {
                                        onNeedLogin()
                                    } else {
                                        pendingSelection = SeatTimeSelection(space, date, slot)
                                        selectedSeatId = null
                                    }
                                }
                            } else {
                                BookingsTab(vm, s.myBookings)
                            }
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
    vm.bookingDialogMessage?.let { message ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = vm::dismissBookingDialog,
            title = { Text("Booking not completed") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = vm::dismissBookingDialog) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SpacesTab(
    vm: SeatsViewModel,
    spaces: List<Space>,
    onSelectTime: (Space, String, String) -> Unit
) {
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
                onSelectTime = { slot -> onSelectTime(space, vm.selectedDate, slot) }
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
    onSelectTime: (String) -> Unit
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
                        val bookingClosed = seatBookingClosed(selectedDate, slot)
                        OutlinedButton(
                            enabled = !full && !bookingClosed && !busy,
                            onClick = { onSelectTime(slot) },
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
                                    when {
                                        bookingClosed -> "Closed"
                                        full -> "Full"
                                        else -> "1 hour"
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Booking closes 30 min before start. No-show releases after 15 min.",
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

private fun seatBookingClosed(date: String, startTime: String): Boolean {
    val day = runCatching { LocalDate.parse(date) }.getOrNull() ?: return false
    val start = runCatching { LocalTime.parse(startTime) }.getOrNull() ?: return false
    return !day.atTime(start).isAfter(LocalDateTime.now().plusMinutes(30))
}

@Composable
private fun SeatSelectionScreen(
    selection: SeatTimeSelection,
    seats: List<com.example.librarysystem.data.model.SeatOption>,
    loading: Boolean,
    busy: Boolean,
    notice: String?,
    selectedSeatId: String?,
    onSelectSeat: (String) -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        selection.space.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${formatSeatDate(selection.date)} · ${formatSeatTime(selection.slot)} · 1 hour",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Choose a seat",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Tap an available seat. Disabled seats are already booked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when {
            loading -> item {
                Box(
                    Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            seats.isEmpty() -> item {
                Text(
                    "No seats are configured for this space.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> item {
                SeatMap(seats, selection.space.type, selectedSeatId, onSelectSeat)
            }
        }
        val selectedSeat = seats.firstOrNull { it.id == selectedSeatId }
        if (selectedSeat != null) {
            item {
                Text(
                    "Selected seat: ${selectedSeat.seatNo}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        notice?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
        item {
            Button(
                onClick = onConfirm,
                enabled = selectedSeat?.isAvailable == true && !busy && !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (busy) "Booking…" else "Confirm seat")
            }
        }
    }
}

@Composable
private fun SeatMap(
    seats: List<com.example.librarysystem.data.model.SeatOption>,
    spaceType: String,
    selectedSeatId: String?,
    onSelectSeat: (String) -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "STAGE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (spaceType == "computer_room") {
                seats.chunked(5).forEachIndexed { rowIndex, rowSeats ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            ('A'.code + rowIndex).toChar().toString(),
                            Modifier.width(20.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        rowSeats.forEachIndexed { index, seat ->
                            if (index > 0) Spacer(Modifier.width(4.dp))
                            SeatSquare(
                                seat,
                                seat.id == selectedSeatId,
                                onSelectSeat,
                                compact = true
                            )
                        }
                    }
                }
            } else {
                seats.chunked(4).forEachIndexed { rowIndex, rowSeats ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            ('A'.code + rowIndex).toChar().toString(),
                            Modifier.width(20.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        when (rowSeats.size) {
                            1 -> {
                                Spacer(Modifier.weight(1f))
                                SeatSquare(rowSeats[0], rowSeats[0].id == selectedSeatId, onSelectSeat)
                                Spacer(Modifier.weight(1f))
                            }
                            2 -> {
                                Spacer(Modifier.weight(1f))
                                SeatSquare(rowSeats[0], rowSeats[0].id == selectedSeatId, onSelectSeat)
                                Spacer(Modifier.width(24.dp))
                                SeatSquare(rowSeats[1], rowSeats[1].id == selectedSeatId, onSelectSeat)
                                Spacer(Modifier.weight(1f))
                            }
                            else -> {
                                rowSeats.take(2).forEach { seat ->
                                    SeatSquare(seat, seat.id == selectedSeatId, onSelectSeat)
                                    if (seat == rowSeats.first()) Spacer(Modifier.width(8.dp))
                                }
                                Spacer(Modifier.width(24.dp))
                                rowSeats.drop(2).forEachIndexed { index, seat ->
                                    if (index > 0) Spacer(Modifier.width(8.dp))
                                    SeatSquare(seat, seat.id == selectedSeatId, onSelectSeat)
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SeatLegendItem("Available", MaterialTheme.colorScheme.outline, outlined = true)
                SeatLegendItem("Selected", MaterialTheme.colorScheme.primary)
                SeatLegendItem("Occupied", MaterialTheme.colorScheme.surfaceVariant)
            }
        }
    }
}

@Composable
private fun SeatSquare(
    seat: com.example.librarysystem.data.model.SeatOption,
    selected: Boolean,
    onSelectSeat: (String) -> Unit,
    compact: Boolean = false
) {
    val shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 5.dp, bottomEnd = 5.dp)
    val seatWidth = if (compact) 44.dp else 52.dp
    val seatHeight = if (compact) 42.dp else 46.dp
    if (selected) {
        Button(
            onClick = { onSelectSeat(seat.id) },
            enabled = seat.isAvailable,
            modifier = Modifier.width(seatWidth).height(seatHeight),
            shape = shape,
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
        ) {
            Text(seat.seatNo, style = MaterialTheme.typography.labelSmall)
        }
    } else {
        OutlinedButton(
            onClick = { onSelectSeat(seat.id) },
            enabled = seat.isAvailable,
            modifier = Modifier.width(seatWidth).height(seatHeight),
            shape = shape,
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
        ) {
            Text(seat.seatNo, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun SeatLegendItem(label: String, color: Color, outlined: Boolean = false) {
    val shape = RoundedCornerShape(4.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(14.dp)
                .height(14.dp)
                .clip(shape)
                .then(
                    if (outlined) Modifier.border(1.dp, color, shape)
                    else Modifier.background(color)
                )
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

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
                    Text(
                        "${b.date} ${b.startTime}–${b.endTime} · ${b.status.replace('_', ' ')}" +
                            (b.seatNo?.let { " · Seat $it" } ?: "")
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (b.status == "booked") {
                            Button(
                                onClick = {
                                    vm.clearNotice()
                                    checkInTarget = b
                                },
                                enabled = !vm.busy
                            ) {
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
            errorMessage = vm.notice,
            onDismiss = { checkInTarget = null },
            onConfirm = { code -> vm.checkIn(b, code) { checkInTarget = null } }
        )
    }
}

/**
 * Students enter the rotating code shown on the staff-only kiosk screen.
 */
@Composable
private fun CheckInDialog(
    booking: SeatBooking,
    busy: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Check in at the kiosk") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${booking.spaceName ?: booking.spaceId} · ${booking.date} ${booking.startTime}" +
                        (booking.seatNo?.let { " · Seat $it" } ?: "")
                )
                Text(
                    "Enter the 6-digit code shown on the staff kiosk.",
                    style = MaterialTheme.typography.labelMedium
                )
                errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(
                    value = code,
                    onValueChange = { if (it.length <= 6) code = it.filter(Char::isDigit) },
                    label = { Text("Kiosk code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(code.trim()) },
                enabled = !busy && code.length == 6
            ) {
                Text(if (busy) "Checking in…" else "Check in")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") } }
    )
}
