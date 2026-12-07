package com.bookworms.app.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import com.bookworms.app.data.AuthorCount
import com.bookworms.app.data.BookCount
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.PersonCount
import com.bookworms.app.data.ReadingYear
import com.bookworms.app.data.UserStats
import com.bookworms.app.ui.components.AppCard
import com.bookworms.app.ui.components.AppTopBar
import com.bookworms.app.ui.components.BookCover
import com.bookworms.app.ui.components.ButtonShape
import com.bookworms.app.ui.components.LoadFailedMessage
import com.bookworms.app.ui.components.LoadingIndicator
import com.bookworms.app.ui.components.ProfilePhoto
import com.bookworms.app.ui.components.SectionHeader
import com.bookworms.app.ui.components.mistedBackground
import com.bookworms.app.ui.theme.BookWormsTheme
import com.bookworms.app.ui.theme.CardBorder
import java.text.DecimalFormat
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

// The user's statistics, opened from Profile or the card on My lists: reading, lending and their library.
@Composable
fun StatsScreen(
    state: LoadState<UserStats>,
    onRetryClick: () -> Unit,
    onBackClick: () -> Unit,
    // Gets the book's ISBN.
    onBookClick: (String) -> Unit = {},
) {
    Scaffold(
        // Transparent, so the misted picture behind the whole screen shows through.
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = { AppTopBar(title = stringResource(R.string.stats_title), onBackClick = onBackClick) },
    ) { padding ->
        when (state) {
            LoadState.Loading -> LoadingIndicator(Modifier.padding(padding))
            LoadState.Failed -> LoadFailedMessage(
                message = stringResource(R.string.load_stats_failed),
                onRetryClick = onRetryClick,
                modifier = Modifier.padding(padding),
            )
            is LoadState.Ready -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
            ) {
                val stats = state.data
                item { SectionHeader(stringResource(R.string.stats_section_reading)) }
                item { ReadingCard(stats.years) }
                item { ShelvesCard(stats) }

                item { SectionHeader(stringResource(R.string.stats_section_lending), Modifier.padding(top = 8.dp)) }
                item { LendingCard(stats) }
                if (stats.lentTo.isNotEmpty() || stats.borrowedFrom.isNotEmpty()) item { PeopleCard(stats) }
                if (stats.mostBorrowed.isNotEmpty()) item { MostBorrowedCard(stats.mostBorrowed, onBookClick) }

                item { SectionHeader(stringResource(R.string.stats_section_library), Modifier.padding(top = 8.dp)) }
                item { LibraryCard(owned = stats.owned, read = stats.ownedRead) }
            }
        }
    }
}

