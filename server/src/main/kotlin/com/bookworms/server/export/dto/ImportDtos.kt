package com.bookworms.server.export.dto

import com.bookworms.server.copies.Availability
import com.bookworms.server.lists.ListType
import com.bookworms.server.shelves.ReadingStatus
import java.time.Instant

// A file from Export data (JSON), read back by Import data. Only the parts that belong to the user alone are read:
// loans, requests, groups and friends need other people, so they're left out even when the file has them.
// Everything is optional here, so a file with a part missing still works – the service checks what it needs.
data class ImportFile(
	val format: String? = null,
	val version: Int? = null,
	val copies: List<ImportCopy> = emptyList(),
	val shelf: List<ImportShelfEntry> = emptyList(),
	val lists: List<ImportList> = emptyList(),
	val reviews: List<ImportReview> = emptyList(),
)

// The id is the one from the server the file came from – here it only tells which entries are the same book.
data class ImportBook(
	val id: String? = null,
	val title: String? = null,
	val authors: String? = null,
	val isbn: String? = null,
	val publisher: String? = null,
	val publishedYear: Int? = null,
)

data class ImportCopy(
	val book: ImportBook,
	val availability: Availability = Availability.AVAILABLE,
	val description: String? = null,
	val visibleInGroups: List<String> = emptyList(),
)

data class ImportShelfEntry(
	val book: ImportBook,
	val status: ReadingStatus,
	val changedAt: Instant? = null,
)

data class ImportList(
	val name: String? = null,
	val description: String? = null,
	val type: ListType = ListType.CUSTOM,
	val books: List<ImportListBook> = emptyList(),
)

data class ImportListBook(
	val book: ImportBook,
	val position: Int = 0,
	val note: String? = null,
)

data class ImportReview(
	val book: ImportBook,
	// null = only a comment, no stars.
	val stars: Double? = null,
	val content: String? = null,
	val hasSpoilers: Boolean = false,
	val hidden: Boolean = false,
	val updatedAt: Instant? = null,
)

// What Import data did, for the message in the app.
data class ImportResult(
	val copiesAdded: Int,
	val shelfChanged: Int,
	val listsCreated: Int,
	val listBooksAdded: Int,
	val reviewsSaved: Int,
	// Already in the account (or newer there), so nothing changed. Importing the same file twice gives only these.
	val alreadyThere: Int,
	// Couldn't be used: no title, a broken ISBN, a text over the limit, or a review an admin had hidden.
	val skipped: Int,
) {
	val added: Int get() = copiesAdded + shelfChanged + listsCreated + listBooksAdded + reviewsSaved
}
