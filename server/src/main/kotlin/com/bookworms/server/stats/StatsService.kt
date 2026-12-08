package com.bookworms.server.stats

import com.bookworms.server.books.BookRepository
import com.bookworms.server.common.ApiException
import com.bookworms.server.copies.BookCopyRepository
import com.bookworms.server.lists.BookListItemRepository
import com.bookworms.server.lists.BookListRepository
import com.bookworms.server.lists.ListType
import com.bookworms.server.loans.Borrowing
import com.bookworms.server.loans.BorrowingRepository
import com.bookworms.server.loans.BorrowingStatus
import com.bookworms.server.shelves.ReadingStatus
import com.bookworms.server.shelves.UserBookStatus
import com.bookworms.server.shelves.UserBookStatusRepository
import com.bookworms.server.stats.dto.AuthorCountResponse
import com.bookworms.server.stats.dto.BookCountResponse
import com.bookworms.server.stats.dto.LendingStatsResponse
import com.bookworms.server.stats.dto.LibraryStatsResponse
import com.bookworms.server.stats.dto.PersonCountResponse
import com.bookworms.server.stats.dto.ReadingStatsResponse
import com.bookworms.server.stats.dto.ReadingYearResponse
import com.bookworms.server.stats.dto.StatsResponse
import com.bookworms.server.users.UserRepository
import com.bookworms.server.users.people
import com.bookworms.server.users.person
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.math.roundToInt

// The user's statistics, counted from what's already there: reading statuses, loans, copies and Favorites.
// A year (or all time) narrows down the favorite author, the loans and the added books; the shelves,
// what's lent out now and the library are always right now. The months of every year always come along.
@Service
class StatsService(
	private val statusRepository: UserBookStatusRepository,
	private val borrowingRepository: BorrowingRepository,
	private val copyRepository: BookCopyRepository,
	private val listRepository: BookListRepository,
	private val listItemRepository: BookListItemRepository,
	private val bookRepository: BookRepository,
	private val userRepository: UserRepository,
) {

	@Transactional(readOnly = true)
	fun stats(userId: UUID, zone: String?, year: Int? = null): StatsResponse {
		val period = Period(zoneOf(zone), year)
		val statuses = statusRepository.findById_UserIdAndDeletedAtIsNull(userId)
		val read = statuses.filter { it.status == ReadingStatus.READ }
		val readIds = read.map { it.id.bookId }.toSet()
		return StatsResponse(
			year = year,
			reading = reading(userId, statuses, read, period),
			lending = lending(userId, period),
			library = library(userId, readIds, period),
		)
	}

	// The time zone the dates are counted in, and the year asked for (null = all time).
	private class Period(val zone: ZoneId, val year: Int?) {
		fun yearOf(instant: Instant): Int = LocalDate.ofInstant(instant, zone).year
		fun contains(instant: Instant): Boolean = year == null || yearOf(instant) == year
	}

	private fun reading(userId: UUID, statuses: List<UserBookStatus>, read: List<UserBookStatus>, period: Period): ReadingStatsResponse {
		val zone = period.zone
		val readDates = read.map { LocalDate.ofInstant(it.updatedAt, zone) }
		val today = LocalDate.now(zone)
		val joined = userRepository.findByIdOrNull(userId)?.let { period.yearOf(it.createdAt) } ?: today.year
		val first = (readDates.map { it.year } + joined).min()
		val years = (today.year downTo first).map { year ->
			val months = (1..12).map { month -> readDates.count { it.year == year && it.monthValue == month } }
			val monthsSoFar = if (year == today.year) today.monthValue else 12
			ReadingYearResponse(year, months.sum(), months, (months.sum().toDouble() / monthsSoFar * 10).roundToInt() / 10.0)
		}
		val favorites = listRepository.findByOwnerIdAndType(userId, ListType.FAVORITES)
			?.takeIf { it.deletedAt == null }
			?.let { listItemRepository.countById_ListId(it.id!!).toInt() } ?: 0
		return ReadingStatsResponse(
			years = years,
			reading = statuses.count { it.status == ReadingStatus.READING },
			toRead = statuses.count { it.status == ReadingStatus.TO_READ },
			favorites = favorites,
			favoriteAuthor = favoriteAuthor(read.filter { period.contains(it.updatedAt) }.map { it.id.bookId }.toSet()),
		)
	}

	// "Lem, Dick" counts for both. With a tie, the first name in the alphabet wins, so it doesn't jump around.
	private fun favoriteAuthor(readIds: Set<UUID>): AuthorCountResponse? =
		bookRepository.findAllById(readIds)
			.flatMap { book -> book.authors.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct() }
			.groupingBy { it }.eachCount()
			.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
			.firstOrNull()?.let { AuthorCountResponse(it.key, it.value) }

	private fun lending(userId: UUID, period: Period): LendingStatsResponse {
		val allLent = borrowingRepository.findByCopyOwnerId(userId)
		// A loan belongs to the year it started in.
		val lent = allLent.filter { period.contains(it.createdAt) }
		val borrowed = borrowingRepository.findByBorrowerId(userId).filter { period.contains(it.createdAt) }
		val returned = borrowed.filter { it.status == BorrowingStatus.RETURNED && it.returnConfirmedByOwnerAt != null }
		val people = userRepository.people(lent.map { it.borrowerId } + borrowed.map { it.copy.ownerId })
		return LendingStatsResponse(
			lentTimes = lent.size,
			borrowedTimes = borrowed.size,
			lentNow = allLent.count { it.status != BorrowingStatus.RETURNED },
			onTimePercent = returned.takeIf { it.isNotEmpty() }?.let { all ->
				(all.count { !it.returnConfirmedByOwnerAt!!.isAfter(it.dueDate) } * 100.0 / all.size).roundToInt()
			},
			lentTo = top(lent, 3) { it.borrowerId }.map { (id, count) -> PersonCountResponse(people.person(id), count) },
			borrowedFrom = top(borrowed, 3) { it.copy.ownerId }.map { (id, count) -> PersonCountResponse(people.person(id), count) },
			mostBorrowed = top(lent, 5) { it.copy.book.id!! }.map { (bookId, count) ->
				val book = lent.first { it.copy.book.id == bookId }.copy.book
				BookCountResponse(bookId, book.isbn, book.title, book.coverUrl, count)
			},
		)
	}

	// The most common keys, the most first. With a tie, the one met first in the newest loans wins.
	private fun top(loans: List<Borrowing>, limit: Int, key: (Borrowing) -> UUID): List<Pair<UUID, Int>> =
		loans.sortedByDescending { it.createdAt }
			.groupingBy(key).eachCount()
			.entries.sortedByDescending { it.value }
			.take(limit)
			.map { it.key to it.value }

	private fun library(userId: UUID, readIds: Set<UUID>, period: Period): LibraryStatsResponse {
		val copies = copyRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId)
		return LibraryStatsResponse(
			owned = copies.size,
			ownedRead = copies.count { it.book.id in readIds },
			added = period.year?.let { copies.count { period.contains(it.createdAt) } },
		)
	}

	private fun zoneOf(zone: String?): ZoneId =
		if (zone.isNullOrBlank()) {
			ZoneOffset.UTC
		} else {
			try {
				ZoneId.of(zone)
			} catch (e: DateTimeException) {
				throw ApiException(HttpStatus.BAD_REQUEST, "INVALID_ZONE", "Unknown time zone: $zone")
			}
		}
}
