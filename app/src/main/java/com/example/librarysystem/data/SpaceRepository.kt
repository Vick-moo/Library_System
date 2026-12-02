package com.example.librarysystem.data

import com.example.librarysystem.data.model.SeatBooking
import com.example.librarysystem.data.model.SeatOption
import com.example.librarysystem.data.model.Space
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

@Serializable
private data class NewSeatBooking(
    @SerialName("student_no") val studentNo: String,
    @SerialName("room_id") val roomId: String,
    @SerialName("seat_id") val seatId: String,
    @SerialName("booking_date") val date: String,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String,
    val status: String = "booked"
)

@Serializable
private data class SeatAvailabilityParams(
    @SerialName("p_room_id") val roomId: String,
    @SerialName("p_booking_date") val date: String,
    @SerialName("p_start_time") val startTime: String
)

@Serializable
private data class SeatLabelRow(
    @SerialName("seat_id") val id: String,
    @SerialName("seat_no") val seatNo: String
)

@Serializable
private data class KioskRoomParams(@SerialName("p_room_id") val roomId: String)

@Serializable
private data class StudentCheckInParams(
    @SerialName("p_booking_id") val bookingId: String,
    @SerialName("p_code") val code: String
)

@Serializable
private data class KioskCodeRow(
    val code: String,
    @SerialName("seconds_left") val secondsLeft: Int
)

data class SeatKioskCode(val code: String, val secondsLeft: Int)

@Serializable
private data class BookingStatus(val status: String)

/**
 * M6 — spaces + seat bookings.
 *
 * Reads rooms, individual seats, and room bookings from Supabase. If the tables do not
 * exist yet (prototype stage) every call falls back to in-memory demo data so
 * the UI is still fully demonstrable offline. [usingDemo] tells the UI to show
 * a "Demo mode" badge.
 */
object SpaceRepository {

    var usingDemo = false
        private set

    private val demoSpaces = listOf(
        Space("demo-computer-1", "Computer Room 1", "computer_room", 10),
        Space("demo-computer-2", "Computer Room 2", "computer_room", 10),
        Space("demo-discussion-1", "Discussion Room 1", "discussion_room", 1),
        Space("demo-discussion-2", "Discussion Room 2", "discussion_room", 1),
        Space("demo-discussion-3", "Discussion Room 3", "discussion_room", 1),
        Space("demo-study-1", "Study Room 1", "study_room", 20),
        Space("demo-study-2", "Study Room 2", "study_room", 20)
    )

    private val memoryBookings = mutableListOf<SeatBooking>()

    suspend fun spaces(): List<Space> = try {
        supabase.from("room")
            .select {
                filter { eq("status", "available") }
                order("name", Order.ASCENDING)
            }
            .decodeList<Space>()
            .also { usingDemo = false }
    } catch (_: Exception) {
        usingDemo = true
        demoSpaces
    }

    suspend fun spaceById(spaceId: String): Space? =
        spaces().firstOrNull { it.id == spaceId }

    /** All bookings of one student (newest first). Applies the 15-min no-show rule. */
    suspend fun myBookings(studentNo: String): List<SeatBooking> {
        val raw = try {
            supabase.from("room_booking")
                .select(
                    columns = Columns.list(
                        "booking_id", "student_no", "room_id", "seat_id",
                        "booking_date", "start_time", "end_time", "status", "checked_in_at"
                    )
                ) {
                    filter { eq("student_no", studentNo) }
                    order("booking_date", Order.DESCENDING)
                }
                .decodeList<SeatBooking>()
                .also { usingDemo = false }
        } catch (_: Exception) {
            usingDemo = true
            memoryBookings.filter { it.studentNo == studentNo }
        }
        val seatNoById = if (!usingDemo) {
            val seatIds = raw.mapNotNull { it.seatId }.distinct()
            if (seatIds.isEmpty()) emptyMap() else runCatching {
                supabase.from("seat")
                    .select(columns = Columns.list("seat_id", "seat_no")) {
                        filter { isIn("seat_id", seatIds) }
                    }
                    .decodeList<SeatLabelRow>()
                    .associate { it.id to it.seatNo }
            }.getOrDefault(emptyMap())
        } else emptyMap()
        val withSeatLabels = raw.map { booking ->
            booking.copy(seatNo = booking.seatId?.let(seatNoById::get) ?: booking.seatNo)
        }
        return applyNoShowRule(withSeatLabels, persist = !usingDemo)
    }

