package com.bookworms.app.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.ProfileBook
import com.bookworms.app.ui.components.AppBottomBar
import com.bookworms.app.ui.components.AppCard
import com.bookworms.app.ui.components.AppTopBar
import com.bookworms.app.ui.components.ProfilePhoto
import com.bookworms.app.ui.components.ButtonShape
import com.bookworms.app.ui.components.SegmentedTabs
import com.bookworms.app.ui.components.mistedBackground
import com.bookworms.app.ui.theme.BookWormsTheme
import com.bookworms.app.ui.theme.CardBorder
import java.time.Year

@Composable
internal fun ProfileScreen(
    userName: String,
    username: String,
    // The numbers under the name. null = not known yet, so a dash is shown.
    booksCount: Int? = null,
    readThisYear: Int? = null,
    friendsCount: Int? = null,
    // "Books that made me". null = not known yet (or no server), so the section isn't there.
    profileBooks: List<ProfileBook>? = null,
    onBookClick: (isbn: String) -> Unit = {},
    onEditProfileBooksClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToMyBooks: () -> Unit = {},
    onNavigateToFriends: () -> Unit = {},
    onNavigateToStats: () -> Unit = {},
    onEditProfileClick: () -> Unit = {},
    onChangePasswordClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    // Full address of the photo on the server, or null when there's none.
    photoUrl: String? = null,
    // A system admin gets the admin panel at the top of the menu.
    isAdmin: Boolean = false,
    onAdminPanelClick: () -> Unit = {},
) {
    Scaffold(
        // Transparent, so the misted picture behind the whole screen shows through.
        modifier = Modifier.mistedBackground(),
        containerColor = Color.Transparent,
        topBar = { AppTopBar(title = stringResource(R.string.profile_title)) },
        bottomBar = { AppBottomBar(currentRoute = "profile", onNavigate = onNavigate) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            item {
                ProfileHeader(
                    userName = userName,
                    username = username,
                    photoUrl = photoUrl,
                    booksCount = booksCount,
                    readThisYear = readThisYear,
                    friendsCount = friendsCount,
                    onEditProfileClick = onEditProfileClick,
                    onBooksClick = onNavigateToMyBooks,
                    onReadClick = onNavigateToStats,
                    onFriendsClick = onNavigateToFriends,
                )
            }

            if (profileBooks != null) {
                item {
                    ProfileBooksSection(
                        title = stringResource(R.string.profile_books_title),
                        books = profileBooks,
                        onBookClick = onBookClick,
                        onEditClick = onEditProfileBooksClick,
                    )
                }
            }

            if (isAdmin) {
                item {
                    ProfileMenuItem(
                        iconResId = R.drawable.ic_admin,
                        title = stringResource(R.string.admin_panel_title),
                        subText = stringResource(R.string.admin_panel_subtitle),
                        onClick = onAdminPanelClick,
                    )
                }
            }
            item {
                ProfileMenuItem(
                    iconResId = R.drawable.ic_book,
                    title = stringResource(R.string.menu_my_books),
                    onClick = onNavigateToMyBooks,
                )
            }
            item {
                ProfileMenuItem(
                    iconResId = R.drawable.ic_stats,
                    title = stringResource(R.string.stats_title),
                    onClick = onNavigateToStats,
                )
            }
            item {
                ProfileMenuItem(
                    iconResId = R.drawable.ic_friends,
                    title = stringResource(R.string.menu_friends),
                    onClick = onNavigateToFriends,
                )
            }
            item {
                ProfileMenuItem(
                    iconResId = R.drawable.ic_notifications,
                    title = stringResource(R.string.notifications_title),
                    onClick = onNavigateToNotifications,
                )
            }
            item { ProfileMenuItem(R.drawable.ic_lock, stringResource(R.string.menu_change_password), onClick = onChangePasswordClick) }
            item { ExportDataItem() }

            item {
                TextButton(
                    onClick = onLogoutClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_logout), contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_logout), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// The photo, name and @username in the middle, the pencil in the corner,
// and three numbers under them – each opens the screen it counts.
@Composable
private fun ProfileHeader(
    userName: String,
    username: String,
    photoUrl: String?,
    booksCount: Int?,
    readThisYear: Int?,
    friendsCount: Int?,
    onEditProfileClick: () -> Unit,
    onBooksClick: () -> Unit,
    onReadClick: () -> Unit,
    onFriendsClick: () -> Unit,
) {
    AppCard {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                ProfilePhoto(photo = photoUrl, size = 72.dp)
                Spacer(Modifier.height(4.dp))
                Text(userName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.username_handle, username),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    ProfileNumber(booksCount, stringResource(R.string.profile_books), onBooksClick, Modifier.weight(1f))
                    ProfileNumber(
                        readThisYear,
                        stringResource(R.string.stats_read_in_year, Year.now().value),
                        onReadClick,
                        Modifier.weight(1f),
                    )
                    ProfileNumber(friendsCount, stringResource(R.string.menu_friends), onFriendsClick, Modifier.weight(1f))
                }
            }
            IconButton(
                onClick = onEditProfileClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
            ) {
                Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.edit_profile_title))
            }
        }
    }
}

