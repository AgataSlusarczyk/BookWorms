package com.bookworms.app.ui.navigation

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bookworms.app.R
import com.bookworms.app.data.AuthRepository
import com.bookworms.app.data.LoadState
import com.bookworms.app.data.isOffline
import com.bookworms.app.data.isSavedCopy
import com.bookworms.app.data.auth.Session
import com.bookworms.app.ui.admin.AdminScreen
import com.bookworms.app.ui.admin.AdminTab
import com.bookworms.app.ui.admin.AdminViewModel
import com.bookworms.app.ui.auth.ForgotPasswordScreen
import com.bookworms.app.ui.auth.ForgotPasswordViewModel
import com.bookworms.app.ui.auth.LoginError
import com.bookworms.app.ui.auth.LoginScreen
import com.bookworms.app.ui.auth.LoginViewModel
import com.bookworms.app.ui.auth.RegisterError
import com.bookworms.app.ui.auth.RegisterScreen
import com.bookworms.app.ui.auth.RegisterViewModel
import com.bookworms.app.ui.book.AddCommentScreen
import com.bookworms.app.ui.book.AdminBookEvent
import com.bookworms.app.ui.book.BookDetailsScreen
import com.bookworms.app.ui.book.BookDetailsViewModel
import com.bookworms.app.ui.book.CopyMessage
import com.bookworms.app.ui.book.findGroupComment
import com.bookworms.app.ui.book.shareBook
import com.bookworms.app.ui.browse.BrowseScreen
import com.bookworms.app.ui.browse.Book
import com.bookworms.app.ui.browse.BrowseViewModel
import com.bookworms.app.ui.components.LoadStateScreen
import com.bookworms.app.ui.friends.FriendListViewModel
import com.bookworms.app.ui.stats.StatsScreen
import com.bookworms.app.ui.stats.StatsViewModel
import com.bookworms.app.ui.friends.FriendProfileScreen
import com.bookworms.app.ui.friends.FriendsEvent
import com.bookworms.app.ui.friends.FriendsScreen
import com.bookworms.app.ui.friends.FriendsViewModel
import com.bookworms.app.ui.group.GroupInvite
import com.bookworms.app.ui.group.InviteToGroupScreen
import com.bookworms.app.ui.group.RecentMember
import com.bookworms.app.ui.group.copyInviteCode
import com.bookworms.app.ui.groups.CreateGroupScreen
import com.bookworms.app.ui.groups.ChatViewModel
import com.bookworms.app.ui.groups.CreateGroupViewModel
import com.bookworms.app.ui.groups.GroupChatScreen
import com.bookworms.app.ui.groups.GroupDetailsScreen
import com.bookworms.app.ui.groups.GroupDetailsViewModel
import com.bookworms.app.ui.groups.GroupInviteSearchSection
import com.bookworms.app.ui.groups.InviteSearchViewModel
import com.bookworms.app.ui.groups.GroupEvent
import com.bookworms.app.ui.groups.GroupsScreen
import com.bookworms.app.ui.groups.GroupsViewModel
import com.bookworms.app.ui.groups.JoinGroupScreen
import com.bookworms.app.ui.groups.JoinGroupViewModel
import com.bookworms.app.ui.library.AddBookEvent
import com.bookworms.app.ui.library.AddBookManualScreen
import com.bookworms.app.ui.library.FindEditionCard
import com.bookworms.app.ui.library.AddBookViewModel
import com.bookworms.app.ui.library.BookForm
import com.bookworms.app.ui.library.LibraryScreen
import com.bookworms.app.ui.library.LibraryViewModel
import com.bookworms.app.ui.library.MyBooksEvent
import com.bookworms.app.ui.library.MyBooksScreen
import com.bookworms.app.ui.library.MyBooksViewModel
import com.bookworms.app.ui.library.MyCopyScreen
import com.bookworms.app.ui.library.toForm
import com.bookworms.app.ui.lists.AddBooksToListScreen
import com.bookworms.app.ui.lists.CreateListViewModel
import com.bookworms.app.ui.lists.CustomListsViewModel
import com.bookworms.app.ui.lists.ListEvent
import com.bookworms.app.ui.lists.ListViewModel
import com.bookworms.app.ui.lists.CreateListScreen
import com.bookworms.app.ui.lists.EditListScreen
import com.bookworms.app.ui.lists.MyListDetailsScreen
import com.bookworms.app.ui.lists.MyListsScreen
import com.bookworms.app.ui.lists.Shelf
import com.bookworms.app.ui.lists.ShelfScreen
import com.bookworms.app.ui.lists.ShelvesViewModel
import com.bookworms.app.ui.loans.LoansScreen
import com.bookworms.app.ui.loans.LoansTab
import com.bookworms.app.ui.loans.LoansViewModel
import com.bookworms.app.ui.notifications.NotificationType
import com.bookworms.app.ui.notifications.NotificationsScreen
import com.bookworms.app.ui.notifications.NotificationsViewModel
import com.bookworms.app.ui.profile.ChangePasswordError
import com.bookworms.app.ui.profile.ChangePasswordScreen
import com.bookworms.app.ui.profile.ChangePasswordViewModel
import com.bookworms.app.ui.profile.EditProfileError
import com.bookworms.app.ui.profile.EditProfileScreen
import com.bookworms.app.ui.profile.EditProfileViewModel
import com.bookworms.app.ui.profile.ProfileMessage
import com.bookworms.app.ui.profile.ProfileBooksEvent
import com.bookworms.app.ui.profile.ProfileBooksScreen
import com.bookworms.app.ui.profile.ProfileBooksViewModel
import com.bookworms.app.ui.profile.ProfileScreen
import com.bookworms.app.ui.profile.ProfileViewModel
import com.bookworms.app.ui.scan.ScanIsbnScreen
import kotlinx.coroutines.flow.Flow
import java.time.format.DateTimeFormatter

// The names of the screens the app can go to.
private object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val BROWSE = "browse"
    const val FORGOT_PASSWORD = "forgot_password"
    // {isbn} is filled in with the book to show, e.g. "book_details/9788308075197".
    // The part after "?" is optional: guest=true when someone browses without an account.
    const val BOOK_DETAILS = "book_details/{isbn}?guest={guest}"
    // group = where the comment goes (none = Public), replyTo = the id of the comment being answered.
    const val ADD_COMMENT = "add_comment/{isbn}?group={group}&replyTo={replyTo}"
    const val SCAN_ISBN = "scan_isbn"
    const val INVITE_TO_GROUP = "invite_to_group/{groupId}"

    // Tabs of the bottom bar – the same names AppBottomBar sends in onNavigate.
    const val LIBRARY = "library"
    const val LOANS = "loans"
    const val LISTS = "lists"
    const val GROUPS = "groups"
    const val PROFILE = "profile"

    // Screens opened from a tab, without the bottom bar.
    const val NOTIFICATIONS = "notifications"
    const val MY_BOOKS = "my_books"
    const val FRIENDS = "friends"
    const val STATS = "stats"
    // isbn = a book from the app to fill the form in with (none = an empty form).
    const val ADD_BOOK_MANUAL = "add_book_manual?isbn={isbn}"
    const val CREATE_GROUP = "create_group"
    const val JOIN_GROUP = "join_group"
    const val CHANGE_PASSWORD = "change_password"
    const val EDIT_PROFILE = "edit_profile"
    const val PROFILE_BOOKS = "profile_books"
    const val CREATE_LIST = "create_list"
    // {listId} = the list's id on the server.
    const val LIST_DETAILS = "list_details/{listId}"
    // {shelf} = Favorites, WantToRead or Read.
    const val SHELF = "shelf/{shelf}"
    const val EDIT_LIST = "edit_list/{listId}"
    const val ADD_BOOKS_TO_LIST = "add_books_to_list/{listId}"
    // {groupId} = the group's id on the server.
    const val GROUP_DETAILS = "group_details/{groupId}"
    const val EDIT_GROUP = "edit_group/{groupId}"
    const val GROUP_CHAT = "group_chat/{groupId}"
    // {copyId} = the copy's id on the server.
    const val MY_COPY = "my_copy/{copyId}"
    const val EDIT_OWN_BOOK = "edit_own_book/{copyId}"
    const val FRIEND_PROFILE = "friend_profile/{friendId}"
    // A friend's shelf ({shelf} = e.g. "WantToRead") or list, opened from the Lists tab of their profile.
    const val FRIEND_SHELF = "friend_shelf/{friendId}/{shelf}"
    const val FRIEND_LIST = "friend_list/{friendId}/{listId}"
    // Only for a system admin (see CurrentUser.isAdmin). The server checks it again on every request.
    const val ADMIN = "admin"
    // Opened from Book details' ⋮ menu – edits the book under it, for everyone.
    const val ADMIN_EDIT_BOOK = "admin_edit_book"

    fun friendProfile(friendId: String) = "friend_profile/$friendId"
    fun friendShelf(friendId: String, shelf: Shelf) = "friend_shelf/$friendId/${shelf.name}"
    fun friendList(friendId: String, listId: String) = "friend_list/$friendId/$listId"

    fun addBookManual(isbn: String? = null) = if (isbn == null) "add_book_manual" else "add_book_manual?isbn=$isbn"

    fun bookDetails(isbn: String, guest: Boolean = false) = if (guest) "book_details/$isbn?guest=true" else "book_details/$isbn"

    fun addComment(isbn: String, group: String? = null, replyTo: String? = null): String {
        // Leaving a part out means "none" – the screen then gets null.
        val options = listOfNotNull(
            group?.let { "group=${Uri.encode(it)}" },
            replyTo?.let { "replyTo=${Uri.encode(it)}" },
        )
        return if (options.isEmpty()) "add_comment/$isbn" else "add_comment/$isbn?" + options.joinToString("&")
    }

    fun listDetails(listId: String) = "list_details/$listId"
    fun shelf(shelf: Shelf) = "shelf/${shelf.name}"
    fun editList(listId: String) = "edit_list/$listId"
    fun addBooksToList(listId: String) = "add_books_to_list/$listId"
    fun groupDetails(groupId: String) = "group_details/$groupId"
    fun editGroup(groupId: String) = "edit_group/$groupId"
    fun groupChat(groupId: String) = "group_chat/$groupId"
    fun inviteToGroup(groupId: String) = "invite_to_group/$groupId"
    fun myCopy(copyId: String) = "my_copy/$copyId"
    fun editOwnBook(copyId: String) = "edit_own_book/$copyId"
}

