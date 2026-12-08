package com.example.librarysystem.ui.seats

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.AuthRepository
import com.example.librarysystem.data.SpaceRepository
import com.example.librarysystem.data.model.SeatBooking
import com.example.librarysystem.data.model.SeatOption
import com.example.librarysystem.data.model.Space
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed interface SeatsUiState {
    data object Loading : SeatsUiState
    data class Ready(
        val spaces: List<Space>,
        val myBookings: List<SeatBooking>,
        val demoMode: Boolean
    ) : SeatsUiState
    data class Error(val message: String) : SeatsUiState
}

/**
 * M6 — Seat & Room Reservation (SYSTEM-SPEC §5.7).
 * Dates: today..today+13 (this week + next week). Slots: 1 hour each.
 */
class SeatsViewModel : ViewModel() {

    var state: SeatsUiState by mutableStateOf(SeatsUiState.Loading)
        private set
    var notice: String? by mutableStateOf(null)
        private set
    var bookingDialogMessage: String? by mutableStateOf(null)
        private set
    var busy: Boolean by mutableStateOf(false)
        private set

    var selectedSpaceId by mutableStateOf<String?>(null)
    var selectedDate by mutableStateOf(LocalDate.now().toString())
    var occupied by mutableStateOf(mapOf<String, Int>())
        private set
    var seatOptions by mutableStateOf<List<SeatOption>>(emptyList())
        private set
    var loadingSeatOptions by mutableStateOf(false)
        private set

    /** 10:00–21:00 start times, one hour each (seats open 10:00–22:00). */
    val slots: List<String> = (10..21).map { "%02d:00".format(it) }

    /** 14 days from today. */
    val days: List<String> = (0..13).map { LocalDate.now().plusDays(it.toLong()).toString() }

    var studentNo: String? by mutableStateOf(null)
        private set

    init { load() }

    fun load() {
        viewModelScope.launch {
            state = SeatsUiState.Loading
            state = try {
                studentNo = try { AuthRepository.myStudentNo() } catch (_: Exception) { null }
                val spaces = SpaceRepository.spaces()
                val mine = studentNo?.let {
                    runCatching { SpaceRepository.myBookings(it) }.getOrDefault(emptyList())
                } ?: emptyList()
                refreshOccupied()
                SeatsUiState.Ready(spaces, withNames(mine, spaces), SpaceRepository.usingDemo)
            } catch (e: Exception) {
                SeatsUiState.Error(e.message ?: "Could not load spaces")
            }
        }
    }

    fun pickSpaceDate(spaceId: String?, date: String) {
        if (spaceId != null) selectedSpaceId = spaceId
        selectedDate = date
        refreshOccupied()
    }

    fun toggleSpace(spaceId: String) {
        selectedSpaceId = if (selectedSpaceId == spaceId) null else spaceId
        refreshOccupied()
    }

    /** Screen entry: drop the previous space/date/notice and reload for the current account. */
    fun startFresh() {
        selectedSpaceId = null
        selectedDate = LocalDate.now().toString()
        notice = null
        bookingDialogMessage = null
        seatOptions = emptyList()
        load()
    }

    fun loadSeatOptions(roomId: String, date: String, startTime: String) {
        if (studentNo == null) {
            notice = "Please sign in with a student account to select a seat."
            return
        }
        loadingSeatOptions = true
        seatOptions = emptyList()
        notice = null
        viewModelScope.launch {
            try {
                seatOptions = SpaceRepository.seatOptions(roomId, date, startTime)
            } catch (e: Exception) {
                notice = when {
                    "permission denied" in (e.message ?: "").lowercase() ->
                        "Please sign in again to check seat availability."
                    else -> "Could not load seat availability. Please try again."
                }
            } finally {
                loadingSeatOptions = false
            }
        }
    }

    fun dismissBookingDialog() {
        bookingDialogMessage = null
    }

    private fun refreshOccupied() {
        val sid = selectedSpaceId ?: return
        viewModelScope.launch {
            val map = mutableMapOf<String, Int>()
            for (s in slots) {
                map[s] = runCatching { SpaceRepository.occupiedCount(sid, selectedDate, s) }.getOrDefault(0)
            }
            occupied = map
        }
    }

    private fun withNames(bookings: List<SeatBooking>, spaces: List<Space>): List<SeatBooking> {
        val byId = spaces.associateBy { it.id }
        return bookings.map {
            if (it.spaceName != null) it
            else it.copy(spaceName = byId[it.spaceId]?.name ?: it.spaceId)
        }
    }

    fun book(
        spaceId: String,
        date: String,
        slot: String,
        seatId: String,
        onBooked: () -> Unit
    ) {
        val me = studentNo ?: run {
            bookingDialogMessage = "Please sign in with a student account to book a seat."
            return
        }
        busy = true
        notice = null
        bookingDialogMessage = null
        viewModelScope.launch {
            try {
                val booking = SpaceRepository.book(me, spaceId, date, slot, seatId)
                notice = "Booked $date $slot · Seat ${booking.seatNo ?: seatId}."
                onBooked()
                load()
            } catch (e: Exception) {
                val error = (e.message ?: "").lowercase()
                bookingDialogMessage = when {
                    "only one seat can be booked" in error ||
                        "already booked this time slot" in error ||
                        "room_booking_one_active_per_student_slot_uidx" in error ->
                        "You can only book one seat for the same date and time."
                    "room_booking_active_seat_slot_uidx" in error ||
                        "room_booking_no_overlap" in error ||
                        "seat is no longer available" in error ||
                        "already booked for that time" in error ->
                        "This seat or time slot is no longer available. Please choose another seat."
                    "permission denied" in error ->
                        "Please sign in again to book a seat."
                    else -> "Could not complete the booking. Please try again."
                }
                loadingSeatOptions = true
                try {
                    seatOptions = SpaceRepository.seatOptions(spaceId, date, slot)
                } catch (_: Exception) {
                    seatOptions = emptyList()
                } finally {
                    loadingSeatOptions = false
                }
            } finally {
                busy = false
            }
        }
    }

    fun cancel(bookingId: String) {
        busy = true
        viewModelScope.launch {
            try {
                SpaceRepository.cancel(bookingId)
                notice = "Booking cancelled."
                load()
            } catch (e: Exception) {
                notice = "Could not cancel."
            } finally {
                busy = false
            }
        }
    }

    fun clearNotice() {
        notice = null
    }

    fun checkIn(booking: SeatBooking, code: String, onCheckedIn: () -> Unit) {
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                SpaceRepository.checkIn(booking.id, code, booking.spaceId)
                notice = "Checked in. Enjoy!"
                onCheckedIn()
                load()
            } catch (e: Exception) {
                notice = when {
                    "invalid or expired kiosk code" in (e.message ?: "").lowercase() ->
                        "The kiosk code is invalid or expired. Ask staff to refresh it."
                    "check-in window" in (e.message ?: "").lowercase() ->
                        "The check-in window has closed."
                    else -> "Could not check in. Please try again."
                }
            } finally {
                busy = false
            }
        }
    }
}
