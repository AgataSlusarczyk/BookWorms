package com.bookworms.app.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.ForgotPasswordRequestDto
import com.bookworms.app.data.network.ResetPasswordRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

enum class ForgotPasswordError {
    InvalidResetCode,
    InvalidNewPassword,
    ServerError,
    ServerUnreachable,
}

data class ForgotPasswordUiState(
    val email: String = "",
    val code: String = "",
    val newPassword: String = "",
    val repeatPassword: String = "",
    val codeSent: Boolean = false,
    val loading: Boolean = false,
    val error: ForgotPasswordError? = null,
    val resetDone: Boolean = false,
) {
    val canSendCode: Boolean get() = isValidEmail(email) && !loading
    val canReset: Boolean
        get() = code.trim().length == 6 &&
            isStrongPassword(newPassword) &&
            repeatPassword == newPassword &&
            !loading
}

class ForgotPasswordViewModel : ViewModel() {

    private val _state = MutableStateFlow(ForgotPasswordUiState())
    val state: StateFlow<ForgotPasswordUiState> = _state.asStateFlow()

    fun onEmailChange(email: String) = _state.update { it.copy(email = email, error = null) }
    fun onCodeChange(code: String) = _state.update { it.copy(code = code, error = null) }
    fun onNewPasswordChange(password: String) = _state.update { it.copy(newPassword = password, error = null) }
    fun onRepeatPasswordChange(password: String) = _state.update { it.copy(repeatPassword = password, error = null) }
    fun useDifferentEmail() = _state.update { it.copy(codeSent = false, code = "", newPassword = "", repeatPassword = "", error = null) }

    fun sendCode() {
        val current = _state.value
        if (!current.canSendCode) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val error = try {
                ApiClient.auth.forgotPassword(ForgotPasswordRequestDto(current.email.trim()))
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                Log.w("BookWorms", "Forgot password failed with HTTP ${e.code()}", e)
                ForgotPasswordError.ServerError
            } catch (e: Exception) {
                Log.w("BookWorms", "Forgot password failed", e)
                ForgotPasswordError.ServerUnreachable
            }
            _state.update { it.copy(loading = false, error = error, codeSent = error == null) }
        }
    }

    fun resetPassword() {
        val current = _state.value
        if (!current.canReset) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val error = try {
                ApiClient.auth.resetPassword(
                    ResetPasswordRequestDto(
                        email = current.email.trim(),
                        code = current.code.trim(),
                        newPassword = current.newPassword,
                    ),
                )
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
                when {
                    e.code() == 400 && "INVALID_RESET_CODE" in body -> ForgotPasswordError.InvalidResetCode
                    e.code() == 400 -> ForgotPasswordError.InvalidNewPassword
                    else -> ForgotPasswordError.ServerError
                }
            } catch (e: Exception) {
                Log.w("BookWorms", "Reset password failed", e)
                ForgotPasswordError.ServerUnreachable
            }
            _state.update { it.copy(loading = false, error = error, resetDone = error == null) }
        }
    }
}