// A big number with a small label under it. A dash until the number is known.
@Composable
private fun ProfileNumber(value: Int?, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = value?.toString() ?: "–",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProfileMenuItem(
    iconResId: Int,
    title: String,
    subText: String? = null,
    trailingText: String? = null,
    onClick: () -> Unit = {},
) {
    AppCard(onClick = onClick) {
        ProfileMenuRow(iconResId, title, subText, trailingText)
    }
}

// Icon, title and an arrow on the right. When the item opens in place (expanded isn't null),
// the arrow points down while it's open.
@Composable
private fun ProfileMenuRow(
    iconResId: Int,
    title: String,
    subText: String? = null,
    trailingText: String? = null,
    expanded: Boolean? = null,
    modifier: Modifier = Modifier,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Icon(painterResource(iconResId), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subText != null) {
                Text(subText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (trailingText != null) {
            Text(
                trailingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (expanded == true) 90f else 0f),
        )
    }
}

// "Export data" opens right here in the card: pick JSON or CSV, then download.
@Composable
private fun ExportDataItem() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var formatIndex by rememberSaveable { mutableIntStateOf(0) }
    val formats = listOf(stringResource(R.string.format_json), stringResource(R.string.format_csv))

    // No onClick on the card itself – only the top row opens and closes it,
    // so tapping the buttons inside doesn't close it by accident.
    AppCard {
        ProfileMenuRow(
            iconResId = R.drawable.ic_download,
            title = stringResource(R.string.menu_export_data),
            subText = if (expanded) null else "JSON/CSV",
            expanded = expanded,
            modifier = Modifier.clickable { expanded = !expanded },
        )
        if (expanded) {
            HorizontalDivider(color = CardBorder)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                SegmentedTabs(tabs = formats, selectedIndex = formatIndex, onSelect = { formatIndex = it })
                Button(
                    // TODO: ask the server for the file in the chosen format.
                    onClick = { expanded = false },
                    shape = ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(stringResource(R.string.action_download))
                }
            }
        }
    }
}

@Preview(device = "id:pixel_8")
@Composable
private fun ProfileScreenPreview() {
    BookWormsTheme {
        ProfileScreen(
            userName = "Anna Kowalska",
            username = "anna",
            booksCount = 24,
            readThisYear = 12,
            friendsCount = 5,
            profileBooks = listOf("Solaris", "Dune", "The Hobbit", "Lalka").mapIndexed { i, title ->
                ProfileBook(bookId = "$i", isbn = "$i", title = title, author = "", coverUrl = null)
            },
            isAdmin = true,
        )
    }
}
