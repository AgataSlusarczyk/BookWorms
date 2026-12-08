package com.bookworms.app.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.isSavedCopy
import com.bookworms.app.ui.components.LoadFailedMessage
import com.bookworms.app.ui.components.LoadingIndicator
import com.bookworms.app.ui.components.OfflineBanner
import com.bookworms.app.ui.components.AppCard
import com.bookworms.app.ui.components.AppTopBar
import com.bookworms.app.ui.components.SectionHeader
import com.bookworms.app.ui.components.mistedBackground
import com.bookworms.app.ui.theme.BookWormsTheme

// All books on one shelf (Favorites, Want to read, Reading or Read), opened with "See all" on My lists.
@Composable
internal fun ShelfScreen(
    shelf: Shelf,
    onBookClick: (isbn: String) -> Unit,
    onBackClick: () -> Unit,
    // The books on each shelf, from the server.
    shelves: LoadState<Map<Shelf, List<ShelfBook>>> = LoadState.Ready(emptyMap()),
    onRetryClick: () -> Unit = {},
    // "Visible to friends" for Favorites, Want to read and Reading. null = not known yet – no switch.
    visibleToFriends: Boolean? = null,
    onVisibleChange: (Boolean) -> Unit = {},
    // The eye on Read: "Hide from friends" for one book.
    onHiddenClick: (ShelfBook) -> Unit = {},
) {
    var sort by rememberSaveable { mutableStateOf(ShelfSort.RecentlyAdded) }
    var availableOnly by rememberSaveable { mutableStateOf(false) }
    // Only Want to read says whether a book can be borrowed, so only there it can be filtered by that.
    val canFilter = shelf == Shelf.WantToRead
    val books = sort.apply((shelves as? LoadState.Ready)?.data?.get(shelf).orEmpty())
        .onlyAvailable(canFilter && availableOnly)

    Scaffold(
        // Transparent, so the misted picture behind the whole screen shows through.
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = { AppTopBar(title = stringResource(shelf.label), onBackClick = onBackClick) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            when (shelves) {
                LoadState.Loading -> item { LoadingIndicator() }
                LoadState.Failed -> item {
                    LoadFailedMessage(stringResource(R.string.load_shelves_failed), onRetryClick = onRetryClick)
                }
                is LoadState.Ready -> {
                    if (shelves.isSavedCopy) item { OfflineBanner(onRetryClick, checking = shelves.checking) }
                    // Read is always on the friend profile, one book at a time can be hidden.
                    // The other shelves are shown or not as a whole.
                    if (shelf == Shelf.Read) {
                        item { HintCard(stringResource(R.string.read_visible_hint)) }
                    } else if (visibleToFriends != null) {
                        item {
                            VisibleToFriendsCard(
                                checked = visibleToFriends,
                                hint = stringResource(R.string.shelf_visible_hint),
                                onCheckedChange = onVisibleChange,
                            )
                        }
                    }
                    item {
                        BooksHeader(
                            bookCount = books.size,
                            sort = sort,
                            onSortChange = { sort = it },
                            availableOnly = if (canFilter) availableOnly else null,
                            onAvailableOnlyChange = { availableOnly = it },
                        )
                    }
                    if (books.isEmpty()) {
                        item {
                            Text(
                                stringResource(if (canFilter && availableOnly) R.string.none_available_now else R.string.shelf_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            items(books, key = { it.isbn }) { book ->
                ShelfBookCard(
                    book,
                    onClick = { onBookClick(book.isbn) },
                    // The eye waits for the server – the copy saved on the phone is only to look at.
                    onHiddenClick = if (shelf == Shelf.Read && !shelves.isSavedCopy) { { onHiddenClick(book) } } else null,
                )
            }
        }
    }
}

// A book on a shelf or on one of the user's own lists – used on My lists, here and on the list's page.
// A borrowed one also says "notify me": on its page the user can wait for it.
// onHiddenClick = the eye for "Hide from friends", only on the user's own Read shelf.
@Composable
internal fun ShelfBookCard(book: ShelfBook, onClick: () -> Unit, onHiddenClick: (() -> Unit)? = null) {
    ListBookCard(
        title = book.title,
        author = book.author,
        status = book.availability,
        extraBadge = if (book.availability == ListStatus.Borrowed) stringResource(R.string.badge_notify_me) else null,
        onClick = onClick,
        isFavorite = book.isFavorite,
        addedDaysAgo = book.addedDaysAgo,
        coverUrl = book.coverUrl,
        hiddenFromFriends = if (onHiddenClick != null) book.hiddenFromFriends else null,
        onHiddenClick = { onHiddenClick?.invoke() },
    )
}

// "Visible to friends" with a gray line under it, and the switch on the right – on shelves and in the list form.
@Composable
internal fun VisibleToFriendsCard(checked: Boolean, hint: String, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.visible_to_friends), style = MaterialTheme.typography.bodyLarge)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}

// A gray line of explanation in a card, e.g. on Read: friends see these books.
@Composable
private fun HintCard(text: String) {
    AppCard {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

// "5 books" on the left, and the order on the right ("Recently added ▾"), which opens a menu.
// Under them "Available now", which shows only the books that can be borrowed right away. null = not offered.
@Composable
internal fun BooksHeader(
    bookCount: Int,
    sort: ShelfSort,
    onSortChange: (ShelfSort) -> Unit,
    availableOnly: Boolean? = null,
    onAvailableOnlyChange: (Boolean) -> Unit = {},
) {
    Column {
        SortRow(bookCount, sort, onSortChange)
        if (availableOnly != null) {
            FilterChip(
                selected = availableOnly,
                onClick = { onAvailableOnlyChange(!availableOnly) },
                label = { Text(stringResource(R.string.filter_available_now)) },
            )
        }
    }
}

@Composable
private fun SortRow(bookCount: Int, sort: ShelfSort, onSortChange: (ShelfSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            pluralStringResource(R.plurals.books_count, bookCount, bookCount),
            Modifier.weight(1f),
        )
        // Box, so the menu opens right under the button.
        Box {
            TextButton(
                onClick = { expanded = true },
                contentPadding = PaddingValues(start = 8.dp, end = 4.dp),
            ) {
                Text(stringResource(sort.label), style = MaterialTheme.typography.labelLarge)
                Icon(
                    painterResource(R.drawable.ic_expand_more),
                    contentDescription = stringResource(R.string.content_desc_sort),
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                ShelfSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(option.label),
                                fontWeight = if (option == sort) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            onSortChange(option)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Preview(device = "id:pixel_8")
@Composable
private fun ShelfScreenPreview() {
    BookWormsTheme {
        ShelfScreen(shelf = Shelf.Favorites, onBookClick = {}, onBackClick = {})
    }
}
