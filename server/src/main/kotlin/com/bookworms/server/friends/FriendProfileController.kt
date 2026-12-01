package com.bookworms.server.friends

import com.bookworms.server.common.userId
import com.bookworms.server.friends.dto.FriendListsResponse
import com.bookworms.server.lists.dto.ListBookResponse
import com.bookworms.server.lists.dto.ListDetailsResponse
import com.bookworms.server.shelves.SharedShelf
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

// A friend's profile: tabs Read and Lists. Books is GET /friends/{friendId}/books (FriendController).
// Someone who isn't a friend gets 404 FRIEND_NOT_FOUND.
@RestController
class FriendProfileController(
	private val profileService: FriendProfileService,
) {

	// Their read books, the newest first, without the ones they hid from friends.
	@GetMapping("/friends/{friendId}/read")
	fun read(@AuthenticationPrincipal jwt: Jwt, @PathVariable friendId: UUID): List<ListBookResponse> =
		profileService.read(jwt.userId(), friendId)

	// The shelves and custom lists they show to friends.
	@GetMapping("/friends/{friendId}/lists")
	fun lists(@AuthenticationPrincipal jwt: Jwt, @PathVariable friendId: UUID): FriendListsResponse =
		profileService.lists(jwt.userId(), friendId)

	// shelf = FAVORITES, TO_READ or READING. A shelf they don't show gets 404 SHELF_NOT_FOUND.
	@GetMapping("/friends/{friendId}/shelves/{shelf}")
	fun shelf(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable friendId: UUID,
		@PathVariable shelf: SharedShelf,
	): List<ListBookResponse> =
		profileService.shelf(jwt.userId(), friendId, shelf)

	// A list they don't show gets 404 LIST_NOT_FOUND, like one that doesn't exist.
	@GetMapping("/friends/{friendId}/lists/{listId}")
	fun list(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable friendId: UUID,
		@PathVariable listId: UUID,
	): ListDetailsResponse =
		profileService.list(jwt.userId(), friendId, listId)
}