    /** Lists every seat in a room and whether it is available for this hour. */
    suspend fun seatOptions(roomId: String, date: String, startTime: String): List<SeatOption> {
        if (usingDemo) return demoSeatOptions(roomId, date, startTime)
        return supabase.postgrest.rpc(
            "available_room_seats",
            SeatAvailabilityParams(roomId, date, startTime)
        ).decodeList<SeatOption>()
    }

    /** Number of seats already occupied at [roomId]/[date]/[startTime]. */
    suspend fun occupiedCount(roomId: String, date: String, startTime: String): Int =
        seatOptions(roomId, date, startTime).count { !it.isAvailable }

    suspend fun staffKioskCode(roomId: String): SeatKioskCode {
        if (usingDemo) {
            return SeatKioskCode(
                code = DynamicCode.current(roomId),
                secondsLeft = DynamicCode.secondsLeft().toInt()
            )
        }
        val row = supabase.postgrest.rpc(
            "staff_room_kiosk_code",
            KioskRoomParams(roomId)
        ).decodeList<KioskCodeRow>().firstOrNull()
            ?: throw IllegalStateException("Kiosk code is unavailable.")
        return SeatKioskCode(row.code, row.secondsLeft)
    }

    /**
     * Student books one 1-hour slot. Enforces SYSTEM-SPEC M6:
     * date within today..today+13, single slot per student per slot.
     */
    suspend fun book(
        studentNo: String,
        spaceId: String,
        date: String,
        startTime: String,
        seatId: String
    ): SeatBooking {
        val day = runCatching { LocalDate.parse(date) }.getOrNull()
            ?: throw IllegalArgumentException("Invalid date")
        val today = LocalDate.now()
        require(!day.isBefore(today) && !day.isAfter(today.plusDays(13))) {
            "Only this week and next week can be booked"
        }
        val start = LocalTime.parse(startTime)
        require(day.atTime(start).isAfter(LocalDateTime.now().plusMinutes(30))) {
            "Bookings close 30 minutes before this time slot."
        }
        val end = start.plusHours(1).toString().padStart(5, '0').let {
            // LocalTime.toString drops trailing ":00"; normalise to HH:mm
            if (it.length == 5) it else it.substring(0, 5)
        }

        val space = spaceById(spaceId) ?: throw IllegalArgumentException("Space not found")

        // A student can hold only one seat during the same time slot.
        val mine = myBookings(studentNo)
        require(mine.none {
            it.date == date &&
                it.startTime == startTime &&
                it.status in listOf("booked", "checked_in")
        }) { "Only one seat can be booked for the same date and time." }

        val selectedSeat = seatOptions(spaceId, date, startTime)
            .firstOrNull { it.id == seatId && it.isAvailable }
            ?: throw IllegalArgumentException("This seat is no longer available.")

        if (usingDemo) {
            return SeatBooking(
                id = "local-" + UUID.randomUUID().toString().take(8),
                studentNo = studentNo,
                spaceId = spaceId,
                seatId = selectedSeat.id,
                date = date,
                startTime = startTime,
                endTime = end,
                status = "booked",
                spaceName = space.name,
                seatNo = selectedSeat.seatNo
            ).also { memoryBookings.add(it) }
        }

        return supabase.from("room_booking").insert(
            NewSeatBooking(
                studentNo = studentNo,
                roomId = spaceId,
                seatId = seatId,
                date = date,
                startTime = startTime,
                endTime = end
            )
        ) { select() }
            .decodeSingle<SeatBooking>()
            .copy(spaceName = space.name, seatNo = selectedSeat.seatNo)
    }

