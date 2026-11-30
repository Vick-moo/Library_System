package com.example.librarysystem.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class WhitelistRow(
    @SerialName("student_no") val studentNo: String,
    val email: String,
    @SerialName("full_name") val fullName: String,
    @SerialName("added_by") val addedBy: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
private data class EmailOnly(val email: String)

@Serializable
private data class NewWhitelistRow(
    @SerialName("student_no") val studentNo: String,
    val email: String,
    @SerialName("full_name") val fullName: String,
    @SerialName("added_by") val addedBy: String? = null
)

/** One roster entry: a person allowed to register. */
data class RosterEntry(
    val studentNo: String,
    val fullName: String,
    val email: String,
    val registered: Boolean,
    val addedBy: String?
)

/**
 * The school roster (`access_whitelist`) — who is allowed to register.
 *
 * Distinct from Members: an account exists only after the student completes the
 * OTP registration, so this list can contain people who have never signed in.
 * RLS: `whitelist_staff_all`, any staff account.
 */
object RosterRepository {

    suspend fun roster(): List<RosterEntry> {
        val rows = supabase.from("access_whitelist")
            .select { order("student_no", Order.ASCENDING) }
            .decodeList<WhitelistRow>()

        val registeredEmails = try {
            supabase.from("account")
                .select(columns = Columns.list("email"))
                .decodeList<EmailOnly>()
                .map { it.email.lowercase() }
                .toSet()
        } catch (_: Exception) {
            emptySet()
        }

        return rows.map {
            RosterEntry(
                studentNo = it.studentNo,
                fullName = it.fullName,
                email = it.email,
                registered = it.email.lowercase() in registeredEmails,
                addedBy = it.addedBy
            )
        }
    }

    suspend fun add(studentNo: String, fullName: String, email: String) {
        val staffNo = try { AuthRepository.myStaffNo() } catch (_: Exception) { null }
        supabase.from("access_whitelist").insert(
            NewWhitelistRow(
                studentNo = studentNo.trim().uppercase(),
                email = email.trim().lowercase(),
                fullName = fullName.trim(),
                addedBy = staffNo
            )
        )
    }

    /** Removing the invitation does not delete an account that already exists. */
    suspend fun remove(studentNo: String) {
        supabase.from("access_whitelist").delete {
            filter { eq("student_no", studentNo) }
        }
    }
}
