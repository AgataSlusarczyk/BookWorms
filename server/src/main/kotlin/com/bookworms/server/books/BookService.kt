package com.bookworms.server.books

import com.bookworms.server.common.ApiException
import com.bookworms.server.copies.toIsbn13
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class BookService(
	private val bookRepository: BookRepository,
	private val coverDownloader: CoverDownloader,
) {

	// No query = the newest books. Otherwise books whose title, author or ISBN contains it.
	// Letter case doesn't matter, and dashes or spaces in an ISBN are skipped, so "978-83-08" works too.
	@Transactional(readOnly = true)
	fun search(query: String?, limit: Int): List<Book> {
		val page = PageRequest.of(0, limit.coerceIn(1, MAX_LIMIT))
		val text = query?.trim().orEmpty()
		if (text.isEmpty()) {
			return bookRepository.findNewest(page)
		}
		// Only digits, dashes and spaces means the user typed (part of) an ISBN.
		val looksLikeIsbn = text.any { it.isDigit() } && text.all { it.isDigit() || it == '-' || it == ' ' }
		val isbnDigits = if (looksLikeIsbn) text.filter { it.isDigit() } else ""
		return bookRepository.search(likePattern(text), isbnDigits, page)
	}

	// The Library screen: books the user or people in their groups have, newest copy first.
	@Transactional(readOnly = true)
	fun library(userId: UUID, limit: Int): List<Book> =
		bookRepository.findInLibraryOf(userId, limit.coerceIn(1, MAX_LIMIT))

	// The ISBN may have dashes or spaces, e.g. "978-83-08-04946-1", and an old 10-digit one works too.
	// Books not in the catalog yet are looked up in Open Library / Google Books and saved.
	@Transactional
	fun findByIsbn(isbn: String): Book {
		// The catalog keeps ISBN-13, so an old ISBN-10 is turned into it first.
		val cleanIsbn = toIsbn13(isbn) ?: throw BookNotFoundException()
		bookRepository.findByIsbn(cleanIsbn)?.let { return it }

		val fetched = coverDownloader.fetchBook(cleanIsbn) ?: throw BookNotFoundException()
		fetched.coverUrl = coverDownloader.download(cleanIsbn)
		return bookRepository.save(fetched)
	}

	// Books on the internet by their title (and author), for a scanned ISBN nobody knows. A query of 2 letters or fewer
	// would match nearly everything, so it gives nothing.
	fun searchOnline(query: String): List<FoundBook> {
		val text = query.trim().take(MAX_ONLINE_QUERY)
		if (text.length < MIN_ONLINE_QUERY) return emptyList()
		return coverDownloader.searchByTitle(text, ONLINE_LIMIT)
	}

	// "%text%" in lower case, with % and _ typed by the user treated as plain characters.
	private fun likePattern(text: String): String {
		val escaped = text.lowercase()
			.replace("!", "!!")
			.replace("%", "!%")
			.replace("_", "!_")
		return "%$escaped%"
	}

	companion object {
		const val MAX_LIMIT = 100
		const val MIN_ONLINE_QUERY = 3
		const val MAX_ONLINE_QUERY = 200
		const val ONLINE_LIMIT = 10
	}
}

class BookNotFoundException :
	ApiException(HttpStatus.NOT_FOUND, "BOOK_NOT_FOUND", "Book not found")