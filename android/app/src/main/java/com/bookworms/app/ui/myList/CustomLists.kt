package com.bookworms.app.ui.lists

// One of the lists the user made themselves ("Your lists" on My lists).
internal data class CustomList(
    val id: String,
    val name: String,
    val description: String?,
    val bookCount: Int,
    // Only in "Add to list" on Book details: whether that book is on this list.
    val containsBook: Boolean = false,
    val visibleToFriends: Boolean = false,
)

// One list opened, with its books – the newest first.
internal data class ListDetails(
    val id: String,
    val name: String,
    val description: String?,
    val books: List<ShelfBook>,
    // Only on the user's own lists.
    val visibleToFriends: Boolean = false,
)

// The longest list name – the same as on the server.
internal const val MaxListNameLength = 30

// Two lists with the same name would be easy to mix up, so we don't allow it (big and small letters count as the same).
// own = the name of the list being edited, which may keep it.
internal fun isListNameTaken(name: String, lists: List<CustomList>, own: String? = null): Boolean =
    lists.any { it.name.equals(name.trim(), ignoreCase = true) && !it.name.equals(own, ignoreCase = true) }
