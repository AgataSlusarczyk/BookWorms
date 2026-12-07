package com.bookworms.app.ui.lists

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.ReadingYear
import com.bookworms.app.ui.components.*
import com.bookworms.app.ui.theme.BookWormsTheme
import com.bookworms.app.ui.theme.BrandBlue
import com.bookworms.app.ui.theme.CardBorder
import com.bookworms.app.ui.theme.PlaceholderGray
import com.bookworms.app.ui.theme.StatusBlueBg
import com.bookworms.app.ui.theme.StatusGreen
import com.bookworms.app.ui.theme.StatusGreenBg

// What can happen to a book on the user's list, with the chip colors for each case.
internal enum class ListStatus(@StringRes val label: Int, val color: Color, val background: Color) {
    Available(R.string.status_available, StatusGreen, StatusGreenBg),
    Borrowed(R.string.status_borrowed, BrandBlue, StatusBlueBg),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyListsScreen(
    onNavigate: (String) -> Unit = {},
    // Gets the list's id.
    onListClick: (String) -> Unit = {},
    onCreateListClick: () -> Unit = {},
    onBookClick: (isbn: String) -> Unit = {},
    // Opens the whole shelf on its own screen.
    onSeeAllClick: (Shelf) -> Unit = {},
    // The books on each shelf, from the server.
    shelves: LoadState<Map<Shelf, List<ShelfBook>>> = LoadState.Ready(emptyMap()),
    // The lists the user made, from the server.
    customLists: LoadState<List<CustomList>> = LoadState.Ready(emptyList()),
    onRetryClick: () -> Unit = {},
    // This year's reading, from the statistics. null = not known (yet), so the card isn't shown.
    readThisYear: ReadingYear? = null,
    onStatsClick: () -> Unit = {},
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val shelf = Shelf.entries[selectedTabIndex]
    val allBooks = (shelves as? LoadState.Ready)?.data?.get(shelf).orEmpty()
    // Only the newest few here, so "Your lists" and the stats card stay close. The rest is behind "See all".
    val previewBooks = ShelfSort.RecentlyAdded.apply(allBooks).take(ShelfPreviewCount)

    Scaffold(
        // Transparent, so the misted picture behind the whole screen shows through.
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = { AppTopBar(title = stringResource(R.string.my_lists_title)) },
        bottomBar = { AppBottomBar(currentRoute = "lists", onNavigate = onNavigate) }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            item {
                SegmentedTabs(
                    tabs = Shelf.entries.map { stringResource(it.label) },
                    selectedIndex = selectedTabIndex,
                    onSelect = { selectedTabIndex = it },
                )
            }
            when (shelves) {
                LoadState.Loading -> item { LoadingIndicator() }
                LoadState.Failed -> item {
                    LoadFailedMessage(stringResource(R.string.load_shelves_failed), onRetryClick = onRetryClick)
                }
                is LoadState.Ready -> if (allBooks.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.shelf_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(previewBooks, key = { it.isbn }) { book ->
                ShelfBookCard(book, onClick = { onBookClick(book.isbn) })
            }
            // Only when there's more than the preview shows.
            if (allBooks.size > previewBooks.size) {
                item {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { onSeeAllClick(shelf) }) {
                            Text(stringResource(R.string.see_all, allBooks.size))
                            Icon(
                                painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.custom_lists), Modifier.padding(top = 4.dp)) }
            item { CustomListsRow(customLists, onListClick = onListClick, onCreateListClick = onCreateListClick) }

            item { HorizontalDivider(color = CardBorder, modifier = Modifier.padding(vertical = 4.dp)) }

            // Shows up once the server has answered. A failure just leaves it out – the shelves matter more here.
            if (readThisYear != null) item { ReadThisYearCard(readThisYear, onClick = onStatsClick) }
        }
    }
}

private const val ShelfPreviewCount = 3

// The cards on this screen use the shared white card with a thin border.
@Composable
private fun ListCard(onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    AppCard(onClick = onClick, content = content)

// Lists the user made themselves, side by side, with a "Create list" tile first.
// While they load (or when they can't), only "Create list" shows – the shelves above already say what's wrong.
@Composable
private fun CustomListsRow(lists: LoadState<List<CustomList>>, onListClick: (String) -> Unit, onCreateListClick: () -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            AppCard(onClick = onCreateListClick, modifier = Modifier.width(CustomListTileWidth)) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CustomListTileHeight),
                ) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.create_list), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        items((lists as? LoadState.Ready)?.data.orEmpty(), key = { it.id }) { list ->
            AppCard(onClick = { onListClick(list.id) }, modifier = Modifier.width(CustomListTileWidth)) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CustomListTileHeight)
                        .padding(8.dp),
                ) {
                    Text(
                        list.name,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        pluralStringResource(R.plurals.books_count, list.bookCount, list.bookCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val CustomListTileWidth = 120.dp
private val CustomListTileHeight = 80.dp

@Composable
internal fun ListBookCard(
    title: String,
    author: String,
    // Whether the book can be borrowed now. null = no tag.
    status: ListStatus?,
    onClick: () -> Unit,
    // A full heart for books on Favorites, an empty one for the rest. null = no heart (not known).
    isFavorite: Boolean? = false,
    extraBadge: String? = null,
    // When the book was put on the list; shown after the author, e.g. "Stanisław Lem · added 5 days ago".
    addedDaysAgo: Int? = null,
    // Full address of the cover. null = the gray box.
    coverUrl: String? = null,
    // The eye on Read: whether friends can see the book. null = no eye.
    hiddenFromFriends: Boolean? = null,
    onHiddenClick: () -> Unit = {},
) {
    AppCard(onClick = onClick) {
        BookRow(
            title = title,
            subtitle = if (addedDaysAgo == null) author else
                "$author · ${pluralStringResource(R.plurals.added_days_ago, addedDaysAgo, addedDaysAgo)}",
            coverUrl = coverUrl,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hiddenFromFriends != null) {
                        IconButton(onClick = onHiddenClick) {
                            Icon(
                                painter = painterResource(if (hiddenFromFriends) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                contentDescription = stringResource(
                                    if (hiddenFromFriends) R.string.show_to_friends else R.string.hide_from_friends,
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (isFavorite != null) {
                        Icon(
                            painter = painterResource(if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border),
                            contentDescription = stringResource(R.string.content_desc_favorite),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            // Only with a tag to show – an empty row would leave a gap under the author.
            chips = if (status == null && extraBadge == null) null else {
                { ListBookChips(status, extraBadge) }
            },
        )
    }
}

// The tags under the author: whether the book can be borrowed, and e.g. "Notify me".
@Composable
private fun RowScope.ListBookChips(status: ListStatus?, extraBadge: String?) {
    if (status != null) {
        StatusTag(
            text = stringResource(status.label),
            dotColor = status.color,
            backgroundColor = status.background,
            textColor = status.color,
        )
    }
    if (extraBadge != null) {
        Text(
            text = extraBadge,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .background(PlaceholderGray, CircleShape)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

// A short line on My lists: how many books were read this year. The whole Statistics screen is one tap away.
@Composable
private fun ReadThisYearCard(year: ReadingYear, onClick: () -> Unit) {
    ListCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Icon(painterResource(R.drawable.ic_stats), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Text(
                stringResource(R.string.stats_read_in_year, year.year),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(year.total.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = stringResource(R.string.stats_title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(device = "id:pixel_8")
@Composable
private fun MyListsScreenPreview() {
    BookWormsTheme {
        MyListsScreen()
    }
}
