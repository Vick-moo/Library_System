package com.example.librarysystem.ui.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.librarysystem.data.AuthRepository
import com.example.librarysystem.data.BookRepository
import com.example.librarysystem.data.SpaceRepository
import com.example.librarysystem.data.StudentSelfRepository
import com.example.librarysystem.data.model.DueDateText
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class EventColor { GREEN, GRAY, RED }

data class CalendarEvent(
    val date: LocalDate,
    val title: String,
    val subtitle: String,
    val color: EventColor,
    val kind: String, // "book" or "seat"
    val activityId: String? = null
)

/**
 * Feature C — Booking Calendar Visualization (SYSTEM-SPEC §Feature C).
 * Green = active, gray = done, red = overdue. Tap a date for details.
 */
class CalendarViewModel : ViewModel() {

    var events by mutableStateOf<List<CalendarEvent>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var month by mutableStateOf(YearMonth.now())
        private set
    var selected by mutableStateOf(LocalDate.now())
        private set
    var kindFilter by mutableStateOf("all") // all | book | seat
        private set

    fun setKind(k: String) { kindFilter = k }
    fun prevMonth() { month = month.minusMonths(1) }
    fun nextMonth() { month = month.plusMonths(1) }
    fun select(d: LocalDate) { selected = d }

    fun load() {
        viewModelScope.launch {
            loading = true
            try {
                val studentNo = try { AuthRepository.myStudentNo() } catch (_: Exception) { null }
                if (studentNo == null) {
                    events = emptyList()
                } else {
                    val today = LocalDate.now()
                    val alertD = async { runCatching { StudentSelfRepository.myAlert() }.getOrNull() }
                    val historyD = async {
                        runCatching { StudentSelfRepository.myHistory() }.getOrDefault(emptyList())
                    }
                    val resD = async { runCatching { BookRepository.myReservations(studentNo) }.getOrDefault(emptyList()) }
                    val seatD = async { runCatching { SpaceRepository.myBookings(studentNo) }.getOrDefault(emptyList()) }

                    val out = mutableListOf<CalendarEvent>()
                    // Loans → due date dot (red if overdue, else green).
                    alertD.await()?.loans?.forEach { loan ->
                        out.add(
                            CalendarEvent(
                                date = loan.dueDate,
                                title = loan.bookTitle,
                                subtitle = if (loan.overdueDays > 0) "Due ${loan.dueDate} · ${loan.overdueDays}d overdue" else "Due ${loan.dueDate}",
                                color = if (loan.overdueDays > 0) EventColor.RED else EventColor.GREEN,
                                kind = "book"
                            )
                        )
                    }
                    // Returned loans → gray event on the return date.
                    historyD.await().forEach { loan ->
                        loan.returnDate?.let { returnedAt ->
                            out.add(
                                CalendarEvent(
                                    date = returnedAt,
                                    title = loan.bookTitle,
                                    subtitle = "Returned $returnedAt",
                                    color = EventColor.GRAY,
                                    kind = "book"
                                )
                            )
                        }
                    }
                    // Reservations → pickup window / reserved date.
                    val res = resD.await()
                    val titles = runCatching { BookRepository.titlesOf(res.map { it.bookId }) }.getOrDefault(emptyMap())
                    res.forEach { r ->
                        val title = titles[r.bookId] ?: "Reserved book"
                        val color = when (r.status) {
                            "ready", "waiting" -> EventColor.GREEN
                            "expired" -> EventColor.RED
                            else -> EventColor.GRAY
                        }
                        val pickupDays = if (r.status == "ready" || r.status == "waiting") {
                            pickupWindowDates(r.pickupStartDate, r.pickupEndDate)
                        } else emptyList()
                        val fallbackDate = when (r.status) {
                            "ready" -> r.pickupEndDate ?: r.reservedAt?.take(10)
                            "waiting", "cancelled", "canceled" -> r.reservedAt?.take(10)
                            else -> r.pickupEndDate ?: r.reservedAt?.take(10)
                        }?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
                        val eventDates = pickupDays.ifEmpty { listOfNotNull(fallbackDate) }
                        val pickupStart = DueDateText.formatIso(r.pickupStartDate)
                        val pickupEnd = DueDateText.formatIso(r.pickupEndDate)
                        val pickupRange = listOfNotNull(pickupStart, pickupEnd)
                            .distinct()
                            .joinToString(" – ")
                        val subtitle = if (pickupDays.isNotEmpty()) {
                            "Reservation · ${r.status} · " +
                                (pickupRange.ifBlank { "pickup window" })
                        } else {
                            "Reservation · ${r.status}"
                        }
                        eventDates.forEach { date ->
                            out.add(
                                CalendarEvent(
                                    date = date,
                                    title = title,
                                    subtitle = subtitle,
                                    color = color,
                                    kind = "book",
                                    activityId = "reservation:${r.id}"
                                )
                            )
                        }
                    }
                    // Seat bookings.
                    val spaces = runCatching { SpaceRepository.spaces() }.getOrDefault(emptyList())
                    val nameOf = spaces.associate { it.id to it.name }
                    seatD.await().forEach { b ->
                        runCatching { LocalDate.parse(b.date) }.getOrNull()?.let { d ->
                            val color = when (b.status) {
                                "booked", "checked_in" -> if (d.isBefore(today)) EventColor.RED else EventColor.GREEN
                                "no_show" -> EventColor.RED
                                else -> EventColor.GRAY
                            }
                            out.add(
                                CalendarEvent(
                                    date = d,
                                    title = b.spaceName ?: nameOf[b.spaceId] ?: "Seat",
                                    subtitle = "${b.startTime}–${b.endTime}" +
                                        (b.seatNo?.let { " · Seat $it" } ?: "") +
                                        " · ${b.status.replace('_', ' ')}",
                                    color = color,
                                    kind = "seat"
                                )
                            )
                        }
                    }
                    events = out.sortedBy { it.date }
                }
            } catch (_: Exception) {
                // keep previous events; calendar never hard-fails
            } finally {
                loading = false
            }
        }
    }

    fun visibleEvents(): List<CalendarEvent> =
        events.filter { (kindFilter == "all" || it.kind == kindFilter) && YearMonth.from(it.date) == month }

    fun selectedEvents(): List<CalendarEvent> =
        events.filter { it.date == selected && (kindFilter == "all" || it.kind == kindFilter) }

    fun upcomingEvents(days: Long = 7): List<CalendarEvent> {
        val firstDay = selected.plusDays(1)
        val lastDay = selected.plusDays(days)
        return events
            .filter {
                !it.date.isBefore(firstDay) &&
                    !it.date.isAfter(lastDay) &&
                    (kindFilter == "all" || it.kind == kindFilter)
            }
            .sortedWith(compareBy<CalendarEvent> { it.date }.thenBy { it.title })
            .distinctBy { event ->
                event.activityId
                    ?: "${event.date}|${event.kind}|${event.title}|${event.subtitle}"
            }
    }
}

private fun pickupWindowDates(startRaw: String?, endRaw: String?): List<LocalDate> {
    fun parse(raw: String?): LocalDate? =
        raw?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    val start = parse(startRaw)
    val end = parse(endRaw)
    if (start == null) return listOfNotNull(end)
    if (end == null) return listOf(start)
    if (end.isBefore(start)) return listOf(start, end)

    val spanDays = ChronoUnit.DAYS.between(start, end)
    return if (spanDays <= 31L) {
        (0L..spanDays).map { start.plusDays(it) }
    } else {
        listOf(start, end)
    }
}
