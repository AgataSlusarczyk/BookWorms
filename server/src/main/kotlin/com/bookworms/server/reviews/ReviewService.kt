package com.bookworms.server.reviews

import com.bookworms.server.books.BookNotFoundException
import com.bookworms.server.books.BookRepository
import com.bookworms.server.reviews.dto.BookReviewsResponse
import com.bookworms.server.reviews.dto.CommentBookRequest
import com.bookworms.server.reviews.dto.RateBookRequest
import com.bookworms.server.reviews.dto.ReviewResponse
import com.bookworms.server.users.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToInt

// Ratings and public comments. Everyone reads them; only a logged-in user writes, and has one review
// of a book: stars, a comment, or both.
@Service
class ReviewService(
	private val reviewRepository: BookReviewRepository,
	private val bookRepository: BookRepository,
	private val userRepository: UserRepository,
) {

	// userId is null for someone browsing without an account.
	@Transactional(readOnly = true)
	fun reviews(bookId: UUID, userId: UUID?): BookReviewsResponse {
		requireBook(bookId)
		val reviews = reviewRepository.findTop100ByBookIdAndIsHiddenFalseOrderByUpdatedAtDesc(bookId)
		// One query for all the authors' names.
		val authors = userRepository.findAllById(reviews.map { it.userId }.toSet()).associateBy { it.id }
		val mine = userId?.let { reviewRepository.findByBookIdAndUserId(bookId, it) }?.takeIf { !it.isHidden }
		return BookReviewsResponse(
			// The table keeps stars × 2, so the average is halved and rounded to one decimal.
			average = reviewRepository.averageRating(bookId)?.let { (it / 2 * 10).roundToInt() / 10.0 },
			count = reviewRepository.countByBookIdAndIsHiddenFalseAndRatingIsNotNull(bookId),
			myRating = mine?.rating?.let { it / 2 },
			myComment = mine?.content,
			myCommentHasSpoilers = mine?.content != null && mine.hasSpoilers,
			reviews = reviews.mapNotNull { review ->
				// A deleted account can't be here (users can't be deleted while they have reviews), but just in case.
				val author = authors[review.userId] ?: return@mapNotNull null
				ReviewResponse(
					id = review.id!!,
					authorName = author.name,
					authorUsername = author.username,
					authorPhotoUrl = author.photoUrl,
					rating = review.rating?.let { it / 2 },
					content = review.content,
					hasSpoilers = review.hasSpoilers,
					updatedAt = review.updatedAt,
				)
			},
		)
	}

	// The first rating adds a review; the next ones change it. The comment stays, unless new text comes with the stars.
	@Transactional
	fun rate(bookId: UUID, userId: UUID, request: RateBookRequest): BookReviewsResponse {
		requireBook(bookId)
		val stars = (request.rating * 2).toShort()
		val review = reviewRepository.findByBookIdAndUserId(bookId, userId)
			?: reviewRepository.save(BookReview(bookId = bookId, userId = userId, rating = stars))
		review.rating = stars
		if (request.content != null) {
			review.content = request.content.trim().ifEmpty { null }
			review.hasSpoilers = request.hasSpoilers && review.content != null
		}
		review.updatedAt = Instant.now()
		// Saved now, so the counts below already include it.
		reviewRepository.flush()
		return reviews(bookId, userId)
	}

	// Writing or changing my public comment. The stars stay as they were – also none.
	@Transactional
	fun comment(bookId: UUID, userId: UUID, request: CommentBookRequest): BookReviewsResponse {
		requireBook(bookId)
		val content = request.content.trim()
		val review = reviewRepository.findByBookIdAndUserId(bookId, userId)
			?: reviewRepository.save(BookReview(bookId = bookId, userId = userId, rating = null, content = content))
		review.content = content
		review.hasSpoilers = request.hasSpoilers
		review.updatedAt = Instant.now()
		reviewRepository.flush()
		return reviews(bookId, userId)
	}

	// Taking a rating back. The comment stays, if there is one. Nothing to take back is fine too.
	@Transactional
	fun removeRating(bookId: UUID, userId: UUID): BookReviewsResponse {
		requireBook(bookId)
		reviewRepository.findByBookIdAndUserId(bookId, userId)?.let {
			if (it.content != null) it.rating = null else reviewRepository.delete(it)
			reviewRepository.flush()
		}
		return reviews(bookId, userId)
	}

	private fun requireBook(bookId: UUID) {
		if (!bookRepository.existsById(bookId)) throw BookNotFoundException()
	}
}
