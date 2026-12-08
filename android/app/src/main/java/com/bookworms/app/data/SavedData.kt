package com.bookworms.app.data

import android.content.Context
import android.util.Log
import com.bookworms.app.data.network.BookSummaryDto
import com.bookworms.app.data.network.CopyDto
import com.bookworms.app.data.network.ListDetailsDto
import com.bookworms.app.data.network.ListSummaryDto
import com.bookworms.app.data.network.LoanDto
import com.bookworms.app.data.network.RequestDto
import com.bookworms.app.data.network.ShelfBookDto
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

// The last answers from the server about the user's books and loans, kept on the phone,
// so My books, Library, Loans, My lists (shelves and lists) and "Books that made me" can still show them
// when the server can't be reached.
// Only to look at: nothing can be changed without the server.
// Each file remembers whose data it is, and logging out deletes them all (Session.end).
object SavedData {

    private lateinit var dir: File

    private val json = Json { ignoreUnknownKeys = true }

    // Called once, when the app starts (BookWormsApp). In the app's own folder – other apps can't read it.
    fun init(context: Context) {
        dir = File(context.filesDir, "saved")
    }

    internal suspend fun saveMyBooks(userId: String, books: SavedMyBooks) =
        write(MyBooksFile, Saved.serializer(SavedMyBooks.serializer()), Saved(userId, books))

    internal suspend fun myBooks(userId: String): SavedMyBooks? =
        read(MyBooksFile, Saved.serializer(SavedMyBooks.serializer()))?.takeIf { it.userId == userId }?.data

    internal suspend fun saveLoans(userId: String, loans: SavedLoans) =
        write(LoansFile, Saved.serializer(SavedLoans.serializer()), Saved(userId, loans))

    internal suspend fun loans(userId: String): SavedLoans? =
        read(LoansFile, Saved.serializer(SavedLoans.serializer()))?.takeIf { it.userId == userId }?.data

    internal suspend fun saveShelves(userId: String, books: List<ShelfBookDto>) =
        saveFor(userId, ShelvesFile, ListSerializer(ShelfBookDto.serializer()), books)

    internal suspend fun shelves(userId: String): List<ShelfBookDto>? =
        readFor(userId, ShelvesFile, ListSerializer(ShelfBookDto.serializer()))

    // "Your lists". A list no longer there takes its saved books with it.
    internal suspend fun saveLists(userId: String, lists: List<ListSummaryDto>) {
        saveFor(userId, ListsFile, ListSerializer(ListSummaryDto.serializer()), lists)
        val kept = lists.map { listFile(it.id) }.toSet()
        withContext(Dispatchers.IO) {
            dir.listFiles { file -> file.name.startsWith(ListFilePrefix) && file.name !in kept }?.forEach { it.delete() }
        }
    }

    internal suspend fun lists(userId: String): List<ListSummaryDto>? =
        readFor(userId, ListsFile, ListSerializer(ListSummaryDto.serializer()))

    // One list with its books – saved when it's opened.
    internal suspend fun saveList(userId: String, list: ListDetailsDto) =
        saveFor(userId, listFile(list.id), ListDetailsDto.serializer(), list)

    internal suspend fun list(userId: String, listId: String): ListDetailsDto? =
        readFor(userId, listFile(listId), ListDetailsDto.serializer())

    internal suspend fun saveProfileBooks(userId: String, books: List<BookSummaryDto>) =
        saveFor(userId, ProfileBooksFile, ListSerializer(BookSummaryDto.serializer()), books)

    internal suspend fun profileBooks(userId: String): List<BookSummaryDto>? =
        readFor(userId, ProfileBooksFile, ListSerializer(BookSummaryDto.serializer()))

    // Logging out: the next person on this phone mustn't see the books and loans.
    fun clear() {
        if (::dir.isInitialized) dir.deleteRecursively()
    }

    private suspend fun <T> saveFor(userId: String, name: String, serializer: KSerializer<T>, value: T) =
        write(name, Saved.serializer(serializer), Saved(userId, value))

    // null also when it's someone else's – the one logged in before on this phone.
    private suspend fun <T> readFor(userId: String, name: String, serializer: KSerializer<T>): T? =
        read(name, Saved.serializer(serializer))?.takeIf { it.userId == userId }?.data

    // The list's id is a UUID from the server, so it's safe in a file name.
    private fun listFile(listId: String) = "$ListFilePrefix$listId.json"

    // A failed save only means there's no copy for later – the screen still shows the fresh data.
    private suspend fun <T> write(name: String, serializer: KSerializer<T>, value: T) = withContext(Dispatchers.IO) {
        try {
            dir.mkdirs()
            File(dir, name).writeText(json.encodeToString(serializer, value))
        } catch (e: Exception) {
            Log.w("BookWorms", "Saving $name on the phone failed", e)
        }
    }

    // null = nothing saved yet, or a file the app can't read anymore (e.g. saved by an older version).
    private suspend fun <T> read(name: String, serializer: KSerializer<T>): T? = withContext(Dispatchers.IO) {
        try {
            val file = File(dir, name)
            if (file.exists()) json.decodeFromString(serializer, file.readText()) else null
        } catch (e: Exception) {
            Log.w("BookWorms", "Reading $name from the phone failed", e)
            null
        }
    }

    private const val MyBooksFile = "my_books.json"
    private const val LoansFile = "loans.json"
    private const val ShelvesFile = "shelves.json"
    private const val ListsFile = "lists.json"
    private const val ListFilePrefix = "list_"
    private const val ProfileBooksFile = "profile_books.json"
}

@Serializable
internal data class Saved<T>(val userId: String, val data: T)

// Kept just as the server sent them, so they're turned into screen data the same way as fresh ones.
@Serializable
internal data class SavedMyBooks(val copies: List<CopyDto>, val lent: List<LoanDto>)

@Serializable
internal data class SavedLoans(
    val borrowed: List<LoanDto>,
    val sent: List<RequestDto>,
    val lent: List<LoanDto>,
    val received: List<RequestDto>,
)
