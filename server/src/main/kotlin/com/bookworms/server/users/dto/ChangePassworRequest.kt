package com.bookworms.server.users.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class ChangePasswordRequest(
	@NotBlank
	val currentPassword: String,

	@NotBlank
	@Size(min = 10, max = 100)
	val newPassword: String,
)