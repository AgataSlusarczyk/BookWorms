package com.bookworms.app.data.network

import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path

// The logged-in user's own books (copies) on our server. Every call needs the login token.
interface CopiesApi {

    // Newest first.
    @GET("me/copies")
    suspend fun myCopies(): List<CopyDto>

    // A book with this ISBN already in the catalog gets the copy (the typed title is then not used).
    // Answers 400 (code INVALID_ISBN) for an ISBN that doesn't have 10 or 13 digits.
    @POST("me/copies")
    suspend fun addCopy(@Body request: AddCopyRequestDto): CopyDto

    @PATCH("copies/{id}")
    suspend fun changeAvailability(@Path("id") id: String, @Body request: ChangeAvailabilityRequestDto): CopyDto

    // "Visible in" on My copy. Only the user's own groups – any other answers 400 (code NOT_GROUP_MEMBER).
    @PUT("copies/{id}/groups")
    suspend fun changeGroups(@Path("id") id: String, @Body request: ChangeGroupsRequestDto): CopyDto

    // Only for a book the user typed in by hand (canEditBook) – otherwise 403 (code BOOK_NOT_EDITABLE).
    @PUT("copies/{id}/book")
    suspend fun editBook(@Path("id") id: String, @Body request: EditBookRequestDto): CopyDto

    // The user's own description – for any of their books, also one from the catalog. Blank = the catalog's again.
    @PUT("copies/{id}/description")
    suspend fun changeDescription(@Path("id") id: String, @Body request: ChangeDescriptionRequestDto): CopyDto

    // The user's own photo of the cover, in the part called "cover" – only this copy shows it.
    // Answers 400 when it isn't a picture and 413 when it's too big. An older own photo is removed.
    @Multipart
    @PUT("copies/{id}/cover")
    suspend fun changeCover(@Path("id") id: String, @Part cover: MultipartBody.Part): CopyDto

    // Back to the catalog's cover.
    @DELETE("copies/{id}/cover")
    suspend fun removeCover(@Path("id") id: String): CopyDto

    // Answers 409 (code COPY_LENT) while someone has the book.
    // Response<Unit>, because the server answers 204 with no body.
    @DELETE("copies/{id}")
    suspend fun removeCopy(@Path("id") id: String): Response<Unit>
}

@Serializable
data class CopyDto(
    val id: String,
    // AVAILABLE, UNAVAILABLE or LOST. Being lent out isn't here – it comes from the loans.
    val availability: String,
    val book: CopyBookDto,
    // true = the user typed this book in by hand, so they can edit it.
    val canEditBook: Boolean = false,
    // The user's own description, or null when they use the catalog's (book.description).
    val description: String? = null,
    // true = book.coverUrl is the user's own photo of this copy, not the catalog's cover.
    val ownCover: Boolean = false,
    // The user's groups that can see it.
    val groupIds: List<String> = emptyList(),
)

@Serializable
data class CopyBookDto(
    val id: String,
    val isbn: String? = null,
    val title: String,
    val authors: String? = null,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val description: String? = null,
    // A path on our server, e.g. "/covers/9788308075197.jpg".
    val coverUrl: String? = null,
)

@Serializable
data class AddCopyRequestDto(
    val isbn: String? = null,
    val title: String,
    val authors: String,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val description: String? = null,
    // true = the user already has this book and wants another copy anyway.
    val addAnother: Boolean = false,
)

@Serializable
data class EditBookRequestDto(
    val title: String,
    val authors: String,
    val publisher: String? = null,
    val publishedYear: Int? = null,
    val description: String? = null,
)

@Serializable
data class ChangeAvailabilityRequestDto(
    val availability: String,
)

@Serializable
data class ChangeGroupsRequestDto(
    val groupIds: List<String>,
)

@Serializable
data class ChangeDescriptionRequestDto(
    val description: String?,
)
