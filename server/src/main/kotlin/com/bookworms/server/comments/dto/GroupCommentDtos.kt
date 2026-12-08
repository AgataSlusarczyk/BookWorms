package com.bookworms.server.comments.dto

import com.bookworms.server.loans.dto.PersonResponse
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

// A new comment in a group's discussion of a book, or a reply to one (parentId).
data class GroupCommentRequest(
	@field:NotBlank
	@field:Size(max = MAX_CONTENT)
	val content: String,
	val hasSpoilers: Boolean = false,
	// The comment this answers. An answer to a reply goes under the same comment as that reply.
	val parentId: UUID? = null,
) {
	companion object {
		const val MAX_CONTENT = 2000
	}
}

// One of the user's groups and what its members say about the book.
data class GroupDiscussionResponse(
	val groupId: UUID,
	val groupName: String,
	// The newest first.
	val comments: List<GroupCommentResponse>,
)

data class GroupCommentResponse(
	val id: UUID,
	val author: PersonResponse,
	val content: String,
	val hasSpoilers: Boolean,
	val createdAt: Instant,
	// The oldest first, like a conversation. Replies have none of their own.
	val replies: List<GroupCommentResponse> = emptyList(),
)
