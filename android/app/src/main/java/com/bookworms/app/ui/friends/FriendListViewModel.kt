package com.bookworms.app.ui.friends

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.data.FriendsRepository
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.load
import com.bookworms.app.ui.lists.ListDetails
import com.bookworms.app.ui.lists.Shelf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// One of a friend's shelves or lists, opened from the Lists tab of their profile. Only to look at.
// Either shelf or listId is given.
internal class FriendListViewModel(
    application: Application,
    private val friendId: String,
    private val shelf: Shelf?,
    private val listId: String?,
) : AndroidViewModel(application) {

    private val repository = FriendsRepository(application.applicationContext)

    private val _list = MutableStateFlow<LoadState<ListDetails>>(LoadState.Loading)
    val list: StateFlow<LoadState<ListDetails>> = _list.asStateFlow()

    // After the fields above: Kotlin sets them top to bottom, and refresh() needs them.
    init {
        refresh()
    }

    // The list already on screen stays while the fresh one loads, e.g. after a book's page was opened and closed.
    fun refresh() {
        if (_list.value !is LoadState.Ready) _list.value = LoadState.Loading
        viewModelScope.launch {
            val fresh = load {
                if (shelf != null) repository.getFriendShelf(friendId, shelf)
                else repository.getFriendList(friendId, listId.orEmpty())
            }
            if (fresh is LoadState.Ready || _list.value !is LoadState.Ready) _list.value = fresh
        }
    }
}
