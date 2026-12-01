package com.bookworms.server.friends

import com.bookworms.server.common.ApiException
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.http.HttpStatus
import java.util.UUID

interface FriendshipRepository : JpaRepository<Friendship, UUID> {

	// Accepted friendships (or requests) where the user is on either side.
	@Query(
		"""
		select f from Friendship f
		where f.status = :status
		  and (f.requesterId = :userId or f.addresseeId = :userId)
		order by f.createdAt desc
		""",
	)
	fun findAllForUserWithStatus(userId: UUID, status: FriendshipStatus): List<Friendship>

	// Incoming requests waiting for this user's decision, newest first.
	fun findByAddresseeIdAndStatusOrderByCreatedAtDesc(
		addresseeId: UUID,
		status: FriendshipStatus,
	): List<Friendship>

	// Any existing row between two people, regardless of who sent the request.
	@Query(
		"""
		select f from Friendship f
		where (f.requesterId = :first and f.addresseeId = :second)
		   or (f.requesterId = :second and f.addresseeId = :first)
		""",
	)
	fun findBetween(first: UUID, second: UUID): Friendship?
}

// Everything on a friend's profile starts with this. Someone who isn't a friend (or doesn't exist) gets 404.
fun FriendshipRepository.requireFriends(userId: UUID, friendId: UUID) {
	findBetween(userId, friendId)?.takeIf { it.status == FriendshipStatus.ACCEPTED } ?: throw FriendNotFoundException()
}

class FriendNotFoundException :
	ApiException(HttpStatus.NOT_FOUND, "FRIEND_NOT_FOUND", "This person isn't your friend")
