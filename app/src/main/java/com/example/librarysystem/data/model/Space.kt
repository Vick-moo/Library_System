package com.example.librarysystem.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * M6 — Seat & Room Reservation (SYSTEM-SPEC §M6).
 *
 * space_type: study_room / discussion_room / seat / games_room
 * status: available / maintenance
 */
@Serializable
data class Space(
    @SerialName("room_id") val id: String,
    val name: String,
    @SerialName("room_type") val type: String = "seat",
    val capacity: Int = 1,
    val status: String = "available"
) {
    val typeLabel: String
        get() = when (type) {
            "study_room" -> "Study room"
            "discussion_room" -> "Discussion room"
            "games_room" -> "Games room"
            "computer_room" -> "Computer room"
            else -> "Seat"
        }
}

/**
 * SEAT_BOOKING row.
 * status: booked / checked_in / completed / no_show / cancelled
 */
@Serializable
data class SeatBooking(
    @SerialName("booking_id") val id: String = "",
    @SerialName("student_no") val studentNo: String = "",
    @SerialName("room_id") val spaceId: String = "",
    @SerialName("seat_id") val seatId: String? = null,
    @SerialName("booking_date") val date: String = "", // yyyy-MM-dd
    @SerialName("start_time") val startTime: String = "", // HH:mm
    @SerialName("end_time") val endTime: String = "",
    val status: String = "booked",
    @SerialName("checked_in_at") val checkedInAt: String? = null,
    // Joined locally for display (not a DB column).
    @kotlinx.serialization.Transient val spaceName: String? = null,
    @kotlinx.serialization.Transient val seatNo: String? = null
)

@Serializable
data class SeatOption(
    @SerialName("seat_id") val id: String,
    @SerialName("seat_no") val seatNo: String,
    @SerialName("is_available") val isAvailable: Boolean
)
