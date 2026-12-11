package com.bookworms.app.data

import com.bookworms.app.BuildConfig
import com.bookworms.app.data.auth.Session
import com.bookworms.app.data.network.ApiClient
import com.bookworms.app.data.network.BookDetailsDto
import com.bookworms.app.data.network.BookReviewsDto
import com.bookworms.app.data.network.BookSummaryDto
import com.bookworms.app.data.network.BooksApi
import com.bookworms.app.data.network.CommentRequestDto
import com.bookworms.app.data.network.CopiesApi
import com.bookworms.app.data.network.GroupCommentDto
import com.bookworms.app.data.network.RateBookRequestDto
import com.bookworms.app.ui.book.BookComment
import com.bookworms.app.ui.book.BookDetails
import com.bookworms.app.ui.book.BookRatings
import com.bookworms.app.ui.book.GroupDiscussion
import com.bookworms.app.ui.browse.Book
import com.bookworms.app.ui.library.BookForm
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import retrofit2.HttpException
import java.time.Duration
import java.time.Instant

// Books for the ViewModels. They don't need to know the books come from the server.
class BookRepository(
    private val api: BooksApi = ApiClient.books,
    private val copies: CopiesApi = ApiClient.copies,
    private val loans: LoansRepository = LoansRepository(),
    private val shelf: ShelfRepository = ShelfRepository(),
) {

    // Books whose title, author or ISBN contains the query. An empty query gives the newest books.
    suspend fun search(query: String): List<Book> =
        api.getBooks(query = query.trim().ifEmpty { null }).mapNotNull { it.toBook() }

    // Books the user or people in their groups have, newest first.
    suspend fun library(limit: Int): List<Book> =
        api.library(limit).mapNotNull { it.toBook() }

    // The book, its ratings and comments, how many copies the user has and who in their groups has it, from the server.
    suspend fun details(isbn: String): BookDetails = coroutineScope {
        val book = api.getBookByIsbn(isbn).toBookDetails(isbn)
        // Asked for at the same time, so the screen waits for the slowest one, not for all of them in a row.
        val reviews = async { api.getReviews(book.id).toBookReviews() }
        // Someone without an account has no books of their own and isn't in any group.
        val loggedIn = Session.token != null
        val own = async { if (loggedIn) copies.myCopies().filter { it.book.id == book.id } else emptyList() }
        val others = async { if (loggedIn) loans.bookCopies(book.id) else null }
        val shelfState = async { if (loggedIn) shelf.state(book.id) else ShelfState() }
        val discussions = async { if (loggedIn) groupDiscussions(book.id) else emptyList() }
        val mine = own.await()
        val state = shelfState.await()
        book.withReviews(reviews.await())
            .copy(
                ownCopies = mine.size,
                myDescription = mine.firstNotNullOfOrNull { it.description },
                isFavorite = state.favorite,
                readingStatus = state.status,
                groupDiscussions = discussions.await(),
            )
            .withCopies(others.await())
    }

    // Only the ratings again, e.g. after an admin hid one.
    suspend fun reviews(bookId: String): BookReviews = api.getReviews(bookId).toBookReviews()

    // What each of the user's groups says about the book, the group they joined first at the top.
    suspend fun groupDiscussions(bookId: String): List<GroupDiscussion> =
        api.groupComments(bookId).map { group ->
            GroupDiscussion(
                groupName = group.groupName,
                groupId = group.groupId,
                comments = group.comments.map { it.toBookComment() },
            )
        }

    // My public comment – a new one, or the old one changed. Gives the ratings and comments after the change.
    suspend fun comment(bookId: String, text: String, hasSpoilers: Boolean): BookReviews =
        api.comment(bookId, CommentRequestDto(text, hasSpoilers)).toBookReviews()

    // A comment in a group's discussion, or a reply to one (replyTo = the comment's id).
    suspend fun groupComment(groupId: String, bookId: String, text: String, hasSpoilers: Boolean, replyTo: String?) {
        api.postGroupComment(groupId, bookId, CommentRequestDto(text, hasSpoilers, parentId = replyTo))
    }

    // Only "Who has it" again, after the user asked for a copy or joined a queue.
    suspend fun copies(bookId: String): BookCopies = loans.bookCopies(bookId)

    // stars = 1–5, or null to take the rating back. Gives the ratings after the change.
    suspend fun rate(bookId: String, stars: Int?): BookReviews {
        val reviews = if (stars == null) api.removeRating(bookId) else api.rate(bookId, RateBookRequestDto(stars))
        return reviews.toBookReviews()
    }

    // Books on Google Books and Open Library by title (and author) – for a scanned ISBN nobody knows.
    suspend fun searchOnline(query: String): List<FoundBook> =
        api.searchOnline(query.trim()).map {
            FoundBook(
                title = it.title,
                author = it.authors,
                isbn = it.isbn,
                publisher = it.publisher,
                year = it.publishedYear,
                description = it.description,
                coverUrl = it.coverUrl,
            )
        }

    // Like formFor, but null when nobody knows this ISBN (the server answers 404) –
    // other errors (no connection) are thrown as before.
    internal suspend fun formForOrNull(isbn: String): BookForm? =
        try {
            formFor(isbn)
        } catch (e: HttpException) {
            if (e.code() == 404) null else throw e
        }

    // The book's details for the Add book form ("I own this book" on Book details).
    internal suspend fun formFor(isbn: String): BookForm {
        val book = api.getBookByIsbn(isbn)
        return BookForm(
            title = book.title,
            author = book.authors.orEmpty(),
            // The form keeps digits only.
            isbn = (book.isbn ?: isbn).filter { it.isDigit() || it == 'X' },
            publisher = book.publisher.orEmpty(),
            year = book.publishedYear,
            description = book.description.orEmpty(),
        )
    }
}