    suspend fun cancel(bookingId: String) {
        if (usingDemo) {
            memoryBookings.replaceAll {
                if (it.id == bookingId && it.status == "booked") it.copy(status = "cancelled") else it
            }
            return
        }
        supabase.from("room_booking").update(BookingStatus("cancelled")) {
            filter { eq("booking_id", bookingId) }
        }
    }

    /**
     * Self check-in with the current hourly kiosk code.
     */
    suspend fun checkIn(bookingId: String, code: String, spaceId: String) {
        if (usingDemo) {
            require(DynamicCode.verify(spaceId, code)) {
                "Invalid or expired kiosk code."
            }
            val checkedInAt = java.time.LocalDateTime.now().toString()
            memoryBookings.replaceAll {
                if (it.id == bookingId) it.copy(status = "checked_in", checkedInAt = checkedInAt) else it
            }
            return
        }
        supabase.postgrest.rpc(
            "student_check_in",
            StudentCheckInParams(bookingId, code.trim())
        ).decodeAs<Boolean>()
    }

    // ---- helpers ----

    private fun demoSeatOptions(roomId: String, date: String, startTime: String): List<SeatOption> {
        val capacity = demoSpaces.firstOrNull { it.id == roomId }?.capacity ?: return emptyList()
        val occupiedIds = memoryBookings
            .filter {
                it.spaceId == roomId &&
                    it.date == date &&
                    it.startTime == startTime &&
                    it.status in listOf("booked", "checked_in")
            }
            .mapNotNull { it.seatId }
            .toSet()
        return (1..capacity).map { number ->
            val label = "S%02d".format(number)
            val seatId = "local-$roomId-$label"
            SeatOption(
                id = seatId,
                seatNo = label,
                isAvailable = seatId !in occupiedIds
            )
        }
    }

    /**
     * 15-min no-show rule: booked past start+15min → no_show (auto release).
     * Completed: end time passed → completed (display only).
     */
    private suspend fun applyNoShowRule(
        list: List<SeatBooking>,
        persist: Boolean
    ): List<SeatBooking> {
        val nowDate = LocalDate.now()
        val nowTime = LocalTime.now()
        return list.map { b ->
            val isPast = runCatching {
                val d = LocalDate.parse(b.date)
                val s = LocalTime.parse(b.startTime)
                d.isBefore(nowDate) || (d == nowDate && s.plusMinutes(15).isBefore(nowTime))
            }.getOrDefault(false)
            if (b.status == "booked" && isPast) {
                if (persist) {
                    runCatching {
                        supabase.from("room_booking").update(BookingStatus("no_show")) {
                            filter { eq("booking_id", b.id) }
                        }
                    }
                } else {
                    memoryBookings.replaceAll {
                        if (it.id == b.id) it.copy(status = "no_show") else it
                    }
                }
                b.copy(status = "no_show")
            } else b
        }.sortedWith(compareBy({ it.date }, { it.startTime }))
    }
}

/**
 * Demo-only rotating code for offline mode. Production kiosk codes are generated
 * and verified by Supabase so the student app never contains the signing secret.
 */
object DynamicCode {
    private const val WINDOW_SECONDS = 3600L

    fun current(spaceId: String, nowEpochSec: Long = System.currentTimeMillis() / 1000): String {
        val bucket = nowEpochSec / WINDOW_SECONDS
        return codeFor(spaceId, bucket)
    }

    fun secondsLeft(nowMillis: Long = System.currentTimeMillis()): Long {
        val sec = (nowMillis / 1000) % WINDOW_SECONDS
        return WINDOW_SECONDS - sec
    }

    fun verify(spaceId: String, code: String): Boolean {
        val now = System.currentTimeMillis() / 1000
        val bucket = now / WINDOW_SECONDS
        return code.trim() == codeFor(spaceId, bucket)
    }

    private fun codeFor(spaceId: String, bucket: Long): String {
        var h = 1125899906842597L
        val s = "$spaceId:$bucket:libsys"
        for (c in s) h = 31 * h + c.code
        return (kotlin.math.abs(h) % 900000 + 100000).toString()
    }
}
