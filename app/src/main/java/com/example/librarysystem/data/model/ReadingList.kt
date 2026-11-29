package com.example.librarysystem.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A student-created reading list folder. */
@Serializable
data class ReadingListFolder(
    @SerialName("list_id") val id: String,
    @SerialName("student_no") val studentNo: String = "",
    val name: String,
    @SerialName("created_at") val createdAt: String? = null
)

/** One row of reading_list_item. Primary key is (list_id, book_id). */
@Serializable
data class ReadingListItemRow(
    @SerialName("list_id") val listId: String,
    @SerialName("book_id") val bookId: String,
    @SerialName("reading_status") val readingStatus: String = "want_to_read",
    val note: String? = null,
    @SerialName("added_at") val addedAt: String? = null
)

/** A reading list entry joined with the book it points at, ready for the UI. */
data class ReadingListItem(
    val bookId: String,
    val title: String,
    val author: String?,
    val coverUrl: String?,
    val status: String,
    val note: String?
)

/** The three statuses allowed by the CHECK constraint on reading_list_item. */
object ReadingStatus {
    const val WANT = "want_to_read"
    const val READING = "reading"
    const val FINISHED = "finished"

    val all = listOf(WANT, READING, FINISHED)

    fun label(status: String): String = when (status) {
        READING -> "Reading"
        FINISHED -> "Finished"
        else -> "Want to read"
    }
}
