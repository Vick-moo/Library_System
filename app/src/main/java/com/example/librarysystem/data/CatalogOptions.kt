package com.example.librarysystem.data

/**
 * Single source of truth for the category and language values a book may use.
 *
 * Staff pick from these lists when adding/editing a book, and the student filter
 * shows the same lists. The database enforces the same values with check
 * constraints, so the three layers can never drift apart.
 */
object CatalogOptions {
    val categories: List<String> = listOf(
        "Art & Design", "Biography", "Business", "Children", "Classics",
        "Comics & Manga", "Cooking", "Drama", "Education", "Fantasy",
        "Fiction", "Health", "History", "Horror", "Language",
        "Law & Politics", "Music", "Mystery", "Nature", "Philosophy",
        "Poetry", "Psychology", "Reference", "Religion", "Romance",
        "Science", "Science Fiction", "Self-Help", "Sports", "Technology",
        "Thriller", "Travel", "Young Adult"
    )
    val languages: List<String> = listOf("English", "Malay", "Chinese")
}
