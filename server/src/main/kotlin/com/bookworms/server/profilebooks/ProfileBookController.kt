package com.bookworms.server.profilebooks

import com.bookworms.server.books.dto.BookSummaryResponse
import com.bookworms.server.common.userId
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

// The books in the order the user put them, e.g. {"bookIds": ["…", "…"]}.
data class ProfileBooksRequest(val bookIds: List<UUID>)

// "Books that made me" on profiles, the first one first. All need a token (see SecurityConfig).
@RestController
class ProfileBookController(
	private val service: ProfileBookService,
) {

	@GetMapping("/me/profile-books")
	fun mine(@AuthenticationPrincipal jwt: Jwt): List<BookSummaryResponse> =
		service.mine(jwt.userId())

	// Up to 5 books, each once – otherwise 400 TOO_MANY_BOOKS or DUPLICATE_BOOK. A book that doesn't exist: 404.
	@PutMapping("/me/profile-books")
	fun set(@AuthenticationPrincipal jwt: Jwt, @RequestBody request: ProfileBooksRequest): List<BookSummaryResponse> =
		service.set(jwt.userId(), request.bookIds)

	@GetMapping("/friends/{friendId}/profile-books")
	fun friends(@AuthenticationPrincipal jwt: Jwt, @PathVariable friendId: UUID): List<BookSummaryResponse> =
		service.friends(jwt.userId(), friendId)
}
