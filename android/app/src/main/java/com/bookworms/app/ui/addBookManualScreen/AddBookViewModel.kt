package com.bookworms.app.ui.library

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.R
import com.bookworms.app.data.AlreadyOwnedException
import com.bookworms.app.data.BookRepository
import com.bookworms.app.data.FoundBook
import com.bookworms.app.data.InvalidIsbnException
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.MyBooksRepository
import com.bookworms.app.data.load
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal sealed interface AddBookEvent {
    // The server saved it. Add book closes.
    data class Added(val book: OwnBook) : AddBookEvent

    // A short message (Toast). The form stays, so nothing typed is lost.
    data class Failed(@StringRes val message: Int) : AddBookEvent
}

// Add book. isbn = a book from the catalog to fill the form in with ("I own this book" on Book details),
// null = an empty form.
internal class AddBookViewModel(
    private val isbn: String?,
    private val books: BookRepository = BookRepository(),
    private val myBooks: MyBooksRepository = MyBooksRepository(),
) : ViewModel() {

    // What the form starts with. null = empty.
    private val _prefill = MutableStateFlow<LoadState<BookForm?>>(LoadState.Loading)
    val prefill: StateFlow<LoadState<BookForm?>> = _prefill.asStateFlow()

    // true while the book is on its way to the server – Save waits for it.
    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    // The book the user already has – Add book asks if they want another copy. null = no question.
    private val _alreadyOwned = MutableStateFlow<BookForm?>(null)
    val alreadyOwned: StateFlow<BookForm?> = _alreadyOwned.asStateFlow()

    private val _events = Channel<AddBookEvent>(Channel.BUFFERED)
    val events: Flow<AddBookEvent> = _events.receiveAsFlow()

    // true when nobody knows the scanned ISBN (not our catalog, Google Books or Open Library) –
    // the form then offers to look the book up by its title. Not when the server just couldn't be reached.
    private val _isbnUnknown = MutableStateFlow(false)
    val isbnUnknown: StateFlow<Boolean> = _isbnUnknown.asStateFlow()

    // The books found by title. null = not searched yet.
    private val _found = MutableStateFlow<LoadState<List<FoundBook>>?>(null)
    val found: StateFlow<LoadState<List<FoundBook>>?> = _found.asStateFlow()

    // The book whose details are on the form now. null = none picked.
    private val _picked = MutableStateFlow<FoundBook?>(null)
    val picked: StateFlow<FoundBook?> = _picked.asStateFlow()

    private var searchJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        if (isbn == null) {
            _prefill.value = LoadState.Ready(null)
            return
        }
        _prefill.value = LoadState.Loading
        viewModelScope.launch {
            val loaded = load { books.formForOrNull(isbn) }
            _isbnUnknown.value = loaded is LoadState.Ready && loaded.data == null
            // When the book isn't known (or the server is unreachable), still prefill the scanned ISBN.
            val form = (loaded as? LoadState.Ready)?.data
            _prefill.value = LoadState.Ready(form ?: BookForm(isbn = isbn))
        }
    }

    // "Search" on the card for an unknown ISBN: Google Books and Open Library by title.
    fun searchOnline(query: String) {
        if (query.isBlank()) return
        searchJob?.cancel()
        _found.value = LoadState.Loading
        searchJob = viewModelScope.launch {
            _found.value = load { books.searchOnline(query) }
        }
    }

    // A found book fills in the form. The ISBN stays the scanned one – it's the user's edition.
    fun pick(book: FoundBook) {
        _picked.value = book
        _prefill.value = LoadState.Ready(
            BookForm(
                title = book.title,
                author = book.author,
                isbn = isbn.orEmpty(),
                publisher = book.publisher.orEmpty(),
                year = book.year,
                description = book.description.orEmpty(),
            ),
        )
    }

    // "Search again": back to the list of found books.
    fun unpick() {
        _picked.value = null
    }

    // addAnother = the user already said yes to a second copy.
    fun save(form: BookForm, addAnother: Boolean = false) {
        if (_saving.value) return
        _saving.value = true
        _alreadyOwned.value = null
        viewModelScope.launch {
            val event = try {
                AddBookEvent.Added(myBooks.add(form, addAnother))
            } catch (e: CancellationException) {
                throw e
            } catch (e: AlreadyOwnedException) {
                // Not an error – the screen asks, and the form stays as it is.
                _alreadyOwned.value = form
                null
            } catch (e: InvalidIsbnException) {
                AddBookEvent.Failed(R.string.isbn_length_hint)
            } catch (e: Exception) {
                Log.w("BookWorms", "Adding a book failed", e)
                AddBookEvent.Failed(R.string.error_save_failed)
            }
            _saving.value = false
            if (event != null) _events.send(event)
        }
    }

    // "Add another" in the question.
    fun addAnother() {
        _alreadyOwned.value?.let { save(it, addAnother = true) }
    }

    // "Cancel" in the question – nothing is added, the form stays.
    fun dontAddAnother() {
        _alreadyOwned.value = null
    }
}