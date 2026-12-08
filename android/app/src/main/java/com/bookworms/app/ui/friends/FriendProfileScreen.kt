package com.bookworms.app.ui.friends

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.Friend
import com.bookworms.app.data.FriendBook
import com.bookworms.app.data.FriendLists
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.ProfileBook
import com.bookworms.app.data.network.GroupSummaryDto
import com.bookworms.app.ui.auth.FieldShape
import com.bookworms.app.ui.components.AppCard
import com.bookworms.app.ui.components.AppTopBar
import com.bookworms.app.ui.components.BookCover
import com.bookworms.app.ui.components.LoadFailedMessage
import com.bookworms.app.ui.components.LoadingIndicator
import com.bookworms.app.ui.components.ProfilePhoto
import com.bookworms.app.ui.components.SegmentedTabs
import com.bookworms.app.ui.components.mistedBackground
import com.bookworms.app.ui.profile.ProfileBooksSection
import com.bookworms.app.ui.lists.Shelf
import com.bookworms.app.ui.lists.ShelfBook
import com.bookworms.app.ui.lists.ShelfBookCard

// The tabs of a friend's profile, in order.
private enum class FriendTab { Read, Lists, Books }

// A friend's profile: their photo and name, Invite / Remove, "Books that made <name>" (when they picked some), and three tabs:
// Read (their read books, without the hidden ones), Lists (the shelves and lists they show to friends)
// and Books (their copies shown in their groups).
@Composable
internal fun FriendProfileScreen(
    friend: Friend,
    myGroups: List<GroupSummaryDto>,
    readState: LoadState<List<ShelfBook>>,
    listsState: LoadState<FriendLists>,
    booksState: LoadState<List<FriendBook>>,
    // Their "Books that made me". null = not known yet – then, like with none picked, there's no section.
    profileBooks: List<ProfileBook>?,
    busy: Boolean,
    onRetryRead: () -> Unit,
    onRetryLists: () -> Unit,
    onRetryBooks: () -> Unit,
    onBookClick: (String) -> Unit,
    onShelfClick: (Shelf) -> Unit,
    onListClick: (listId: String) -> Unit,
    onInviteToGroup: (String) -> Unit,
    onRemoveFriend: () -> Unit,
    onBackClick: () -> Unit,
) {
    var showInviteDialog by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.tab_friend_read),
        stringResource(R.string.tab_friend_lists),
        stringResource(R.string.tab_friend_books),
    )

    Scaffold(
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = friend.name,
                onBackClick = onBackClick,
            )
        },
    ) { padding ->
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            item {
                Spacer(Modifier.height(4.dp))
                AppCard {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        ProfilePhoto(photo = friend.photoUrl, size = 72.dp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = friend.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.username_handle, friend.username),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                        ) {
                            Button(
                                onClick = { showInviteDialog = true },
                                enabled = !busy,
                                shape = FieldShape,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.invite_title))
                            }
                            OutlinedButton(
                                onClick = onRemoveFriend,
                                enabled = !busy,
                                shape = FieldShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.action_remove))
                            }
                        }
                    }
                }
            }

            if (!profileBooks.isNullOrEmpty()) {
                item {
                    ProfileBooksSection(
                        // Only the first name – "Books that made Ola" reads better than the full name.
                        title = stringResource(R.string.friend_profile_books, friend.name.substringBefore(' ')),
                        books = profileBooks,
                        onBookClick = onBookClick,
                    )
                }
            }

            item {
                SegmentedTabs(
                    tabs = tabs,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                )
            }

            when (FriendTab.entries[selectedTab]) {
                FriendTab.Read -> tabContent(readState, R.string.load_friend_read_failed, onRetryRead) { books ->
                    if (books.isEmpty()) {
                        item { EmptyText(stringResource(R.string.friend_read_empty)) }
                    } else {
                        items(books, key = { it.bookId }) { book ->
                            ShelfBookCard(book, onClick = { onBookClick(book.isbn) })
                        }
                    }
                }
                FriendTab.Lists -> tabContent(listsState, R.string.load_friend_lists_failed, onRetryLists) { lists ->
                    if (lists.shelves.isEmpty() && lists.lists.isEmpty()) {
                        item { EmptyText(stringResource(R.string.friend_lists_empty)) }
                    } else {
                        items(lists.shelves, key = { "shelf-${it.first.name}" }) { (shelf, count) ->
                            FriendListCard(stringResource(shelf.label), count, onClick = { onShelfClick(shelf) })
                        }
                        items(lists.lists, key = { "list-${it.id}" }) { list ->
                            FriendListCard(list.name, list.bookCount, onClick = { onListClick(list.id) })
                        }
                    }
                }
                FriendTab.Books -> tabContent(booksState, R.string.load_friend_books_failed, onRetryBooks) { books ->
                    if (books.isEmpty()) {
                        item { EmptyText(stringResource(R.string.friend_books_empty)) }
                    } else {
                        items(books, key = { it.copyId }) { book ->
                            FriendBookCard(
                                book = book,
                                onClick = book.isbn?.let { isbn -> { onBookClick(isbn) } },
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showInviteDialog) {
        InviteToGroupDialog(
            friendName = friend.name,
            groups = myGroups,
            onSelectGroup = { groupId ->
                showInviteDialog = false
                onInviteToGroup(groupId)
            },
            onDismiss = { showInviteDialog = false },
        )
    }
}

// A spinning circle or "Try again" until the tab's data is there, then content.
private fun <T> LazyListScope.tabContent(
    state: LoadState<T>,
    failedMessage: Int,
    onRetryClick: () -> Unit,
    content: LazyListScope.(T) -> Unit,
) {
    when (state) {
        LoadState.Loading -> item { LoadingIndicator() }
        LoadState.Failed -> item { LoadFailedMessage(stringResource(failedMessage), onRetryClick) }
        is LoadState.Ready -> content(state.data)
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

// A shelf or list on the Lists tab: its name, how many books, and an arrow – a tap opens it.
@Composable
private fun FriendListCard(name: String, bookCount: Int, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pluralStringResource(R.plurals.books_count, bookCount, bookCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Cover, title, author and year – like a book on Group details. A tap opens Book details (books with an ISBN).
@Composable
private fun FriendBookCard(book: FriendBook, onClick: (() -> Unit)?) {
    AppCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(12.dp),
        ) {
            BookCover(book.coverUrl)
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    book.authors?.takeIf { it.isNotBlank() },
                    book.publishedYear?.toString(),
                ).joinToString(" · ")
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
