package com.bookworms.server.profilebooks

import com.bookworms.server.books.BookNotFoundException
import com.bookworms.server.books.BookRepository
import com.bookworms.server.books.dto.BookSummaryResponse
import com.bookworms.server.books.dto.toSummaryResponse
import com.bookworms.server.common.ApiException
import com.bookworms.server.friends.FriendshipRepository
import com.bookworms.server.friends.requireFriends
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

// "Books that made me": the user picks up to 5 books for their profile, and their friends see them.
// Any book from the catalog can be picked – the app offers the user's favorites and read books.
@Service
class ProfileBookService(
	private val repository: ProfileBookRepository,
	private val bookRepository: BookRepository,
	private val friendshipRepository: FriendshipRepository,
) {

	@Transactional(readOnly = true)
	fun mine(userId: UUID): List<BookSummaryResponse> = books(userId)

	// Someone who isn't a friend gets 404 FRIEND_NOT_FOUND.
	@Transactional(readOnly = true)
	fun friends(userId: UUID, friendId: UUID): List<BookSummaryResponse> {
		friendshipRepository.requireFriends(userId, friendId)
		return books(friendId)
	}

	// The new books replace the old ones, in the order given. An empty list takes them all away.
	@Transactional
	fun set(userId: UUID, bookIds: List<UUID>): List<BookSummaryResponse> {
		if (bookIds.size > MAX_BOOKS) {
			throw ApiException(HttpStatus.BAD_REQUEST, "TOO_MANY_BOOKS", "A profile shows up to $MAX_BOOKS books")
		}
		if (bookIds.toSet().size != bookIds.size) {
			throw ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_BOOK", "Each book can be picked once")
		}
		val found = bookRepository.findAllById(bookIds).map { it.id!! }.toSet()
		if (!found.containsAll(bookIds)) throw BookNotFoundException()

		repository.deleteAllOfUser(userId)
		repository.saveAll(bookIds.mapIndexed { place, bookId -> ProfileBook(ProfileBookId(userId, bookId), place.toShort()) })
		return books(userId)
	}

	private fun books(ownerId: UUID): List<BookSummaryResponse> {
		val picked = repository.findById_UserIdOrderByPlace(ownerId)
		val books = bookRepository.findAllById(picked.map { it.id.bookId }).associateBy { it.id!! }
		return picked.mapNotNull { books[it.id.bookId]?.toSummaryResponse() }
	}

	private companion object {
		const val MAX_BOOKS = 5
	}
}
