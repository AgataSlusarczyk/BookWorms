package com.bookworms.server.export

import com.bookworms.server.books.Book
import com.bookworms.server.books.BookRepository
import com.bookworms.server.common.ApiException
import com.bookworms.server.copies.BookCopyRepository
import com.bookworms.server.copies.CopyGroupVisibilityRepository
import com.bookworms.server.export.dto.ExportBook
import com.bookworms.server.export.dto.ExportBorrowRequest
import com.bookworms.server.export.dto.ExportCopy
import com.bookworms.server.export.dto.ExportGroup
import com.bookworms.server.export.dto.ExportList
import com.bookworms.server.export.dto.ExportListBook
import com.bookworms.server.export.dto.ExportLoan
import com.bookworms.server.export.dto.ExportPerson
import com.bookworms.server.export.dto.ExportProfile
import com.bookworms.server.export.dto.ExportReview
import com.bookworms.server.export.dto.ExportShelfEntry
import com.bookworms.server.export.dto.LoanRole
import com.bookworms.server.export.dto.UserExport
import com.bookworms.server.friends.FriendshipRepository
import com.bookworms.server.friends.FriendshipStatus
import com.bookworms.server.groups.GroupMemberRepository
import com.bookworms.server.groups.GroupRepository
import com.bookworms.server.lists.BookListItemRepository
import com.bookworms.server.lists.BookListRepository
import com.bookworms.server.lists.ListType
import com.bookworms.server.loans.BorrowRequestRepository
import com.bookworms.server.loans.Borrowing
import com.bookworms.server.loans.BorrowingRepository
import com.bookworms.server.reviews.BookReviewRepository
import com.bookworms.server.shelves.UserBookStatusRepository
import com.bookworms.server.users.UserRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

