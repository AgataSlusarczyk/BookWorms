package com.bookworms.server.auth.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ForgotPasswordRequest(
	@NotBlank
	@Email
	val email: String,
)

data class ResetPasswordRequest(
	@NotBlank
	@Email
	val email: String,

	@NotBlank
	val code: String,

	@NotBlank
	@Size(min = 10, max = 100)
	val newPassword: String,
)