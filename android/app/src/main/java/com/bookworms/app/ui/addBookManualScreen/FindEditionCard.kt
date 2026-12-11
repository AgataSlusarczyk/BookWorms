package com.bookworms.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.FoundBook
import com.bookworms.app.data.LoadState
import com.bookworms.app.ui.auth.FieldShape
import com.bookworms.app.ui.auth.authFieldColors
import com.bookworms.app.ui.components.AppCard
import com.bookworms.app.ui.components.BookCover
import com.bookworms.app.ui.components.LoadingIndicator

// The server looks a book up by title only from 3 letters on.
private const val MinQueryLength = 3

// On Add book, when nobody knows the scanned ISBN – usually a new edition of a book that is known.
// The user searches Google Books and Open Library by title, picks the book, and its details fill in the form.
// picked = the book on the form now: the card then only says where the details came from.
@Composable
internal fun FindEditionCard(
    isbn: String,
    found: LoadState<List<FoundBook>>?,
    picked: FoundBook?,
    onSearch: (String) -> Unit,
    onPick: (FoundBook) -> Unit,
    onSearchAgain: () -> Unit,
) {
    AppCard {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            if (picked != null) {
                Text(
                    text = stringResource(R.string.find_edition_picked, picked.title),
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = onSearchAgain) {
                    Text(stringResource(R.string.find_edition_again))
                }
                return@Column
            }

            Text(
                text = stringResource(R.string.find_edition_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.find_edition_text, isbn),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // rememberSaveable, so the typed title survives rotating the phone.
            var query by rememberSaveable { mutableStateOf("") }
            val focus = LocalFocusManager.current
            val canSearch = query.trim().length >= MinQueryLength
            val search = {
                if (canSearch) {
                    // Hides the keyboard, so the results can be seen.
                    focus.clearFocus()
                    onSearch(query)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.find_edition_placeholder)) },
                // The Enter key on the keyboard searches too.
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                trailingIcon = {
                    IconButton(onClick = search, enabled = canSearch) {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = stringResource(R.string.find_edition_search),
                        )
                    }
                },
                shape = FieldShape,
                colors = authFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            when (found) {
                null -> Unit
                LoadState.Loading -> LoadingIndicator()
                LoadState.Failed -> Text(
                    text = stringResource(R.string.find_edition_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                is LoadState.Ready -> if (found.data.isEmpty()) {
                    Text(
                        text = stringResource(R.string.find_edition_nothing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    found.data.forEach { book -> FoundBookRow(book, onClick = { onPick(book) }) }
                }
            }
        }
    }
}

// One found book: cover, title, author, and the publisher and year, which tell its editions apart.
@Composable
private fun FoundBookRow(book: FoundBook, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            BookCover(url = book.coverUrl)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val edition = listOfNotNull(book.publisher, book.year?.toString()).joinToString(" · ")
                if (edition.isNotEmpty()) {
                    Text(
                        text = edition,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
