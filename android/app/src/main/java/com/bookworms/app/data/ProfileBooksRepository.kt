package com.bookworms.app.data

import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.BookSummaryDto
import com.bookworms.app.data.network.FriendsApi
import com.bookworms.app.data.network.ProfileApi
import com.bookworms.app.data.network.ProfileBooksRequestDto

// The most books "Books that made me" can have – the server refuses more.
const val MaxProfileBooks = 5

// One of the books on a profile. isbn = null: a book that can't be opened (Book details needs the ISBN).
data class ProfileBook(
    val bookId: String,
    val isbn: String?,
    val title: String,
    val author: String,
    val coverUrl: String?,
)

// "Books that made me": the user's own (they pick them) and a friend's (only to look at).
class ProfileBooksRepository(
    private val profile: ProfileApi = ApiClient.profile,
    private val friends: FriendsApi = ApiClient.friends,
) {
    suspend fun mine(): List<ProfileBook> = profile.profileBooks().map { it.toProfileBook() }

    suspend fun friends(friendId: String): List<ProfileBook> = friends.getFriendProfileBooks(friendId).map { it.toProfileBook() }

    // In this order – the first one is shown first. Answers with what the server saved.
    suspend fun set(books: List<ProfileBook>): List<ProfileBook> =
        profile.setProfileBooks(ProfileBooksRequestDto(books.map { it.bookId })).map { it.toProfileBook() }
}

private fun BookSummaryDto.toProfileBook() = ProfileBook(
    bookId = id,
    isbn = isbn,
    title = title,
    author = authors.orEmpty(),
    coverUrl = serverUrl(coverUrl),
)
