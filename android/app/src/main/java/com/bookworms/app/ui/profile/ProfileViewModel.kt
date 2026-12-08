package com.bookworms.app.ui.profile

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.R
import com.bookworms.app.data.ExportFormat
import com.bookworms.app.data.ImportFileTooBigException
import com.bookworms.app.data.InvalidImportFileException
import com.bookworms.app.data.MyBooksRepository
import com.bookworms.app.data.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: MyBooksRepository = MyBooksRepository(),
    private val profileRepository: ProfileRepository = ProfileRepository(),
) : ViewModel() {

    // null until the server answers, so no made-up number shows up for a moment.
    private val _booksCount = MutableStateFlow<Int?>(null)
    val booksCount: StateFlow<Int?> = _booksCount.asStateFlow()

    // true while Export data downloads the file – the button shows a spinning circle and waits.
    private val _exporting = MutableStateFlow(false)
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()

    // true while Import data sends the file – the row shows "Importing…" and can't be tapped.
    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    // Short messages (Toast) about how Export data and Import data went, each shown once.
    private val _messages = Channel<ProfileMessage>(Channel.BUFFERED)
    val messages: Flow<ProfileMessage> = _messages.receiveAsFlow()

    // Asked every time Profile opens, because the user may have just added or removed a book in My books.
    fun refresh() {
        viewModelScope.launch {
            try {
                _booksCount.value = repository.count()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Not worth an error on the screen – the number just stays as it was.
                Log.w("BookWorms", "Counting my books failed", e)
            }
        }
    }

    // target = the file the user just made in the system's "Save as".
    fun export(format: ExportFormat, resolver: ContentResolver, target: Uri) {
        if (_exporting.value) return
        _exporting.value = true
        viewModelScope.launch {
            try {
                profileRepository.export(format, resolver, target)
                _messages.send(ProfileMessage.Text(R.string.export_saved))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Export data failed", e)
                _messages.send(ProfileMessage.Text(R.string.export_failed))
            } finally {
                _exporting.value = false
            }
        }
    }

    // source = the file the user picked, a JSON from Export data.
    fun importData(resolver: ContentResolver, source: Uri) {
        if (_importing.value) return
        _importing.value = true
        viewModelScope.launch {
            try {
                val result = profileRepository.importData(resolver, source)
                _messages.send(ProfileMessage.Imported(result.added, result.skipped))
                // The file may have brought new books, so the number next to My books changes.
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: InvalidImportFileException) {
                _messages.send(ProfileMessage.Text(if (e.newerApp) R.string.import_newer_app else R.string.import_invalid_file))
            } catch (e: ImportFileTooBigException) {
                _messages.send(ProfileMessage.Text(R.string.import_too_big))
            } catch (e: Exception) {
                Log.w("BookWorms", "Import data failed", e)
                _messages.send(ProfileMessage.Text(R.string.import_failed))
            } finally {
                _importing.value = false
            }
        }
    }
}

// A message for a Toast on Profile.
sealed interface ProfileMessage {
    data class Text(@StringRes val text: Int) : ProfileMessage

    // added = new things in the account; skipped = entries in the file that couldn't be used.
    data class Imported(val added: Int, val skipped: Int) : ProfileMessage
}
