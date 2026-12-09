package com.bookworms.app.ui.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.ChangePasswordRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

enum class ChangePasswordError {
    WrongCurrentPassword,
    InvalidNewPassword,
    ServerUnreachable,
}

data class ChangePasswordUiState(
    val saving: Boolean = false,
    val error: ChangePasswordError? = null,
    val saved: Boolean = false,
)

class ChangePasswordViewModel : ViewModel() {

    private val _state = MutableStateFlow(ChangePasswordUiState())
    val state: StateFlow<ChangePasswordUiState> = _state.asStateFlow()

    fun clearError() = _state.update { it.copy(error = null) }

    fun changePassword(currentPassword: String, newPassword: String) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val error = try {
                ApiClient.profile.changePassword(ChangePasswordRequestDto(currentPassword, newPassword))
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
                when {
                    e.code() == 400 && "WRONG_PASSWORD" in body -> ChangePasswordError.WrongCurrentPassword
                    e.code() == 400 -> ChangePasswordError.InvalidNewPassword
                    else -> ChangePasswordError.ServerUnreachable
                }
            } catch (e: Exception) {
                Log.w("BookWorms", "Changing password failed", e)
                ChangePasswordError.ServerUnreachable
            }
            _state.update { it.copy(saving = false, error = error, saved = error == null) }
        }
    }
}