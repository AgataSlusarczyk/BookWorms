package com.bookworms.server.copies.dto

import com.bookworms.server.books.BookSource
import com.bookworms.server.copies.Availability
import com.bookworms.server.copies.BookCopy
import java.time.Instant
import java.util.UUID

// One of my books, for My books and My copy.
data class CopyResponse(
	val id: UUID,
	val availability: Availability,
	val book: CopyBookResponse,
	// true = the owner typed this book in by hand, so the app can show Edit book.
	val canEditBook: Boolean,
	// The owner's own description, or null when they use the catalog's (book.description).
	val description: String?,
	// true = book.coverUrl is the owner's own photo of this copy, not the catalog's cover.
	val ownCover: Boolean,
	// The owner's groups that can see it ("Visible in" on My copy).
	val groupIds: List<UUID>,
	val createdAt: Instant,
	val updatedAt: Instant,
)

// The book the copy is of – what My books and the Edit book form show.
data class CopyBookResponse(
	val id: UUID,
	val isbn: String?,
	val title: String,
	val authors: String?,
	val publisher: String?,
	val publishedYear: Int?,
	val description: String?,
	// A path on this server, e.g. "/covers/9788308075197.jpg", or null when there's no cover.
	// The owner's own photo of the copy when there is one (see ownCover).
	val coverUrl: String?,
)

fun BookCopy.toResponse(groupIds: List<UUID>) = CopyResponse(
	id = id!!,
	availability = availability,
	book = CopyBookResponse(
		id = book.id!!,
		isbn = book.isbn,
		title = book.title,
		authors = book.authors,
		publisher = book.publisher,
		publishedYear = book.publishedYear?.toInt(),
		description = book.description,
		coverUrl = coverUrl ?: book.coverUrl,
	),
	canEditBook = book.source == BookSource.MANUAL && book.createdBy == ownerId,
	description = description,
	ownCover = coverUrl != null,
	groupIds = groupIds,
	createdAt = createdAt,
	updatedAt = updatedAt,
)
