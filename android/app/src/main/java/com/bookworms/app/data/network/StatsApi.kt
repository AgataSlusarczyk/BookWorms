package com.bookworms.app.data.network

import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

// The logged-in user's statistics – the Statistics screen.
interface StatsApi {

    // zone: the phone's time zone, e.g. "Europe/Warsaw", so a book read just after midnight lands in the right month.
    // year: only that year's favorite author, loans and added books. null = all time (left out of the address).
    @GET("me/stats")
    suspend fun stats(@Query("zone") zone: String, @Query("year") year: Int? = null): StatsDto
}

@Serializable
data class StatsDto(
    // The year asked for. null = all time.
    val year: Int? = null,
    val reading: ReadingStatsDto,
    val lending: LendingStatsDto,
    val library: LibraryStatsDto,
)

@Serializable
data class ReadingStatsDto(
    // Every year from the one the user joined in to this one, the newest first – whatever year was asked for.
    val years: List<ReadingYearDto>,
    val reading: Int,
    val toRead: Int,
    val favorites: Int,
    val favoriteAuthor: AuthorCountDto? = null,
)

@Serializable
data class ReadingYearDto(
    val year: Int,
    val total: Int,
    // 12 numbers, January first.
    val months: List<Int>,
    val averagePerMonth: Double,
)

@Serializable
data class AuthorCountDto(val name: String, val books: Int)

@Serializable
data class LendingStatsDto(
    val lentTimes: Int,
    val borrowedTimes: Int,
    val lentNow: Int,
    // 0–100. null = nothing given back yet.
    val onTimePercent: Int? = null,
    val lentTo: List<PersonCountDto>,
    val borrowedFrom: List<PersonCountDto>,
    val mostBorrowed: List<BookCountDto>,
)

@Serializable
data class PersonCountDto(val person: PersonDto, val count: Int)

@Serializable
data class BookCountDto(
    val bookId: String,
    val isbn: String? = null,
    val title: String,
    val coverUrl: String? = null,
    val count: Int,
)

@Serializable
data class LibraryStatsDto(
    val owned: Int,
    val ownedRead: Int,
    // Copies added in the year asked for. null = all time was asked for.
    val added: Int? = null,
)
