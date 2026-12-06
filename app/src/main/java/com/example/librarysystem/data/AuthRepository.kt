package com.example.librarysystem.data

import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class AccountIdRow(val account_id: String)

@Serializable
private data class StudentNoRow(val student_no: String)

@Serializable
private data class StaffNoRow(val staff_no: String)

@Serializable
private data class FullNameRow(@SerialName("full_name") val fullName: String?)

@Serializable
private data class StaffRoleRow(@SerialName("staff_role") val role: String)

@Serializable
private data class StaffNoOnly(@SerialName("staff_no") val staffNo: String)

@Serializable
private data class MyProfileRow(
    val email: String,
    @SerialName("full_name") val fullName: String? = null,
    val phone: String? = null
)

@Serializable
private data class AccountStatusRow(@SerialName("account_status") val status: String)

/** Values shown on the settings screen. */
data class MyProfile(
    val email: String,
    val fullName: String,
    val phone: String?
)

object AuthRepository {

    /** Whitelist check works for guests (SECURITY DEFINER, granted to anon). */
    suspend fun isWhitelisted(email: String): Boolean {
        val res = supabase.postgrest.rpc(
            "is_whitelisted",
            mapOf("p_email" to email.trim())
        )
        return res.decodeAs<Boolean>()
    }

    /** True if an auth account already exists (in that case no email is sent). */
    suspend fun accountExists(email: String): Boolean {
        val res = supabase.postgrest.rpc(
            "account_exists",
            mapOf("p_email" to email.trim())
        )
        return res.decodeAs<Boolean>()
    }

