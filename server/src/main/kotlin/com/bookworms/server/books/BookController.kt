package com.bookworms.server.books

import com.bookworms.server.books.dto.BookDetailsResponse
import com.bookworms.server.books.dto.BookSummaryResponse
import com.bookworms.server.books.dto.toDetailsResponse
import com.bookworms.server.books.dto.toSummaryResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

// The public catalog – works without logging in (see SecurityConfig).
@RestController
@RequestMapping("/books")
class BookController(
	private val bookService: BookService,
) {

	@GetMapping
	fun search(
		@RequestParam(required = false) query: String?,
		@RequestParam(defaultValue = "50") limit: Int,
	): List<BookSummaryResponse> =
		bookService.search(query, limit).map { it.toSummaryResponse() }

	// Books from Google Books and Open Library by title (and author), not saved – for Add book, when the scanned
	// ISBN isn't known anywhere. Only for logged-in users (see SecurityConfig), so strangers can't use up our Google quota.
	@GetMapping("/online")
	fun searchOnline(@RequestParam query: String): List<FoundBook> =
		bookService.searchOnline(query)

	@GetMapping("/isbn/{isbn}")
	fun findByIsbn(@PathVariable isbn: String): BookDetailsResponse =
		bookService.findByIsbn(isbn).toDetailsResponse()
}
