package com.bookworms.server.notifications

import com.bookworms.server.loans.Borrowing
import com.bookworms.server.loans.BorrowingRepository
import com.bookworms.server.loans.BorrowingStatus
import com.bookworms.server.notifications.NotificationType.RETURN_DUE
import com.bookworms.server.notifications.NotificationType.RETURN_OVERDUE
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

// Reminds the one who borrowed a book to give it back: once DUE_SOON before the due date (RETURN_DUE)
// and once when it has passed (RETURN_OVERDUE). Each loan gets each of them at most once.
@Component
class ReturnReminders(
	private val borrowingRepository: BorrowingRepository,
	private val notificationRepository: NotificationRepository,
	private val notificationService: NotificationService,
) {

	// Every hour, and a minute after the server starts – so a reminder that fell due while it was off isn't late.
	@Scheduled(fixedRate = 60, initialDelay = 1, timeUnit = TimeUnit.MINUTES)
	@Transactional
	fun sendNow() = send(Instant.now())

	// `now` is a parameter so the tests can move the clock forward.
	@Transactional
	fun send(now: Instant) {
		// Only books still with the borrower: not the ones waiting for the handover or already given back.
		val loans = borrowingRepository.findByStatusAndDueDateBefore(BorrowingStatus.BORROWED, now.plus(DUE_SOON))
		if (loans.isEmpty()) return
		val (overdue, dueSoon) = loans.partition { !it.dueDate.isAfter(now) }

		remind(RETURN_OVERDUE, overdue)
		// A loan that's already overdue (e.g. the server was off) gets only the overdue one.
		remind(RETURN_DUE, dueSoon)
	}

	private fun remind(type: NotificationType, loans: List<Borrowing>) {
		if (loans.isEmpty()) return
		val alreadyReminded = notificationRepository.findReferenceIds(type, loans.map { it.id!! }).toSet()
		loans.filter { it.id !in alreadyReminded }
			.forEach { notificationService.notify(it.borrowerId, type, it.id!!) }
	}

	companion object {
		val DUE_SOON: Duration = Duration.ofDays(2)
	}
}
