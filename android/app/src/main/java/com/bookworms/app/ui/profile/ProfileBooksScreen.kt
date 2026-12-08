package com.bookworms.app.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.MaxProfileBooks
import com.bookworms.app.data.ProfileBook
import com.bookworms.app.ui.components.AppCard
import com.bookworms.app.ui.components.AppTopBar
import com.bookworms.app.ui.components.BookRow
import com.bookworms.app.ui.components.mistedBackground

// Picking "Books that made me": the picked ones on top, in order, with arrows to move them and an X;
// under them the user's favorites and read books, a tap adds one. Save sends it all to the server.
@Composable
internal fun ProfileBooksScreen(
    picker: ProfileBooksPicker,
    saving: Boolean,
    onAdd: (ProfileBook) -> Unit,
    onRemove: (ProfileBook) -> Unit,
    onMove: (ProfileBook, by: Int) -> Unit,
    onSaveClick: () -> Unit,
    onBackClick: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = stringResource(R.string.profile_books_title),
                onBackClick = onBackClick,
                actions = {
                    TextButton(onClick = onSaveClick, enabled = !saving) {
                        Text(stringResource(R.string.save_action), fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            item {
                Text(
                    text = stringResource(R.string.profile_books_hint, MaxProfileBooks),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { SectionTitle(stringResource(R.string.profile_books_picked, picker.picked.size, MaxProfileBooks)) }
            if (picker.picked.isEmpty()) {
                item { Hint(stringResource(R.string.profile_books_none_picked)) }
            }
            items(picker.picked, key = { "picked-${it.bookId}" }) { book ->
                val index = picker.picked.indexOf(book)
                AppCard {
                    BookRow(
                        title = "${index + 1}. ${book.title}",
                        subtitle = book.author,
                        coverUrl = book.coverUrl,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onMove(book, -1) }, enabled = index > 0) {
                                    Icon(
                                        painterResource(R.drawable.ic_expand_more),
                                        contentDescription = stringResource(R.string.move_up),
                                        modifier = Modifier.rotate(180f),
                                    )
                                }
                                IconButton(onClick = { onMove(book, 1) }, enabled = index < picker.picked.lastIndex) {
                                    Icon(painterResource(R.drawable.ic_expand_more), contentDescription = stringResource(R.string.move_down))
                                }
                                IconButton(onClick = { onRemove(book) }) {
                                    Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.action_remove))
                                }
                            }
                        },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.profile_books_offered)) }
            if (picker.offered.isEmpty()) {
                item { Hint(stringResource(R.string.profile_books_nothing_offered)) }
            }
            items(picker.offered, key = { "offered-${it.bookId}" }) { book ->
                // A full profile can't take more – first remove one of the picked books.
                AppCard(onClick = if (picker.isFull) null else ({ onAdd(book) })) {
                    BookRow(
                        title = book.title,
                        subtitle = book.author,
                        coverUrl = book.coverUrl,
                        trailing = {
                            IconButton(onClick = { onAdd(book) }, enabled = !picker.isFull) {
                                Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.profile_books_add))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
