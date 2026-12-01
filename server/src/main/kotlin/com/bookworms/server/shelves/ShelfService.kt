package com.bookworms.server.shelves

import com.bookworms.server.books.BookNotFoundException
import com.bookworms.server.books.BookRepository
import com.bookworms.server.books.dto.toSummaryResponse
import com.bookworms.server.common.ApiException
import com.bookworms.server.lists.BookList
import com.bookworms.server.lists.BookListItem
import com.bookworms.server.lists.BookListItemId
import com.bookworms.server.lists.BookListItemRepository
import com.bookworms.server.lists.BookListRepository
import com.bookworms.server.lists.ListType
import com.bookworms.server.lists.dto.ListBookResponse
import com.bookworms.server.loans.BookAvailabilityService
import com.bookworms.server.shelves.dto.MyShelfStateResponse
import com.bookworms.server.shelves.dto.ShelfBookResponse
import com.bookworms.server.shelves.dto.ShelfVisibilityResponse
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

// The user's shelves on My lists: the books they marked with a heart (Favorites) or a reading status
// (Want to read, Reading, Read). Only the user sees them – and their friends see Read, plus the shelves
// the user switched to "Visible to friends", without the books hidden from friends.
@Service
class ShelfService(
	private val statusRepository: UserBookStatusRepository,
	private val listRepository: BookListRepository,
	private val itemRepository: BookListItemRepository,
	private val bookRepository: BookRepository,
	private val availabilityService: BookAvailabilityService,
	private val visibilityRepository: ShelfFriendVisibilityRepository,
) {

	// Every book with a heart or a status – each once, with both. The app sorts them onto the shelves.
	@Transactional(readOnly = true)
	fun shelf(userId: UUID): List<ShelfBookResponse> {
		val statuses = statusRepository.findById_UserIdAndDeletedAtIsNull(userId).associateBy { it.id.bookId }
		val favorites = favoritesList(userId)?.let { itemRepository.findById_ListId(it.id!!) }.orEmpty()
			.associateBy { it.id.bookId }
		val bookIds = statuses.keys + favorites.keys
		val availability = availabilityService.forBooks(userId, bookIds)
		return bookRepository.findAllById(bookIds).map { book ->
			val status = statuses[book.id]
			val favorite = favorites[book.id]
			ShelfBookResponse(
				book = book.toSummaryResponse(),
				status = status?.status,
				statusChangedAt = status?.updatedAt,
				favorite = favorite != null,
				favoritedAt = favorite?.addedAt,
				hiddenFromFriends = status?.hiddenFromFriends ?: false,
				availability = availability[book.id],
			)
		}
	}

	// The heart and the status on Book details.
	@Transactional(readOnly = true)
	fun book(userId: UUID, bookId: UUID): MyShelfStateResponse {
		requireBook(bookId)
		return state(userId, bookId)
	}

	@Transactional
	fun setStatus(userId: UUID, bookId: UUID, status: ReadingStatus): MyShelfStateResponse {
		requireBook(bookId)
		val row = statusRepository.findByIdOrNull(UserBookId(userId, bookId))
		when {
			row == null -> statusRepository.save(UserBookStatus(UserBookId(userId, bookId), status))
			// The same status again changes nothing, so "added 5 days ago" stays right.
			row.deletedAt == null && row.status == status -> Unit
			else -> {
				row.status = status
				row.deletedAt = null
				row.updatedAt = Instant.now()
			}
		}
		return state(userId, bookId)
	}

	// Nothing to take back is fine too.
	@Transactional
	fun removeStatus(userId: UUID, bookId: UUID): MyShelfStateResponse {
		requireBook(bookId)
		currentStatus(userId, bookId)?.let {
			it.deletedAt = Instant.now()
			it.updatedAt = Instant.now()
		}
		return state(userId, bookId)
	}

	// "Hide from friends" for a book with a status. Without a status there's nothing to hide, and nothing changes.
	// updatedAt stays, so "added 5 days ago" stays right.
	@Transactional
	fun setHiddenFromFriends(userId: UUID, bookId: UUID, hidden: Boolean): MyShelfStateResponse {
		requireBook(bookId)
		currentStatus(userId, bookId)?.hiddenFromFriends = hidden
		return state(userId, bookId)
	}

	@Transactional(readOnly = true)
	fun visibility(userId: UUID): ShelfVisibilityResponse =
		ShelfVisibilityResponse(visibleToFriends = SharedShelf.entries.filter { it in visibilityRepository.sharedShelves(userId) })

	// Switching it on twice, or off when it's off, is fine too.
	@Transactional
	fun setVisibility(userId: UUID, shelf: SharedShelf, visible: Boolean): ShelfVisibilityResponse {
		val id = ShelfFriendVisibilityId(userId, shelf)
		val exists = visibilityRepository.existsById(id)
		if (visible && !exists) visibilityRepository.save(ShelfFriendVisibility(id))
		if (!visible && exists) visibilityRepository.deleteById(id)
		return visibility(userId)
	}

	// --- On a friend's profile. The caller checks first that they're friends (see FriendProfileService). ---

	// Read: the friend's read books, the newest first, without the hidden ones. Always visible.
	@Transactional(readOnly = true)
	fun friendsRead(viewerId: UUID, friendId: UUID): List<ListBookResponse> =
		withBooks(viewerId, statusEntries(friendId, ReadingStatus.READ))

	// The shelves the friend shows, each with how many books friends see on it.
	@Transactional(readOnly = true)
	fun friendsShelves(friendId: UUID): Map<SharedShelf, Int> {
		val shared = visibilityRepository.sharedShelves(friendId)
		return SharedShelf.entries.filter { it in shared }.associateWith { entries(friendId, it).size }
	}

	// One of those shelves opened. A private one looks like one that doesn't exist.
	@Transactional(readOnly = true)
	fun friendsShelf(viewerId: UUID, friendId: UUID, shelf: SharedShelf): List<ListBookResponse> {
		if (shelf !in visibilityRepository.sharedShelves(friendId)) throw ShelfNotFoundException()
		return withBooks(viewerId, entries(friendId, shelf))
	}

	// The book ids on a shelf, each with when it got there – the newest first. Hidden books are left out.
	private fun entries(ownerId: UUID, shelf: SharedShelf): List<Pair<UUID, Instant>> = when (shelf) {
		SharedShelf.TO_READ -> statusEntries(ownerId, ReadingStatus.TO_READ)
		SharedShelf.READING -> statusEntries(ownerId, ReadingStatus.READING)
		SharedShelf.FAVORITES -> {
			val hidden = statusRepository.findById_UserIdAndDeletedAtIsNull(ownerId)
				.filter { it.hiddenFromFriends }
				.map { it.id.bookId }
				.toSet()
			favoritesList(ownerId)?.let { itemRepository.findById_ListId(it.id!!) }.orEmpty()
				.filter { it.id.bookId !in hidden }
				.sortedByDescending { it.addedAt }
				.map { it.id.bookId to it.addedAt }
		}
	}

	private fun statusEntries(ownerId: UUID, status: ReadingStatus): List<Pair<UUID, Instant>> =
		statusRepository.findById_UserIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(ownerId, status)
			.filter { !it.hiddenFromFriends }
			.map { it.id.bookId to it.updatedAt }

	// The books in the same order, with the tags for the one looking.
	private fun withBooks(viewerId: UUID, entries: List<Pair<UUID, Instant>>): List<ListBookResponse> {
		val ids = entries.map { it.first }
		val books = bookRepository.findAllById(ids).associateBy { it.id!! }
		val availability = availabilityService.forBooks(viewerId, ids)
		return entries.mapNotNull { (bookId, addedAt) ->
			val book = books[bookId] ?: return@mapNotNull null
			ListBookResponse(book = book.toSummaryResponse(), addedAt = addedAt, availability = availability[bookId])
		}
	}

	// Tapping the heart twice is fine – the book is on Favorites once.
	@Transactional
	fun addFavorite(userId: UUID, bookId: UUID): MyShelfStateResponse {
		requireBook(bookId)
		// Made the first time it's needed.
		val list = favoritesList(userId) ?: listRepository.save(BookList(userId, FAVORITES_NAME, ListType.FAVORITES))
		val itemId = BookListItemId(list.id!!, bookId)
		if (!itemRepository.existsById(itemId)) {
			itemRepository.save(BookListItem(itemId, position = itemRepository.lastPosition(list.id!!) + 1))
			list.updatedAt = Instant.now()
		}
		return state(userId, bookId)
	}

	@Transactional
	fun removeFavorite(userId: UUID, bookId: UUID): MyShelfStateResponse {
		requireBook(bookId)
		favoritesList(userId)?.let { list ->
			itemRepository.findByIdOrNull(BookListItemId(list.id!!, bookId))?.let {
				itemRepository.delete(it)
				list.updatedAt = Instant.now()
			}
		}
		return state(userId, bookId)
	}

	// The heart, the status and "Hide from friends" of one book, as they are now.
	private fun state(userId: UUID, bookId: UUID): MyShelfStateResponse {
		val status = currentStatus(userId, bookId)
		return MyShelfStateResponse(
			status = status?.status,
			favorite = isFavorite(userId, bookId),
			hiddenFromFriends = status?.hiddenFromFriends ?: false,
		)
	}

	private fun favoritesList(userId: UUID): BookList? = listRepository.findByOwnerIdAndType(userId, ListType.FAVORITES)

	private fun isFavorite(userId: UUID, bookId: UUID): Boolean =
		favoritesList(userId)?.let { itemRepository.existsById(BookListItemId(it.id!!, bookId)) } ?: false

	private fun currentStatus(userId: UUID, bookId: UUID): UserBookStatus? =
		statusRepository.findByIdOrNull(UserBookId(userId, bookId))?.takeIf { it.deletedAt == null }

	private fun requireBook(bookId: UUID) {
		if (!bookRepository.existsById(bookId)) throw BookNotFoundException()
	}

	private companion object {
		// The app shows its own, translated name – this one is only in the database.
		const val FAVORITES_NAME = "Favorites"
	}
}

class ShelfNotFoundException :
	ApiException(HttpStatus.NOT_FOUND, "SHELF_NOT_FOUND", "This shelf isn't shown to friends")
