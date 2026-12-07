package com.bookworms.app.ui.book

import java.time.LocalDate

// Everything the book details screen shows about one book.
data class BookDetails(
    // The book's id on the server – ratings are kept under it.
    val id: String,
    val isbn: String,
    val title: String,
    val author: String,
    // The server may not know these, so they're null then and the screen leaves them out.
    val year: Int?,
    val pages: Int?,
    // Only for the admin's Edit book form – the screen doesn't show it.
    val publisher: String? = null,
    // A genre code from the server, e.g. "SCI_FI" – genreName() turns it into a name.
    val genre: String?,
    // The catalog's description – the same for everyone.
    val description: String?,
    // The user's own description of their copy, shown instead of the catalog's. null = none.
    val myDescription: String? = null,
    // Full address of the cover image, or null when there's none.
    val coverUrl: String? = null,
    // Copies that other people in the user's groups own.
    val copies: List<BookCopy>,
    // The user's groups, the ones they joined first at the top. "Who has it" shows each, even without copies.
    val groups: List<String> = emptyList(),
    // How many copies the user has themselves (usually 0 or 1).
    val ownCopies: Int = 0,
    // Everyone sees these, even people without an account. For now these are the ratings someone wrote a few words to.
    val publicComments: List<BookComment>,
    // One for each of the user's groups. Only people in that group see it.
    val groupDiscussions: List<GroupDiscussion>,
    val ratings: BookRatings = BookRatings(),
    // The heart and the reading status of the logged-in user. null status = none picked.
    val isFavorite: Boolean = false,
    val readingStatus: ReadingStatus? = null,
)

// What everyone thinks of the book, and what the user thinks.
data class BookRatings(
    // In stars, e.g. 4.5, or null when nobody rated the book yet.
    val average: Double? = null,
    val count: Int = 0,
    // The user's own stars (1–5), or null when they haven't rated it.
    val mine: Int? = null,
    // The user's own public comment, so Add comment can open it for editing. null = none.
    val myComment: String? = null,
    val myCommentHasSpoilers: Boolean = false,
)

data class BookCopy(
    // The copy's id on the server – requests and the queue are kept under it.
    val id: String,
    val ownerName: String,
    val status: CopyStatus,
    // Full address of the owner's photo, or null for the gray circle.
    val ownerPhotoUrl: String? = null,
    // The user's groups the owner shares this copy with. Someone in two groups shows up in both.
    val groups: List<String>,
    // The user's request waiting for the owner's answer, or null. Its id takes it back.
    val myRequestId: String? = null,
)

sealed interface CopyStatus {
    // On the owner's shelf, so it can be borrowed right away.
    data class Available(val addedOn: LocalDate) : CopyStatus

    // Someone has it now – byMe when it's the user.
    data class Borrowed(val returnBy: LocalDate, val byMe: Boolean, val queue: Queue) : CopyStatus

    // The owner doesn't lend it right now (e.g. reads it themselves). People can still wait for it.
    data class NotLending(val queue: Queue) : CopyStatus
}

// The line of people waiting for a copy. position = the user's place, or null when they don't wait.
data class Queue(val position: Int?, val length: Int) {
    // The place the user has, or would get after joining.
    val placeForUser: Int get() = position ?: (length + 1)
}

data class BookComment(
    val id: String,
    val authorName: String,
    val text: String,
    val daysAgo: Int,
    // The text stays hidden until someone taps it.
    val hasSpoilers: Boolean = false,
    // 1–5 stars, or null when the author didn't rate the book. Only public comments have it.
    val rating: Int? = null,
    // Answers under the comment. Only group discussions have them – public comments don't.
    val replies: List<BookComment> = emptyList(),
    // Full address of the author's photo, or null for the gray circle.
    val authorPhotoUrl: String? = null,
)

// What one group says about the book.
data class GroupDiscussion(
    val groupName: String,
    // The group's id on the server – comments are sent under it.
    val groupId: String = "",
    val comments: List<BookComment>,
)

// The user's groups where someone has the book, with the copies in each. Groups where nobody has it are left out.
fun BookDetails.copiesByGroup(): List<Pair<String, List<BookCopy>>> =
    groups.map { group -> group to copies.filter { group in it.groups } }.filter { (_, copies) -> copies.isNotEmpty() }

// Names of the groups where at least one copy can be borrowed right now.
fun BookDetails.groupsWithAvailableCopy(): List<String> =
    copiesByGroup().filter { (_, copies) -> copies.any { it.status is CopyStatus.Available } }.map { it.first }

// Looks for a comment or a reply with this id in all the group discussions.
fun BookDetails.findGroupComment(id: String): BookComment? =
    groupDiscussions.flatMap { it.comments }.find { it.id == id }

// What the user picked under "Your reading status".
enum class ReadingStatus { TO_READ, IN_PROGRESS, FINISHED }

// Only for the preview in Android Studio.
// TODO: group discussions from the server – until then Book details shows them empty.
val sampleBookDetails = BookDetails(
    id = "sample",
    isbn = "978-83-08-04815-3",
    title = "Solaris",
    author = "Stanisław Lem",
    year = 1961,
    pages = 224,
    genre = "SCI_FI",
    description = "Stacja badawcza nad oceanem planety, który odpowiada na ludzkie pytania " +
        "w sposób niemożliwy do rozszyfrowania.",
    copies = listOf(
        // Anna is only in Czytelnia 23, so in Rodzina the book is borrowed and can't be had right now.
        BookCopy("c1", "Anna K.", CopyStatus.Available(addedOn = LocalDate.of(2026, 9, 12)), groups = listOf("Czytelnia 23")),
        BookCopy(
            "c2",
            "Marek W.",
            CopyStatus.Borrowed(returnBy = LocalDate.of(2026, 11, 20), byMe = false, queue = Queue(position = null, length = 1)),
            groups = listOf("Czytelnia 23", "Rodzina"),
        ),
    ),
    groups = listOf("Czytelnia 23", "Rodzina"),
    publicComments = listOf(
        BookComment("p1", "Marek W.", "Pierwsze 50 stron się wlecze, potem nie da się odłożyć.", daysAgo = 3, rating = 4),
        BookComment("p2", "Anna K.", "Lepsze niż film. Zakończenie zostaje w głowie na długo.", daysAgo = 8, rating = 5),
        BookComment("p3", "Tomek L.", "Kelvin w końcu zostaje na stacji, bo nie potrafi zostawić Harey.", daysAgo = 12, hasSpoilers = true),
    ),
    groupDiscussions = listOf(
        GroupDiscussion(
            groupName = "Czytelnia 23",
            comments = listOf(
                BookComment(
                    id = "g1",
                    authorName = "Ola N.",
                    text = "Czytamy to na czwartek? Jestem w połowie i nie wiem, co myśleć o oceanie.",
                    daysAgo = 2,
                    replies = listOf(
                        BookComment("g1r1", "Marek W.", "Tak, na czwartek. Ocean to cała zagadka – Lem celowo nic nie wyjaśnia.", daysAgo = 2),
                        BookComment("g1r2", "Anna K.", "Poczekaj do rozdziału o Harey, wtedy wszystko się zmienia.", daysAgo = 1, hasSpoilers = true),
                    ),
                ),
            ),
        ),
        GroupDiscussion(groupName = "Rodzina", comments = emptyList()),
    ),
    ratings = BookRatings(average = 4.5, count = 2, mine = 4),
)
