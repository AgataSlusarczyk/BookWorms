package com.bookworms.server.shelves

import com.bookworms.server.common.userId
import com.bookworms.server.shelves.dto.MyShelfStateResponse
import com.bookworms.server.shelves.dto.SetHiddenFromFriendsRequest
import com.bookworms.server.shelves.dto.SetReadingStatusRequest
import com.bookworms.server.shelves.dto.SetShelfVisibilityRequest
import com.bookworms.server.shelves.dto.ShelfBookResponse
import com.bookworms.server.shelves.dto.ShelfVisibilityResponse
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

// Favorites and the reading status. Each change answers with the book's heart and status after it.
@RestController
class ShelfController(
	private val shelfService: ShelfService,
) {

	@GetMapping("/me/shelf")
	fun shelf(@AuthenticationPrincipal jwt: Jwt): List<ShelfBookResponse> =
		shelfService.shelf(jwt.userId())

	// Which shelves friends can see. Read isn't here: friends always see it, without the hidden books.
	@GetMapping("/me/shelf/visibility")
	fun visibility(@AuthenticationPrincipal jwt: Jwt): ShelfVisibilityResponse =
		shelfService.visibility(jwt.userId())

	@PutMapping("/me/shelf/visibility/{shelf}")
	fun setVisibility(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable shelf: SharedShelf,
		@Valid @RequestBody request: SetShelfVisibilityRequest,
	): ShelfVisibilityResponse =
		shelfService.setVisibility(jwt.userId(), shelf, request.visibleToFriends!!)

	@GetMapping("/me/shelf/{bookId}")
	fun book(@AuthenticationPrincipal jwt: Jwt, @PathVariable bookId: UUID): MyShelfStateResponse =
		shelfService.book(jwt.userId(), bookId)

	@PutMapping("/me/shelf/{bookId}/status")
	fun setStatus(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable bookId: UUID,
		@Valid @RequestBody request: SetReadingStatusRequest,
	): MyShelfStateResponse =
		shelfService.setStatus(jwt.userId(), bookId, request.status!!)

	@DeleteMapping("/me/shelf/{bookId}/status")
	fun removeStatus(@AuthenticationPrincipal jwt: Jwt, @PathVariable bookId: UUID): MyShelfStateResponse =
		shelfService.removeStatus(jwt.userId(), bookId)

	// "Hide from friends" for a book with a reading status.
	@PutMapping("/me/shelf/{bookId}/hidden")
	fun setHiddenFromFriends(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable bookId: UUID,
		@Valid @RequestBody request: SetHiddenFromFriendsRequest,
	): MyShelfStateResponse =
		shelfService.setHiddenFromFriends(jwt.userId(), bookId, request.hidden!!)

	@PutMapping("/me/shelf/{bookId}/favorite")
	fun addFavorite(@AuthenticationPrincipal jwt: Jwt, @PathVariable bookId: UUID): MyShelfStateResponse =
		shelfService.addFavorite(jwt.userId(), bookId)

	@DeleteMapping("/me/shelf/{bookId}/favorite")
	fun removeFavorite(@AuthenticationPrincipal jwt: Jwt, @PathVariable bookId: UUID): MyShelfStateResponse =
		shelfService.removeFavorite(jwt.userId(), bookId)
}
