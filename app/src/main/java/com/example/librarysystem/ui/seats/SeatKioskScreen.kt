package com.example.librarysystem.ui.seats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.librarysystem.data.SeatKioskCode
import com.example.librarysystem.data.SpaceRepository
import com.example.librarysystem.data.model.Space
import com.example.librarysystem.ui.components.LibraryTopAppBar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
fun SeatKioskScreen() {
    var rooms by remember { mutableStateOf<List<Space>>(emptyList()) }
    var selectedRoomId by rememberSaveable { mutableStateOf<String?>(null) }
    var kioskCode by remember { mutableStateOf<SeatKioskCode?>(null) }
    var loadingRooms by remember { mutableStateOf(true) }
    var loadingCode by remember { mutableStateOf(false) }
    var demoMode by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            rooms = SpaceRepository.spaces()
            demoMode = SpaceRepository.usingDemo
            if (selectedRoomId == null || rooms.none { it.id == selectedRoomId }) {
                selectedRoomId = rooms.firstOrNull()?.id
            }
            if (rooms.isEmpty()) error = "No rooms are available."
        } catch (_: Exception) {
            error = "Could not load rooms. Check the connection and staff access."
        } finally {
            loadingRooms = false
        }
    }

    LaunchedEffect(selectedRoomId) {
        val roomId = selectedRoomId ?: return@LaunchedEffect
        while (true) {
            try {
                loadingCode = true
                val nextCode = SpaceRepository.staffKioskCode(roomId)
                kioskCode = nextCode
                error = null
                loadingCode = false
                repeat(nextCode.secondsLeft.coerceAtLeast(1)) {
                    delay(1_000)
                    kioskCode = kioskCode?.let {
                        it.copy(secondsLeft = (it.secondsLeft - 1).coerceAtLeast(0))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                loadingCode = false
                error = "Could not load the kiosk code. Check staff access and try again."
                delay(5_000)
            }
        }
    }

    val selectedRoom = rooms.firstOrNull { it.id == selectedRoomId }
    Scaffold(
        topBar = { LibraryTopAppBar(title = "Seat Kiosk") },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Select room",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (loadingRooms) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rooms.forEach { room ->
                        FilterChip(
                            selected = room.id == selectedRoomId,
                            onClick = { selectedRoomId = room.id },
                            label = { Text(room.name) }
                        )
                    }
                }
            }

            if (kioskCode != null && selectedRoom != null) {
                val code = kioskCode!!
                Card(Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            selectedRoom.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Current check-in code",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            code.code,
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 8.sp
                        )
                        Text(
                            "Refreshes in ${code.secondsLeft / 60}:${"%02d".format(code.secondsLeft % 60)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loadingCode || loadingRooms -> CircularProgressIndicator()
                        else -> Text(
                            error ?: "Select a room to show its check-in code.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (demoMode) {
                Text(
                    "Demo code only — not secure for real check-ins.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                "Keep this screen on the staff kiosk. Students enter the code on their phones.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
