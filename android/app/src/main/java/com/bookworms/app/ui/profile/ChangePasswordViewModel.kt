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

data class ChangePasswordUiState(
    val saving: Boolean = false,
    val error: String? = null,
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
                if (e.code() == 400) "Current password is incorrect" else "Could not change password (${e.code()})"
            } catch (e: Exception) {
                Log.w("BookWorms", "Changing password failed", e)
                "Could not connect to server"
            }
            _state.update { it.copy(saving = false, error = error, saved = error == null) }
        }
    }
}