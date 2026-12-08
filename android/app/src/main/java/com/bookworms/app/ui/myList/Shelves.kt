package com.bookworms.app.ui.lists

import androidx.annotation.StringRes
import com.bookworms.app.R
import java.text.Collator
import java.time.Duration
import java.time.Instant
import java.util.Locale

// The built-in lists every user has, in the order of the tabs on My lists.
// Favorites = the heart on Book details; the others come from the reading status there.
// serverName = the shelf on the server, for "Visible to friends". Read has none: friends always see it,
// without the books hidden one by one.
enum class Shelf(@StringRes val label: Int, internal val serverName: String?) {
    Favorites(R.string.tab_favorites, "FAVORITES"),
    WantToRead(R.string.tab_want_to_read, "TO_READ"),
    Reading(R.string.tab_reading, "READING"),
    Read(R.string.tab_read, null),
}

// The server's FAVORITES / TO_READ / READING. null for anything else.
internal fun String.toShelf(): Shelf? = Shelf.entries.firstOrNull { it.serverName == this }

// One book on a shelf or on one of the user's own lists.
// addedAt = when it was put there (the heart tapped, the status picked, added to the list).
internal data class ShelfBook(
    // The book's id on the server.
    val bookId: String,
    val isbn: String,
    val title: String,
    val author: String,
    val coverUrl: String?,
    val addedAt: Instant,
    // A full heart on every shelf, not only on Favorites. null = not known (the user's own lists) – no heart.
    val isFavorite: Boolean?,
    // Whether someone in the user's groups can lend it. Only on Want to read and the user's own lists;
    // null there = nobody has it to lend.
    val availability: ListStatus? = null,
    // "Hide from friends" – only known on the user's own Read shelf.
    val hiddenFromFriends: Boolean = false,
) {
    // 0 for today.
    val addedDaysAgo: Int get() = Duration.between(addedAt, Instant.now()).toDays().toInt().coerceAtLeast(0)
}

// The orders the books on a shelf can be shown in.
internal enum class ShelfSort(@StringRes val label: Int) {
    RecentlyAdded(R.string.sort_recently_added),
    Title(R.string.sort_title),
    Author(R.string.sort_author);

    fun apply(books: List<ShelfBook>): List<ShelfBook> = when (this) {
        RecentlyAdded -> books.sortedByDescending { it.addedAt }
        Title -> books.sortedWith(compareBy(polishOrder) { it.title })
        // By surname (the last word), e.g. "Stanisław Lem" goes under L. Same author: by title.
        Author -> books.sortedWith(
            compareBy<ShelfBook, String>(polishOrder) { it.author.substringAfterLast(' ') }
                .thenBy(polishOrder) { it.title }
        )
    }
}

// "Available now" on Want to read and the user's own lists: only the books the user can read right away –
// their own copy at home, or one they can borrow now.
internal fun List<ShelfBook>.onlyAvailable(only: Boolean): List<ShelfBook> =
    if (only) filter { it.availability == ListStatus.Owned || it.availability == ListStatus.Available } else this

// The server's OWNED / AVAILABLE / LENT_OUT / BORROWED. null for anything else.
internal fun String.toListStatus(): ListStatus? = when (this) {
    "OWNED" -> ListStatus.Owned
    "LENT_OUT" -> ListStatus.LentOut
    "AVAILABLE" -> ListStatus.Available
    "BORROWED" -> ListStatus.Borrowed
    else -> null
}

// Sorts like a Polish dictionary: "Ł" comes right after "L", not after "Z".
private val polishOrder = Collator.getInstance(Locale.forLanguageTag("pl"))
