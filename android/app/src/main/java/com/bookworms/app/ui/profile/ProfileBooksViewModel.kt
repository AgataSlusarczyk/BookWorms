package com.bookworms.app.ui.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.MaxProfileBooks
import com.bookworms.app.data.ProfileBook
import com.bookworms.app.data.ProfileBooksRepository
import com.bookworms.app.data.ShelfRepository
import com.bookworms.app.data.load
import com.bookworms.app.ui.lists.Shelf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// picked = the books on the profile, in order. offered = the user's favorites and read books that aren't picked.
internal data class ProfileBooksPicker(
    val picked: List<ProfileBook>,
    val offered: List<ProfileBook>,
) {
    val isFull: Boolean get() = picked.size >= MaxProfileBooks
}

internal sealed interface ProfileBooksEvent {
    data object Saved : ProfileBooksEvent
    data object SaveFailed : ProfileBooksEvent
}

// Picking "Books that made me". Nothing goes to the server until Save.
internal class ProfileBooksViewModel(
    private val repository: ProfileBooksRepository = ProfileBooksRepository(),
    private val shelf: ShelfRepository = ShelfRepository(),
) : ViewModel() {

    private val _state = MutableStateFlow<LoadState<ProfileBooksPicker>>(LoadState.Loading)
    val state: StateFlow<LoadState<ProfileBooksPicker>> = _state.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _events = Channel<ProfileBooksEvent>(Channel.BUFFERED)
    val events: Flow<ProfileBooksEvent> = _events.receiveAsFlow()

    // Every book the user could pick – favorites first, then read books – each once.
    private var candidates: List<ProfileBook> = emptyList()

    init {
        refresh()
    }

    fun refresh() {
        _state.value = LoadState.Loading
        viewModelScope.launch {
            _state.value = load {
                val picked = async { repository.mine() }
                val shelves = shelf.shelves()
                candidates = (shelves[Shelf.Favorites].orEmpty() + shelves[Shelf.Read].orEmpty())
                    .distinctBy { it.bookId }
                    .map { ProfileBook(it.bookId, it.isbn, it.title, it.author, it.coverUrl) }
                withOffered(picked.await())
            }
        }
    }

    fun add(book: ProfileBook) = change { picked -> if (picked.size < MaxProfileBooks) picked + book else picked }

    fun remove(book: ProfileBook) = change { picked -> picked.filter { it.bookId != book.bookId } }

    // by = -1 moves it one place up (to the left on the profile), 1 one place down.
    fun move(book: ProfileBook, by: Int) = change { picked ->
        val from = picked.indexOfFirst { it.bookId == book.bookId }
        val to = from + by
        if (from < 0 || to !in picked.indices) {
            picked
        } else {
            picked.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    fun save() {
        val current = (_state.value as? LoadState.Ready)?.data ?: return
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            try {
                repository.set(current.picked)
                _events.send(ProfileBooksEvent.Saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Saving profile books failed", e)
                _events.send(ProfileBooksEvent.SaveFailed)
            } finally {
                _saving.value = false
            }
        }
    }

    private fun change(transform: (List<ProfileBook>) -> List<ProfileBook>) {
        _state.update { state ->
            if (state is LoadState.Ready) LoadState.Ready(withOffered(transform(state.data.picked))) else state
        }
    }

    private fun withOffered(picked: List<ProfileBook>): ProfileBooksPicker {
        val pickedIds = picked.map { it.bookId }.toSet()
        return ProfileBooksPicker(picked = picked, offered = candidates.filter { it.bookId !in pickedIds })
    }
}
