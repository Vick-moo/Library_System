package com.example.librarysystem.data

import com.example.librarysystem.data.model.ReadingListFolder
import com.example.librarysystem.data.model.ReadingListItem
import com.example.librarysystem.data.model.ReadingListItemRow
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class NewFolder(
    @SerialName("student_no") val studentNo: String,
    val name: String
)

@Serializable
private data class FolderName(val name: String)

@Serializable
private data class NewListItem(
    @SerialName("list_id") val listId: String,
    @SerialName("book_id") val bookId: String
)

@Serializable
private data class ItemStatus(
    @SerialName("reading_status") val readingStatus: String
)

@Serializable
private data class ItemNote(val note: String?)

@Serializable
private data class ItemListRef(@SerialName("list_id") val listId: String)

@Serializable
private data class BookLite(
    @SerialName("book_id") val bookId: String,
    val title: String,
    val author: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null
)

/**
 * Reading lists for the signed-in student.
 *
 * Access is enforced by RLS: `rl_own_all` and `rli_own_all` only allow rows where
 * `reading_list.student_no = current_student_no()`. There is no staff policy, so
 * library staff cannot read any of these rows even through the API — the privacy
 * requirement is a database rule, not a UI one.
 */
object ReadingListRepository {

    suspend fun myFolders(): List<ReadingListFolder> =
        supabase.from("reading_list")
            .select {
                order("created_at", Order.ASCENDING)
            }
            .decodeList<ReadingListFolder>()

    /** Folder list plus how many books sit in each one. */
    suspend fun myFoldersWithCounts(): List<Pair<ReadingListFolder, Int>> {
        val folders = myFolders()
        val items = supabase.from("reading_list_item")
            .select(columns = Columns.list("list_id"))
            .decodeList<ItemListRef>()
        val counts = items.groupingBy { it.listId }.eachCount()
        return folders.map { it to (counts[it.id] ?: 0) }
    }

    /**
     * `student_no` must be sent explicitly: the column is NOT NULL and the
     * `rl_own_all` policy checks `student_no = current_student_no()`, so an
     * insert without it is rejected (403, not a validation error).
     */
    suspend fun createFolder(name: String) {
        val me = AuthRepository.myStudentNo()
            ?: throw IllegalStateException("not_student")
        supabase.from("reading_list").insert(NewFolder(me, name.trim()))
    }

    suspend fun renameFolder(listId: String, name: String) {
        supabase.from("reading_list").update(FolderName(name.trim())) {
            filter { eq("list_id", listId) }
        }
    }

    /** Items are removed by the ON DELETE CASCADE on reading_list_item. */
    suspend fun deleteFolder(listId: String) {
        supabase.from("reading_list").delete {
            filter { eq("list_id", listId) }
        }
    }

    /** Entries in one folder, joined with title and author for display. */
    suspend fun itemsIn(listId: String): List<ReadingListItem> {
        val rows = supabase.from("reading_list_item")
            .select {
                filter { eq("list_id", listId) }
                order("added_at", Order.DESCENDING)
            }
            .decodeList<ReadingListItemRow>()
        if (rows.isEmpty()) return emptyList()

        val books = try {
            supabase.from("book")
                .select(columns = Columns.list("book_id", "title", "author", "cover_url")) {
                    filter { isIn("book_id", rows.map { it.bookId }.distinct()) }
                }
                .decodeList<BookLite>()
                .associateBy { it.bookId }
        } catch (_: Exception) {
            emptyMap()
        }

        return rows.map { row ->
            val book = books[row.bookId]
            ReadingListItem(
                bookId = row.bookId,
                title = book?.title ?: "Unknown title",
                author = book?.author,
                coverUrl = book?.coverUrl,
                status = row.readingStatus,
                note = row.note
            )
        }
    }

    /** Folder ids that already contain this book, for the "add to list" dialog. */
    suspend fun foldersContaining(bookId: String): Set<String> =
        supabase.from("reading_list_item")
            .select(columns = Columns.list("list_id")) {
                filter { eq("book_id", bookId) }
            }
            .decodeList<ItemListRef>()
            .map { it.listId }
            .toSet()

    suspend fun addBook(listId: String, bookId: String) {
        supabase.from("reading_list_item").insert(NewListItem(listId, bookId))
    }

    suspend fun setStatus(listId: String, bookId: String, status: String) {
        supabase.from("reading_list_item").update(ItemStatus(status)) {
            filter {
                eq("list_id", listId)
                eq("book_id", bookId)
            }
        }
    }

    suspend fun setNote(listId: String, bookId: String, note: String?) {
        supabase.from("reading_list_item").update(
            ItemNote(note?.trim()?.takeIf { it.isNotEmpty() })
        ) {
            filter {
                eq("list_id", listId)
                eq("book_id", bookId)
            }
        }
    }

    suspend fun removeBook(listId: String, bookId: String) {
        supabase.from("reading_list_item").delete {
            filter {
                eq("list_id", listId)
                eq("book_id", bookId)
            }
        }
    }
}
