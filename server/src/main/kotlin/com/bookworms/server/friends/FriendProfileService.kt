package com.bookworms.server.friends

import com.bookworms.server.friends.dto.FriendListsResponse
import com.bookworms.server.friends.dto.FriendShelfResponse
import com.bookworms.server.lists.ListService
import com.bookworms.server.lists.dto.ListBookResponse
import com.bookworms.server.lists.dto.ListDetailsResponse
import com.bookworms.server.shelves.SharedShelf
import com.bookworms.server.shelves.ShelfService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

// A friend's profile: Read, Lists (their shelves and lists shown to friends) and Books (FriendService).
// Only for friends. The Available / Borrowed tags are for the one looking, like on their own lists.
@Service
class FriendProfileService(
	private val friendshipRepository: FriendshipRepository,
	private val shelfService: ShelfService,
	private val listService: ListService,
) {

	@Transactional(readOnly = true)
	fun read(userId: UUID, friendId: UUID): List<ListBookResponse> {
		friendshipRepository.requireFriends(userId, friendId)
		return shelfService.friendsRead(userId, friendId)
	}

	@Transactional(readOnly = true)
	fun lists(userId: UUID, friendId: UUID): FriendListsResponse {
		friendshipRepository.requireFriends(userId, friendId)
		return FriendListsResponse(
			shelves = shelfService.friendsShelves(friendId).map { (shelf, count) -> FriendShelfResponse(shelf, count) },
			lists = listService.friendsLists(friendId),
		)
	}

	@Transactional(readOnly = true)
	fun shelf(userId: UUID, friendId: UUID, shelf: SharedShelf): List<ListBookResponse> {
		friendshipRepository.requireFriends(userId, friendId)
		return shelfService.friendsShelf(userId, friendId, shelf)
	}

	@Transactional(readOnly = true)
	fun list(userId: UUID, friendId: UUID, listId: UUID): ListDetailsResponse {
		friendshipRepository.requireFriends(userId, friendId)
		return listService.friendsList(userId, friendId, listId)
	}
}
