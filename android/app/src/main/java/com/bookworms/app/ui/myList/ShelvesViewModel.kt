package com.bookworms.app.ui.lists

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.R
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.ShelfRepository
import com.bookworms.app.data.load
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// The user's shelves (Favorites, Want to read, Reading, Read) for My lists and "See all",
// and what friends see of them.
class ShelvesViewModel(
    private val repository: ShelfRepository = ShelfRepository(),
) : ViewModel() {

    private val _shelves = MutableStateFlow<LoadState<Map<Shelf, List<ShelfBook>>>>(LoadState.Loading)
    internal val shelves: StateFlow<LoadState<Map<Shelf, List<ShelfBook>>>> = _shelves.asStateFlow()

    // The shelves switched to "Visible to friends". null = not known yet – the switch waits.
    private val _visibleShelves = MutableStateFlow<Set<Shelf>?>(null)
    internal val visibleShelves: StateFlow<Set<Shelf>?> = _visibleShelves.asStateFlow()

    // A short message (Toast) when a change didn't reach the server.
    private val _messages = Channel<Int>(Channel.BUFFERED)
    internal val messages: Flow<Int> = _messages.receiveAsFlow()

    // Called each time the screen shows up, e.g. after a heart was tapped on Book details.
    // The books already on the screen stay there while the new ones load, so it doesn't blink.
    fun refresh() {
        if (_shelves.value !is LoadState.Ready) _shelves.value = LoadState.Loading
        viewModelScope.launch {
            val fresh = load { repository.shelves() }
            // A failed refresh keeps the books already shown.
            if (fresh is LoadState.Ready || _shelves.value !is LoadState.Ready) _shelves.value = fresh
        }
        viewModelScope.launch {
            change(onFailure = {}, quiet = true) { _visibleShelves.value = repository.visibleShelves() }
        }
    }

    // The switch moves right away and goes back if the server doesn't take it.
    internal fun setVisible(shelf: Shelf, visible: Boolean) {
        val before = _visibleShelves.value ?: return
        _visibleShelves.value = if (visible) before + shelf else before - shelf
        viewModelScope.launch {
            change(onFailure = { _visibleShelves.value = before }) {
                _visibleShelves.value = repository.setVisible(shelf, visible)
            }
        }
    }

    // The eye on Read: "Hide from friends" on or off. Changes right away, like the heart.
    internal fun setHidden(book: ShelfBook, hidden: Boolean) {
        setHiddenOnShelves(book.bookId, hidden)
        viewModelScope.launch {
            change(onFailure = { setHiddenOnShelves(book.bookId, !hidden) }) { repository.setHidden(book.bookId, hidden) }
        }
    }

    private fun setHiddenOnShelves(bookId: String, hidden: Boolean) = _shelves.update { state ->
        if (state !is LoadState.Ready) return@update state
        LoadState.Ready(
            state.data.mapValues { (_, books) ->
                books.map { if (it.bookId == bookId) it.copy(hiddenFromFriends = hidden) else it }
            },
        )
    }

    // quiet = no message, e.g. when only loading failed: the switch just doesn't show up.
    private suspend fun change(onFailure: () -> Unit, quiet: Boolean = false, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BookWorms", "Changing what friends see failed", e)
            onFailure()
            if (!quiet) _messages.send(R.string.error_save_failed)
        }
    }
}
