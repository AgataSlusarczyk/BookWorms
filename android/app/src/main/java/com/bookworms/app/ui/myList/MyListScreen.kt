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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.bookworms.app.data.isSavedCopy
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
    // The user has their own copy at home.
    Owned(R.string.status_owned, StatusGreen, StatusGreenBg),
    // The user's own copy is lent to someone right now.
    LentOut(R.string.status_lent_out, BrandBlue, StatusBlueBg),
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
            // Shelves or lists from the copy saved on the phone: only to look at until the server answers.
            val savedCopy = shelves.isSavedCopy || customLists.isSavedCopy
            if (savedCopy) {
                item {
                    OfflineBanner(
                        onRetryClick,
                        checking = (shelves as? LoadState.Ready)?.checking == true || (customLists as? LoadState.Ready)?.checking == true,
                    )
                }
            }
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

            item { CustomListsHeader(onCreateListClick, enabled = !savedCopy) }
            item { CustomListsRow(customLists, onListClick = onListClick, onCreateListClick = onCreateListClick, canCreate = !savedCopy) }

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

// "Your lists" with "+ New list" on the right – always in the same place, however many lists there are.
@Composable
private fun CustomListsHeader(onCreateListClick: () -> Unit, enabled: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        SectionHeader(stringResource(R.string.custom_lists), Modifier.weight(1f))
        OutlinedButton(
            onClick = onCreateListClick,
            enabled = enabled,
            shape = ButtonShape,
            contentPadding = PaddingValues(horizontal = 12.dp),
            modifier = Modifier.height(32.dp),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.new_list), style = MaterialTheme.typography.labelLarge)
        }
    }
}

// Lists the user made themselves, side by side. With none yet, a dashed card says what lists are for
// and makes the first one. While they load (or when they can't), nothing – the shelves above already say what's wrong.
@Composable
private fun CustomListsRow(
    lists: LoadState<List<CustomList>>,
    onListClick: (String) -> Unit,
    onCreateListClick: () -> Unit,
    // false without the server – nothing can be made then.
    canCreate: Boolean,
) {
    if (lists !is LoadState.Ready) return
    if (lists.data.isEmpty()) {
        if (!canCreate) return
        FirstListCard(onCreateListClick)
        return
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(lists.data, key = { it.id }) { list ->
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

// A card with a dashed frame, for a list that isn't there yet.
@Composable
private fun FirstListCard(onClick: () -> Unit) {
    val frame = MaterialTheme.colorScheme.outline
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .drawBehind {
                val width = 1.5.dp.toPx()
                drawRoundRect(
                    color = frame,
                    cornerRadius = CornerRadius(12.dp.toPx()),
                    style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                )
            }
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.first_list_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
