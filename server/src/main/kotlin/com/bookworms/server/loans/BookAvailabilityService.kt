package com.bookworms.server.loans

import com.bookworms.server.copies.Availability
import com.bookworms.server.copies.BookCopyRepository
import com.bookworms.server.copies.CopyGroupVisibilityRepository
import com.bookworms.server.groups.GroupMemberRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

// Can the user read the book right away?
// OWNED = they have their own copy at home (not lost, not lent to someone).
// AVAILABLE = someone in their groups has a copy that can be asked for right now.
// LENT_OUT = their own copy is lent to someone right now, and nobody in the groups has a free one.
// BORROWED = none can, but at least one is lent out, so it comes back ("Notify me").
enum class BookAvailability { OWNED, AVAILABLE, LENT_OUT, BORROWED }

// The tag next to a book on the user's lists and on Want to read. The user's own copy comes first:
// at home it's OWNED. Lent out, a free copy in the groups still wins – the user can read that one now.
// Other copies count only when they're shown in the user's groups – not removed, not lost.
// A book nobody has, or only has as "not available", isn't in the answer at all.
@Service
class BookAvailabilityService(
	private val copyRepository: BookCopyRepository,
	private val visibilityRepository: CopyGroupVisibilityRepository,
	private val memberRepository: GroupMemberRepository,
	private val borrowingRepository: BorrowingRepository,
) {

	@Transactional(readOnly = true)
	fun forBooks(userId: UUID, bookIds: Collection<UUID>): Map<UUID, BookAvailability> {
		if (bookIds.isEmpty()) return emptyMap()
		val (atHome, lentAway) = ownCopies(userId, bookIds)
		val fromGroups = fromGroups(userId, bookIds - atHome)
		val lent = (lentAway - atHome).filter { fromGroups[it] != BookAvailability.AVAILABLE }
		return fromGroups + lent.associateWith { BookAvailability.LENT_OUT } + atHome.associateWith { BookAvailability.OWNED }
	}

	// The books the user has a copy of: first the ones with a copy at home, then the ones with a copy lent to someone.
	// Lost copies don't count.
	private fun ownCopies(userId: UUID, bookIds: Collection<UUID>): Pair<Set<UUID>, Set<UUID>> {
		val ids = bookIds.toSet()
		val mine = copyRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId)
			.filter { it.book.id in ids && it.availability != Availability.LOST }
		if (mine.isEmpty()) return emptySet<UUID>() to emptySet()
		val lentOut = borrowingRepository.findByCopy_IdInAndStatusNot(mine.map { it.id!! }, BorrowingStatus.RETURNED)
			.map { it.copy.id!! }
			.toSet()
		val (away, home) = mine.partition { it.id in lentOut }
		return home.map { it.book.id!! }.toSet() to away.map { it.book.id!! }.toSet()
	}

	private fun fromGroups(userId: UUID, bookIds: Collection<UUID>): Map<UUID, BookAvailability> {
		if (bookIds.isEmpty()) return emptyMap()
		val myGroups = memberRepository.findById_UserIdOrderByJoinedAtAsc(userId).map { it.id.groupId }.toSet()
		if (myGroups.isEmpty()) return emptyMap()

		val allCopies = copyRepository.findByBook_IdInAndOwnerIdNotAndDeletedAtIsNull(bookIds, userId)
			.filter { it.availability != Availability.LOST }
		val visible = visibilityRepository.findById_CopyIdIn(allCopies.map { it.id!! })
			.filter { it.id.groupId in myGroups }
			.map { it.id.copyId }
			.toSet()
		val copies = allCopies.filter { it.id in visible }
		if (copies.isEmpty()) return emptyMap()

		// Every loan that isn't over yet – also one waiting for the handover.
		val lentOut = borrowingRepository.findByCopy_IdInAndStatusNot(copies.map { it.id!! }, BorrowingStatus.RETURNED)
			.map { it.copy.id!! }
			.toSet()

		return copies.groupBy { it.book.id!! }.mapNotNull { (bookId, bookCopies) ->
			when {
				bookCopies.any { it.availability == Availability.AVAILABLE && it.id !in lentOut } -> bookId to BookAvailability.AVAILABLE
				bookCopies.any { it.id in lentOut } -> bookId to BookAvailability.BORROWED
				else -> null
			}
		}.toMap()
	}
}
