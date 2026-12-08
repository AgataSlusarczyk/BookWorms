package com.bookworms.app.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.isSavedCopy
import com.bookworms.app.ui.components.AppTopBar
import com.bookworms.app.ui.components.LoadFailedMessage
import com.bookworms.app.ui.components.LoadingIndicator
import com.bookworms.app.ui.components.OfflineBanner
import com.bookworms.app.ui.components.mistedBackground
import com.bookworms.app.ui.theme.BookWormsTheme
import java.time.Instant
import java.time.temporal.ChronoUnit

// The books on one of the user's own lists, opened from "Your lists" in My lists.
// The pencil at the top opens Edit list, the button at the bottom adds books.
// Also a friend's shelf or list from their profile: then without the pencil and the button – only to look at.
@Composable
internal fun MyListDetailsScreen(
    list: LoadState<ListDetails>,
    onBookClick: (isbn: String) -> Unit,
    // null = someone else's list, which can't be changed.
    onEditClick: (() -> Unit)?,
    onAddBooksClick: (() -> Unit)?,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit = {},
    // Instead of the list's name, e.g. a friend's shelf: its name comes from the app.
    title: String? = null,
) {
    var sort by rememberSaveable { mutableStateOf(ShelfSort.RecentlyAdded) }
    var availableOnly by rememberSaveable { mutableStateOf(false) }
    val details = (list as? LoadState.Ready)?.data
    val books = sort.apply(details?.books.orEmpty()).onlyAvailable(availableOnly)
    // The copy saved on the phone is only to look at – no editing or adding books until the server answers.
    val canChange = details != null && !list.isSavedCopy

    Scaffold(
        // Transparent, so the misted picture behind the whole screen shows through.
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(title = title ?: details?.name.orEmpty(), onBackClick = onBackClick) {
                // Only once the list is here – the form starts with its name and books.
                if (canChange && onEditClick != null) {
                    IconButton(onClick = onEditClick) {
                        Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.edit_list_title))
                    }
                }
            }
        },
        floatingActionButton = {
            if (canChange && onAddBooksClick != null) {
                ExtendedFloatingActionButton(
                    onClick = onAddBooksClick,
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text(stringResource(R.string.add_books)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { padding ->
        LazyColumn(
            // Extra space at the bottom, so the last book isn't hidden under the button.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = if (onAddBooksClick != null) 88.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            when (list) {
                LoadState.Loading -> item { LoadingIndicator() }
                LoadState.Failed -> item {
                    LoadFailedMessage(stringResource(R.string.load_list_failed), onRetryClick = onRetryClick)
                }
                is LoadState.Ready -> {
                    if (list.isSavedCopy) item { OfflineBanner(onRetryClick, checking = list.checking) }
                    // On the user's own list: a reminder that friends can see it.
                    if (onEditClick != null && list.data.visibleToFriends) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painterResource(R.drawable.ic_friends),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    stringResource(R.string.visible_to_friends),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    list.data.description?.let { description ->
                        item {
                            Text(
                                description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (list.data.books.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.list_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        item {
                            BooksHeader(
                                bookCount = books.size,
                                sort = sort,
                                onSortChange = { sort = it },
                                availableOnly = availableOnly,
                                onAvailableOnlyChange = { availableOnly = it },
                            )
                        }
                        if (books.isEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.none_available_now),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            items(books, key = { it.bookId }) { book ->
                ShelfBookCard(book, onClick = { onBookClick(book.isbn) })
            }
        }
    }
}

@Preview(device = "id:pixel_8")
@Composable
private fun MyListDetailsScreenPreview() {
    val now = Instant.now()
    BookWormsTheme {
        MyListDetailsScreen(
            list = LoadState.Ready(
                ListDetails(
                    id = "1",
                    name = "Sci-fi",
                    description = "Space and robots",
                    books = listOf(
                        ShelfBook("b1", "9788308049461", "Solaris", "Stanisław Lem", null, now, null, ListStatus.Available),
                        ShelfBook("b2", "9788381884850", "Dune", "Frank Herbert", null, now.minus(3, ChronoUnit.DAYS), null, ListStatus.Borrowed),
                    ),
                ),
            ),
            onBookClick = {},
            onEditClick = {},
            onAddBooksClick = {},
            onBackClick = {},
        )
    }
}
