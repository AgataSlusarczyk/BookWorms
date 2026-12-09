package com.bookworms.server.loans

import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.UUID

interface BorrowingRepository : JpaRepository<Borrowing, UUID> {

	// Is the copy lent out right now?
	fun existsByCopyIdAndStatusNot(copyId: UUID, status: BorrowingStatus): Boolean

	// Who has these copies now – one query for a group's whole library.
	fun findByCopy_IdInAndStatusNot(copyIds: Collection<UUID>, status: BorrowingStatus): List<Borrowing>

	// Each loan comes with its copy and book, because the lists show the title.
	@EntityGraph(attributePaths = ["copy", "copy.book"])
	fun findWithCopyById(id: UUID): Borrowing?

	@EntityGraph(attributePaths = ["copy", "copy.book"])
	fun findWithCopyByIdIn(ids: Collection<UUID>): List<Borrowing>

	// "Borrowing": books I have from other people. The one to give back soonest first.
	@EntityGraph(attributePaths = ["copy", "copy.book"])
	fun findByBorrowerIdAndStatusNotOrderByDueDateAsc(borrowerId: UUID, status: BorrowingStatus): List<Borrowing>

	// "Lent": my books other people have.
	@EntityGraph(attributePaths = ["copy", "copy.book"])
	fun findByCopyOwnerIdAndStatusNotOrderByDueDateAsc(ownerId: UUID, status: BorrowingStatus): List<Borrowing>

	// For Export data: every loan, the returned ones too, the oldest first.
	@EntityGraph(attributePaths = ["copy", "copy.book"])
	fun findByBorrowerIdOrderByCreatedAtAsc(borrowerId: UUID): List<Borrowing>

	@EntityGraph(attributePaths = ["copy", "copy.book"])
	fun findByCopyOwnerIdOrderByCreatedAtAsc(ownerId: UUID): List<Borrowing>

	// Every loan of my books, the given-back ones too – for the statistics.
	@EntityGraph(attributePaths = ["copy", "copy.book"])
	fun findByCopyOwnerId(ownerId: UUID): List<Borrowing>

	// For the return reminders: the loans due before the given time.
	fun findByStatusAndDueDateBefore(status: BorrowingStatus, before: Instant): List<Borrowing>

	// Every book I've borrowed, the given-back ones too.
	@EntityGraph(attributePaths = ["copy"])
	fun findByBorrowerId(borrowerId: UUID): List<Borrowing>
}
