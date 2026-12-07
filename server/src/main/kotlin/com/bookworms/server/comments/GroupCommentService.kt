package com.bookworms.server.comments

import com.bookworms.server.books.BookNotFoundException
import com.bookworms.server.books.BookRepository
import com.bookworms.server.comments.dto.GroupCommentRequest
import com.bookworms.server.comments.dto.GroupCommentResponse
import com.bookworms.server.comments.dto.GroupDiscussionResponse
import com.bookworms.server.common.ApiException
import com.bookworms.server.groups.GroupMemberId
import com.bookworms.server.groups.GroupMemberRepository
import com.bookworms.server.groups.GroupRepository
import com.bookworms.server.loans.dto.PersonResponse
import com.bookworms.server.users.UserRepository
import com.bookworms.server.users.people
import com.bookworms.server.users.person
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

// Group discussions on Book details. Only members read and write them – like the rest of a group,
// someone outside it gets "not found".
@Service
class GroupCommentService(
	private val commentRepository: GroupBookCommentRepository,
	private val memberRepository: GroupMemberRepository,
	private val groupRepository: GroupRepository,
	private val bookRepository: BookRepository,
	private val userRepository: UserRepository,
) {

	// Every group of the user, the one they joined first at the top – also the ones where nobody wrote yet.
	@Transactional(readOnly = true)
	fun discussions(userId: UUID, bookId: UUID): List<GroupDiscussionResponse> {
		requireBook(bookId)
		val groupIds = memberRepository.findById_UserIdOrderByJoinedAtAsc(userId).map { it.id.groupId }
		if (groupIds.isEmpty()) return emptyList()
		val groups = groupRepository.findAllById(groupIds).associateBy { it.id!! }
		val comments = commentRepository.findByBookIdAndGroupIdInOrderByCreatedAtAsc(bookId, groupIds)
		val people = userRepository.people(comments.map { it.userId })
		val replies = comments.filter { it.parentId != null }.groupBy { it.parentId!! }
		val topLevel = comments.filter { it.parentId == null }.groupBy { it.groupId }

		return groupIds.mapNotNull { groupId ->
			val group = groups[groupId] ?: return@mapNotNull null
			GroupDiscussionResponse(
				groupId = groupId,
				groupName = group.name,
				comments = topLevel[groupId].orEmpty().reversed().map { comment ->
					comment.toResponse(people, replies[comment.id].orEmpty().map { it.toResponse(people) })
				},
			)
		}
	}

	@Transactional
	fun post(userId: UUID, groupId: UUID, bookId: UUID, request: GroupCommentRequest): GroupCommentResponse {
		if (!memberRepository.existsById(GroupMemberId(userId, groupId))) {
			throw ApiException(HttpStatus.NOT_FOUND, "GROUP_NOT_FOUND", "Group not found")
		}
		requireBook(bookId)
		// Replies are one level deep: an answer to a reply goes under the comment that reply answers.
		val parentId = request.parentId?.let { id ->
			val parent = commentRepository.findById(id).orElse(null)
				?.takeIf { it.groupId == groupId && it.bookId == bookId }
				?: throw ApiException(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "Comment not found")
			parent.parentId ?: parent.id
		}
		val comment = commentRepository.save(
			GroupBookComment(
				groupId = groupId,
				bookId = bookId,
				userId = userId,
				content = request.content.trim(),
				hasSpoilers = request.hasSpoilers,
				parentId = parentId,
			),
		)
		return comment.toResponse(userRepository.people(listOf(userId)))
	}

	private fun requireBook(bookId: UUID) {
		if (!bookRepository.existsById(bookId)) throw BookNotFoundException()
	}

	private fun GroupBookComment.toResponse(
		people: Map<UUID, PersonResponse>,
		replies: List<GroupCommentResponse> = emptyList(),
	) = GroupCommentResponse(
		id = id!!,
		author = people.person(userId),
		content = content,
		hasSpoilers = hasSpoilers,
		createdAt = createdAt,
		replies = replies,
	)
}
