package com.example.librarysystem.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class AccountRow(
    @SerialName("account_id") val accountId: String,
    val email: String,
    @SerialName("full_name") val fullName: String,
    val phone: String? = null,
    @SerialName("account_status") val accountStatus: String
)

@Serializable
private data class StudentRef(
    @SerialName("student_no") val studentNo: String,
    @SerialName("account_id") val accountId: String
)

@Serializable
private data class StatusUpdate(@SerialName("account_status") val status: String)

@Serializable
private data class LoanRow(
    @SerialName("copy_id") val copyId: String,
    @SerialName("borrow_date") val borrowDate: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("return_date") val returnDate: String? = null,
    val status: String
)

@Serializable
private data class CopyRef(
    @SerialName("copy_id") val copyId: String,
    @SerialName("book_id") val bookId: String
)

@Serializable
private data class BookRef(
    @SerialName("book_id") val bookId: String,
    val title: String
)

@Serializable
private data class FineAmount(val amount: Double)

@Serializable
private data class MemberStaffRoleRow(@SerialName("staff_role") val role: String)

/** One row in the staff member list. */
data class MemberSummary(
    val accountId: String,
    val fullName: String,
    val email: String,
    val studentNo: String?,
    val status: String
)

data class MemberLoan(
    val bookTitle: String,
    val borrowDate: String?,
    val dueDate: String?,
    val returnDate: String?,
    val status: String
)

data class MemberDetail(
    val summary: MemberSummary,
    val phone: String?,
    val loans: List<MemberLoan>,
    val unpaidFines: Double,
    /** null when this account is a student only. */
    val staffRole: String?
)

/**
 * Staff view of memberships.
 *
 * Reads rely on `account_read`, which allows any staff account to see every
 * account row; writes rely on `account_staff_update`. Both are existing policies
 * — this screen needs no new database function.
 */
object MemberRepository {

    suspend fun search(query: String): List<MemberSummary> {
        val q = query.trim()
        val accounts = if (q.isEmpty()) {
            supabase.from("account")
                .select { order("full_name", Order.ASCENDING) }
                .decodeList<AccountRow>()
        } else {
            val byProfile = supabase.from("account")
                .select {
                    filter {
                        or {
                            ilike("full_name", "%$q%")
                            ilike("email", "%$q%")
                        }
                    }
                }
                .decodeList<AccountRow>()

            val idsByNumber = supabase.from("student")
                .select(columns = Columns.list("student_no", "account_id")) {
                    filter { ilike("student_no", "%$q%") }
                }
                .decodeList<StudentRef>()
                .map { it.accountId }

            val byNumber = if (idsByNumber.isEmpty()) {
                emptyList()
            } else {
                supabase.from("account")
                    .select { filter { isIn("account_id", idsByNumber) } }
                    .decodeList<AccountRow>()
            }

            (byProfile + byNumber).distinctBy { it.accountId }
        }

        val students = supabase.from("student")
            .select(columns = Columns.list("student_no", "account_id"))
            .decodeList<StudentRef>()
            .associateBy { it.accountId }

        return accounts
            .map {
                MemberSummary(
                    accountId = it.accountId,
                    fullName = it.fullName,
                    email = it.email,
                    studentNo = students[it.accountId]?.studentNo,
                    status = it.accountStatus
                )
            }
            .sortedBy { it.fullName.lowercase() }
    }

    suspend fun detail(accountId: String): MemberDetail? {
        val account = supabase.from("account")
            .select { filter { eq("account_id", accountId) } }
            .decodeSingleOrNull<AccountRow>() ?: return null

        val studentNo = supabase.from("student")
            .select(columns = Columns.list("student_no", "account_id")) {
                filter { eq("account_id", accountId) }
            }
            .decodeSingleOrNull<StudentRef>()
            ?.studentNo

        val loans = if (studentNo == null) {
            emptyList()
        } else {
            loadLoans(studentNo)
        }

        val unpaid = if (studentNo == null) 0.0 else {
            try {
                supabase.from("fine")
                    .select(columns = Columns.list("amount")) {
                        filter {
                            eq("student_no", studentNo)
                            eq("status", "unpaid")
                        }
                    }
                    .decodeList<FineAmount>()
                    .sumOf { it.amount }
            } catch (_: Exception) {
                0.0
            }
        }

        val staffRole = try {
            supabase.from("staff")
                .select(columns = Columns.list("staff_role")) {
                    filter { eq("account_id", accountId) }
                }
                .decodeSingleOrNull<MemberStaffRoleRow>()
                ?.role
        } catch (_: Exception) {
            null
        }

        return MemberDetail(
            summary = MemberSummary(
                accountId = account.accountId,
                fullName = account.fullName,
                email = account.email,
                studentNo = studentNo,
                status = account.accountStatus
            ),
            phone = account.phone,
            loans = loans,
            unpaidFines = unpaid,
            staffRole = staffRole
        )
    }

    private suspend fun loadLoans(studentNo: String): List<MemberLoan> {
        val rows = supabase.from("borrow_record")
            .select(
                columns = Columns.list(
                    "copy_id", "borrow_date", "due_date", "return_date", "status"
                )
            ) {
                filter { eq("student_no", studentNo) }
                order("borrow_date", Order.DESCENDING)
                limit(20)
            }
            .decodeList<LoanRow>()

        if (rows.isEmpty()) return emptyList()

        val copies = supabase.from("book_copy")
            .select(columns = Columns.list("copy_id", "book_id")) {
                filter { isIn("copy_id", rows.map { it.copyId }.distinct()) }
            }
            .decodeList<CopyRef>()
            .associateBy { it.copyId }

        val bookIds = copies.values.map { it.bookId }.distinct()
        val books = if (bookIds.isEmpty()) emptyMap() else {
            supabase.from("book")
                .select(columns = Columns.list("book_id", "title")) {
                    filter { isIn("book_id", bookIds) }
                }
                .decodeList<BookRef>()
                .associateBy { it.bookId }
        }

        return rows.map { row ->
            val bookId = copies[row.copyId]?.bookId
            MemberLoan(
                bookTitle = bookId?.let { books[it]?.title } ?: "Unknown title",
                borrowDate = row.borrowDate?.take(10),
                dueDate = row.dueDate?.take(10),
                returnDate = row.returnDate?.take(10),
                status = row.status
            )
        }
    }

    /** Staff-only RPC: updates the status and writes an audit entry. */
    suspend fun setStatus(accountId: String, status: String) {
        supabase.postgrest.rpc(
            "set_member_status",
            mapOf(
                "p_account_id" to accountId,
                "p_status" to status
            )
        )
    }

    /**
     * Removes the person, keeps the transactions. Only works on an expired
     * membership with no open loans; the student row and its borrowing history
     * survive under the student number.
     */
    suspend fun anonymise(accountId: String) {
        supabase.postgrest.rpc(
            "anonymise_member",
            mapOf("p_account_id" to accountId)
        )
    }

    /**
     * Head librarian only: gives a student account a staff row with the
     * librarian role. Returns the new staff number (e.g. STF005).
     */
    suspend fun promoteToLibrarian(accountId: String): String =
        supabase.postgrest.rpc(
            "promote_to_librarian",
            mapOf("p_account_id" to accountId)
        ).decodeAs<String>()

    /**
     * Staff-assisted reset: sets a temporary password on the account's login.
     * Used when the student cannot receive the recovery email.
     */
    suspend fun setPassword(accountId: String, password: String) {
        supabase.postgrest.rpc(
            "staff_set_password",
            mapOf(
                "p_account_id" to accountId,
                "p_password" to password
            )
        )
    }
}
