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
import com.bookworms.app.data.ProfileBook
import com.bookworms.app.data.ProfileBooksRepository
import com.bookworms.app.data.ProfileRepository
import com.bookworms.app.data.StatsRepository
import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.FriendsApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.Year

// The numbers and "Books that made me" on top of Profile. Each is null until the server answers,
// so no made-up number or empty row shows up for a moment. When the server can't be reached,
// they stay as they were (null the first time – then that part of the screen just isn't there).
class ProfileViewModel(
    private val repository: MyBooksRepository = MyBooksRepository(),
    private val profile: ProfileRepository = ProfileRepository(),
    private val profileBooks: ProfileBooksRepository = ProfileBooksRepository(),
    private val stats: StatsRepository = StatsRepository(),
    private val friends: FriendsApi = ApiClient.friends,
) : ViewModel() {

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

    // Books marked read this year.
    private val _readThisYear = MutableStateFlow<Int?>(null)
    val readThisYear: StateFlow<Int?> = _readThisYear.asStateFlow()

    private val _friendsCount = MutableStateFlow<Int?>(null)
    val friendsCount: StateFlow<Int?> = _friendsCount.asStateFlow()

    private val _books = MutableStateFlow<List<ProfileBook>?>(null)
    val books: StateFlow<List<ProfileBook>?> = _books.asStateFlow()

    // Asked every time Profile opens, because the user may have just added a book, picked books or made a friend.
    fun refresh() {
        update(_booksCount, "Counting my books") { repository.count() }
        update(_readThisYear, "Counting this year's books") {
            val thisYear = Year.now().value
            stats.stats().years.firstOrNull { it.year == thisYear }?.total ?: 0
        }
        update(_friendsCount, "Counting friends") { friends.getFriends().size }
        viewModelScope.launch {
            try {
                _books.value = profileBooks.mine()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Without the server: the books saved on the phone, unless fresher ones are on the screen already.
                Log.w("BookWorms", "Loading profile books failed", e)
                if (_books.value == null) _books.value = profileBooks.savedMine()
            }
        }
        // The name, photo and admin role as the server has them – they may have changed on another phone or by an admin.
        viewModelScope.launch {
            try {
                profile.refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // What's saved on the phone stays.
                Log.w("BookWorms", "Refreshing the profile failed", e)
            }
        }
    }

    // Not worth an error on the screen – the value just stays as it was.
    private fun <T> update(state: MutableStateFlow<T?>, what: String, load: suspend () -> T) {
        viewModelScope.launch {
            try {
                state.value = load()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "$what failed", e)
            }
        }
    }

    // target = the file the user just made in the system's "Save as".
    fun export(format: ExportFormat, resolver: ContentResolver, target: Uri) {
        if (_exporting.value) return
        _exporting.value = true
        viewModelScope.launch {
            try {
                profile.export(format, resolver, target)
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
                val result = profile.importData(resolver, source)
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
