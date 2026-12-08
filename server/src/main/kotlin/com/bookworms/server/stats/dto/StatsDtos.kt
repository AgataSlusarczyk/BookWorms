package com.bookworms.server.stats.dto

import com.bookworms.server.loans.dto.PersonResponse
import java.util.UUID

// Everything on the Statistics screen, in one answer.
data class StatsResponse(
	// The year asked for. null = all time.
	val year: Int?,
	val reading: ReadingStatsResponse,
	val lending: LendingStatsResponse,
	val library: LibraryStatsResponse,
)

data class ReadingStatsResponse(
	// Every year from the one the user joined in (or read their first book in) to this one, the newest first,
	// also the years with nothing read. Always all of them, whatever year was asked for.
	val years: List<ReadingYearResponse>,
	// Right now, whatever year was asked for.
	val reading: Int,
	val toRead: Int,
	val favorites: Int,
	// The author with the most books read in the year asked for (or ever). null = nothing read then.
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

// Loans that started in the year asked for (or ever) – except lentNow, which is always right now.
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
	// My copies, right now.
	val owned: Int,
	// How many of them I've read.
	val ownedRead: Int,
	// How many of my copies I added in the year asked for. null = all time was asked for (that's owned).
	val added: Int?,
)
