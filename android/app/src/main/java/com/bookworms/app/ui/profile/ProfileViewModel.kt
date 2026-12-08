package com.bookworms.app.ui.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.data.MyBooksRepository
import com.bookworms.app.data.ProfileBook
import com.bookworms.app.data.ProfileBooksRepository
import com.bookworms.app.data.ProfileRepository
import com.bookworms.app.data.StatsRepository
import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.FriendsApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
}