// Export data on Profile: everything that belongs to the user, as one file they keep.
@Service
class ExportService(
	private val userRepository: UserRepository,
	private val bookRepository: BookRepository,
	private val copyRepository: BookCopyRepository,
	private val visibilityRepository: CopyGroupVisibilityRepository,
	private val statusRepository: UserBookStatusRepository,
	private val listRepository: BookListRepository,
	private val itemRepository: BookListItemRepository,
	private val reviewRepository: BookReviewRepository,
	private val borrowingRepository: BorrowingRepository,
	private val requestRepository: BorrowRequestRepository,
	private val memberRepository: GroupMemberRepository,
	private val groupRepository: GroupRepository,
	private val friendshipRepository: FriendshipRepository,
) {

	// One read-only transaction, so all parts of the file show the same moment.
	@Transactional(readOnly = true)
	fun export(userId: UUID): UserExport {
		val user = userRepository.findByIdOrNull(userId)
			?: throw ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "User no longer exists")

		val memberships = memberRepository.findById_UserIdOrderByJoinedAtAsc(userId)
		val copies = copyRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId).reversed()
		val visibility = visibilityRepository.findById_CopyIdIn(copies.map { it.id!! })
		// The copies' groups are the user's groups, except for a group they've just left – asked for together.
		val groupNames = groupRepository.findAllById(memberships.map { it.id.groupId } + visibility.map { it.id.groupId })
			.associate { it.id!! to it.name }
		val groupsOfCopy = visibility.groupBy({ it.id.copyId }, { groupNames[it.id.groupId] })

		val statuses = statusRepository.findById_UserIdAndDeletedAtIsNull(userId).sortedBy { it.updatedAt }
		val lists = listRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtAsc(userId)
		val items = itemRepository.findById_ListIdIn(lists.map { it.id!! }).groupBy { it.id.listId }
		val reviews = reviewRepository.findByUserIdOrderByCreatedAtAsc(userId)

		val lent = borrowingRepository.findByCopyOwnerIdOrderByCreatedAtAsc(userId)
		val borrowed = borrowingRepository.findByBorrowerIdOrderByCreatedAtAsc(userId)
		val requests = requestRepository.findByRequesterIdOrderByCreatedAtAsc(userId)

		val friendIds = friendshipRepository.findAllForUserWithStatus(userId, FriendshipStatus.ACCEPTED)
			.map { if (it.requesterId == userId) it.addresseeId else it.requesterId }
		// Everyone else in the file, in one query: borrowers, owners and friends.
		val people = userRepository.findAllById(
			lent.map { it.borrowerId } + borrowed.map { it.copy.ownerId } + requests.map { it.copy.ownerId } + friendIds,
		).associateBy { it.id!! }
		fun nameOf(id: UUID) = people[id]?.name.orEmpty()

		// Copies and loans bring their books along; the rest only has the ids.
		val books = bookRepository.findAllById(
			statuses.map { it.id.bookId } + items.values.flatten().map { it.id.bookId } + reviews.map { it.bookId },
		).associate { it.id!! to it.toExport() }

		return UserExport(
			exportedAt = Instant.now(),
			profile = ExportProfile(user.name, user.username, user.email, user.createdAt),
			copies = copies.map { copy ->
				ExportCopy(
					book = copy.book.toExport(),
					availability = copy.availability,
					description = copy.description,
					visibleInGroups = groupsOfCopy[copy.id].orEmpty().filterNotNull().sorted(),
					addedAt = copy.createdAt,
				)
			},
			shelf = statuses.mapNotNull { status ->
				books[status.id.bookId]?.let { ExportShelfEntry(it, status.status, status.updatedAt) }
			},
			lists = lists.map { list ->
				ExportList(
					name = list.name,
					description = list.description,
					type = list.type,
					visibility = list.visibility,
					createdAt = list.createdAt,
					books = items[list.id].orEmpty().sortedBy { it.position }.mapNotNull { item ->
						books[item.id.bookId]?.let { ExportListBook(it, item.position, item.note, item.addedAt) }
					},
				)
			},
			reviews = reviews.mapNotNull { review ->
				books[review.bookId]?.let {
					ExportReview(
						book = it,
						stars = review.rating?.let { it / 2.0 },
						content = review.content,
						hasSpoilers = review.hasSpoilers,
						hidden = review.isHidden,
						createdAt = review.createdAt,
						updatedAt = review.updatedAt,
					)
				}
			},
			loans = (lent.map { it.toExport(LoanRole.LENDER, nameOf(it.borrowerId)) } +
				borrowed.map { it.toExport(LoanRole.BORROWER, nameOf(it.copy.ownerId)) })
				.sortedBy { it.borrowedAt },
			borrowRequests = requests.map {
				ExportBorrowRequest(it.copy.book.toExport(), nameOf(it.copy.ownerId), it.status, it.createdAt)
			},
			groups = memberships.mapNotNull { member ->
				groupNames[member.id.groupId]?.let { ExportGroup(it, member.groupRole, member.joinedAt) }
			},
			friends = friendIds.mapNotNull { people[it] }
				.map { ExportPerson(it.name, it.username) }
				.sortedBy { it.name.lowercase() },
		)
	}

	// The same data as a table for Excel or Google Sheets: one row for each book the user has anything to do with.
	@Transactional(readOnly = true)
	fun exportCsv(userId: UUID): String = toCsv(export(userId))

	internal fun toCsv(export: UserExport): String {
		val copies = export.copies.groupBy { it.book.id }
		val statuses = export.shelf.associateBy { it.book.id }
		val reviews = export.reviews.associateBy { it.book.id }
		val favorites = export.lists.filter { it.type == ListType.FAVORITES }.flatMap { it.books }.associateBy { it.book.id }
		val customLists = export.lists.filter { it.type == ListType.CUSTOM }
			.flatMap { list -> list.books.map { it.book.id to list.name } }
			.groupBy({ it.first }, { it.second })
		val listAdds = export.lists.flatMap { it.books }.groupBy { it.book.id }

		val books = (export.copies.map { it.book } + export.shelf.map { it.book } +
			export.lists.flatMap { list -> list.books.map { it.book } } + export.reviews.map { it.book })
			.distinctBy { it.id }
			.sortedWith(compareBy({ it.title.lowercase() }, { it.authors.orEmpty().lowercase() }))

		val rows = books.map { book ->
			val myCopies = copies[book.id].orEmpty()
			val review = reviews[book.id]
			// The first time the book showed up anywhere in the user's things.
			val firstAdded = listOfNotNull(
				myCopies.minOfOrNull { it.addedAt },
				statuses[book.id]?.changedAt,
				listAdds[book.id]?.minOf { it.addedAt },
				review?.createdAt,
			).minOrNull()
			listOf(
				book.title,
				book.authors,
				book.isbn,
				book.publisher,
				book.publishedYear?.toString(),
				statuses[book.id]?.status?.name,
				if (favorites.containsKey(book.id)) "yes" else "no",
				review?.stars?.let(::stars),
				review?.content,
				myCopies.size.toString(),
				myCopies.map { it.availability.name }.distinct().joinToString("; "),
				customLists[book.id].orEmpty().sorted().joinToString("; "),
				firstAdded?.atOffset(ZoneOffset.UTC)?.toLocalDate()?.toString(),
			)
		}
		return Csv.write(CSV_HEADER, rows)
	}

	// 4.0 → "4", 4.5 → "4.5".
	private fun stars(value: Double): String =
		if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

	private fun Book.toExport() = ExportBook(id!!, title, authors, isbn, publisher, publishedYear)

	private fun Borrowing.toExport(role: LoanRole, otherPerson: String) = ExportLoan(
		role = role,
		book = copy.book.toExport(),
		otherPerson = otherPerson,
		status = status,
		borrowedAt = createdAt,
		dueDate = dueDate,
		returnedAt = returnConfirmedByOwnerAt,
	)

	companion object {
		val CSV_HEADER = listOf(
			"title", "authors", "isbn", "publisher", "published_year", "shelf_status", "favorite", "my_rating",
			"my_review", "owned_copies", "availability", "lists", "date_added",
		)
	}
}
