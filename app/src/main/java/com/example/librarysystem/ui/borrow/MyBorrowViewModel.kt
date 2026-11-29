package com.example.librarysystem.ui.borrow

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.AuthRepository
import com.example.librarysystem.data.BookRepository
import com.example.librarysystem.data.StudentSelfRepository
import com.example.librarysystem.data.model.LoanHistory
import com.example.librarysystem.data.model.MyLoan
import com.example.librarysystem.data.model.Reservation
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** Library-wide cap: loans + active reservations share one budget of 2. */
const val LOAN_LIMIT = 2

/** Reservations still occupying one slot of that budget. */
val ACTIVE_RESERVATION_STATUSES = setOf("waiting", "ready")

data class ReservationItem(
    val reservation: Reservation,
    val bookTitle: String,
    val coverUrl: String? = null,
    val queuePosition: Int? = null
)

sealed interface MyBorrowUiState {
    data object Loading : MyBorrowUiState
    data class Ready(
        val loans: List<MyLoan>,
        val unpaidTotal: Double,
        val reservations: List<ReservationItem>,
        val history: List<LoanHistory>
    ) : MyBorrowUiState {
        /** Loans + active reservations, the number the "N/2" counter shows. */
        val activeCount: Int
            get() = loans.size + reservations.count { it.reservation.status in ACTIVE_RESERVATION_STATUSES }
        val atLimit: Boolean get() = activeCount >= LOAN_LIMIT
    }
    data class Error(val message: String) : MyBorrowUiState
}

/**
 * M5 student side — "Borrow" tab (SYSTEM-SPEC §5.5/5.6):
 * one "My loans" list holding both borrowed books and active reservations,
 * followed by the closed-loan history.
 *
 * The last successful snapshot stays on screen while a new one is fetched,
 * so re-entering the tab no longer flashes a full-screen spinner.
 */
class MyBorrowViewModel : ViewModel() {

    var state: MyBorrowUiState by mutableStateOf(MyBorrowUiState.Loading)
        private set
    var notice: String? by mutableStateOf(null)
        private set
    var busy: Boolean by mutableStateOf(false)
        private set

    /** True while a pull-to-refresh is running (drives the indicator). */
    var refreshing: Boolean by mutableStateOf(false)
        private set

    /** Entering the tab: silent reload when a cached snapshot already exists. */
    fun load() = fetch(showLoading = state !is MyBorrowUiState.Ready)

    /** Pull-to-refresh: keep the cached list visible, just spin the indicator. */
    fun refresh() {
        if (refreshing) return
        refreshing = true
        fetch(showLoading = false)
    }

    private fun fetch(showLoading: Boolean) {
        viewModelScope.launch {
            if (showLoading) state = MyBorrowUiState.Loading
            try {
                val studentNo = AuthRepository.myStudentNo()
                val next = if (studentNo == null) {
                    MyBorrowUiState.Ready(emptyList(), 0.0, emptyList(), emptyList())
                } else {
                    val alertD = async { runCatching { StudentSelfRepository.myAlert() }.getOrNull() }
                    val historyD = async {
                        runCatching { StudentSelfRepository.myHistory() }.getOrDefault(emptyList())
                    }
                    val resRaw = async {
                        runCatching { BookRepository.myReservations(studentNo) }.getOrDefault(emptyList())
                    }
                    val reservations = resRaw.await()
                    val meta = runCatching {
                        BookRepository.bookMetaOf(reservations.map { it.bookId })
                    }.getOrDefault(emptyMap())
                    // Queue position per active reservation (best effort, null if RPC missing).
                    val items = reservations.map { r ->
                        val pos = if (r.status in ACTIVE_RESERVATION_STATUSES) {
                            runCatching { BookRepository.queuePosition(r.id) }.getOrNull()
                        } else null
                        ReservationItem(
                            reservation = r,
                            bookTitle = meta[r.bookId]?.title ?: r.bookId.take(8),
                            coverUrl = meta[r.bookId]?.coverUrl,
                            queuePosition = pos
                        )
                    }.sortedWith(
                        compareBy<ReservationItem> {
                            when (it.reservation.status) {
                                "ready" -> 0
                                "waiting" -> 1
                                else -> 2
                            }
                        }.thenByDescending { it.reservation.reservedAt ?: "" }
                    )
                    val alert = alertD.await()
                    MyBorrowUiState.Ready(
                        loans = alert?.loans ?: emptyList(),
                        unpaidTotal = alert?.unpaidTotal ?: 0.0,
                        reservations = items,
                        history = historyD.await()
                    )
                }
                state = next
            } catch (e: Exception) {
                if (state is MyBorrowUiState.Ready) {
                    notice = "Could not refresh. Pull down to try again."
                } else {
                    state = MyBorrowUiState.Error(e.message ?: "Could not load")
                }
            } finally {
                refreshing = false
            }
        }
    }

    fun cancelReservation(id: String) {
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                BookRepository.cancelReservation(id)
                notice = "Reservation cancelled."
                load()
            } catch (e: Exception) {
                notice = "Could not cancel. Try again."
            } finally {
                busy = false
            }
        }
    }
}
