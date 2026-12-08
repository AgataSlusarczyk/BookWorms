package com.bookworms.server.export.dto

import com.bookworms.server.copies.Availability
import com.bookworms.server.groups.GroupRole
import com.bookworms.server.lists.ListType
import com.bookworms.server.lists.ListVisibility
import com.bookworms.server.loans.BorrowingStatus
import com.bookworms.server.loans.RequestStatus
import com.bookworms.server.shelves.ReadingStatus
import com.fasterxml.jackson.annotation.JsonPropertyOrder
import java.time.Instant
import java.util.UUID

// Everything that belongs to one user, for Export data (GET /me/export?format=json).
// Made only for the export – never the entities themselves, so the password hash or other inner fields can't slip in.
// Other people show up only with their name (and username for friends), never with their email.
@JsonPropertyOrder("format", "version", "exportedAt", "profile")
data class UserExport(
	val exportedAt: Instant,
	val profile: ExportProfile,
	// Copies the user owns. Removed ones are left out.
	val copies: List<ExportCopy>,
	// Want to read, Reading, Read, Abandoned.
	val shelf: List<ExportShelfEntry>,
	// Favorites and the user's own lists.
	val lists: List<ExportList>,
	val reviews: List<ExportReview>,
	// Both ways: books the user lent and books they borrowed, the returned ones too.
	val loans: List<ExportLoan>,
	// Requests the user sent to borrow someone's book.
	val borrowRequests: List<ExportBorrowRequest>,
	val groups: List<ExportGroup>,
	val friends: List<ExportPerson>,
) {
	// Lets a program that reads the file tell what it is, and which shape it has.
	val format: String = FORMAT
	val version: Int = VERSION

	companion object {
		const val FORMAT = "bookworms-export"
		// Goes up when the shape changes in a way an older reader wouldn't understand.
		const val VERSION = 1
	}
}

data class ExportProfile(
	val name: String,
	val username: String,
	val email: String,
	val createdAt: Instant,
)

// A book from the catalog. The id is the same in every part of the file, so a program can match them up.
data class ExportBook(
	val id: UUID,
	val title: String,
	val authors: String?,
	val isbn: String?,
	val publisher: String?,
	val publishedYear: Short?,
)

data class ExportCopy(
	val book: ExportBook,
	val availability: Availability,
	// The owner's own description, or null when they use the catalog's.
	val description: String?,
	// Names of the groups where the copy can be seen.
	val visibleInGroups: List<String>,
	val addedAt: Instant,
)

data class ExportShelfEntry(
	val book: ExportBook,
	val status: ReadingStatus,
	val changedAt: Instant,
)

data class ExportList(
	val name: String,
	val description: String?,
	val type: ListType,
	val visibility: ListVisibility,
	val createdAt: Instant,
	// In the list's order.
	val books: List<ExportListBook>,
)

data class ExportListBook(
	val book: ExportBook,
	val position: Int,
	val note: String?,
	val addedAt: Instant,
)

data class ExportReview(
	val book: ExportBook,
	// 1–5, with halves, e.g. 4.5. null = only a comment, no stars.
	val stars: Double?,
	val content: String?,
	val hasSpoilers: Boolean,
	// An admin hid it. It's still the user's, so it's in the file.
	val hidden: Boolean,
	val createdAt: Instant,
	val updatedAt: Instant,
)

// LENDER = the user's book went to someone else. BORROWER = the user has someone else's book.
enum class LoanRole { LENDER, BORROWER }

data class ExportLoan(
	val role: LoanRole,
	val book: ExportBook,
	// The other side's name: the borrower for LENDER, the owner for BORROWER.
	val otherPerson: String,
	val status: BorrowingStatus,
	val borrowedAt: Instant,
	val dueDate: Instant,
	val returnedAt: Instant?,
)

data class ExportBorrowRequest(
	val book: ExportBook,
	val owner: String,
	val status: RequestStatus,
	val createdAt: Instant,
)

data class ExportGroup(
	val name: String,
	val role: GroupRole,
	val joinedAt: Instant,
)

data class ExportPerson(
	val name: String,
	val username: String,
)