    suspend fun signUp(email: String, password: String) {
        supabase.auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun verifyCode(email: String, code: String) {
        supabase.auth.verifyEmailOtp(
            type = OtpType.Email.EMAIL,
            email = email.trim(),
            token = code.trim()
        )
    }

    /** Creates account + student rows from the whitelist. Call after verify. Returns student_no. */
    suspend fun finalizeRegistration(): String {
        return supabase.postgrest.rpc("finalize_registration").decodeAs<String>()
    }

    suspend fun signIn(email: String, password: String) {
        supabase.auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    /**
     * Emailed reset: step 1 sends the recovery email, step 2 verifies the code
     * and sets the new password. Same mechanism the registration flow uses.
     */
    suspend fun requestRecoveryEmail(email: String) {
        supabase.auth.resetPasswordForEmail(email.trim())
    }

    suspend fun verifyRecoveryCode(email: String, code: String) {
        supabase.auth.verifyEmailOtp(
            type = OtpType.Email.RECOVERY,
            email = email.trim(),
            token = code.trim()
        )
    }

    suspend fun setPasswordAndSignOut(newPassword: String) {
        supabase.auth.updateUser { password = newPassword }
        supabase.auth.signOut()
    }
    suspend fun resetPasswordWithDob(
        studentNo: String,
        dateOfBirth: String,
        newPassword: String
    ) {
        supabase.postgrest.rpc(
            "reset_password_with_dob",
            mapOf(
                "p_student_no" to studentNo.trim(),
                "p_dob" to dateOfBirth.trim(),
                "p_password" to newPassword
            )
        )
    }

    suspend fun updatePassword(newPassword: String) {
        supabase.auth.updateUser { password = newPassword }
    }

    suspend fun signOut() {
        supabase.auth.signOut()
    }

    fun currentEmail(): String? =
        supabase.auth.currentSessionOrNull()?.user?.email

    /** Full name of the logged-in user, or null for guests. */
    suspend fun myFullName(): String? {
        val email = currentEmail() ?: return null
        return supabase.from("account")
            .select(columns = Columns.list("full_name")) {
                filter { eq("email", email) }
            }
            .decodeSingleOrNull<FullNameRow>()?.fullName
    }

    /** account_id of the logged-in user, or null for guests. */
    suspend fun myAccountId(): String? {
        val email = currentEmail() ?: return null
        return supabase.from("account")
            .select(columns = Columns.list("account_id")) {
                filter { eq("email", email) }
            }
            .decodeSingleOrNull<AccountIdRow>()?.account_id
    }

    /** student_no of the logged-in student, or null for guests / staff-only accounts. */
    suspend fun myStudentNo(): String? {
        val email = currentEmail() ?: return null
        val acc = supabase.from("account")
            .select(columns = Columns.list("account_id")) {
                filter { eq("email", email) }
            }
            .decodeSingleOrNull<AccountIdRow>() ?: return null
        return supabase.from("student")
            .select(columns = Columns.list("student_no")) {
                filter { eq("account_id", acc.account_id) }
            }
            .decodeSingleOrNull<StudentNoRow>()?.student_no
    }

    /** admin / librarian / assistant, or null when the account has no staff row. */
    suspend fun myStaffRole(): String? {
        val email = currentEmail() ?: return null
        val acc = supabase.from("account")
            .select(columns = Columns.list("account_id")) {
                filter { eq("email", email) }
            }
            .decodeSingleOrNull<AccountIdRow>() ?: return null
        return supabase.from("staff")
            .select(columns = Columns.list("staff_role")) {
                filter { eq("account_id", acc.account_id) }
            }
            .decodeSingleOrNull<StaffRoleRow>()?.role
    }

    /** staff_no of the logged-in staff member. */
    suspend fun myStaffNo(): String? {
        val email = currentEmail() ?: return null
        val acc = supabase.from("account")
            .select(columns = Columns.list("account_id")) {
                filter { eq("email", email) }
            }
            .decodeSingleOrNull<AccountIdRow>() ?: return null
        return supabase.from("staff")
            .select(columns = Columns.list("staff_no")) {
                filter { eq("account_id", acc.account_id) }
            }
            .decodeSingleOrNull<StaffNoOnly>()?.staffNo
    }

    /** Email, name and phone of the signed-in user, for the settings screen. */
    suspend fun myProfile(): MyProfile? {
        val email = currentEmail() ?: return null
        val row = supabase.from("account")
            .select(columns = Columns.list("email", "full_name", "phone")) {
                filter { eq("email", email) }
            }
            .decodeSingleOrNull<MyProfileRow>() ?: return null
        return MyProfile(
            email = row.email,
            fullName = row.fullName.orEmpty(),
            phone = row.phone
        )
    }

    /**
     * Update only the caller's phone number. The name is owned by the school
     * roster, so it is deliberately not writable from the app.
     */
    suspend fun saveMyContact(phone: String?) {
        supabase.postgrest.rpc(
            "save_my_contact",
            mapOf("p_phone" to phone?.trim())
        )
    }

    /**
     * Membership status of the signed-in user: pending / active / expired / suspended.
     * Null for guests.
     */
    suspend fun myAccountStatus(): String? {
        val email = currentEmail() ?: return null
        return supabase.from("account")
            .select(columns = Columns.list("account_status")) {
                filter { eq("email", email) }
            }
            .decodeSingleOrNull<AccountStatusRow>()?.status
    }

    /** True only for an `active` membership; guests and any other status are false. */
    suspend fun accountIsActive(): Boolean = myAccountStatus() == "active"

    /** Roles of the current user: subset of {"student", "staff"}. */
    suspend fun myRoles(): Set<String> {
        val email = currentEmail() ?: return emptySet()
        val roles = mutableSetOf<String>()
        val acc = supabase.from("account")
            .select(columns = Columns.list("account_id")) {
                filter { eq("email", email) }
            }
            .decodeSingleOrNull<AccountIdRow>() ?: return roles
        val isStudent = supabase.from("student")
            .select(columns = Columns.list("student_no")) {
                filter { eq("account_id", acc.account_id) }
            }
            .decodeList<StudentNoRow>().isNotEmpty()
        if (isStudent) roles.add("student")
        val isStaff = supabase.from("staff")
            .select(columns = Columns.list("staff_no")) {
                filter { eq("account_id", acc.account_id) }
            }
            .decodeList<StaffNoRow>().isNotEmpty()
        if (isStaff) roles.add("staff")
        return roles
    }
}
