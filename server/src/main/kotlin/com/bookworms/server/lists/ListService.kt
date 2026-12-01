package com.bookworms.server.lists

import com.bookworms.server.books.BookNotFoundException
import com.bookworms.server.books.BookRepository
import com.bookworms.server.books.dto.toSummaryResponse
import com.bookworms.server.common.ApiException
import com.bookworms.server.lists.dto.ListBookResponse
import com.bookworms.server.lists.dto.ListDetailsResponse
import com.bookworms.server.lists.dto.ListRequest
import com.bookworms.server.lists.dto.ListSummaryResponse
import com.bookworms.server.loans.BookAvailabilityService
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

// The lists the user makes themselves on My lists ("Custom lists"). Only the user sees them,
// and their friends too once a list is switched to "Visible to friends".
// Favorites is a list too, but it has its own tab and is changed with the heart – see ShelfService.
@Service
class ListService(
	private val listRepository: BookListRepository,
	private val itemRepository: BookListItemRepository,
	private val bookRepository: BookRepository,
	private val availabilityService: BookAvailabilityService,
) {

	// With bookId: also says which lists have that book – for "Add to list" on Book details.
	@Transactional(readOnly = true)
	fun lists(userId: UUID, bookId: UUID? = null): List<ListSummaryResponse> {
		val lists = listRepository.findByOwnerIdAndTypeAndDeletedAtIsNullOrderByCreatedAtDesc(userId, ListType.CUSTOM)
		val items = itemRepository.findById_ListIdIn(lists.map { it.id!! })
		val counts = items.groupingBy { it.id.listId }.eachCount()
		val withBook = items.filter { it.id.bookId == bookId }.map { it.id.listId }.toSet()
		return lists.map { list ->
			list.toSummary(counts[list.id] ?: 0).copy(containsBook = bookId?.let { list.id in withBook })
		}
	}

	@Transactional(readOnly = true)
	fun list(userId: UUID, listId: UUID): ListDetailsResponse = ownList(userId, listId).toDetails(userId)

	// The custom lists a friend shows to friends, newest first – for their friend profile.
	@Transactional(readOnly = true)
	fun friendsLists(friendId: UUID): List<ListSummaryResponse> {
		val lists = listRepository.findByOwnerIdAndTypeAndDeletedAtIsNullOrderByCreatedAtDesc(friendId, ListType.CUSTOM)
			.filter { it.visibleToFriends }
		val counts = itemRepository.findById_ListIdIn(lists.map { it.id!! }).groupingBy { it.id.listId }.eachCount()
		return lists.map { it.toSummary(counts[it.id] ?: 0) }
	}

	// One of them opened. The tags are for the one looking, not the owner.
	// Someone else's, a private or a deleted list all look like one that doesn't exist.
	@Transactional(readOnly = true)
	fun friendsList(viewerId: UUID, friendId: UUID, listId: UUID): ListDetailsResponse =
		listRepository.findByIdOrNull(listId)
			?.takeIf { it.ownerId == friendId && it.type == ListType.CUSTOM && it.deletedAt == null && it.visibleToFriends }
			?.toDetails(viewerId)
			?: throw ListNotFoundException()

	@Transactional
	fun create(userId: UUID, request: ListRequest): ListSummaryResponse {
		val trimmedName = request.name.trim()
		requireFreeName(userId, trimmedName)
		val list = BookList(userId, trimmedName)
		list.description = cleanDescription(request.description)
		list.visibleToFriends = request.visibleToFriends ?: false
		return listRepository.save(list).toSummary(bookCount = 0)
	}

	// Edit list: a new name and description. The list may keep its own name, also with other big/small letters.
	@Transactional
	fun update(userId: UUID, listId: UUID, request: ListRequest): ListSummaryResponse {
		val list = ownList(userId, listId)
		val trimmedName = request.name.trim()
		if (!trimmedName.equals(list.name, ignoreCase = true)) requireFreeName(userId, trimmedName)
		list.name = trimmedName
		list.description = cleanDescription(request.description)
		request.visibleToFriends?.let { list.visibleToFriends = it }
		list.updatedAt = Instant.now()
		return list.toSummary(bookCount = itemRepository.findById_ListId(listId).size)
	}

	// A book goes on the list once – adding it again changes nothing.
	@Transactional
	fun addBook(userId: UUID, listId: UUID, bookId: UUID) {
		val list = ownList(userId, listId)
		requireBook(bookId)
		val itemId = BookListItemId(listId, bookId)
		if (itemRepository.existsById(itemId)) return
		itemRepository.save(BookListItem(itemId, position = itemRepository.lastPosition(listId) + 1))
		list.updatedAt = Instant.now()
	}

	// A book that isn't on the list is fine too.
	@Transactional
	fun removeBook(userId: UUID, listId: UUID, bookId: UUID) {
		val list = ownList(userId, listId)
		requireBook(bookId)
		itemRepository.findByIdOrNull(BookListItemId(listId, bookId))?.let {
			itemRepository.delete(it)
			list.updatedAt = Instant.now()
		}
	}

	// The list only gets marked as deleted, so phones that still have it can tell it's gone.
	// Its name is free again right away.
	@Transactional
	fun delete(userId: UUID, listId: UUID) {
		val list = ownList(userId, listId)
		list.deletedAt = Instant.now()
		list.updatedAt = Instant.now()
	}

	// Someone else's list looks the same as one that doesn't exist, so nobody can check what ids others have.
	private fun ownList(userId: UUID, listId: UUID): BookList =
		listRepository.findByIdOrNull(listId)
			?.takeIf { it.ownerId == userId && it.type == ListType.CUSTOM && it.deletedAt == null }
			?: throw ListNotFoundException()

	private fun requireBook(bookId: UUID) {
		if (!bookRepository.existsById(bookId)) throw BookNotFoundException()
	}

	private fun requireFreeName(userId: UUID, name: String) {
		if (listRepository.existsByOwnerIdAndDeletedAtIsNullAndNameIgnoreCase(userId, name)) throw ListNameTakenException()
	}

	// An empty description is the same as none.
	private fun cleanDescription(description: String?): String? = description?.trim()?.ifEmpty { null }

	// The books with the tags for the one looking: the owner, or a friend on the owner's profile.
	private fun BookList.toDetails(viewerId: UUID): ListDetailsResponse {
		val items = itemRepository.findById_ListId(id!!).associateBy { it.id.bookId }
		val availability = availabilityService.forBooks(viewerId, items.keys)
		val books = bookRepository.findAllById(items.keys)
			.map { book ->
				ListBookResponse(
					book = book.toSummaryResponse(),
					addedAt = items.getValue(book.id!!).addedAt,
					availability = availability[book.id],
				)
			}
			.sortedByDescending { it.addedAt }
		return ListDetailsResponse(
			id = id!!,
			name = name,
			description = description,
			visibleToFriends = visibleToFriends,
			books = books,
		)
	}

	private fun BookList.toSummary(bookCount: Int) = ListSummaryResponse(
		id = id!!,
		name = name,
		description = description,
		bookCount = bookCount,
		createdAt = createdAt,
		visibleToFriends = visibleToFriends,
	)
}

class ListNameTakenException :
	ApiException(HttpStatus.CONFLICT, "LIST_NAME_TAKEN", "You already have a list with this name")

class ListNotFoundException :
	ApiException(HttpStatus.NOT_FOUND, "LIST_NOT_FOUND", "List not found")
