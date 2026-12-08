package com.bookworms.server.comments

import com.bookworms.server.comments.dto.GroupCommentRequest
import com.bookworms.server.comments.dto.GroupCommentResponse
import com.bookworms.server.comments.dto.GroupDiscussionResponse
import com.bookworms.server.common.userId
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

// Group discussions of a book. Both need a token (see SecurityConfig).
@RestController
class GroupCommentController(
	private val commentService: GroupCommentService,
) {

	// What each of my groups says about the book.
	@GetMapping("/books/{bookId}/group-comments")
	fun discussions(@AuthenticationPrincipal jwt: Jwt, @PathVariable bookId: UUID): List<GroupDiscussionResponse> =
		commentService.discussions(jwt.userId(), bookId)

	@PostMapping("/groups/{groupId}/books/{bookId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	fun post(
		@AuthenticationPrincipal jwt: Jwt,
		@PathVariable groupId: UUID,
		@PathVariable bookId: UUID,
		@Valid @RequestBody request: GroupCommentRequest,
	): GroupCommentResponse =
		commentService.post(jwt.userId(), groupId, bookId, request)
}
