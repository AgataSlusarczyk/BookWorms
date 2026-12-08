package com.bookworms.app.data

import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.PersonCountDto
import com.bookworms.app.data.network.StatsApi
import java.time.ZoneId

// The numbers on the Statistics screen, for one year (or all time).
// The shelves, lentNow and the library are always right now; the months come for every year.
data class UserStats(
    // The year these numbers are for. null = all time.
    val year: Int?,
    // Every year from the one the user joined in to this one, the newest first.
    val years: List<ReadingYear>,
    val reading: Int,
    val toRead: Int,
    val favorites: Int,
    // null = nothing read in that year (or ever).
    val favoriteAuthor: AuthorCount?,
    val lentTimes: Int,
    val borrowedTimes: Int,
    val lentNow: Int,
    // 0–100. null = the user hasn't given anything back yet.
    val onTimePercent: Int?,
    val lentTo: List<PersonCount>,
    val borrowedFrom: List<PersonCount>,
    val mostBorrowed: List<BookCount>,
    val owned: Int,
    val ownedRead: Int,
    // Copies added in that year. null = all time.
    val added: Int?,
)

// One year of reading: 12 numbers, January first.
data class ReadingYear(val year: Int, val total: Int, val months: List<Int>, val averagePerMonth: Double)

data class AuthorCount(val name: String, val books: Int)

data class PersonCount(val name: String, val photoUrl: String?, val count: Int)

// isbn = null: a book without one, so it can't open Book details.
data class BookCount(val isbn: String?, val title: String, val coverUrl: String?, val count: Int)

class StatsRepository(private val api: StatsApi = ApiClient.stats) {

    // year = null: all time.
    suspend fun stats(year: Int? = null): UserStats {
        val dto = api.stats(ZoneId.systemDefault().id, year)
        val reading = dto.reading
        val lending = dto.lending
        return UserStats(
            year = dto.year,
            years = reading.years.map { ReadingYear(it.year, it.total, it.months, it.averagePerMonth) },
            reading = reading.reading,
            toRead = reading.toRead,
            favorites = reading.favorites,
            favoriteAuthor = reading.favoriteAuthor?.let { AuthorCount(it.name, it.books) },
            lentTimes = lending.lentTimes,
            borrowedTimes = lending.borrowedTimes,
            lentNow = lending.lentNow,
            onTimePercent = lending.onTimePercent,
            lentTo = lending.lentTo.map { it.toPersonCount() },
            borrowedFrom = lending.borrowedFrom.map { it.toPersonCount() },
            mostBorrowed = lending.mostBorrowed.map { BookCount(it.isbn, it.title, serverUrl(it.coverUrl), it.count) },
            owned = dto.library.owned,
            ownedRead = dto.library.ownedRead,
            added = dto.library.added,
        )
    }

    private fun PersonCountDto.toPersonCount() = PersonCount(person.name, serverUrl(person.photoUrl), count)
}
