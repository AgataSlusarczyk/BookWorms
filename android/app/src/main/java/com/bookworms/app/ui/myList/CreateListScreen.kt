package com.bookworms.app.ui.lists

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.LoadState
import com.bookworms.app.ui.auth.FieldShape
import com.bookworms.app.ui.auth.LabeledField
import com.bookworms.app.ui.auth.authFieldColors
import com.bookworms.app.ui.browse.Book
import com.bookworms.app.ui.browse.sampleBooks
import com.bookworms.app.ui.components.AppCard
import com.bookworms.app.ui.components.AppTopBar
import com.bookworms.app.ui.components.BookRow
import com.bookworms.app.ui.components.LoadFailedMessage
import com.bookworms.app.ui.components.LoadingIndicator
import com.bookworms.app.ui.components.SectionHeader
import com.bookworms.app.ui.components.mistedBackground
import com.bookworms.app.ui.theme.BookWormsTheme

// Enough results to find the book, without pushing the rest of the form far down.
private const val MaxSearchResults = 5

@Composable
internal fun CreateListScreen(
    // The user's lists, so a name that's taken shows right away.
    lists: List<CustomList>,
    // The search for books to add, from the server (see BrowseViewModel).
    search: String,
    onSearchChange: (String) -> Unit,
    results: LoadState<List<Book>>,
    onRetrySearchClick: () -> Unit,
    // true while the list is being made – the button waits.
    saving: Boolean,
    onCreateClick: (name: String, description: String, visibleToFriends: Boolean, books: List<Book>) -> Unit,
    onBookClick: (isbn: String) -> Unit,
    onBackClick: () -> Unit,
) {
    ListFormScreen(
        title = stringResource(R.string.create_list),
        buttonText = stringResource(R.string.create_list),
        searchLabel = R.string.list_books_label,
        addedHeader = R.string.list_books_added,
        lists = lists,
        search = search,
        onSearchChange = onSearchChange,
        results = results,
        onRetrySearchClick = onRetrySearchClick,
        saving = saving,
        onSubmit = onCreateClick,
        onBookClick = onBookClick,
        onBackClick = onBackClick,
    )
}

