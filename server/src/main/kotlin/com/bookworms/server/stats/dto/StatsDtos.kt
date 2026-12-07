package com.bookworms.server.stats.dto

import com.bookworms.server.loans.dto.PersonResponse
import java.util.UUID

// Everything on the Statistics screen, in one answer.
data class StatsResponse(
	val reading: ReadingStatsResponse,
	val lending: LendingStatsResponse,
	val library: LibraryStatsResponse,
)

data class ReadingStatsResponse(
	// Each year with a book read in it, the newest first. This year is always there, even with nothing read yet.
	val years: List<ReadingYearResponse>,
	val reading: Int,
	val toRead: Int,
	val favorites: Int,
	// The author with the most read books. null = nothing read yet.
	val favoriteAuthor: AuthorCountResponse?,
)

// A book counts in the month it was marked as read.
data class ReadingYearResponse(
	val year: Int,
	val total: Int,
	// Always 12 numbers: January first.
	val months: List<Int>,
	// This year: divided by the months so far, not by 12.
	val averagePerMonth: Double,
)

data class AuthorCountResponse(
	val name: String,
	val books: Int,
)

data class LendingStatsResponse(
	// How many times my books were lent to someone, the ones given back too.
	val lentTimes: Int,
	// How many times I borrowed someone's book.
	val borrowedTimes: Int,
	// My books other people have right now.
	val lentNow: Int,
	// Of the books I gave back, how many on time – 0 to 100. null = I haven't given anything back yet.
	val onTimePercent: Int?,
	// The people I lend to the most, at most 3.
	val lentTo: List<PersonCountResponse>,
	// The people I borrow from the most, at most 3.
	val borrowedFrom: List<PersonCountResponse>,
	// My books lent the most times, at most 5.
	val mostBorrowed: List<BookCountResponse>,
)

data class PersonCountResponse(
	val person: PersonResponse,
	val count: Int,
)

data class BookCountResponse(
	val bookId: UUID,
	// The app opens Book details by ISBN. null = a book typed in by hand without one.
	val isbn: String?,
	val title: String,
	val coverUrl: String?,
	val count: Int,
)

data class LibraryStatsResponse(
	// My copies.
	val owned: Int,
	// How many of them I've read.
	val ownedRead: Int,
)
