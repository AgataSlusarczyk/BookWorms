package com.bookworms.app.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.MaxProfileBooks
import com.bookworms.app.data.ProfileBook
import com.bookworms.app.ui.components.AppCard
import com.bookworms.app.ui.components.BookCover
import com.bookworms.app.ui.components.ButtonShape

// "Books that made me" on a profile: up to 5 covers side by side, the first one on the left.
// onEditClick = null: someone else's profile – nothing to change, and nothing at all when they haven't picked any.
@Composable
internal fun ProfileBooksSection(
    title: String,
    books: List<ProfileBook>,
    onBookClick: (isbn: String) -> Unit,
    onEditClick: (() -> Unit)? = null,
) {
    if (books.isEmpty() && onEditClick == null) return
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (onEditClick != null && books.isNotEmpty()) {
                    IconButton(onClick = onEditClick) {
                        Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.profile_books_edit))
                    }
                }
            }
            if (books.isEmpty()) {
                Text(
                    text = stringResource(R.string.profile_books_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = { onEditClick?.invoke() }, shape = ButtonShape) {
                    Text(stringResource(R.string.profile_books_pick))
                }
            } else {
                // Always 5 places, so the covers are the same size however many there are.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    books.forEach { book ->
                        ProfileBookCover(book, onBookClick, Modifier.weight(1f))
                    }
                    repeat(MaxProfileBooks - books.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

// A cover with the title under it. A book without an ISBN can't be opened.
@Composable
private fun ProfileBookCover(book: ProfileBook, onBookClick: (String) -> Unit, modifier: Modifier = Modifier) {
    val isbn = book.isbn
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .then(if (isbn != null) Modifier.clickable { onBookClick(isbn) } else Modifier),
    ) {
        BookCover(
            book.coverUrl,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        )
        Text(
            text = book.title,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
