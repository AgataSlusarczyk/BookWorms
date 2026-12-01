package com.bookworms.app.ui.lists

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.R
import com.bookworms.app.data.ListNameTakenException
import com.bookworms.app.data.ListsRepository
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.load
import com.bookworms.app.ui.browse.Book
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

// "Your lists" on My lists. Create list and Edit list use it too, to tell a name that's taken already.
internal class CustomListsViewModel(private val repository: ListsRepository = ListsRepository()) : ViewModel() {

    private val _lists = MutableStateFlow<LoadState<List<CustomList>>>(LoadState.Loading)
    val lists: StateFlow<LoadState<List<CustomList>>> = _lists.asStateFlow()

    // Called each time the screen shows up, so a list made, changed or deleted elsewhere is right here.
    // The lists already on screen stay while the fresh ones load.
    fun refresh() {
        if (_lists.value !is LoadState.Ready) _lists.value = LoadState.Loading
        viewModelScope.launch {
            val fresh = load { repository.lists() }
            if (fresh is LoadState.Ready || _lists.value !is LoadState.Ready) _lists.value = fresh
        }
    }
}

// What happened to something sent to the server. Each one is handled once.
internal sealed interface ListEvent {
    // Create list: open the new list.
    data class Opened(val listId: String) : ListEvent

    // Edit list or Add books was saved – back to the list.
    data object Saved : ListEvent

    // The list was deleted – back to My lists.
    data object Deleted : ListEvent

    // A short message (Toast).
    data class Failed(@StringRes val message: Int) : ListEvent
}

// Runs a change, one at a time, and turns an error into a message.
internal abstract class ListSavingViewModel : ViewModel() {

    // true while a change is on its way – the buttons wait for it.
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _events = Channel<ListEvent>(Channel.BUFFERED)
    val events: Flow<ListEvent> = _events.receiveAsFlow()

    protected suspend fun send(event: ListEvent) = _events.send(event)

    protected fun save(block: suspend () -> Unit) {
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ListNameTakenException) {
                // Made on another phone in the meantime – the field here didn't know yet.
                _events.send(ListEvent.Failed(R.string.error_list_name_taken))
            } catch (e: Exception) {
                Log.w("BookWorms", "Saving a list failed", e)
                _events.send(ListEvent.Failed(R.string.error_save_failed))
            } finally {
                _saving.value = false
            }
        }
    }
}

// Create list.
internal class CreateListViewModel(private val repository: ListsRepository = ListsRepository()) : ListSavingViewModel() {

    // The list is made first, then the picked books go on it. If a book doesn't make it, the list still opens –
    // it's there already – and the message says so; the book can be added again from the list.
    fun create(name: String, description: String, visibleToFriends: Boolean, books: List<Book>) = save {
        val list = repository.create(name, description, visibleToFriends)
        val failed = addAll(list.id, books)
        if (failed) send(ListEvent.Failed(R.string.error_list_books_failed))
        send(ListEvent.Opened(list.id))
    }

    private suspend fun addAll(listId: String, books: List<Book>): Boolean {
        var failed = false
        for (book in books) {
            val id = book.id ?: continue
            try {
                repository.addBook(listId, id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Adding a book to a new list failed", e)
                failed = true
            }
        }
        return failed
    }
}

// One opened list. Edit list and Add books opened from it share it (see AppNavigation),
// so after a change the list already shows it.
internal class ListViewModel(
    private val listId: String,
    private val repository: ListsRepository = ListsRepository(),
) : ListSavingViewModel() {

    private val _list = MutableStateFlow<LoadState<ListDetails>>(LoadState.Loading)
    val list: StateFlow<LoadState<ListDetails>> = _list.asStateFlow()

    init {
        refresh()
    }

    // The list already on screen stays while the fresh one loads, e.g. after a book's page was opened and closed.
    fun refresh() {
        if (_list.value !is LoadState.Ready) _list.value = LoadState.Loading
        viewModelScope.launch {
            val fresh = load { repository.list(listId) }
            if (fresh is LoadState.Ready || _list.value !is LoadState.Ready) _list.value = fresh
        }
    }

    // Edit list: the name, description and "Visible to friends", and the books after the user added and took off some.
    fun update(name: String, description: String, visibleToFriends: Boolean, books: List<Book>) = save {
        val before = (_list.value as? LoadState.Ready)?.data?.books.orEmpty().map { it.bookId }.toSet()
        val after = books.mapNotNull { it.id }.toSet()
        repository.update(listId, name, description, visibleToFriends)
        for (id in before - after) repository.removeBook(listId, id)
        for (id in after - before) repository.addBook(listId, id)
        reload()
        send(ListEvent.Saved)
    }

    // Add books: the picked ones (their ids on the server) go on the list.
    fun addBooks(bookIds: List<String>) = save {
        for (id in bookIds) repository.addBook(listId, id)
        reload()
        send(ListEvent.Saved)
    }

    fun delete() = save {
        repository.delete(listId)
        send(ListEvent.Deleted)
    }

    private suspend fun reload() {
        _list.value = LoadState.Ready(repository.list(listId))
    }
}
