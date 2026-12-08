package com.bookworms.app.ui.friends

import android.app.Application
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bookworms.app.R
import com.bookworms.app.data.AlreadyInvitedException
import com.bookworms.app.data.Friend
import com.bookworms.app.data.FriendBook
import com.bookworms.app.data.FriendLists
import com.bookworms.app.data.FriendsOverview
import com.bookworms.app.data.FriendsRepository
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.ProfileBook
import com.bookworms.app.data.ProfileBooksRepository
import com.bookworms.app.data.load
import com.bookworms.app.ui.lists.ShelfBook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal sealed interface FriendsEvent {
    // A short message (Toast).
    data class Message(@StringRes val message: Int) : FriendsEvent
    data object FriendRemoved : FriendsEvent
}

internal class FriendsViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val repository = FriendsRepository(application.applicationContext)
    private val profileBooks = ProfileBooksRepository()

    private val _overview = MutableStateFlow<LoadState<FriendsOverview>>(LoadState.Loading)
    val overview: StateFlow<LoadState<FriendsOverview>> = _overview.asStateFlow()

    private val _friendBooks = MutableStateFlow<LoadState<List<FriendBook>>>(LoadState.Loading)
    val friendBooks: StateFlow<LoadState<List<FriendBook>>> = _friendBooks.asStateFlow()

    // The opened friend's Read tab: their read books, without the ones they hid.
    private val _friendRead = MutableStateFlow<LoadState<List<ShelfBook>>>(LoadState.Loading)
    internal val friendRead: StateFlow<LoadState<List<ShelfBook>>> = _friendRead.asStateFlow()

    // The opened friend's Lists tab: the shelves and lists they show to friends.
    private val _friendLists = MutableStateFlow<LoadState<FriendLists>>(LoadState.Loading)
    internal val friendLists: StateFlow<LoadState<FriendLists>> = _friendLists.asStateFlow()

    // The friend's "Books that made me", on top of their profile. null = not known yet (or the server
    // couldn't be reached) – then the section isn't there, like when they haven't picked any.
    private val _friendProfileBooks = MutableStateFlow<List<ProfileBook>?>(null)
    val friendProfileBooks: StateFlow<List<ProfileBook>?> = _friendProfileBooks.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Friend>>(emptyList())
    val searchResults: StateFlow<List<Friend>> = _searchResults.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _events = Channel<FriendsEvent>(Channel.BUFFERED)
    val events: Flow<FriendsEvent> = _events.receiveAsFlow()

    private var searchJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        _overview.value = LoadState.Loading
        viewModelScope.launch {
            try {
                _overview.value = LoadState.Ready(repository.getOverview())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Loading friends failed, checking offline cache", e)
                val cached = repository.getCachedOverview()
                _overview.value = if (cached != null) LoadState.Ready(cached) else LoadState.Failed
            }
        }
    }

    // All three tabs of a friend's profile, at the same time.
    fun loadFriendProfile(friendId: String) {
        loadFriendProfileBooks(friendId)
        loadFriendRead(friendId)
        loadFriendLists(friendId)
        loadFriendBooks(friendId)
    }

    private fun loadFriendProfileBooks(friendId: String) {
        _friendProfileBooks.value = null
        viewModelScope.launch {
            try {
                _friendProfileBooks.value = profileBooks.friends(friendId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Loading friend profile books failed", e)
            }
        }
    }

    fun loadFriendRead(friendId: String) {
        _friendRead.value = LoadState.Loading
        viewModelScope.launch { _friendRead.value = load { repository.getFriendRead(friendId) } }
    }

    fun loadFriendLists(friendId: String) {
        _friendLists.value = LoadState.Loading
        viewModelScope.launch { _friendLists.value = load { repository.getFriendLists(friendId) } }
    }

    fun loadFriendBooks(friendId: String) {
        _friendBooks.value = LoadState.Loading
        viewModelScope.launch {
            try {
                _friendBooks.value = LoadState.Ready(repository.getFriendBooks(friendId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Loading friend books failed", e)
                _friendBooks.value = LoadState.Failed
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        searchJob?.cancel()
        if (newQuery.trim().length < 2) {
            _searchResults.value = emptyList()
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            try {
                _searchResults.value = repository.searchUsers(newQuery)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Searching users failed", e)
            }
        }
    }

    fun sendRequest(userId: String) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                repository.sendRequest(userId)
                _searchResults.value = _searchResults.value.filterNot { it.id == userId }
                _events.send(FriendsEvent.Message(R.string.friend_request_sent))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Sending friend request failed", e)
                _events.send(FriendsEvent.Message(R.string.error_friend_request_failed))
            } finally {
                _busy.value = false
            }
        }
    }

    fun accept(requestId: String) = runAction { repository.acceptRequest(requestId) }
    fun reject(requestId: String) = runAction { repository.rejectRequest(requestId) }

    fun remove(userId: String) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                repository.removeFriend(userId)
                _overview.value = LoadState.Ready(repository.getOverview())
                _events.send(FriendsEvent.FriendRemoved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Removing friend failed", e)
                _events.send(FriendsEvent.Message(R.string.error_save_failed))
            } finally {
                _busy.value = false
            }
        }
    }

    fun inviteToGroup(groupId: String, userId: String) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                repository.inviteToGroup(groupId, userId)
                _events.send(FriendsEvent.Message(R.string.group_invitation_sent))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Group invitation failed", e)
                val message = if (e is AlreadyInvitedException) R.string.error_already_invited else R.string.error_invite_failed
                _events.send(FriendsEvent.Message(message))
            } finally {
                _busy.value = false
            }
        }
    }

    fun acceptGroupInvitation(invitationId: String) = runAction(R.string.group_joined) {
        repository.acceptGroupInvitation(invitationId)
    }

    fun rejectGroupInvitation(invitationId: String) = runAction(R.string.invitation_declined) {
        repository.rejectGroupInvitation(invitationId)
    }

    private fun runAction(@StringRes successMessage: Int? = null, block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                block()
                _overview.value = LoadState.Ready(repository.getOverview())
                if (successMessage != null) _events.send(FriendsEvent.Message(successMessage))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("BookWorms", "Friend action failed", e)
                _events.send(FriendsEvent.Message(R.string.error_save_failed))
            } finally {
                _busy.value = false
            }
        }
    }
}
