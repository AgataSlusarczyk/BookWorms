package com.bookworms.app.data

import com.bookworms.app.data.auth.Session
import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.SetHiddenRequestDto
import com.bookworms.app.data.network.SetReadingStatusRequestDto
import com.bookworms.app.data.network.SetShelfVisibilityRequestDto
import com.bookworms.app.data.network.ShelfApi
import com.bookworms.app.data.network.ShelfBookDto
import com.bookworms.app.data.network.ShelfStateDto
import com.bookworms.app.data.network.ShelfVisibilityDto
import com.bookworms.app.ui.book.ReadingStatus
import com.bookworms.app.ui.lists.Shelf
import com.bookworms.app.ui.lists.ShelfBook
import com.bookworms.app.ui.lists.toListStatus
import com.bookworms.app.ui.lists.toShelf
import java.time.Instant

// The heart and the reading status of one book.
data class ShelfState(val status: ReadingStatus? = null, val favorite: Boolean = false)

// Favorites and the reading status, kept on the server.
class ShelfRepository(private val api: ShelfApi = ApiClient.shelf) {

    // The books on each shelf. A book can be on two: Favorites and the one of its status.
    // Kept on the phone too, for when the server can't be reached (savedShelves).
    internal suspend fun shelves(): Map<Shelf, List<ShelfBook>> {
        val books = api.shelf()
        Session.user.value?.let { SavedData.saveShelves(it.id, books) }
        return books.toShelves()
    }

    // The shelves as the server last sent them, or null when there's no copy on the phone.
    internal suspend fun savedShelves(): Map<Shelf, List<ShelfBook>>? {
        val user = Session.user.value ?: return null
        return SavedData.shelves(user.id)?.toShelves()
    }

    private fun List<ShelfBookDto>.toShelves(): Map<Shelf, List<ShelfBook>> {
        val shelves = mutableMapOf<Shelf, MutableList<ShelfBook>>()
        for (dto in this) {
            // The app opens a book by its ISBN, so a book without one couldn't be opened.
            val isbn = dto.book.isbn ?: continue
            fun add(shelf: Shelf, at: String?) {
                shelves.getOrPut(shelf) { mutableListOf() } += ShelfBook(
                    bookId = dto.book.id,
                    isbn = isbn,
                    title = dto.book.title,
                    author = dto.book.authors.orEmpty(),
                    coverUrl = serverUrl(dto.book.coverUrl),
                    addedAt = at?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: Instant.now(),
                    isFavorite = dto.favorite,
                    // Only Want to read shows whether the book can be borrowed – on the others it's read or loved already.
                    availability = if (shelf == Shelf.WantToRead) dto.availability?.toListStatus() else null,
                    hiddenFromFriends = dto.hiddenFromFriends,
                )
            }
            if (dto.favorite) add(Shelf.Favorites, dto.favoritedAt)
            dto.status?.toReadingStatus()?.shelf()?.let { add(it, dto.statusChangedAt) }
        }
        return shelves
    }

    suspend fun state(bookId: String): ShelfState = api.state(bookId).toShelfState()

    // null takes the status back.
    suspend fun setStatus(bookId: String, status: ReadingStatus?): ShelfState =
        if (status == null) api.removeStatus(bookId).toShelfState()
        else api.setStatus(bookId, SetReadingStatusRequestDto(status.serverName())).toShelfState()

    suspend fun setFavorite(bookId: String, favorite: Boolean): ShelfState =
        if (favorite) api.addFavorite(bookId).toShelfState() else api.removeFavorite(bookId).toShelfState()

    // "Hide from friends" for one book.
    suspend fun setHidden(bookId: String, hidden: Boolean) {
        api.setHidden(bookId, SetHiddenRequestDto(hidden))
    }

    // The shelves the user shows to friends.
    internal suspend fun visibleShelves(): Set<Shelf> = api.visibility().toShelves()

    // Read can't be switched – friends always see it.
    internal suspend fun setVisible(shelf: Shelf, visible: Boolean): Set<Shelf> {
        val name = shelf.serverName ?: return visibleShelves()
        return api.setVisibility(name, SetShelfVisibilityRequestDto(visible)).toShelves()
    }
}

private fun ShelfVisibilityDto.toShelves() =
    visibleToFriends.mapNotNull { it.toShelf() }.toSet()

private fun ShelfStateDto.toShelfState() = ShelfState(status = status?.toReadingStatus(), favorite = favorite)

// The server's names are different from the app's – the app's match the buttons on Book details.
private fun ReadingStatus.serverName() = when (this) {
    ReadingStatus.TO_READ -> "TO_READ"
    ReadingStatus.IN_PROGRESS -> "READING"
    ReadingStatus.FINISHED -> "READ"
}

// null for a status the app doesn't show (ABANDONED).
private fun String.toReadingStatus(): ReadingStatus? = when (this) {
    "TO_READ" -> ReadingStatus.TO_READ
    "READING" -> ReadingStatus.IN_PROGRESS
    "READ" -> ReadingStatus.FINISHED
    else -> null
}

private fun ReadingStatus.shelf() = when (this) {
    ReadingStatus.TO_READ -> Shelf.WantToRead
    ReadingStatus.IN_PROGRESS -> Shelf.Reading
    ReadingStatus.FINISHED -> Shelf.Read
}
