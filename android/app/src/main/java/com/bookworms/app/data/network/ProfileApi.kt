package com.bookworms.app.data.network

import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Query
import retrofit2.http.Streaming

// The logged-in user's own profile.
interface ProfileApi {

    // The logged-in user as the server sees them now, e.g. after an admin made them a system admin.
    @GET("me")
    suspend fun me(): UserDto

    // Sends all three fields, changed or not. Answers 409 with code EMAIL_TAKEN or USERNAME_TAKEN
    // when someone else already has them, and 400 when a field isn't accepted.
    @PUT("me")
    suspend fun updateProfile(@Body request: UpdateProfileRequestDto): UserDto

    @PUT("me/password")
    suspend fun changePassword(@Body request: ChangePasswordRequestDto)

    // The photo as a file in a form, in the part called "photo". Answers 400 when it isn't a picture
    // and 413 when it's too big. The old photo is removed.
    @Multipart
    @PUT("me/photo")
    suspend fun changePhoto(@Part photo: MultipartBody.Part): UserDto

    @DELETE("me/photo")
    suspend fun removePhoto(): UserDto

    // Export data: everything of the user's as a file, format = "json" or "csv".
    // Streaming, so the file goes straight to where it's saved instead of all into memory first.
    @Streaming
    @GET("me/export")
    suspend fun export(@Query("format") format: String): ResponseBody

    // Import data: a JSON file from Export data, in the part called "file". It only adds, never removes.
    // Answers 400 with INVALID_IMPORT_FILE (not an export file) or UNSUPPORTED_VERSION (from a newer app),
    // and 413 when it's too big.
    @Multipart
    @POST("me/import")
    suspend fun importData(@Part file: MultipartBody.Part): ImportResultDto

    // "Books that made me", the first one first.
    @GET("me/profile-books")
    suspend fun profileBooks(): List<BookSummaryDto>

    // Replaces them all. Up to 5, each once – otherwise 400.
    @PUT("me/profile-books")
    suspend fun setProfileBooks(@Body request: ProfileBooksRequestDto): List<BookSummaryDto>
}

// What Import data did. The server sends each part's count too; the app only needs the totals.
@Serializable
data class ImportResultDto(
    val added: Int,
    val alreadyThere: Int,
    val skipped: Int,
)

@Serializable
data class ProfileBooksRequestDto(val bookIds: List<String>)

@Serializable
data class UpdateProfileRequestDto(
    val name: String,
    val username: String,
    val email: String,
)

@Serializable
data class ChangePasswordRequestDto(
    val currentPassword: String,
    val newPassword: String,
)