@Composable
fun AppNavigation() {
    // Remembers which screen is open and which ones are behind it.
    val navController = rememberNavController()

    // Switching tabs in the bottom bar: no growing pile of screens, and each tab keeps
    // its state (scroll position, selected tab) when you come back to it.
    // The Loans tab to show next time Loans opens – set by a tap in Notifications.
    var loansTab by remember { mutableStateOf<LoansTab?>(null) }

    val navigateBottomBar: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Routes.LIBRARY) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Temporary – most screens only know a book's title, so we look it up in the sample books.
    // A title that isn't there (e.g. "Pachnidło") opens the first sample book.

    val user by Session.user.collectAsState()
    // Remembered together with the first screen, so a logout that happens before the check below runs
    // (e.g. the first request of the Library already got 401) is still noticed.
    var wasLoggedIn by remember { mutableStateOf(user != null) }

    // Someone who logged in before goes straight to the Library. Checked once, when the app opens.
    val startDestination = remember { if (wasLoggedIn) Routes.LIBRARY else Routes.LOGIN }

    // The server stopped accepting the token (see ApiClient) – back to login, with no way "back" into the app.
    LaunchedEffect(user) {
        if (wasLoggedIn && user == null && navController.currentDestination?.route != Routes.LOGIN) {
            navController.navigate(Routes.LOGIN) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
        wasLoggedIn = user != null
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.LOGIN) {
            val viewModel: LoginViewModel = viewModel()
            val state by viewModel.state.collectAsState()

            // The server accepted the email and password.
            LaunchedEffect(state.loggedIn) {
                if (state.loggedIn) {
                    navController.navigate(Routes.LIBRARY) {
                        // Removes login from the pile, so "back" doesn't return to it.
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            }

            LoginScreen(
                email = state.email,
                password = state.password,
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                errorMessage = when (state.error) {
                    LoginError.InvalidCredentials -> stringResource(R.string.error_login_invalid)
                    LoginError.AccountBlocked -> stringResource(R.string.error_account_blocked)
                    LoginError.ServerUnreachable -> stringResource(R.string.error_server_unreachable)
                    null -> null
                },
                loggingIn = state.loggingIn,
                loginEnabled = state.canLogIn,
                onLoginClick = viewModel::login,
                onForgotPasswordClick = { navController.navigate(Routes.FORGOT_PASSWORD) },
                onRegisterClick = { navController.navigate(Routes.REGISTER) },
                onBrowseWithoutAccountClick = { navController.navigate(Routes.BROWSE) },
            )
        }

        composable(Routes.BROWSE) {
            // Searches the catalog on the server.
            val viewModel: BrowseViewModel = viewModel()
            val query by viewModel.query.collectAsState()
            val results by viewModel.results.collectAsState()

            BrowseScreen(
                query = query,
                results = results,
                onQueryChange = viewModel::onQueryChange,
                onRetryClick = viewModel::retry,
                onBookClick = { book -> navController.navigate(Routes.bookDetails(book.isbn, guest = true)) },
                // Login is already under this screen, so we just go back to it.
                onLoginClick = { navController.popBackStack() },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.REGISTER) {
            val viewModel: RegisterViewModel = viewModel()
            val state by viewModel.state.collectAsState()

            // The account is created and the user is logged in.
            LaunchedEffect(state.registered) {
                if (state.registered) {
                    navController.navigate(Routes.LIBRARY) {
                        // Removes sign-up and login from the pile, so "back" doesn't return to them.
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            }

            RegisterScreen(
                name = state.name,
                username = state.username,
                email = state.email,
                password = state.password,
                repeatPassword = state.repeatPassword,
                onNameChange = viewModel::onNameChange,
                onUsernameChange = viewModel::onUsernameChange,
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                onRepeatPasswordChange = viewModel::onRepeatPasswordChange,
                termsAccepted = state.termsAccepted,
                onTermsAcceptedChange = viewModel::onTermsAcceptedChange,
                usernameError = when {
                    state.usernameInvalid -> stringResource(R.string.error_username_invalid)
                    state.error == RegisterError.UsernameTaken -> stringResource(R.string.error_username_taken)
                    else -> null
                },
                emailError = if (state.emailInvalid) stringResource(R.string.error_email_invalid) else null,
                passwordError = if (state.passwordTooWeak) stringResource(R.string.error_password_too_weak) else null,
                repeatPasswordError = if (state.passwordsDontMatch) stringResource(R.string.error_passwords_dont_match) else null,
                errorMessage = when (state.error) {
                    RegisterError.EmailTaken -> stringResource(R.string.error_email_taken)
                    // Shown under the username field instead.
                    RegisterError.UsernameTaken -> null
                    RegisterError.InvalidData -> stringResource(R.string.error_sign_up_invalid)
                    RegisterError.ServerUnreachable -> stringResource(R.string.error_server_unreachable)
                    null -> null
                },
                creatingAccount = state.creatingAccount,
                createAccountEnabled = state.canCreateAccount,
                onCreateAccountClick = viewModel::createAccount,
                // Login is already under this screen, so we just go back to it.
                onLoginClick = { navController.popBackStack() },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.FORGOT_PASSWORD) {
            val viewModel: ForgotPasswordViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val context = LocalContext.current

            LaunchedEffect(state.resetDone) {
                if (state.resetDone) {
                    Toast.makeText(context, R.string.password_reset_success, Toast.LENGTH_LONG).show()
                    navController.popBackStack()
                }
            }

            ForgotPasswordScreen(
                state = state,
                onEmailChange = viewModel::onEmailChange,
                onCodeChange = viewModel::onCodeChange,
                onNewPasswordChange = viewModel::onNewPasswordChange,
                onRepeatPasswordChange = viewModel::onRepeatPasswordChange,
                onSendCodeClick = viewModel::sendCode,
                onResetPasswordClick = viewModel::resetPassword,
                onUseDifferentEmailClick = viewModel::useDifferentEmail,
                onLoginClick = { navController.popBackStack() },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.LIBRARY) {
            val viewModel: LibraryViewModel = viewModel()
            val books by viewModel.books.collectAsState()
            val savedBooks by viewModel.savedBooks.collectAsState()
            val checking by viewModel.checking.collectAsState()
            // Each time the tab opens – the user or someone in their groups may have added a book.
            LaunchedEffect(Unit) { viewModel.refresh() }

            LibraryScreen(
                books = books,
                onRetryClick = viewModel::refresh,
                onNavigate = navigateBottomBar,
                onBookClick = { book -> navController.navigate(Routes.bookDetails(book.isbn)) },
                savedBooks = savedBooks,
                checking = checking,
                // My copy only opens with My books under it (they share the books, see myBooksViewModel).
                onSavedBookClick = { book ->
                    navController.navigate(Routes.MY_BOOKS)
                    navController.navigate(Routes.myCopy(book.id))
                },
            )
        }

        composable(Routes.LOANS) {
            val viewModel: LoansViewModel = viewModel()
            val loans by viewModel.loans.collectAsState()
            val saving by viewModel.saving.collectAsState()
            val context = LocalContext.current

            // Each time the tab opens – a request may have come in since it was last seen.
            LaunchedEffect(Unit) { viewModel.refresh() }
            LaunchedEffect(viewModel) {
                viewModel.errors.collect { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
            }

            LoansScreen(
                loans = loans,
                saving = saving,
                onRetryClick = viewModel::refresh,
                onMarkReturned = viewModel::markReturned,
                onAccept = viewModel::accept,
                onReject = viewModel::reject,
                onCancelRequest = viewModel::cancel,
                onNavigate = navigateBottomBar,
                onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                // The page of someone else's book comes from the server – without it there's nothing to show.
                onOfflineBookClick = { Toast.makeText(context, R.string.offline_book_page, Toast.LENGTH_SHORT).show() },
                openTab = loansTab,
                onTabOpened = { loansTab = null },
            )
        }

        composable(Routes.GROUPS) {
            val viewModel: GroupsViewModel = viewModel()
            val groups by viewModel.groups.collectAsState()
            // Each time the tab opens – a group may have been made, joined or left since.
            LaunchedEffect(Unit) { viewModel.refresh() }
            GroupsScreen(
                groups = groups,
                onRetryClick = viewModel::refresh,
                onNavigate = navigateBottomBar,
                onCreateGroupClick = { navController.navigate(Routes.CREATE_GROUP) },
                onJoinGroupClick = { navController.navigate(Routes.JOIN_GROUP) },
                onGroupClick = { group -> navController.navigate(Routes.groupDetails(group.id)) },
            )
        }

        composable(Routes.LISTS) {
            val viewModel: ShelvesViewModel = viewModel()
            val shelves by viewModel.shelves.collectAsState()
            val listsViewModel: CustomListsViewModel = viewModel()
            val customLists by listsViewModel.lists.collectAsState()
            // Only for the "Read in 2026" card at the bottom.
            val statsViewModel: StatsViewModel = viewModel()
            val stats by statsViewModel.stats.collectAsState()
            // Runs each time My lists shows up again, e.g. after a heart was tapped on Book details.
            LaunchedEffect(Unit) {
                viewModel.refresh()
                listsViewModel.refresh()
                statsViewModel.refresh()
            }
            MyListsScreen(
                onNavigate = navigateBottomBar,
                onListClick = { listId -> navController.navigate(Routes.listDetails(listId)) },
                onCreateListClick = { navController.navigate(Routes.CREATE_LIST) },
                onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                onSeeAllClick = { shelf -> navController.navigate(Routes.shelf(shelf)) },
                shelves = shelves,
                customLists = customLists,
                onRetryClick = {
                    viewModel.refresh()
                    listsViewModel.refresh()
                    statsViewModel.refresh()
                },
                // The newest year is this year.
                readThisYear = (stats as? LoadState.Ready)?.data?.years?.firstOrNull(),
                onStatsClick = { navController.navigate(Routes.STATS) },
            )
        }

        composable(Routes.STATS) {
            val viewModel: StatsViewModel = viewModel()
            val stats by viewModel.stats.collectAsState()
            val year by viewModel.year.collectAsState()
            val updating by viewModel.updating.collectAsState()
            // Runs each time the screen shows up again, e.g. after coming back from a book.
            LaunchedEffect(Unit) { viewModel.refresh() }
            StatsScreen(
                state = stats,
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
                onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                selectedYear = year,
                onYearSelect = viewModel::selectYear,
                updating = updating,
            )
        }

        composable(Routes.SHELF) { backStackEntry ->
            // The route has the shelf's name, e.g. "WantToRead"; valueOf turns it back into Shelf.WantToRead.
            val shelf = Shelf.valueOf(backStackEntry.arguments?.getString("shelf") ?: Shelf.Favorites.name)
            val viewModel: ShelvesViewModel = viewModel()
            val shelves by viewModel.shelves.collectAsState()
            val visibleShelves by viewModel.visibleShelves.collectAsState()
            val context = LocalContext.current
            LaunchedEffect(Unit) { viewModel.refresh() }
            LaunchedEffect(viewModel) {
                viewModel.messages.collect { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
            }
            ShelfScreen(
                shelf = shelf,
                onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                onBackClick = { navController.popBackStack() },
                shelves = shelves,
                onRetryClick = viewModel::refresh,
                visibleToFriends = visibleShelves?.let { shelf in it },
                onVisibleChange = { visible -> viewModel.setVisible(shelf, visible) },
                onHiddenClick = { book -> viewModel.setHidden(book, !book.hiddenFromFriends) },
            )
        }

        composable(Routes.PROFILE) {
            val viewModel: ProfileViewModel = viewModel()
            val booksCount by viewModel.booksCount.collectAsState()
            val exporting by viewModel.exporting.collectAsState()
            val importing by viewModel.importing.collectAsState()
            val context = LocalContext.current
            val readThisYear by viewModel.readThisYear.collectAsState()
            val friendsCount by viewModel.friendsCount.collectAsState()
            val profileBooks by viewModel.books.collectAsState()
            // Runs each time Profile shows up again, e.g. after coming back from My books.
            LaunchedEffect(Unit) { viewModel.refresh() }
            LaunchedEffect(viewModel) {
                viewModel.messages.collect { message ->
                    val text = when (message) {
                        is ProfileMessage.Text -> context.getString(message.text)
                        is ProfileMessage.Imported -> listOfNotNull(
                            if (message.added == 0) {
                                context.getString(R.string.import_nothing_new)
                            } else {
                                context.resources.getQuantityString(R.plurals.import_done, message.added, message.added)
                            },
                            message.skipped.takeIf { it > 0 }
                                ?.let { context.resources.getQuantityString(R.plurals.import_skipped, it, it) },
                        ).joinToString(" ")
                    }
                    Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                }
            }

            ProfileScreen(
                userName = user?.name.orEmpty(),
                username = user?.username.orEmpty(),
                booksCount = booksCount,
                readThisYear = readThisYear,
                friendsCount = friendsCount,
                profileBooks = profileBooks,
                onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                onEditProfileBooksClick = { navController.navigate(Routes.PROFILE_BOOKS) },
                onNavigate = navigateBottomBar,
                onNavigateToNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                onNavigateToMyBooks = { navController.navigate(Routes.MY_BOOKS) },
                onNavigateToFriends = { navController.navigate(Routes.FRIENDS) },
                onNavigateToStats = { navController.navigate(Routes.STATS) },
                photoUrl = user?.photoUrl,
                onEditProfileClick = { navController.navigate(Routes.EDIT_PROFILE) },
                onChangePasswordClick = { navController.navigate(Routes.CHANGE_PASSWORD) },
                exporting = exporting,
                onExport = { format, target -> viewModel.export(format, context.contentResolver, target) },
                importing = importing,
                onImport = { source -> viewModel.importData(context.contentResolver, source) },
                isAdmin = user?.isAdmin == true,
                onAdminPanelClick = { navController.navigate(Routes.ADMIN) },
                onLogoutClick = {
                    AuthRepository().logout()
                    navController.navigate(Routes.LOGIN) {
                        // Clears every screen, so after logging out "back" can't open the app's inside.
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.ADMIN) {
            val viewModel: AdminViewModel = viewModel()
            var tab by rememberSaveable { mutableStateOf(AdminTab.Overview) }
            val stats by viewModel.stats.collectAsState()
            val users by viewModel.users.collectAsState()
            val userQuery by viewModel.userQuery.collectAsState()
            val groups by viewModel.groups.collectAsState()
            val books by viewModel.books.collectAsState()
            val bookQuery by viewModel.bookQuery.collectAsState()
            val logs by viewModel.logs.collectAsState()
            val busyId by viewModel.busyId.collectAsState()
            val context = LocalContext.current

            // Each time a tab opens, and when the panel shows up again (e.g. after deleting a book on Book details).
            LaunchedEffect(tab) { viewModel.refresh(tab) }
            LaunchedEffect(viewModel) {
                viewModel.messages.collect { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
            }

            AdminScreen(
                tab = tab,
                onTabChange = { tab = it },
                stats = stats,
                users = users,
                userQuery = userQuery,
                onUserQueryChange = viewModel::onUserQueryChange,
                groups = groups,
                books = books,
                bookQuery = bookQuery,
                onBookQueryChange = viewModel::onBookQueryChange,
                logs = logs,
                busyId = busyId,
                onSetBlocked = viewModel::setBlocked,
                onDeleteGroup = viewModel::deleteGroup,
                onBookClick = { book -> navController.navigate(Routes.bookDetails(book.isbn)) },
                onRetryClick = { viewModel.refresh(tab) },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.ADMIN_EDIT_BOOK) { entry ->
            val viewModel = bookDetailsViewModel(navController, entry)
            val state by viewModel.book.collectAsState()
            val saving by viewModel.adminBusy.collectAsState()
            HandleAdminBookEvents(viewModel.adminEvents, navController)

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_book_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { book ->
                AddBookManualScreen(
                    // Editing never shows the scanner – the ISBN of a saved book doesn't change.
                    onScanIsbnClick = {},
                    onBackClick = { navController.popBackStack() },
                    // Back on Book details once the server saved it (AdminBookEvent.Edited).
                    onSaveClick = viewModel::editBook,
                    editing = BookForm(
                        title = book.title,
                        author = book.author,
                        isbn = book.isbn.filter { it.isDigit() || it == 'X' },
                        publisher = book.publisher.orEmpty(),
                        year = book.year,
                        description = book.description.orEmpty(),
                    ),
                    saving = saving,
                )
            }
        }

        composable(Routes.CREATE_LIST) {
            val viewModel: CreateListViewModel = viewModel()
            val saving by viewModel.saving.collectAsState()
            val search = bookSearch()
            // Only to tell a name that's taken – the form waits for nothing.
            val listsViewModel: CustomListsViewModel = viewModel()
            val lists by listsViewModel.lists.collectAsState()
            LaunchedEffect(Unit) { listsViewModel.refresh() }
            // Opens the new list. popUpTo takes Create list off the stack, so Back goes to My lists, not here.
            HandleListEvents(viewModel.events, navController, closeOnOpen = Routes.CREATE_LIST)

            CreateListScreen(
                lists = (lists as? LoadState.Ready)?.data.orEmpty(),
                search = search.query,
                onSearchChange = search.viewModel::onQueryChange,
                results = search.results,
                onRetrySearchClick = search.viewModel::retry,
                saving = saving,
                onCreateClick = viewModel::create,
                onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.LIST_DETAILS) { entry ->
            val viewModel = listViewModel(navController, entry)
            val list by viewModel.list.collectAsState()
            val listId = entry.arguments?.getString("listId").orEmpty()
            // Runs each time the list shows up again, e.g. after a book's page was opened and closed.
            LaunchedEffect(Unit) { viewModel.refresh() }
            MyListDetailsScreen(
                list = list,
                onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                onEditClick = { navController.navigate(Routes.editList(listId)) },
                onAddBooksClick = { navController.navigate(Routes.addBooksToList(listId)) },
                onBackClick = { navController.popBackStack() },
                onRetryClick = viewModel::refresh,
            )
        }

        composable(Routes.EDIT_LIST) { entry ->
            val viewModel = listViewModel(navController, entry)
            val state by viewModel.list.collectAsState()
            val saving by viewModel.saving.collectAsState()
            val search = bookSearch()
            val listsViewModel: CustomListsViewModel = viewModel()
            val lists by listsViewModel.lists.collectAsState()
            LaunchedEffect(Unit) { listsViewModel.refresh() }
            HandleListEvents(viewModel.events, navController)

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_list_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { list ->
                EditListScreen(
                    list = list,
                    lists = (lists as? LoadState.Ready)?.data.orEmpty(),
                    search = search.query,
                    onSearchChange = search.viewModel::onQueryChange,
                    results = search.results,
                    onRetrySearchClick = search.viewModel::retry,
                    saving = saving,
                    onSaveClick = viewModel::update,
                    onDeleteClick = viewModel::delete,
                    onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                    onBackClick = { navController.popBackStack() },
                )
            }
        }

        composable(Routes.ADD_BOOKS_TO_LIST) { entry ->
            val viewModel = listViewModel(navController, entry)
            val state by viewModel.list.collectAsState()
            val saving by viewModel.saving.collectAsState()
            val search = bookSearch()
            HandleListEvents(viewModel.events, navController)

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_list_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { list ->
                AddBooksToListScreen(
                    listName = list.name,
                    booksOnList = list.books.map { it.bookId }.toSet(),
                    search = search.query,
                    onSearchChange = search.viewModel::onQueryChange,
                    results = search.results,
                    onRetrySearchClick = search.viewModel::retry,
                    saving = saving,
                    onAddClick = viewModel::addBooks,
                    onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                    onBackClick = { navController.popBackStack() },
                )
            }
        }

        composable(Routes.GROUP_DETAILS) { entry ->
            val viewModel = groupDetailsViewModel(navController, entry)
            val state by viewModel.group.collectAsState()
            val books by viewModel.books.collectAsState()
            val saving by viewModel.saving.collectAsState()
            HandleGroupEvents(viewModel.events, navController)
            val chatViewModel = chatViewModel(navController, entry)
            val lastMessage by chatViewModel.lastMessage.collectAsState()
            val user by Session.user.collectAsState()
            // Each time Group details shows up, e.g. back from the chat, so the card has the newest message.
            LaunchedEffect(Unit) { chatViewModel.refresh() }

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_group_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { group ->
                GroupDetailsScreen(
                    group = group,
                    books = books,
                    saving = saving,
                    onRetryBooksClick = viewModel::refresh,
                    onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                    onInviteClick = group.inviteCode?.let { { navController.navigate(Routes.inviteToGroup(group.id)) } },
                    onEditClick = { navController.navigate(Routes.editGroup(group.id)) },
                    onMakeAdmin = viewModel::makeAdmin,
                    onRemoveMember = viewModel::removeMember,
                    onLeaveClick = viewModel::leave,
                    onBackClick = { navController.popBackStack() },
                    lastMessage = lastMessage,
                    myId = user?.id,
                    onChatClick = { navController.navigate(Routes.groupChat(group.id)) },
                )
            }
        }

        composable(Routes.GROUP_CHAT) { entry ->
            val viewModel = groupDetailsViewModel(navController, entry)
            val state by viewModel.group.collectAsState()
            val chatViewModel = chatViewModel(navController, entry)
            HandleGroupEvents(chatViewModel.events, navController)

            GroupChatScreen(
                groupName = (state as? LoadState.Ready)?.data?.name.orEmpty(),
                viewModel = chatViewModel,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.EDIT_GROUP) { entry ->
            val viewModel = groupDetailsViewModel(navController, entry)
            val state by viewModel.group.collectAsState()
            val saving by viewModel.saving.collectAsState()
            HandleGroupEvents(viewModel.events, navController)

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_group_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { group ->
                // Starts with the group's current details.
                var name by rememberSaveable { mutableStateOf(group.name) }
                var description by rememberSaveable { mutableStateOf(group.description) }
                var membersCanInvite by rememberSaveable { mutableStateOf(group.membersCanInvite) }
                // The photo change is only a draft until Save (see PhotoPicker).
                var newPhoto by rememberSaveable { mutableStateOf<Uri?>(null) }
                var photoRemoved by rememberSaveable { mutableStateOf(false) }
                val resolver = LocalContext.current.contentResolver

                CreateGroupScreen(
                    name = name,
                    description = description,
                    onNameChange = { name = it },
                    onDescriptionChange = { description = it },
                    // Back on Group details once the server saved it (GroupEvent.Saved).
                    onCreateGroupClick = {
                        viewModel.update(
                            name,
                            description,
                            membersCanInvite,
                            newPhoto,
                            removePhoto = photoRemoved && newPhoto == null && group.photoUrl != null,
                            resolver = resolver,
                        )
                    },
                    onBackClick = { navController.popBackStack() },
                    saving = saving,
                    membersCanInvite = membersCanInvite,
                    onMembersCanInviteChange = { membersCanInvite = it },
                    onDeleteClick = viewModel::delete,
                    photoUrl = group.photoUrl,
                    newPhoto = newPhoto,
                    photoRemoved = photoRemoved,
                    onPhotoPick = {
                        newPhoto = it
                        photoRemoved = false
                    },
                    onPhotoRemove = {
                        newPhoto = null
                        photoRemoved = true
                    },
                )
            }
        }

        composable(Routes.PROFILE_BOOKS) {
            val viewModel: ProfileBooksViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val saving by viewModel.saving.collectAsState()
            val context = LocalContext.current
            LaunchedEffect(viewModel) {
                viewModel.events.collect { event ->
                    when (event) {
                        // Profile asks the server again when it shows up, so it gets the new books.
                        ProfileBooksEvent.Saved -> navController.popBackStack()
                        ProfileBooksEvent.SaveFailed ->
                            Toast.makeText(context, R.string.profile_books_save_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_books_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { picker ->
                ProfileBooksScreen(
                    picker = picker,
                    saving = saving,
                    onAdd = viewModel::add,
                    onRemove = viewModel::remove,
                    onMove = viewModel::move,
                    onSaveClick = viewModel::save,
                    onBackClick = { navController.popBackStack() },
                )
            }
        }

        composable(Routes.EDIT_PROFILE) {
            val viewModel: EditProfileViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val resolver = LocalContext.current.contentResolver

            LaunchedEffect(state.saved) {
                if (state.saved) navController.popBackStack()
            }

            EditProfileScreen(
                name = state.name,
                username = state.username,
                email = state.email,
                onNameChange = viewModel::onNameChange,
                onUsernameChange = viewModel::onUsernameChange,
                onEmailChange = viewModel::onEmailChange,
                usernameError = when {
                    state.usernameInvalid -> stringResource(R.string.error_username_invalid)
                    state.error == EditProfileError.UsernameTaken -> stringResource(R.string.error_username_taken)
                    else -> null
                },
                emailError = when {
                    state.emailInvalid -> stringResource(R.string.error_email_invalid)
                    state.error == EditProfileError.EmailTaken -> stringResource(R.string.error_email_taken_by_someone)
                    else -> null
                },
                errorMessage = when (state.error) {
                    EditProfileError.InvalidData -> stringResource(R.string.error_profile_invalid)
                    EditProfileError.InvalidPhoto -> stringResource(R.string.error_photo_invalid)
                    EditProfileError.ServerUnreachable -> stringResource(R.string.error_server_unreachable)
                    // Shown under their fields instead.
                    EditProfileError.EmailTaken, EditProfileError.UsernameTaken, null -> null
                },
                saving = state.saving,
                saveEnabled = state.canSave,
                onSaveClick = { newPhoto, removePhoto -> viewModel.save(newPhoto, removePhoto, resolver) },
                onBackClick = { navController.popBackStack() },
                photoUrl = user?.photoUrl,
            )
        }

        composable(Routes.CHANGE_PASSWORD) {
            val viewModel: ChangePasswordViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val context = LocalContext.current

            LaunchedEffect(state.saved) {
                if (state.saved) {
                    Toast.makeText(context, R.string.password_changed, Toast.LENGTH_SHORT).show()
                    navController.popBackStack()
                }
            }

            ChangePasswordScreen(
                onSaveClick = viewModel::changePassword,
                onBackClick = { navController.popBackStack() },
                saving = state.saving,
                errorMessage = when (state.error) {
                    ChangePasswordError.WrongCurrentPassword -> stringResource(R.string.error_wrong_current_password)
                    ChangePasswordError.InvalidNewPassword -> stringResource(R.string.error_change_password_invalid)
                    ChangePasswordError.ServerUnreachable -> stringResource(R.string.error_server_unreachable)
                    null -> null
                },
                onFieldChange = viewModel::clearError,
            )
        }

        composable(Routes.NOTIFICATIONS) {
            val viewModel: NotificationsViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val answers by viewModel.answers.collectAsState()
            val refreshing by viewModel.refreshing.collectAsState()
            val saving by viewModel.saving.collectAsState()
            val context = LocalContext.current

            LaunchedEffect(viewModel) {
                viewModel.errors.collect { message -> Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
            }

            NotificationsScreen(
                state = state,
                answers = answers,
                refreshing = refreshing,
                saving = saving,
                onRefresh = viewModel::refresh,
                onMarkAllRead = viewModel::markAllRead,
                onAccept = viewModel::accept,
                onReject = viewModel::reject,
                onNotificationClick = { item ->
                    viewModel.markRead(item.id)
                    val bookPage = item.bookIsbn?.let { Routes.bookDetails(it) }
                    val open = (state as? LoadState.Ready)?.data?.openRequests.orEmpty()
                    // Which Loans tab it's about, or null when it's not about Loans.
                    val tab = when (item.type) {
                        // Still waiting for an answer – on Requests. Answered or taken back – nothing there anymore.
                        NotificationType.BorrowRequested -> LoansTab.Requests.takeIf { item.referenceId in open }
                        // The book the user is borrowing now, and when to give it back.
                        NotificationType.RequestAccepted, NotificationType.ReturnDue, NotificationType.ReturnOverdue -> LoansTab.Borrowing
                        else -> null
                    }
                    // Maybe someone else has it (rejected), or it can be asked for right away (available) – the book's page.
                    val showBook = item.type == NotificationType.RequestRejected || item.type == NotificationType.CopyAvailable
                    // A taken-back request and a returned book have nothing to show – the card is just marked read.
                    when {
                        tab != null -> {
                            loansTab = tab
                            navigateBottomBar(Routes.LOANS)
                        }
                        showBook && bookPage != null -> navController.navigate(bookPage)
                    }
                },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.FRIENDS) { entry ->
            val viewModel: FriendsViewModel = viewModel(entry)
            val overview by viewModel.overview.collectAsState()
            val query by viewModel.query.collectAsState()
            val searchResults by viewModel.searchResults.collectAsState()
            val busy by viewModel.busy.collectAsState()
            val context = LocalContext.current

            LaunchedEffect(viewModel) {
                viewModel.events.collect { event ->
                    when (event) {
                        is FriendsEvent.Message -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                        FriendsEvent.FriendRemoved -> Toast.makeText(context, R.string.friend_removed, Toast.LENGTH_SHORT).show()
                    }
                }
            }

            LoadStateScreen(
                state = overview,
                failedMessage = stringResource(R.string.load_friends_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { data ->
                FriendsScreen(
                    overview = data,
                    query = query,
                    searchResults = searchResults,
                    busy = busy,
                    onQueryChange = viewModel::onQueryChange,
                    onSendRequest = viewModel::sendRequest,
                    onAcceptRequest = viewModel::accept,
                    onRejectRequest = viewModel::reject,
                    onAcceptGroupInvitation = viewModel::acceptGroupInvitation,
                    onRejectGroupInvitation = viewModel::rejectGroupInvitation,
                    onFriendClick = { friend -> navController.navigate(Routes.friendProfile(friend.id)) },
                    onInviteFriendToGroup = viewModel::inviteToGroup,
                    onRemoveFriend = viewModel::remove,
                    onRetryClick = viewModel::refresh,
                    onBackClick = { navController.popBackStack() },
                )
            }
        }

        composable(Routes.FRIEND_PROFILE) { entry ->
            val friendId = entry.arguments?.getString("friendId").orEmpty()
            val parentEntry = remember(entry) { navController.getBackStackEntry(Routes.FRIENDS) }
            val viewModel: FriendsViewModel = viewModel(parentEntry)
            val state by viewModel.overview.collectAsState()
            val readState by viewModel.friendRead.collectAsState()
            val listsState by viewModel.friendLists.collectAsState()
            val booksState by viewModel.friendBooks.collectAsState()
            val profileBooks by viewModel.friendProfileBooks.collectAsState()
            val busy by viewModel.busy.collectAsState()
            val context = LocalContext.current

            LaunchedEffect(friendId) {
                viewModel.loadFriendProfile(friendId)
            }

            // Friends is under this screen and not listening now, so the messages are shown here.
            LaunchedEffect(viewModel) {
                viewModel.events.collect { event ->
                    when (event) {
                        is FriendsEvent.Message -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                        FriendsEvent.FriendRemoved -> {
                            Toast.makeText(context, R.string.friend_removed, Toast.LENGTH_SHORT).show()
                            navController.popBackStack()
                        }
                    }
                }
            }

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_friends_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { data ->
                val friend = data.friends.find { it.id == friendId }
                if (friend == null) {
                    CloseWhenGone(navController, entry)
                    return@LoadStateScreen
                }
                FriendProfileScreen(
                    friend = friend,
                    myGroups = data.myGroups,
                    readState = readState,
                    listsState = listsState,
                    booksState = booksState,
                    profileBooks = profileBooks,
                    busy = busy,
                    onRetryRead = { viewModel.loadFriendRead(friend.id) },
                    onRetryLists = { viewModel.loadFriendLists(friend.id) },
                    onRetryBooks = { viewModel.loadFriendBooks(friend.id) },
                    onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
                    onShelfClick = { shelf -> navController.navigate(Routes.friendShelf(friend.id, shelf)) },
                    onListClick = { listId -> navController.navigate(Routes.friendList(friend.id, listId)) },
                    onInviteToGroup = { groupId -> viewModel.inviteToGroup(groupId, friend.id) },
                    onRemoveFriend = { viewModel.remove(friend.id) },
                    onBackClick = { navController.popBackStack() },
                )
            }
        }

        composable(Routes.FRIEND_SHELF) { entry ->
            val friendId = entry.arguments?.getString("friendId").orEmpty()
            val shelf = Shelf.valueOf(entry.arguments?.getString("shelf") ?: Shelf.Favorites.name)
            FriendListRoute(navController, friendId, shelf = shelf, listId = null, title = stringResource(shelf.label))
        }

        composable(Routes.FRIEND_LIST) { entry ->
            val friendId = entry.arguments?.getString("friendId").orEmpty()
            val listId = entry.arguments?.getString("listId").orEmpty()
            FriendListRoute(navController, friendId, shelf = null, listId = listId, title = null)
        }

        composable(Routes.MY_BOOKS) { entry ->
            val viewModel = myBooksViewModel(navController, entry)
            val books by viewModel.books.collectAsState()
            MyBooksScreen(
                books = books,
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
                onAddBookClick = { navController.navigate(Routes.addBookManual()) },
                onBookClick = { book -> navController.navigate(Routes.myCopy(book.id)) },
            )
        }

        composable(Routes.MY_COPY) { entry ->
            val copyId = entry.arguments?.getString("copyId").orEmpty()
            val viewModel = myBooksViewModel(navController, entry)
            val state by viewModel.books.collectAsState()
            val saving by viewModel.saving.collectAsState()
            val groups by viewModel.groups.collectAsState()
            val context = LocalContext.current
            ShowMyBooksErrors(viewModel)

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_books_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { books ->
                val book = books.find { it.id == copyId }
                if (book == null) {
                    // Removed (here, or on another phone) – back to My books.
                    CloseWhenGone(navController, entry)
                    return@LoadStateScreen
                }
                // The copy saved on the phone: only to look at.
                val offline = state.isSavedCopy
                MyCopyScreen(
                    book = book,
                    groups = groups,
                    saving = saving || offline,
                    onAvailableChange = { viewModel.setAvailable(book, it) },
                    onVisibleInChange = { groupId, visible -> viewModel.setVisibleIn(book, groupId, visible) },
                    onRetryGroupsClick = viewModel::refreshGroups,
                    // Every book can be edited: a typed-in one whole, a catalog one only the user's own description.
                    onEditClick = if (!offline) {
                        { navController.navigate(Routes.editOwnBook(book.id)) }
                    } else {
                        null
                    },
                    // Without the server it opens too – from the phone's copy, like here.
                    onOpenBookPageClick = book.isbn?.let { isbn -> { navController.navigate(Routes.bookDetails(isbn)) } },
                    onRemoveClick = { viewModel.remove(book) },
                    onBackClick = { navController.popBackStack() },
                    onCoverPicked = { photo -> viewModel.changeCover(book, context.contentResolver, photo) },
                    onRemoveCoverClick = { viewModel.removeCover(book) },
                    offline = offline,
                    checking = (state as? LoadState.Ready)?.checking == true,
                    onRetryClick = viewModel::refresh,
                )
            }
        }

        composable(Routes.EDIT_OWN_BOOK) { entry ->
            val copyId = entry.arguments?.getString("copyId").orEmpty()
            val viewModel = myBooksViewModel(navController, entry)
            val state by viewModel.books.collectAsState()
            val saving by viewModel.saving.collectAsState()
            ShowMyBooksErrors(viewModel, onEdited = { navController.popBackStack() })

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_books_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { books ->
                val book = books.find { it.id == copyId }
                if (book == null) {
                    CloseWhenGone(navController, entry)
                    return@LoadStateScreen
                }
                AddBookManualScreen(
                    onScanIsbnClick = { navController.navigate(Routes.SCAN_ISBN) },
                    onBackClick = { navController.popBackStack() },
                    // Back on My copy once the server saved it (onEdited above).
                    onSaveClick = { form ->
                        if (book.canEditBook) viewModel.editBook(book, form) else viewModel.setMyDescription(book, form.description)
                    },
                    editing = book.toForm(),
                    saving = saving,
                    onlyDescription = !book.canEditBook,
                )
            }
        }

        composable(
            Routes.ADD_BOOK_MANUAL,
            arguments = listOf(navArgument("isbn") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { entry ->
            val isbn = entry.arguments?.getString("isbn")
            val viewModel = viewModel { AddBookViewModel(isbn) }
            val prefill by viewModel.prefill.collectAsState()
            val saving by viewModel.saving.collectAsState()
            val alreadyOwned by viewModel.alreadyOwned.collectAsState()
            val isbnUnknown by viewModel.isbnUnknown.collectAsState()
            val found by viewModel.found.collectAsState()
            val picked by viewModel.picked.collectAsState()
            // My books may be open underneath (also when Add book was opened from a book's page on the way).
            // Then the new book goes straight onto its list.
            val myBooksEntry = remember(entry) { runCatching { navController.getBackStackEntry(Routes.MY_BOOKS) }.getOrNull() }
            val myBooks = myBooksEntry?.let { viewModel(it) { MyBooksViewModel() } }
            val context = LocalContext.current

            LaunchedEffect(viewModel) {
                viewModel.events.collect { event ->
                    when (event) {
                        is AddBookEvent.Added -> {
                            myBooks?.added(event.book)
                            Toast.makeText(context, R.string.book_added, Toast.LENGTH_SHORT).show()
                            // Back to where Add book was opened from: My books or the book's page.
                            navController.popBackStack()
                        }
                        is AddBookEvent.Failed -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }

            LoadStateScreen(
                state = prefill,
                failedMessage = stringResource(R.string.load_book_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { form ->
                AddBookManualScreen(
                    onScanIsbnClick = { navController.navigate(Routes.SCAN_ISBN) },
                    onBackClick = { navController.popBackStack() },
                    onSaveClick = { viewModel.save(it) },
                    prefill = form,
                    saving = saving,
                    // Nobody knows the scanned ISBN: look the book up by its title instead.
                    findEdition = if (isbnUnknown && isbn != null) {
                        {
                            FindEditionCard(
                                isbn = isbn,
                                found = found,
                                picked = picked,
                                onSearch = viewModel::searchOnline,
                                onPick = viewModel::pick,
                                onSearchAgain = viewModel::unpick,
                            )
                        }
                    } else {
                        null
                    },
                )
            }

            if (alreadyOwned != null) {
                AlertDialog(
                    onDismissRequest = viewModel::dontAddAnother,
                    title = { Text(stringResource(R.string.already_owned_title)) },
                    text = { Text(stringResource(R.string.already_owned_text)) },
                    confirmButton = {
                        TextButton(onClick = viewModel::addAnother) { Text(stringResource(R.string.add_another_action)) }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dontAddAnother) { Text(stringResource(R.string.cancel)) }
                    },
                )
            }
        }

        composable(Routes.JOIN_GROUP) {
            val viewModel: JoinGroupViewModel = viewModel()
            val found by viewModel.found.collectAsState()
            val notFound by viewModel.notFound.collectAsState()
            val busy by viewModel.saving.collectAsState()
            // Opens the new group. Join group goes off the stack, so Back goes to Groups, not here.
            HandleGroupEvents(viewModel.events, navController, closeOnOpen = Routes.JOIN_GROUP)

            JoinGroupScreen(
                found = found,
                notFound = notFound,
                busy = busy,
                onCodeChange = viewModel::onCodeChange,
                onFindClick = viewModel::find,
                onJoinClick = viewModel::join,
                onBackClick = { navController.popBackStack() },
            )
        }

        composable(Routes.CREATE_GROUP) {
            val viewModel: CreateGroupViewModel = viewModel()
            val saving by viewModel.saving.collectAsState()
            var name by rememberSaveable { mutableStateOf("") }
            var description by rememberSaveable { mutableStateOf("") }
            // Opens the new group. Create group goes off the stack, so Back goes to Groups, not here.
            HandleGroupEvents(viewModel.events, navController, closeOnOpen = Routes.CREATE_GROUP)

            CreateGroupScreen(
                name = name,
                description = description,
                onNameChange = { name = it },
                onDescriptionChange = { description = it },
                onCreateGroupClick = { viewModel.create(name, description) },
                onBackClick = { navController.popBackStack() },
                saving = saving,
            )
        }

        composable(
            Routes.BOOK_DETAILS,
            arguments = listOf(navArgument("guest") { type = NavType.BoolType; defaultValue = false }),
        ) { entry ->
            val isbn = entry.arguments?.getString("isbn").orEmpty()
            val isGuest = entry.arguments?.getBoolean("guest") ?: false
            // Loads the book, its ratings, comments and who has it from the server.
            val viewModel = viewModel { BookDetailsViewModel(isbn) }
            val state by viewModel.book.collectAsState()
            val adminBusy by viewModel.adminBusy.collectAsState()
            HandleAdminBookEvents(viewModel.adminEvents, navController)
            val ratingFailed by viewModel.ratingFailed.collectAsState()
            val busyCopy by viewModel.busyCopy.collectAsState()
            val copyMessage by viewModel.copyMessage.collectAsState()
            val shelfFailed by viewModel.shelfFailed.collectAsState()
            val lists by viewModel.lists.collectAsState()
            val context = LocalContext.current

            // Said once, when the heart or the reading status didn't reach the server.
            LaunchedEffect(shelfFailed) {
                if (shelfFailed) {
                    Toast.makeText(context, R.string.shelf_change_failed, Toast.LENGTH_LONG).show()
                    viewModel.shelfErrorShown()
                }
            }

            // Said once, when a rating didn't reach the server.
            LaunchedEffect(ratingFailed) {
                if (ratingFailed) {
                    Toast.makeText(context, R.string.rating_failed, Toast.LENGTH_LONG).show()
                    viewModel.ratingErrorShown()
                }
            }

            // Said once, after the server answered a tap on a copy's button.
            LaunchedEffect(copyMessage) {
                val text = when (val message = copyMessage) {
                    null -> return@LaunchedEffect
                    is CopyMessage.RequestSent -> context.getString(R.string.request_sent_to, message.ownerName)
                    CopyMessage.CopyChanged -> context.getString(R.string.copy_changed)
                    CopyMessage.Failed -> context.getString(R.string.copy_action_failed)
                }
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                viewModel.copyMessageShown()
            }

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_book_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { book ->
                BookDetailsScreen(
                    book = book,
                    onFavoriteClick = viewModel::toggleFavorite,
                    onReadingStatusChange = viewModel::setReadingStatus,
                    onRatingChange = viewModel::rate,
                    onSendRequest = viewModel::sendRequest,
                    onCancelRequest = viewModel::cancelRequest,
                    onJoinQueue = viewModel::joinQueue,
                    onLeaveQueue = viewModel::leaveQueue,
                    busyCopyId = busyCopy,
                    lists = lists,
                    onOpenLists = viewModel::loadLists,
                    onToggleList = viewModel::toggleList,
                    onShareClick = { shareBook(context, book) },
                    // Opens Add book with this book's details already filled in.
                    onOwnBookClick = { navController.navigate(Routes.addBookManual(book.isbn)) },
                    onAddCommentClick = { groupName -> navController.navigate(Routes.addComment(book.isbn, group = groupName)) },
                    onReplyClick = { groupName, comment ->
                        navController.navigate(Routes.addComment(book.isbn, group = groupName, replyTo = comment.id))
                    },
                    onBackClick = { navController.popBackStack() },
                    isGuest = isGuest,
                    offline = state.isOffline,
                    onRetryClick = viewModel::refresh,
                    // Login is at the bottom of the pile (under Browse), so we go back down to it.
                    onLoginClick = { navController.popBackStack(Routes.LOGIN, inclusive = false) },
                    isAdmin = user?.isAdmin == true,
                    onAdminEditClick = { navController.navigate(Routes.ADMIN_EDIT_BOOK) },
                    onAdminDeleteBook = viewModel::deleteBook,
                    onAdminHideReview = { comment -> viewModel.hideReview(comment.id) },
                    adminBusy = adminBusy,
                )
            }
        }

        composable(
            Routes.ADD_COMMENT,
            arguments = listOf(
                navArgument("group") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("replyTo") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry ->
            val isbn = entry.arguments?.getString("isbn").orEmpty()
            val group = entry.arguments?.getString("group")
            val replyTo = entry.arguments?.getString("replyTo")
            // The same ViewModel as Book details under it, so a posted comment shows up there right away.
            val bookEntry = remember(entry) { navController.getBackStackEntry(Routes.BOOK_DETAILS) }
            val viewModel = viewModel(viewModelStoreOwner = bookEntry) { BookDetailsViewModel(isbn) }
            val state by viewModel.book.collectAsState()
            val saving by viewModel.commentSaving.collectAsState()
            val context = LocalContext.current
            LaunchedEffect(viewModel) {
                viewModel.commentEvents.collect { posted ->
                    if (posted) {
                        navController.popBackStack()
                    } else {
                        Toast.makeText(context, R.string.comment_post_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            }

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_book_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { book ->
                AddCommentScreen(
                    bookTitle = book.title,
                    bookAuthor = book.author,
                    groups = book.groupDiscussions.map { it.groupName },
                    initialGroup = group,
                    onPostClick = { text, hasSpoilers, groupName ->
                        viewModel.postComment(text, hasSpoilers, groupName, replyTo)
                    },
                    onBackClick = { navController.popBackStack() },
                    replyingTo = replyTo?.let { book.findGroupComment(it) },
                    coverUrl = book.coverUrl,
                    myComment = book.ratings.myComment,
                    myCommentHasSpoilers = book.ratings.myCommentHasSpoilers,
                    saving = saving,
                )
            }
        }

        // Opened from Add book. Reads a barcode and opens the Add book form with the scanned ISBN.
        composable(Routes.SCAN_ISBN) {
            var scannedIsbn by remember { mutableStateOf<String?>(null) }

            ScanIsbnScreen(
                recognizedIsbn = scannedIsbn,
                onIsbnRecognized = { code ->
                    if (scannedIsbn == null) {
                        scannedIsbn = code
                        navController.navigate(Routes.addBookManual(code)) {
                            popUpTo(Routes.ADD_BOOK_MANUAL) { inclusive = true }
                        }
                    }
                },
                onEnterIsbnManuallyClick = { navController.popBackStack() },
                onAddWithoutIsbnClick = { navController.popBackStack() },
                onCloseClick = { navController.popBackStack() },
            )
        }

        composable(Routes.INVITE_TO_GROUP) { entry ->
            val viewModel = groupDetailsViewModel(navController, entry)
            val state by viewModel.group.collectAsState()
            val saving by viewModel.saving.collectAsState()
            // Needed for the clipboard and the share menu.
            val context = LocalContext.current
            HandleGroupEvents(viewModel.events, navController)
            // Its own ViewModel, on this screen only: the search starts empty each time Invite opens.
            val search = viewModel(entry) { InviteSearchViewModel(entry.arguments?.getString("groupId").orEmpty()) }
            val query by search.query.collectAsState()
            val results by search.results.collectAsState()
            val invited by search.invited.collectAsState()
            val inviting by search.saving.collectAsState()
            HandleGroupEvents(search.events, navController)

            LoadStateScreen(
                state = state,
                failedMessage = stringResource(R.string.load_group_failed),
                onRetryClick = viewModel::refresh,
                onBackClick = { navController.popBackStack() },
            ) { group ->
                val code = group.inviteCode
                if (code == null) {
                    // The admin stopped letting members invite in the meantime.
                    LaunchedEffect(Unit) { navController.popBackStack() }
                    return@LoadStateScreen
                }
                val invite = GroupInvite(groupName = group.name, code = code)
                InviteToGroupScreen(
                    invite = invite,
                    // The newest members first – the server sends the earliest first.
                    recentMembers = group.members.asReversed().take(RecentMembersCount).map {
                        RecentMember(it.name, stringResource(R.string.member_joined, it.joined.format(JoinedDate)), it.isAdmin, it.photoUrl)
                    },
                    onCopyCodeClick = { copyInviteCode(context, invite.code) },
                    onGenerateNewCodeClick = viewModel::newInviteCode,
                    onCloseClick = { navController.popBackStack() },
                    saving = saving,
                    inviteSearch = {
                        GroupInviteSearchSection(
                            query = query,
                            results = results,
                            invited = invited,
                            onQueryChange = search::onQueryChange,
                            onInviteClick = search::invite,
                            saving = inviting,
                        )
                    },
                )
            }
        }
    }
}

// My books, My copy and Edit book share one ViewModel – the one of My books, which is always under the other two.
// So a change saved on one of them shows on the others right away.
@Composable
private fun myBooksViewModel(navController: NavController, entry: NavBackStackEntry): MyBooksViewModel {
    val owner = remember(entry) {
        if (entry.destination.route == Routes.MY_BOOKS) entry else navController.getBackStackEntry(Routes.MY_BOOKS)
    }
    return viewModel(owner) { MyBooksViewModel() }
}

// Shows what went wrong with a change (a short Toast). onEdited = what to do when Edit book was saved.
@Composable
private fun ShowMyBooksErrors(viewModel: MyBooksViewModel, onEdited: () -> Unit = {}) {
    val context = LocalContext.current
    val currentOnEdited by rememberUpdatedState(onEdited)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                MyBooksEvent.Edited -> currentOnEdited()
                is MyBooksEvent.Failed -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

// The book this screen shows is no longer in My books – close the screen (once, even while it slides away).
@Composable
private fun CloseWhenGone(navController: NavController, entry: NavBackStackEntry) {
    LaunchedEffect(entry) {
        if (navController.currentBackStackEntry == entry) navController.popBackStack()
    }
}

// Group details, Edit group and Invite share one ViewModel – the one of Group details, which is always under the
// other two. So a change saved on one of them shows on the others right away.
@Composable
private fun groupDetailsViewModel(navController: NavController, entry: NavBackStackEntry): GroupDetailsViewModel {
    val owner = remember(entry) {
        if (entry.destination.route == Routes.GROUP_DETAILS) entry else navController.getBackStackEntry(Routes.GROUP_DETAILS)
    }
    val groupId = owner.arguments?.getString("groupId").orEmpty()
    return viewModel(owner) { GroupDetailsViewModel(groupId) }
}

// Edit book (admin) works on the Book details under it, so saving shows the new details there right away.
@Composable
private fun bookDetailsViewModel(navController: NavController, entry: NavBackStackEntry): BookDetailsViewModel {
    val owner = remember(entry) { navController.getBackStackEntry(Routes.BOOK_DETAILS) }
    val isbn = owner.arguments?.getString("isbn").orEmpty()
    return viewModel(owner) { BookDetailsViewModel(isbn) }
}

// What to do after an admin's change of a book: close the screen, or say what happened (a short Toast).
@Composable
private fun HandleAdminBookEvents(events: Flow<AdminBookEvent>, navController: NavController) {
    val context = LocalContext.current
    LaunchedEffect(events) {
        events.collect { event ->
            val message = when (event) {
                // From Edit book back to Book details.
                AdminBookEvent.Edited -> {
                    navController.popBackStack()
                    R.string.admin_book_edited
                }
                // The book's page has nothing to show anymore.
                AdminBookEvent.Deleted -> {
                    navController.popBackStack()
                    R.string.admin_book_deleted
                }
                AdminBookEvent.ReviewHidden -> R.string.admin_review_hidden
                AdminBookEvent.Failed -> R.string.admin_action_failed
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }
}

// The chat's ViewModel lives with Group details too, so the chat screen and the card there share the messages,
// and what's typed stays when the user goes back and opens the chat again.
@Composable
private fun chatViewModel(navController: NavController, entry: NavBackStackEntry): ChatViewModel {
    val owner = remember(entry) {
        if (entry.destination.route == Routes.GROUP_DETAILS) entry else navController.getBackStackEntry(Routes.GROUP_DETAILS)
    }
    val groupId = owner.arguments?.getString("groupId").orEmpty()
    return viewModel(owner) { ChatViewModel(groupId) }
}

// What to do after a group change: open a group, go back, or show what went wrong.
// closeOnOpen = the screen that goes off the stack when a group opens (Create group, Join group).
@Composable
private fun HandleGroupEvents(events: Flow<GroupEvent>, navController: NavController, closeOnOpen: String? = null) {
    val context = LocalContext.current
    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is GroupEvent.Opened -> navController.navigate(Routes.groupDetails(event.groupId)) {
                    if (closeOnOpen != null) popUpTo(closeOnOpen) { inclusive = true }
                }
                GroupEvent.Saved -> navController.popBackStack()
                // Left or deleted: back to the Groups tab, which loads the list again.
                GroupEvent.Gone -> if (!navController.popBackStack(Routes.GROUPS, inclusive = false)) {
                    navController.navigate(Routes.GROUPS) { popUpTo(Routes.LIBRARY) }
                }
                is GroupEvent.Failed -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

// One opened list's ViewModel lives with the list's page, so Edit list and Add books opened from it
// share it: after a change, the list already shows it.
@Composable
private fun listViewModel(navController: NavController, entry: NavBackStackEntry): ListViewModel {
    val owner = remember(entry) {
        if (entry.destination.route == Routes.LIST_DETAILS) entry else navController.getBackStackEntry(Routes.LIST_DETAILS)
    }
    val listId = owner.arguments?.getString("listId").orEmpty()
    return viewModel(owner) { ListViewModel(listId) }
}

@Composable
private fun HandleListEvents(events: Flow<ListEvent>, navController: NavController, closeOnOpen: String? = null) {
    val context = LocalContext.current
    LaunchedEffect(events) {
        events.collect { event ->
            when (event) {
                is ListEvent.Opened -> navController.navigate(Routes.listDetails(event.listId)) {
                    if (closeOnOpen != null) popUpTo(closeOnOpen) { inclusive = true }
                }
                ListEvent.Saved -> navController.popBackStack()
                // The list is gone, so we go all the way back to My lists.
                ListEvent.Deleted -> navController.popBackStack(Routes.LISTS, inclusive = false)
                is ListEvent.Failed -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

// The search for books to put on a list, from the server. Each screen that uses it has its own.
private class BookSearch(val viewModel: BrowseViewModel, val query: String, val results: LoadState<List<Book>>)

@Composable
private fun bookSearch(): BookSearch {
    // Before the user types anything: the books in their Library, the ones they most likely want on a list.
    val viewModel: BrowseViewModel = viewModel { BrowseViewModel(libraryWhenEmpty = true) }
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()
    return BookSearch(viewModel, query, results)
}

// A friend's shelf or list: the list page without the pencil and the "Add books" button.
@Composable
private fun FriendListRoute(navController: NavController, friendId: String, shelf: Shelf?, listId: String?, title: String?) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: FriendListViewModel = viewModel { FriendListViewModel(application, friendId, shelf, listId) }
    val list by viewModel.list.collectAsState()
    // Runs each time it shows up again, e.g. after a book's page was opened and closed.
    LaunchedEffect(Unit) { viewModel.refresh() }
    MyListDetailsScreen(
        list = list,
        onBookClick = { isbn -> navController.navigate(Routes.bookDetails(isbn)) },
        onEditClick = null,
        onAddBooksClick = null,
        onBackClick = { navController.popBackStack() },
        onRetryClick = viewModel::refresh,
        title = title,
    )
}

// How many of the newest members Invite shows.
private const val RecentMembersCount = 5

private val JoinedDate = DateTimeFormatter.ofPattern("dd.MM.yyyy")