// How many books were read in the picked year, with a bar for every month.
@Composable
private fun ReadingCard(years: List<ReadingYear>) {
    // Which year is shown. Starts at the newest one (this year).
    var selectedYear by rememberSaveable { mutableIntStateOf(years.first().year) }
    val stats = years.firstOrNull { it.year == selectedYear } ?: years.first()
    // The month with the most books gets a full-height, dark bar; the others are measured against it.
    val most = stats.months.max().coerceAtLeast(1)

    AppCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.stats_books_read_in), style = MaterialTheme.typography.titleMedium)
                YearPicker(selected = stats.year, years = years.map { it.year }, onSelect = { selectedYear = it })
                Spacer(Modifier.weight(1f))
                Text(stats.total.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(16.dp))

            // Every bar gets an equal share of the width (weight 1), with small gaps between them.
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
            ) {
                stats.months.forEach { books ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            // A month with no books still gets a thin line, so the gap doesn't look like a bug.
                            .fillMaxHeight((books.toFloat() / most).coerceAtLeast(0.04f))
                            .background(
                                if (books == most) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                            )
                    )
                }
            }

            HorizontalDivider(color = CardBorder)
            Spacer(Modifier.height(6.dp))

            // Same weights as the bars, so every letter sits right under its bar: J F M A …
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                Month.entries.forEach { month ->
                    Text(
                        month.getDisplayName(TextStyle.NARROW_STANDALONE, Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.stats_average_per_month, DecimalFormat("0.#").format(stats.averagePerMonth)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// The year in blue with a small arrow. Tapping it opens a list of years to pick from.
@Composable
private fun YearPicker(selected: Int, years: List<Int>, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    // Box, so the menu opens right under the year.
    Box {
        TextButton(
            onClick = { expanded = true },
            // Only one year – nothing to pick.
            enabled = years.size > 1,
            contentPadding = PaddingValues(start = 6.dp, end = 2.dp),
        ) {
            Text(selected.toString(), style = MaterialTheme.typography.titleMedium)
            if (years.size > 1) {
                Icon(
                    painterResource(R.drawable.ic_expand_more),
                    contentDescription = stringResource(R.string.content_desc_pick_year),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            years.forEach { year ->
                DropdownMenuItem(
                    text = { Text(year.toString(), fontWeight = if (year == selected) FontWeight.Bold else FontWeight.Normal) },
                    onClick = {
                        onSelect(year)
                        expanded = false
                    },
                )
            }
        }
    }
}

// Reading / To read / Favorites side by side, and the favorite author under them.
@Composable
private fun ShelvesCard(stats: UserStats) {
    AppCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                BigNumber(stats.reading, stringResource(R.string.stats_reading), Modifier.weight(1f))
                BigNumber(stats.toRead, stringResource(R.string.stats_to_read), Modifier.weight(1f))
                BigNumber(stats.favorites, stringResource(R.string.stats_favorites), Modifier.weight(1f))
            }
            stats.favoriteAuthor?.let { author ->
                HorizontalDivider(color = CardBorder, modifier = Modifier.padding(vertical = 12.dp))
                FavoriteAuthor(author)
            }
        }
    }
}

@Composable
private fun FavoriteAuthor(author: AuthorCount) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                stringResource(R.string.stats_favorite_author),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(author.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            pluralStringResource(R.plurals.stats_books, author.books, author.books),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// A number in big letters with a small label under it.
@Composable
private fun BigNumber(value: Int, label: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LendingCard(stats: UserStats) {
    AppCard {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            StatRow(stringResource(R.string.stats_lent_times), stringResource(R.string.stats_times, stats.lentTimes))
            StatRow(stringResource(R.string.stats_borrowed_times), stringResource(R.string.stats_times, stats.borrowedTimes))
            StatRow(stringResource(R.string.stats_lent_now), stats.lentNow.toString())
            // Only after the first book given back – before that there's nothing to count.
            stats.onTimePercent?.let { StatRow(stringResource(R.string.stats_on_time), "$it%") }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

// Who the user lends to and borrows from the most.
@Composable
private fun PeopleCard(stats: UserStats) {
    AppCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (stats.lentTo.isNotEmpty()) PeopleList(stringResource(R.string.stats_lent_to), stats.lentTo)
            if (stats.lentTo.isNotEmpty() && stats.borrowedFrom.isNotEmpty()) HorizontalDivider(color = CardBorder)
            if (stats.borrowedFrom.isNotEmpty()) PeopleList(stringResource(R.string.stats_borrowed_from), stats.borrowedFrom)
        }
    }
}

@Composable
private fun PeopleList(title: String, people: List<PersonCount>) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    people.forEach { person ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfilePhoto(photo = person.photoUrl, size = 32.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                person.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.stats_times, person.count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// The user's books lent the most times. A tap opens the book.
@Composable
private fun MostBorrowedCard(books: List<BookCount>, onBookClick: (String) -> Unit) {
    AppCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.stats_most_borrowed), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            books.forEachIndexed { index, book ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        // Rounded, so the gray flash on tap doesn't have square corners.
                        .clip(ButtonShape)
                        .then(if (book.isbn != null) Modifier.clickable { onBookClick(book.isbn) } else Modifier)
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        "${index + 1}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(24.dp),
                    )
                    BookCover(book.coverUrl, Modifier.size(width = 30.dp, height = 40.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        book.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        stringResource(R.string.stats_times, book.count),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// How many books the user owns, and how much of that is read.
@Composable
private fun LibraryCard(owned: Int, read: Int) {
    AppCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.stats_owned), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(owned.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (owned > 0) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { read.toFloat() / owned },
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.stats_owned_read, read, owned),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(device = "id:pixel_8")
@Composable
private fun StatsScreenPreview() {
    BookWormsTheme {
        StatsScreen(
            state = LoadState.Ready(
                UserStats(
                    years = listOf(ReadingYear(2026, 12, listOf(1, 0, 2, 1, 3, 0, 1, 2, 0, 1, 1, 0), 1.0)),
                    reading = 2,
                    toRead = 9,
                    favorites = 6,
                    favoriteAuthor = AuthorCount("Stanisław Lem", 4),
                    lentTimes = 8,
                    borrowedTimes = 5,
                    lentNow = 2,
                    onTimePercent = 92,
                    lentTo = listOf(PersonCount("Anna", null, 3), PersonCount("Marek", null, 2)),
                    borrowedFrom = listOf(PersonCount("Marek", null, 2)),
                    mostBorrowed = listOf(BookCount("1", "Solaris", null, 3), BookCount(null, "Diuna", null, 2)),
                    owned = 24,
                    ownedRead = 15,
                ),
            ),
            onRetryClick = {},
            onBackClick = {},
        )
    }
}
