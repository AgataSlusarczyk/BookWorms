package com.bookworms.server.auth

import com.bookworms.server.auth.dto.ForgotPasswordRequest
import com.bookworms.server.auth.dto.LoginRequest
import com.bookworms.server.auth.dto.LoginResponse
import com.bookworms.server.auth.dto.RegisterRequest
import com.bookworms.server.auth.dto.ResetPasswordRequest
import com.bookworms.server.common.ApiException
import com.bookworms.server.users.User
import com.bookworms.server.users.UserRepository
import com.bookworms.server.users.UserStatus
import com.bookworms.server.users.UsernameAlreadyTakenException
import com.bookworms.server.users.dto.toResponse
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.mail.MailException
import org.springframework.mail.SimpleMailMessage
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

@Service
class AuthService(
	private val userRepository: UserRepository,
	private val passwordEncoder: PasswordEncoder,
	private val tokenService: TokenService,
	private val mailSender: JavaMailSender,
	@Value("\${spring.mail.username:projekt.fas.io@gmail.com}")
	private val fromEmail: String,
) {

	private val logger = LoggerFactory.getLogger(AuthService::class.java)
	private val random = SecureRandom()
	private val resetCodes = ConcurrentHashMap<String, ResetEntry>()

	private data class ResetEntry(
		val code: String,
		val expiresAt: Instant,
		val failedAttempts: Int = 0,
	)

	@Transactional
	fun register(request: RegisterRequest): User {
		val email = request.email.lowercase()
		if (userRepository.existsByEmail(email)) {
			throw EmailAlreadyTakenException()
		}
		val username = request.username.lowercase()
		if (userRepository.existsByUsername(username)) {
			throw UsernameAlreadyTakenException()
		}
		val user = User(
			name = request.name.trim(),
			username = username,
			email = email,
			passwordHash = passwordEncoder.encode(request.password)!!,
		)
		return userRepository.save(user)
	}

	@Transactional(readOnly = true)
	fun login(request: LoginRequest): LoginResponse {
		val user = userRepository.findByEmail(request.email.lowercase())
		if (user == null || !passwordEncoder.matches(request.password, user.passwordHash)) {
			throw InvalidCredentialsException()
		}
		// Only after the password, so nobody learns that an email is blocked without knowing the password.
		if (user.status == UserStatus.BLOCKED) {
			throw AccountBlockedException()
		}
		return LoginResponse(
			token = tokenService.createToken(user),
			user = user.toResponse(),
		)
	}

		fun forgotPassword(request: ForgotPasswordRequest) {
		val email = request.email.trim().lowercase()
		if (!userRepository.existsByEmail(email)) return

		val code = String.format("%06d", random.nextInt(1_000_000))
		resetCodes[email] = ResetEntry(code, Instant.now().plus(Duration.ofMinutes(15)))

		val message = SimpleMailMessage().apply {
			from = fromEmail
			setTo(email)
			subject = "BookWorms – Password reset code"
			text = """
				Hi,

				Your password reset code is: $code

				This code is valid for 15 minutes. If you didn't request a password reset, you can ignore this email.
			""".trimIndent()
		}
		try {
			mailSender.send(message)
		} catch (e: MailException) {
			resetCodes.remove(email)
			logger.error("Failed to send password reset email", e)
			throw ApiException(
				HttpStatus.SERVICE_UNAVAILABLE,
				"EMAIL_SEND_FAILED",
				"Could not send password reset email",
			)
		}
	}


	@Transactional
	fun resetPassword(request: ResetPasswordRequest) {
		val email = request.email.trim().lowercase()
		val submittedCode = request.code.trim()
		val now = Instant.now()
		var matched = false

		resetCodes.compute(email) { _, entry ->
			when {
				entry == null || now.isAfter(entry.expiresAt) -> null
				entry.code == submittedCode -> {
					matched = true
					null
				}
				else -> {
					val attempts = entry.failedAttempts + 1
					if (attempts >= MAX_RESET_ATTEMPTS) null else entry.copy(failedAttempts = attempts)
				}
			}
		}

		if (!matched) {
			throw ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_CODE", "Invalid or expired reset code")
		}

		val user = userRepository.findByEmail(email)
			?: throw ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_CODE", "Invalid or expired reset code")

		user.passwordHash = passwordEncoder.encode(request.newPassword)!!
	}

	private companion object {
		const val MAX_RESET_ATTEMPTS = 5
	}
}

class EmailAlreadyTakenException :
	ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Email is already taken")

class InvalidCredentialsException :
	ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password")

// A system admin blocked the account. 403 at login; 401 with the same code for a token given out before (BlockedUserFilter).
class AccountBlockedException :
	ApiException(HttpStatus.FORBIDDEN, ACCOUNT_BLOCKED, "This account is blocked")

const val ACCOUNT_BLOCKED = "ACCOUNT_BLOCKED"