// The form shared by Create list and Edit list: name, description, and a search to add books.
// Edit list fills it in with the list's current values and can put extra things under the button.
@Composable
internal fun ListFormScreen(
    title: String,
    buttonText: String,
    @StringRes searchLabel: Int,
    // Header above the picked books, e.g. "Added · 2". Gets the number of books.
    @StringRes addedHeader: Int,
    lists: List<CustomList>,
    search: String,
    onSearchChange: (String) -> Unit,
    results: LoadState<List<Book>>,
    onRetrySearchClick: () -> Unit,
    saving: Boolean,
    onSubmit: (name: String, description: String, visibleToFriends: Boolean, books: List<Book>) -> Unit,
    onBookClick: (isbn: String) -> Unit,
    onBackClick: () -> Unit,
    initialName: String = "",
    initialDescription: String = "",
    // A new list is private: friends see it only once it's switched on.
    initialVisibleToFriends: Boolean = false,
    initialBooks: List<Book> = emptyList(),
    belowButton: @Composable ColumnScope.() -> Unit = {},
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    var visibleToFriends by rememberSaveable { mutableStateOf(initialVisibleToFriends) }
    // Whole books, not only ISBNs: the search results change while typing, but the picked books stay.
    var addedBooks by rememberSaveable(stateSaver = BooksSaver) { mutableStateOf(initialBooks) }

    // The list being edited may keep its own name.
    val trimmedName = name.trim()
    val nameTaken = isListNameTaken(trimmedName, lists, own = initialName.ifEmpty { null })

    val addedIsbns = addedBooks.map { it.isbn }
    val shownResults = (results as? LoadState.Ready)?.data.orEmpty()
        // Only books the server knows can go on a list.
        .filter { it.id != null && it.isbn !in addedIsbns }
        .take(MaxSearchResults)

    Scaffold(
        // Transparent, so the misted picture behind the whole screen shows through.
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = { AppTopBar(title = title, onBackClick = onBackClick) },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                // imePadding makes room for the keyboard, so the field you type in moves up above it.
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            LabeledField(label = stringResource(R.string.list_name_label)) {
                OutlinedTextField(
                    value = name,
                    // Stops typing at the limit instead of showing an error.
                    onValueChange = { name = it.take(MaxListNameLength) },
                    singleLine = true,
                    shape = FieldShape,
                    colors = authFieldColors(),
                    placeholder = { Text(stringResource(R.string.list_name_placeholder)) },
                    isError = nameTaken,
                    supportingText = {
                        if (nameTaken) {
                            Text(stringResource(R.string.error_list_name_taken))
                        } else {
                            // Counter on the right, under the field, e.g. "12/30".
                            Text("${name.length}/$MaxListNameLength", textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(8.dp))

            LabeledField(label = stringResource(R.string.group_description_label)) {
                OutlinedTextField(
                    value = description,
                    // The same limit as on the server.
                    onValueChange = { description = it.take(MaxListDescriptionLength) },
                    shape = FieldShape,
                    colors = authFieldColors(),
                    placeholder = { Text(stringResource(R.string.list_description_placeholder)) },
                    // A few lines high from the start, so it's clear you can write more here.
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp),
                )
            }

            Spacer(Modifier.height(8.dp))

            VisibleToFriendsCard(
                checked = visibleToFriends,
                hint = stringResource(R.string.list_visible_hint),
                onCheckedChange = { visibleToFriends = it },
            )

            Spacer(Modifier.height(16.dp))

            LabeledField(label = stringResource(searchLabel)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    shape = FieldShape,
                    colors = authFieldColors(),
                    placeholder = { Text(stringResource(R.string.list_books_search_placeholder)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Results while typing. "+" adds the book and hides it from the results.
            if (search.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                when (results) {
                    LoadState.Loading -> LoadingIndicator()
                    LoadState.Failed -> LoadFailedMessage(stringResource(R.string.load_books_failed), onRetrySearchClick)
                    is LoadState.Ready -> if (shownResults.isEmpty()) {
                        Text(
                            stringResource(R.string.no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            shownResults.forEach { book ->
                                ListFormBookCard(
                                    book = book,
                                    iconRes = R.drawable.ic_add,
                                    iconDescription = stringResource(R.string.add_book_to_list, book.title),
                                    onClick = { onBookClick(book.isbn) },
                                    onIconClick = { addedBooks = addedBooks + book },
                                )
                            }
                        }
                    }
                }
            }

            // The books already picked. "×" takes a book off again.
            if (addedBooks.isNotEmpty()) {
                SectionHeader(stringResource(addedHeader, addedBooks.size), Modifier.padding(top = 16.dp, bottom = 8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    addedBooks.forEach { book ->
                        ListFormBookCard(
                            book = book,
                            iconRes = R.drawable.ic_close,
                            iconDescription = stringResource(R.string.remove_book_from_list, book.title),
                            onClick = { onBookClick(book.isbn) },
                            onIconClick = { addedBooks = addedBooks - book },
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { onSubmit(trimmedName, description.trim(), visibleToFriends, addedBooks) },
                // Spaces alone don't count as a name. Books are optional – they can be added later too.
                enabled = trimmedName.isNotEmpty() && !nameTaken && !saving,
                shape = FieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(buttonText)
            }

            belowButton()
        }
    }
}

// A book in the form: cover, title, author and one button on the right ("+" to add or "×" to remove).
// The button adds/removes; the rest of the card opens the book.
@Composable
private fun ListFormBookCard(book: Book, iconRes: Int, iconDescription: String, onClick: () -> Unit, onIconClick: () -> Unit) {
    AppCard(onClick = onClick) {
        BookRow(
            title = book.title,
            subtitle = book.author,
            coverUrl = book.coverUrl,
            trailing = {
                IconButton(onClick = onIconClick) {
                    Icon(painterResource(iconRes), contentDescription = iconDescription, tint = MaterialTheme.colorScheme.primary)
                }
            },
        )
    }
}

@Preview(device = "id:pixel_8")
@Composable
private fun CreateListScreenPreview() {
    BookWormsTheme {
        CreateListScreen(
            lists = emptyList(),
            search = "lem",
            onSearchChange = {},
            results = LoadState.Ready(sampleBooks.map { it.copy(id = it.isbn) }),
            onRetrySearchClick = {},
            saving = false,
            onCreateClick = { _, _, _, _ -> },
            onBookClick = {},
            onBackClick = {},
        )
    }
}

// Keeps the picked books when the phone is turned: each book as a few texts in a row.
private val BooksSaver = listSaver<List<Book>, String?>(
    save = { books -> books.flatMap { listOf(it.isbn, it.title, it.author, it.year?.toString(), it.coverUrl, it.id) } },
    restore = { saved ->
        saved.chunked(6).map {
            Book(isbn = it[0]!!, title = it[1]!!, author = it[2]!!, year = it[3]?.toIntOrNull(), coverUrl = it[4], id = it[5])
        }
    },
)

private const val MaxListDescriptionLength = 500
