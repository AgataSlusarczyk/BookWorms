package com.bookworms.app.data.network

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// The public book catalog on our server. Reading works without logging in.
interface BooksApi {

    // No query = the newest books. Otherwise books whose title, author or ISBN contains it.
    @GET("books")
    suspend fun getBooks(
        @Query("query") query: String? = null,
        @Query("limit") limit: Int? = null,
    ): List<BookSummaryDto>

    // The Library: books the user or people in their groups have, newest first. Needs logging in.
    @GET("me/library")
    suspend fun library(@Query("limit") limit: Int? = null): List<BookSummaryDto>

    // Books from Google Books and Open Library by title (and author), not saved anywhere – for Add book, when nobody
    // knows the scanned ISBN. Needs logging in. A query shorter than 3 letters gives an empty list.
    @GET("books/online")
    suspend fun searchOnline(@Query("query") query: String): List<FoundBookDto>

    // Everything about one book. The ISBN may have dashes.
    @GET("books/isbn/{isbn}")
    suspend fun getBookByIsbn(@Path("isbn") isbn: String): BookDetailsDto

    // The book's ratings. Works without logging in – then myRating is always null.
    @GET("books/{bookId}/reviews")
    suspend fun getReviews(@Path("bookId") bookId: String): BookReviewsDto

    // Needs logging in. Rating again changes the old rating. Answers with the ratings after the change.
    @PUT("books/{bookId}/review")
    suspend fun rate(@Path("bookId") bookId: String, @Body request: RateBookRequestDto): BookReviewsDto

    @DELETE("books/{bookId}/review")
    suspend fun removeRating(@Path("bookId") bookId: String): BookReviewsDto

    // My public comment. Sending it again changes the old one; the stars stay. Needs logging in.
    @PUT("books/{bookId}/review/comment")
    suspend fun comment(@Path("bookId") bookId: String, @Body request: CommentRequestDto): BookReviewsDto

    // What each of the user's groups says about the book. Needs logging in.
    @GET("books/{bookId}/group-comments")
    suspend fun groupComments(@Path("bookId") bookId: String): List<GroupDiscussionDto>

    // A comment in a group's discussion, or a reply (parentId). Only for members of the group.
    @POST("groups/{groupId}/books/{bookId}/comments")
    suspend fun postGroupComment(
        @Path("groupId") groupId: String,
        @Path("bookId") bookId: String,
        @Body request: CommentRequestDto,
    ): GroupCommentDto
}

@Serializable
data class CommentRequestDto(
    val content: String,
    val hasSpoilers: Boolean = false,
    // Only for a reply in a group: the comment it answers.
    val parentId: String? = null,
)

@Serializable
data class GroupDiscussionDto(
    val groupId: String,
    val groupName: String,
    // The newest first.
    val comments: List<GroupCommentDto> = emptyList(),
)

@Serializable
data class GroupCommentDto(
    val id: String,
    val author: PersonDto,
    val content: String,
    val hasSpoilers: Boolean = false,
    // e.g. "2026-11-14T20:15:00Z".
    val createdAt: String,
    // The oldest first.
    val replies: List<GroupCommentDto> = emptyList(),
)

@Serializable
data class RateBookRequestDto(
    // Whole stars, 1–5.
    val rating: Int,
)

@Serializable
data class BookReviewsDto(
    // In stars, e.g. 4.5. null when nobody rated the book yet.
    val average: Double? = null,
    val count: Int = 0,
    val myRating: Int? = null,
    // The user's own public comment, for editing it. null = none.
    val myComment: String? = null,
    val myCommentHasSpoilers: Boolean = false,
    // The newest first.
    val reviews: List<ReviewDto> = emptyList(),
)

@Serializable
data class ReviewDto(
    val id: String,
    val authorName: String,
    val authorPhotoUrl: String? = null,
    // null = only words, no stars.
    val rating: Int? = null,
    // null = only stars, no words.
    val content: String? = null,
    val hasSpoilers: Boolean = false,
    // e.g. "2026-11-14T20:15:00Z".
    val updatedAt: String,
)

// A book as the server sends it in a list.
@Serializable
data class BookSummaryDto(
    val id: String,
    val isbn: String? = null,
    val title: String,
    val authors: String? = null,
    val publishedYear: Int? = null,
    // A path on our server, e.g. "/covers/9788308075197.jpg".
    val coverUrl: String? = null,
)

// A book found on Google Books or Open Library by its title. Not in our catalog.
@Serializable
data class FoundBookDto(
    val title: String,
    val authors: String,
    val isbn: String? = null,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val pageCount: Int? = null,
    val description: String? = null,
    // A full address on Google or Open Library, not on our server.
    val coverUrl: String? = null,
)

// One book with everything the details screen needs.
@Serializable
data class BookDetailsDto(
    val id: String,
    val isbn: String? = null,
    val title: String,
    val authors: String? = null,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val pageCount: Int? = null,
    val description: String? = null,
    val coverUrl: String? = null,
    // Genre codes, e.g. ["SCI_FI"].
    val genres: List<String> = emptyList(),
)
