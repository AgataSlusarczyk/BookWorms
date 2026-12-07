package com.bookworms.app.data

import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.PersonCountDto
import com.bookworms.app.data.network.StatsApi
import java.time.ZoneId

// The numbers on the Statistics screen.
data class UserStats(
    // The newest year first. This year is always there.
    val years: List<ReadingYear>,
    val reading: Int,
    val toRead: Int,
    val favorites: Int,
    // null = nothing read yet.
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
)

// One year of reading: 12 numbers, January first.
data class ReadingYear(val year: Int, val total: Int, val months: List<Int>, val averagePerMonth: Double)

data class AuthorCount(val name: String, val books: Int)

data class PersonCount(val name: String, val photoUrl: String?, val count: Int)

// isbn = null: a book without one, so it can't open Book details.
data class BookCount(val isbn: String?, val title: String, val coverUrl: String?, val count: Int)

class StatsRepository(private val api: StatsApi = ApiClient.stats) {

    suspend fun stats(): UserStats {
        val dto = api.stats(ZoneId.systemDefault().id)
        val reading = dto.reading
        val lending = dto.lending
        return UserStats(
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
        )
    }

    private fun PersonCountDto.toPersonCount() = PersonCount(person.name, serverUrl(person.photoUrl), count)
}
