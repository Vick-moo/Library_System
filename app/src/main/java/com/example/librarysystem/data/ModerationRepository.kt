package com.example.librarysystem.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable
private data class ReviewRow(
    @SerialName("review_id") val reviewId: String,
    @SerialName("student_no") val studentNo: String,
    @SerialName("book_id") val bookId: String,
    val rating: Int,
    val comment: String? = null,
    val status: String,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("moderation_reason") val reason: String? = null
)

@Serializable
private data class ReportRow(
    @SerialName("review_id") val reviewId: String,
    val reason: String? = null,
    val status: String = "pending"
)

@Serializable
private data class BookTitle(
    @SerialName("book_id") val bookId: String,
    val title: String
)

@Serializable
private data class StudentAccount(
    @SerialName("student_no") val studentNo: String,
    @SerialName("account_id") val accountId: String
)

@Serializable
private data class AccountName(
    @SerialName("account_id") val accountId: String,
    @SerialName("full_name") val fullName: String
)

@Serializable
private data class ModerationUpdate(
    val status: String,
    @SerialName("moderated_by") val moderatedBy: String? = null,
    @SerialName("moderated_at") val moderatedAt: String? = null,
    @SerialName("moderation_reason") val reason: String? = null
)

@Serializable
private data class ReportStatus(val status: String)

@Serializable
data class BannedTerm(
    @SerialName("term_id") val id: String,
    val term: String
)

@Serializable
private data class NewTerm(val term: String)

/** One row in the staff moderation queue. */
data class ModerationItem(
    val reviewId: String,
    val bookTitle: String,
    val reviewerName: String,
    val studentNo: String,
    val rating: Int,
    val comment: String?,
    val status: String,
    val reportCount: Int,
    val lastReportReason: String?,
    val createdAt: String?
)

/**
 * Staff moderation over `review` and `review_report`.
 *
 * The queue merges two sources: reviews already moved out of `published`, and
 * published reviews that a student has reported. Writes use the existing
 * `review_staff_all` policy.
 */
object ModerationRepository {

    suspend fun queue(): List<ModerationItem> {
        val alreadyModerated = try {
            supabase.from("review")
                .select { filter { neq("status", "published") } }
                .decodeList<ReviewRow>()
        } catch (_: Exception) {
            emptyList()
        }

        val reports = try {
            supabase.from("review_report")
                .select(columns = Columns.list("review_id", "reason", "status")) {
                    filter { eq("status", "pending") }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<ReportRow>()
        } catch (_: Exception) {
            emptyList()
        }

        val reportedIds = reports.map { it.reviewId }.distinct()
        val reported = if (reportedIds.isEmpty()) emptyList() else try {
            supabase.from("review")
                .select { filter { isIn("review_id", reportedIds) } }
                .decodeList<ReviewRow>()
        } catch (_: Exception) {
            emptyList()
        }

        val rows = (alreadyModerated + reported).distinctBy { it.reviewId }
        if (rows.isEmpty()) return emptyList()

        val books = try {
            supabase.from("book")
                .select(columns = Columns.list("book_id", "title")) {
                    filter { isIn("book_id", rows.map { it.bookId }.distinct()) }
                }
                .decodeList<BookTitle>()
                .associateBy { it.bookId }
        } catch (_: Exception) {
            emptyMap()
        }

        val names = try {
            val students = supabase.from("student")
                .select(columns = Columns.list("student_no", "account_id")) {
                    filter { isIn("student_no", rows.map { it.studentNo }.distinct()) }
                }
                .decodeList<StudentAccount>()
                .associateBy { it.studentNo }
            val accounts = if (students.isEmpty()) emptyMap() else supabase.from("account")
                .select(columns = Columns.list("account_id", "full_name")) {
                    filter { isIn("account_id", students.values.map { it.accountId }) }
                }
                .decodeList<AccountName>()
                .associateBy { it.accountId }
            students.mapValues { (_, s) -> accounts[s.accountId]?.fullName ?: s.studentNo }
        } catch (_: Exception) {
            emptyMap()
        }

        val reportCounts = reports.groupingBy { it.reviewId }.eachCount()
        val lastReason = reports.groupBy { it.reviewId }
            .mapValues { (_, list) -> list.firstOrNull()?.reason }

        return rows
            .map { row ->
                ModerationItem(
                    reviewId = row.reviewId,
                    bookTitle = books[row.bookId]?.title ?: "Unknown title",
                    reviewerName = names[row.studentNo] ?: row.studentNo,
                    studentNo = row.studentNo,
                    rating = row.rating,
                    comment = row.comment,
                    status = if (row.status == "published" && (reportCounts[row.reviewId] ?: 0) > 0) {
                        "reported"
                    } else {
                        row.status
                    },
                    reportCount = reportCounts[row.reviewId] ?: 0,
                    lastReportReason = lastReason[row.reviewId],
                    createdAt = row.createdAt
                )
            }
            .sortedWith(compareByDescending<ModerationItem> { it.reportCount }.thenByDescending { it.createdAt ?: "" })
    }

    /** status = published (restore) / hidden / removed. Resolves pending reports. */
    suspend fun act(reviewId: String, status: String, reason: String?) {
        val staffNo = try { AuthRepository.myStaffNo() } catch (_: Exception) { null }
        supabase.from("review").update(
            ModerationUpdate(
                status = status,
                moderatedBy = staffNo,
                moderatedAt = Instant.now().toString(),
                reason = reason?.trim()?.ifBlank { null }
            )
        ) {
            filter { eq("review_id", reviewId) }
        }
        if (status != "published") {
            try {
                supabase.from("review_report").update(ReportStatus("resolved")) {
                    filter {
                        eq("review_id", reviewId)
                        eq("status", "pending")
                    }
                }
            } catch (_: Exception) {
                // Report resolution is best effort; the review state is what matters.
            }
        }
    }

    // ---- Banned terms ------------------------------------------------------

    suspend fun terms(): List<BannedTerm> =
        supabase.from("banned_terms")
            .select { order("term", Order.ASCENDING) }
            .decodeList<BannedTerm>()

    /** Matching is a case-insensitive substring test, so keep terms specific. */
    suspend fun addTerm(term: String) {
        supabase.from("banned_terms").insert(NewTerm(term.trim().lowercase()))
    }

    suspend fun deleteTerm(termId: String) {
        supabase.from("banned_terms").delete {
            filter { eq("term_id", termId) }
        }
    }
}
