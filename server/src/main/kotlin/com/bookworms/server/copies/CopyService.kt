package com.bookworms.server.copies

import com.bookworms.server.books.Book
import com.bookworms.server.books.BookRepository
import com.bookworms.server.books.BookSource
import com.bookworms.server.common.ApiException
import com.bookworms.server.copies.dto.AddCopyRequest
import com.bookworms.server.copies.dto.CopyResponse
import com.bookworms.server.copies.dto.EditBookRequest
import com.bookworms.server.copies.dto.toResponse
import com.bookworms.server.groups.GroupMemberRepository
import com.bookworms.server.loans.BorrowRequestRepository
import com.bookworms.server.loans.BorrowingRepository
import com.bookworms.server.loans.BorrowingStatus
import com.bookworms.server.loans.QueueRepository
import com.bookworms.server.loans.RequestStatus
import com.bookworms.server.notifications.NotificationService
import com.bookworms.server.notifications.NotificationType
import com.bookworms.server.users.PhotoFiles
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.io.InputStream
import java.time.Instant
import java.util.UUID

// The user's own books: add, list, change, remove. Only the owner can touch a copy.
@Service
class CopyService(
	private val copyRepository: BookCopyRepository,
	private val bookRepository: BookRepository,
	private val borrowingRepository: BorrowingRepository,
	private val requestRepository: BorrowRequestRepository,
	private val queueRepository: QueueRepository,
	private val visibilityRepository: CopyGroupVisibilityRepository,
	private val memberRepository: GroupMemberRepository,
	private val notificationService: NotificationService,
	private val photoFiles: PhotoFiles,
) {

	@Transactional(readOnly = true)
	fun myCopies(ownerId: UUID): List<CopyResponse> =
		describe(copyRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(ownerId))

	// A book with this ISBN already in the catalog gets the new copy, so copies of one book stay together.
	// Otherwise (or without an ISBN) the book is added to the catalog first, as typed in by this user.
	// A second copy of a book the user already has needs addAnother – it's more often a mistake than a real second copy.
	@Transactional
	fun addCopy(ownerId: UUID, request: AddCopyRequest): CopyResponse {
		val isbn = request.isbn?.let { toIsbn13(it) }
		if (!request.addAnother && ownsBook(ownerId, isbn, request.title.trim(), request.authors.trim())) {
			throw ApiException(HttpStatus.CONFLICT, "ALREADY_OWNED", "You already have this book")
		}
		val book = isbn?.let { bookRepository.findByIsbn(it) }
			?: bookRepository.save(
				Book(
					source = BookSource.MANUAL,
					title = request.title.trim(),
					authors = request.authors.trim(),
					isbn = isbn,
					publisher = request.publisher?.trim()?.ifEmpty { null },
					publishedYear = request.publishedYear?.toShort(),
					description = request.description?.trim()?.ifEmpty { null },
					createdBy = ownerId,
				),
			)
		// Flushed now, because the next query is plain SQL and needs the copy's row to be in the database already.
		val copy = copyRepository.saveAndFlush(BookCopy(book = book, ownerId = ownerId))
		copyRepository.showInAllOwnersGroups(copy.id!!, ownerId)
		return describe(copy)
	}

	@Transactional
	fun changeAvailability(ownerId: UUID, copyId: UUID, availability: Availability): CopyResponse {
		val copy = myCopy(ownerId, copyId)
		copy.availability = availability
		if (availability == Availability.AVAILABLE &&
			!borrowingRepository.existsByCopyIdAndStatusNot(copyId, BorrowingStatus.RETURNED)
		) {
			notificationService.releaseQueue(copyId)
		}
		return describe(copy)
	}

	// The groups that see the copy from now on. Taking a group away doesn't touch loans or requests already made.
	@Transactional
	fun changeGroups(ownerId: UUID, copyId: UUID, groupIds: Set<UUID>): CopyResponse {
		val copy = myCopy(ownerId, copyId)
		val myGroups = memberRepository.findById_UserIdOrderByJoinedAtAsc(ownerId).map { it.id.groupId }.toSet()
		if (!myGroups.containsAll(groupIds)) {
			throw ApiException(HttpStatus.BAD_REQUEST, "NOT_GROUP_MEMBER", "You can only show your books in your own groups")
		}
		visibilityRepository.deleteById_CopyId(copyId)
		// Flushed first, so the old rows are gone before the same ones are added again.
		visibilityRepository.flush()
		visibilityRepository.saveAll(groupIds.map { CopyGroupVisibility(CopyGroupVisibilityId(copyId, it)) })
		// The visibility rows aren't the copy's, so updatedAt is moved by hand – phones need to see the change.
		copy.updatedAt = Instant.now()
		return describe(copy)
	}

	// Only a book this user typed in by hand – a catalog book is shared, so changing it would change it for everyone.
	@Transactional
	fun editBook(ownerId: UUID, copyId: UUID, request: EditBookRequest): CopyResponse {
		val copy = myCopy(ownerId, copyId)
		val book = copy.book
		if (book.source != BookSource.MANUAL || book.createdBy != ownerId) {
			throw ApiException(HttpStatus.FORBIDDEN, "BOOK_NOT_EDITABLE", "Only books you added by hand can be edited")
		}
		book.title = request.title.trim()
		book.authors = request.authors.trim()
		book.publisher = request.publisher?.trim()?.ifEmpty { null }
		book.publishedYear = request.publishedYear?.toShort()
		book.description = request.description?.trim()?.ifEmpty { null }
		// The book's row isn't the copy's, so the copy's updatedAt is moved by hand – phones need to see the change.
		copy.updatedAt = Instant.now()
		return describe(copy)
	}

	// The owner's own description – any book, also one from the catalog, because it doesn't change the book for others.
	// Blank = back to the catalog's description.
	@Transactional
	fun changeDescription(ownerId: UUID, copyId: UUID, description: String?): CopyResponse {
		val copy = myCopy(ownerId, copyId)
		copy.description = description?.trim()?.ifEmpty { null }
		return describe(copy)
	}

	// The owner's own photo of the cover replaces the catalog's on this copy only. An older own photo is removed.
	// A book with no cover from the catalog (e.g. a new edition typed in by hand) takes the newest such photo as its
	// own cover, so new copies, Browse and Book details show it too. A cover from the catalog is never replaced.
	@Transactional
	fun changeCover(ownerId: UUID, copyId: UUID, photo: InputStream): CopyResponse {
		val copy = myCopy(ownerId, copyId)
		val old = copy.coverUrl
		val path = photoFiles.save(photo)
		copy.coverUrl = path
		photoFiles.delete(old)

		val book = copy.book
		val bookCover = book.coverUrl
		if (bookCover == null || bookCover.startsWith(PHOTOS_PATH)) {
			// The book gets its own file, so it stays when this copy's photo is changed or removed.
			book.coverUrl = photoFiles.duplicate(path)
			photoFiles.delete(bookCover)
		}
		return describe(copy)
	}

	// Back to the catalog's cover.
	@Transactional
	fun removeCover(ownerId: UUID, copyId: UUID): CopyResponse {
		val copy = myCopy(ownerId, copyId)
		photoFiles.delete(copy.coverUrl)
		copy.coverUrl = null
		return describe(copy)
	}

	// The row stays with deletedAt set, so phones can learn the book is gone.
	// A lent-out book can't be removed – someone has it, and it has to come back first.
	// Requests still waiting for it are rejected, so the people who asked aren't left waiting forever – and they're told.
	@Transactional
	fun removeCopy(ownerId: UUID, copyId: UUID) {
		val copy = myCopy(ownerId, copyId)
		if (borrowingRepository.existsByCopyIdAndStatusNot(copyId, BorrowingStatus.RETURNED)) {
			throw ApiException(HttpStatus.CONFLICT, "COPY_LENT", "This book is lent out right now")
		}
		copy.deletedAt = Instant.now()
		requestRepository.findByCopyIdAndStatus(copyId, RequestStatus.PENDING)
			.forEach {
				it.status = RequestStatus.REJECTED
				notificationService.notify(it.requesterId, NotificationType.REQUEST_REJECTED, it.id!!)
			}
		// The book is gone, so the people waiting are just taken off the queue – there's nothing to tell them it's back.
		queueRepository.deleteById_CopyId(copyId)
	}

	// Someone else's copy that this user can see – it's in one of their groups. Used for asking and for the queue.
	// A copy they can't see answers the same as a missing one.
	@Transactional(readOnly = true)
	fun othersCopy(userId: UUID, copyId: UUID): BookCopy {
		val copy = copyRepository.findWithBookById(copyId)
		if (copy == null || copy.deletedAt != null ||
			(copy.ownerId != userId && !copyRepository.isVisibleTo(copyId, userId))
		) {
			throw ApiException(HttpStatus.NOT_FOUND, "COPY_NOT_FOUND", "Copy not found")
		}
		if (copy.ownerId == userId) {
			throw ApiException(HttpStatus.BAD_REQUEST, "OWN_COPY", "This is your own book")
		}
		return copy
	}

	private fun ownsBook(ownerId: UUID, isbn: String?, title: String, authors: String): Boolean =
		if (isbn != null) {
			copyRepository.existsByOwnerIdAndBook_IsbnAndDeletedAtIsNull(ownerId, isbn)
		} else {
			copyRepository.existsByOwnerIdAndBook_IsbnIsNullAndBook_TitleIgnoreCaseAndBook_AuthorsIgnoreCaseAndDeletedAtIsNull(
				ownerId, title, authors,
			)
		}

	// Copies for the app, each with the groups that see it – one query for all of them.
	private fun describe(copies: List<BookCopy>): List<CopyResponse> {
		val groupsOf = visibilityRepository.findById_CopyIdIn(copies.map { it.id!! })
			.groupBy({ it.id.copyId }, { it.id.groupId })
		return copies.map { it.toResponse(groupsOf[it.id].orEmpty()) }
	}

	private fun describe(copy: BookCopy): CopyResponse = describe(listOf(copy)).single()

	// Someone else's copy answers the same as a missing one, so nobody can guess other people's copies.
	private fun myCopy(ownerId: UUID, copyId: UUID): BookCopy {
		val copy = copyRepository.findWithBookById(copyId)
		if (copy == null || copy.deletedAt != null || copy.ownerId != ownerId) {
			throw ApiException(HttpStatus.NOT_FOUND, "COPY_NOT_FOUND", "Copy not found")
		}
		return copy
	}
}

// Covers made from someone's photo live with the other photos, e.g. "/photos/<file>.jpg" – catalog covers don't.
private const val PHOTOS_PATH = "/photos/"

// The catalog keeps ISBN-13 without dashes. An old ISBN-10 is turned into its ISBN-13 (978 in front, new check digit).
// Empty = no ISBN. Anything else that isn't an ISBN is an error.
internal fun toIsbn13(text: String): String? {
	val isbn = text.filter { it.isDigit() || it == 'X' || it == 'x' }.uppercase()
	return when {
		isbn.isEmpty() -> null
		isbn.length == 13 && isbn.all { it.isDigit() } -> isbn
		isbn.length == 10 && isbn.take(9).all { it.isDigit() } -> {
			val first12 = "978" + isbn.take(9)
			val sum = first12.mapIndexed { i, c -> (c - '0') * if (i % 2 == 0) 1 else 3 }.sum()
			first12 + (10 - sum % 10) % 10
		}
		else -> throw ApiException(HttpStatus.BAD_REQUEST, "INVALID_ISBN", "ISBN must have 10 or 13 digits")
	}
}
