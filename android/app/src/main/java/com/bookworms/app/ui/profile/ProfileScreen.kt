package com.bookworms.app.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.bookworms.app.data.ExportFormat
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
    // true while Export data downloads the file.
    exporting: Boolean = false,
    // The user picked where to save the file (target) – now it can be downloaded there.
    onExport: (format: ExportFormat, target: Uri) -> Unit = { _, _ -> },
    // true while Import data sends the file.
    importing: Boolean = false,
    // The user picked a file and said yes – now it can be sent.
    onImport: (source: Uri) -> Unit = {},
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
            item { ExportDataItem(exporting = exporting, onExport = onExport) }
            item { ImportDataItem(importing = importing, onImport = onImport) }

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

// "Export data" opens right here in the card: pick JSON or CSV, then Download asks the system where to save the file.
@Composable
private fun ExportDataItem(
    exporting: Boolean = false,
    onExport: (ExportFormat, Uri) -> Unit = { _, _ -> },
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var formatIndex by rememberSaveable { mutableIntStateOf(0) }
    val formats = ExportFormat.entries
    val format = formats[formatIndex]

    // The system's "Save as" (no permission needed): the user picks the folder, e.g. Downloads or Google Drive.
    // One for each format, because the type of file is set up front. null = they closed it without saving.
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.JSON.mimeType)) { uri ->
        if (uri != null) onExport(ExportFormat.JSON, uri)
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)) { uri ->
        if (uri != null) onExport(ExportFormat.CSV, uri)
    }

    // No onClick on the card itself – only the top row opens and closes it,
    // so tapping the buttons inside doesn't close it by accident.
    AppCard {
        ProfileMenuRow(
            iconResId = R.drawable.ic_download,
            title = stringResource(R.string.menu_export_data),
            subText = if (expanded) null else stringResource(R.string.export_formats),
            expanded = expanded,
            modifier = Modifier.clickable { expanded = !expanded },
        )
        if (expanded) {
            HorizontalDivider(color = CardBorder)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                SegmentedTabs(
                    tabs = listOf(stringResource(R.string.format_json), stringResource(R.string.format_csv)),
                    selectedIndex = formatIndex,
                    onSelect = { formatIndex = it },
                )
                Text(
                    stringResource(if (format == ExportFormat.JSON) R.string.export_json_hint else R.string.export_csv_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = {
                        val launcher = if (format == ExportFormat.JSON) saveJson else saveCsv
                        launcher.launch(format.fileName())
                    },
                    enabled = !exporting,
                    shape = ButtonShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    if (exporting) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Text(stringResource(R.string.action_download))
                    }
                }
            }
        }
    }
}

// "Import data": pick a JSON file from Export data, say yes, and what's new in it is added to the account.
@Composable
private fun ImportDataItem(
    importing: Boolean = false,
    onImport: (Uri) -> Unit = {},
) {
    // The file waiting for the user's yes. Kept as text, so it survives turning the phone.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }

    // The system's file picker. Some places (e.g. Google Drive) call a .json file just "binary", so both types are allowed.
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) picked = uri.toString()
    }

    AppCard(onClick = if (importing) null else ({ pickFile.launch(arrayOf("application/json", "application/octet-stream")) })) {
        ProfileMenuRow(
            iconResId = R.drawable.ic_upload,
            title = stringResource(R.string.menu_import_data),
            subText = stringResource(if (importing) R.string.import_in_progress else R.string.import_hint),
        )
    }

    picked?.let { uri ->
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(stringResource(R.string.import_confirm_title)) },
            text = { Text(stringResource(R.string.import_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    picked = null
                    onImport(Uri.parse(uri))
                }) { Text(stringResource(R.string.import_action)) }
            },
            dismissButton = {
                TextButton(onClick = { picked = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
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
