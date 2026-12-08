package com.bookworms.app.data.network

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.POST

// Signing up and logging in on our server.
interface AuthApi {

    // Answers 409 with code EMAIL_TAKEN or USERNAME_TAKEN when someone already has this email or username.
    // Gives no token – log in after it.
    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequestDto): UserDto

    // Answers 401 (code INVALID_CREDENTIALS) for a wrong email or password.
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequestDto): LoginResponseDto

    @POST("auth/forgot-password")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequestDto)

    @POST("auth/reset-password")
    suspend fun resetPassword(@Body request: ResetPasswordRequestDto)
}

@Serializable
data class RegisterRequestDto(
    val name: String,
    val username: String,
    val email: String,
    val password: String,
)

@Serializable
data class LoginRequestDto(
    val email: String,
    val password: String,
)

@Serializable
data class ForgotPasswordRequestDto(
    val email: String,
)

@Serializable
data class ResetPasswordRequestDto(
    val email: String,
    val code: String,
    val newPassword: String,
)

// token goes into the Authorization header of the next requests (see ApiClient).
@Serializable
data class LoginResponseDto(
    val token: String,
    val user: UserDto,
)

@Serializable
data class UserDto(
    val id: String,
    val name: String,
    val username: String,
    val email: String,
    // A path on our server, e.g. "/photos/<file>.jpg", or null when there's no photo.
    val photoUrl: String? = null,
    // USER or SYSTEM_ADMIN. An older server doesn't send it – then nobody is an admin.
    val role: String = "USER",
)