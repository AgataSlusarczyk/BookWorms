package com.bookworms.server.copies

import com.bookworms.server.books.Book
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.time.Instant
import java.util.UUID

// One physical book someone owns – "Agata has Solaris". The book itself (title, author) is in the catalog.
@Entity
@Table(name = "book_copies")
class BookCopy(
	@field:ManyToOne(fetch = FetchType.LAZY, optional = false)
	@field:JoinColumn(name = "book_id")
	var book: Book,
	var ownerId: UUID,
) {
	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	var id: UUID? = null

	// Set only by the owner. "Lent out" isn't kept here – it comes from the loans.
	@Enumerated(EnumType.STRING)
	var availability: Availability = Availability.AVAILABLE

	// The owner's own description, used instead of the catalog's. Only the owner sees it. null = the catalog's one.
	@field:Column(columnDefinition = "text")
	var description: String? = null

	// The owner's own photo of the cover, e.g. "/photos/<file>.jpg", used instead of the catalog's.
	// null = the catalog book's cover. The catalog stays the same for everyone else's copies.
	var coverUrl: String? = null

	// Goes up on every save. If two changes clash, the second one fails instead of overwriting the first.
	@Version
	var version: Int = 0

	val createdAt: Instant = Instant.now()

	// The phone will ask for "what changed since…", so every change moves this.
	var updatedAt: Instant = Instant.now()

	// Removing a copy only sets this. The row stays, so phones can learn it's gone.
	var deletedAt: Instant? = null

	@PreUpdate
	fun touch() {
		updatedAt = Instant.now()
	}
}

enum class Availability { AVAILABLE, UNAVAILABLE, LOST }
