package com.bookworms.app.data

import com.bookworms.app.data.auth.Session
import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.ListBookDto
import com.bookworms.app.data.network.ListDetailsDto
import com.bookworms.app.data.network.ListRequestDto
import com.bookworms.app.data.network.ListSummaryDto
import com.bookworms.app.data.network.ListsApi
import com.bookworms.app.data.network.errorCode
import com.bookworms.app.ui.lists.CustomList
import com.bookworms.app.ui.lists.ListDetails
import com.bookworms.app.ui.lists.ShelfBook
import com.bookworms.app.ui.lists.toListStatus
import retrofit2.HttpException
import retrofit2.Response
import java.time.Instant

// The user's own lists, kept on the server. Every function throws when the server can't be reached
// or answers with an error.
class ListsRepository(private val api: ListsApi = ApiClient.lists) {

    // Newest first. With bookId, each list says whether that book is on it.
    // Without it (My lists) they're kept on the phone too, for when the server can't be reached.
    internal suspend fun lists(bookId: String? = null): List<CustomList> {
        val lists = api.lists(bookId)
        if (bookId == null) Session.user.value?.let { SavedData.saveLists(it.id, lists) }
        return lists.map { it.toCustomList() }
    }

    internal suspend fun savedLists(): List<CustomList>? {
        val user = Session.user.value ?: return null
        return SavedData.lists(user.id)?.map { it.toCustomList() }
    }

    // Kept on the phone too, so a list opened once can be looked at without the server.
    internal suspend fun list(id: String): ListDetails {
        val list = api.list(id)
        Session.user.value?.let { SavedData.saveList(it.id, list) }
        return list.toListDetails()
    }

    internal suspend fun savedList(id: String): ListDetails? {
        val user = Session.user.value ?: return null
        return SavedData.list(user.id, id)?.toListDetails()
    }

    // Throws ListNameTakenException when another of the user's lists has this name.
    internal suspend fun create(name: String, description: String, visibleToFriends: Boolean): CustomList =
        nameMayBeTaken { api.create(ListRequestDto(name, description, visibleToFriends)).toCustomList() }

    internal suspend fun update(id: String, name: String, description: String, visibleToFriends: Boolean): CustomList =
        nameMayBeTaken { api.update(id, ListRequestDto(name, description, visibleToFriends)).toCustomList() }

    suspend fun delete(id: String) = api.delete(id).orThrow()

    suspend fun addBook(listId: String, bookId: String) = api.addBook(listId, bookId).orThrow()

    suspend fun removeBook(listId: String, bookId: String) = api.removeBook(listId, bookId).orThrow()

    private suspend fun <T> nameMayBeTaken(call: suspend () -> T): T =
        try {
            call()
        } catch (e: HttpException) {
            if (e.code() == 409 && e.errorCode() == "LIST_NAME_TAKEN") throw ListNameTakenException()
            throw e
        }
}

class ListNameTakenException : Exception("Another list has this name")

private fun Response<Unit>.orThrow() {
    if (!isSuccessful) throw HttpException(this)
}

internal fun ListSummaryDto.toCustomList() = CustomList(
    id = id,
    name = name,
    description = description,
    bookCount = bookCount,
    containsBook = containsBook == true,
    visibleToFriends = visibleToFriends,
)

internal fun ListDetailsDto.toListDetails() = ListDetails(
    id = id,
    name = name,
    description = description,
    books = books.toShelfBooks(),
    visibleToFriends = visibleToFriends,
)

// The app opens a book by its ISBN, so a book without one is left out.
internal fun List<ListBookDto>.toShelfBooks(): List<ShelfBook> = mapNotNull { dto ->
    val isbn = dto.book.isbn ?: return@mapNotNull null
    ShelfBook(
        bookId = dto.book.id,
        isbn = isbn,
        title = dto.book.title,
        author = dto.book.authors.orEmpty(),
        coverUrl = serverUrl(dto.book.coverUrl),
        addedAt = dto.addedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: Instant.now(),
        isFavorite = null,
        availability = dto.availability?.toListStatus(),
    )
}