// null for a book without an ISBN: the app opens book details by ISBN, so it couldn't open this one.
private fun BookSummaryDto.toBook(): Book? = isbn?.let {
    Book(
        isbn = it,
        title = title,
        author = authors.orEmpty(),
        year = publishedYear,
        coverUrl = serverUrl(coverUrl),
        id = id,
    )
}

// A book found on the internet by its title – another edition of the scanned one, usually. coverUrl is a full address.
data class FoundBook(
    val title: String,
    val author: String,
    val isbn: String?,
    val publisher: String?,
    val year: Int?,
    val description: String?,
    val coverUrl: String?,
)

// The ratings part of Book details: the numbers, and the ratings someone wrote a few words to.
data class BookReviews(val ratings: BookRatings, val comments: List<BookComment>)

fun BookDetails.withReviews(reviews: BookReviews) = copy(ratings = reviews.ratings, publicComments = reviews.comments)

fun BookDetails.withCopies(others: BookCopies?) =
    if (others == null) this else copy(groups = others.groups, copies = others.copies)

private fun GroupCommentDto.toBookComment(): BookComment = BookComment(
    id = id,
    authorName = author.name,
    authorPhotoUrl = serverUrl(author.photoUrl),
    text = content,
    daysAgo = daysSince(createdAt),
    hasSpoilers = hasSpoilers,
    replies = replies.map { it.toBookComment() },
)

private fun BookReviewsDto.toBookReviews() = BookReviews(
    ratings = BookRatings(
        average = average,
        count = count,
        mine = myRating,
        myComment = myComment,
        myCommentHasSpoilers = myCommentHasSpoilers,
    ),
    comments = reviews.mapNotNull { review ->
        // Stars alone already count in the average – only ratings with words show up as comments.
        val text = review.content ?: return@mapNotNull null
        BookComment(
            id = review.id,
            authorName = review.authorName,
            authorPhotoUrl = serverUrl(review.authorPhotoUrl),
            text = text,
            daysAgo = daysSince(review.updatedAt),
            hasSpoilers = review.hasSpoilers,
            rating = review.rating,
        )
    },
)

// 0 for today. A date the app can't read counts as today too – better than not showing the comment.
private fun daysSince(time: String): Int =
    runCatching { Duration.between(Instant.parse(time), Instant.now()).toDays().toInt().coerceAtLeast(0) }
        .getOrDefault(0)

private fun BookDetailsDto.toBookDetails(requestedIsbn: String) = BookDetails(
    id = id,
    isbn = isbn ?: requestedIsbn,
    title = title,
    author = authors.orEmpty(),
    year = publishedYear,
    pages = pageCount,
    publisher = publisher,
    // The screen shows one genre.
    genre = genres.firstOrNull(),
    description = description,
    coverUrl = serverUrl(coverUrl),
    copies = emptyList(),
    publicComments = emptyList(),
    groupDiscussions = emptyList(),
)

// The server sends covers as paths on itself, e.g. "/covers/9788308075197.jpg". Images need the full address.
internal fun serverUrl(path: String?): String? = when {
    path == null -> null
    path.startsWith("http://") || path.startsWith("https://") -> path
    else -> BuildConfig.API_BASE_URL.trimEnd('/') + "/" + path.trimStart('/')
}
