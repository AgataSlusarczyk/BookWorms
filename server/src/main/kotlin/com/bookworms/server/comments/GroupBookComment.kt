package com.bookworms.server.comments

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.UUID

// A comment about a book that only one group sees – separate from the public ones (see BookReview).
// A reply has parentId = the comment it answers.
@Entity
@Table(name = "group_book_comments")
class GroupBookComment(
	val groupId: UUID,
	val bookId: UUID,
	val userId: UUID,
	@field:Column(columnDefinition = "text")
	val content: String,
	val hasSpoilers: Boolean = false,
	val parentId: UUID? = null,
) {
	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	var id: UUID? = null

	val createdAt: Instant = Instant.now()
}

interface GroupBookCommentRepository : JpaRepository<GroupBookComment, UUID> {

	// Everything said about the book in these groups – comments and replies – oldest first.
	fun findByBookIdAndGroupIdInOrderByCreatedAtAsc(bookId: UUID, groupIds: Collection<UUID>): List<GroupBookComment>
}
