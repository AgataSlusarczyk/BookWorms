package com.bookworms.app.data.network

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// The lists the user makes themselves on My lists ("Your lists"). Only the user sees them,
// and their friends too once a list is "Visible to friends".
// Favorites isn't here – it's the heart (ShelfApi).
interface ListsApi {

    // Newest first. With bookId, each list also says whether that book is on it (containsBook).
    @GET("me/lists")
    suspend fun lists(@Query("bookId") bookId: String? = null): List<ListSummaryDto>

    // 409 LIST_NAME_TAKEN when another of the user's lists has this name.
    @POST("me/lists")
    suspend fun create(@Body request: ListRequestDto): ListSummaryDto

    @GET("me/lists/{id}")
    suspend fun list(@Path("id") id: String): ListDetailsDto

    @PUT("me/lists/{id}")
    suspend fun update(@Path("id") id: String, @Body request: ListRequestDto): ListSummaryDto

    @DELETE("me/lists/{id}")
    suspend fun delete(@Path("id") id: String): Response<Unit>

    // Adding a book that's there already is fine, and so is taking off one that isn't.
    @PUT("me/lists/{id}/books/{bookId}")
    suspend fun addBook(@Path("id") id: String, @Path("bookId") bookId: String): Response<Unit>

    @DELETE("me/lists/{id}/books/{bookId}")
    suspend fun removeBook(@Path("id") id: String, @Path("bookId") bookId: String): Response<Unit>
}

@Serializable
data class ListRequestDto(
    val name: String,
    val description: String? = null,
    val visibleToFriends: Boolean? = null,
)

@Serializable
data class ListSummaryDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val bookCount: Int = 0,
    val visibleToFriends: Boolean = false,
    // Only when asked about one book.
    val containsBook: Boolean? = null,
)

@Serializable
data class ListDetailsDto(
    val id: String,
    val name: String,
    val description: String? = null,
    val visibleToFriends: Boolean = false,
    // Newest first.
    val books: List<ListBookDto> = emptyList(),
)

@Serializable
data class ListBookDto(
    val book: BookSummaryDto,
    val addedAt: String? = null,
    // AVAILABLE or BORROWED in the user's groups. null = nobody there has it to lend.
    val availability: String? = null,
)
