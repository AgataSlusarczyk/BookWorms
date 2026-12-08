package com.bookworms.app.data.network

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

// A friend, or someone found by search. The server never sends emails here.
@Serializable
data class FriendDto(
    val id: String,
    val name: String,
    val username: String = "",
    // A path on the server, e.g. "/photos/<file>.jpg". null = no photo.
    val photoUrl: String? = null,
)

@Serializable
data class FriendBookDto(
    val copyId: String,
    val isbn: String? = null,
    val title: String,
    val authors: String? = null,
    val publishedYear: Int? = null,
    // A path on the server, e.g. "/covers/<file>.jpg". null = no cover.
    val coverUrl: String? = null,
)

@Serializable
data class FriendRequestDto(
    val id: String,
    val requesterId: String,
    val requesterName: String,
    val requesterUsername: String = "",
    val requesterPhotoUrl: String? = null,
)

// A friend's Lists tab.
@Serializable
data class FriendListsDto(
    val shelves: List<FriendShelfDto> = emptyList(),
    val lists: List<ListSummaryDto> = emptyList(),
)

@Serializable
data class FriendShelfDto(
    val shelf: String,
    val bookCount: Int = 0,
)

// By id, from search.
@Serializable
data class SendFriendRequestBody(
    val userId: String,
)

interface FriendsApi {

    @GET("friends")
    suspend fun getFriends(): List<FriendDto>

    @GET("friends/{friendId}/books")
    suspend fun getFriendBooks(@Path("friendId") friendId: String): List<FriendBookDto>

    // Their read books, the newest first, without the ones they hid. The tags are for the user.
    @GET("friends/{friendId}/read")
    suspend fun getFriendRead(@Path("friendId") friendId: String): List<ListBookDto>

    // The shelves and lists they show to friends.
    @GET("friends/{friendId}/lists")
    suspend fun getFriendLists(@Path("friendId") friendId: String): FriendListsDto

    // Their "Books that made me", the first one first.
    @GET("friends/{friendId}/profile-books")
    suspend fun getFriendProfileBooks(@Path("friendId") friendId: String): List<BookSummaryDto>

    // shelf = FAVORITES, TO_READ or READING.
    @GET("friends/{friendId}/shelves/{shelf}")
    suspend fun getFriendShelf(@Path("friendId") friendId: String, @Path("shelf") shelf: String): List<ListBookDto>

    @GET("friends/{friendId}/lists/{listId}")
    suspend fun getFriendList(@Path("friendId") friendId: String, @Path("listId") listId: String): ListDetailsDto

    @GET("friends/requests")
    suspend fun getIncomingRequests(): List<FriendRequestDto>

    @GET("friends/search")
    suspend fun searchUsers(@Query("query") query: String): List<FriendDto>

    @POST("friends/requests")
    suspend fun sendRequest(@Body body: SendFriendRequestBody)

    @POST("friends/requests/{id}/accept")
    suspend fun acceptRequest(@Path("id") requestId: String)

    @POST("friends/requests/{id}/reject")
    suspend fun rejectRequest(@Path("id") requestId: String)

    @DELETE("friends/{userId}")
    suspend fun removeFriend(@Path("userId") userId: String)
}
