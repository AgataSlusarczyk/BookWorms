package com.bookworms.server.export

import com.bookworms.server.books.Book
import com.bookworms.server.books.BookRepository
import com.bookworms.server.books.BookSource
import com.bookworms.server.common.ApiException
import com.bookworms.server.copies.BookCopy
import com.bookworms.server.copies.BookCopyRepository
import com.bookworms.server.copies.CopyGroupVisibility
import com.bookworms.server.copies.CopyGroupVisibilityId
import com.bookworms.server.copies.CopyGroupVisibilityRepository
import com.bookworms.server.copies.dto.MAX_DESCRIPTION
import com.bookworms.server.copies.toIsbn13
import com.bookworms.server.export.dto.ImportBook
import com.bookworms.server.export.dto.ImportCopy
import com.bookworms.server.export.dto.ImportFile
import com.bookworms.server.export.dto.ImportList
import com.bookworms.server.export.dto.ImportResult
import com.bookworms.server.export.dto.ImportReview
import com.bookworms.server.export.dto.ImportShelfEntry
import com.bookworms.server.export.dto.UserExport
import com.bookworms.server.groups.GroupMemberRepository
import com.bookworms.server.groups.GroupRepository
import com.bookworms.server.lists.BookList
import com.bookworms.server.lists.BookListItem
import com.bookworms.server.lists.BookListItemId
import com.bookworms.server.lists.BookListItemRepository
import com.bookworms.server.lists.BookListRepository
import com.bookworms.server.lists.ListType
import com.bookworms.server.reviews.BookReview
import com.bookworms.server.reviews.BookReviewRepository
import com.bookworms.server.reviews.dto.RateBookRequest
import com.bookworms.server.shelves.UserBookId
import com.bookworms.server.shelves.UserBookStatus
import com.bookworms.server.shelves.UserBookStatusRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import java.io.InputStream
import java.time.Instant
import java.util.UUID
import kotlin.math.roundToInt

// Import data on Profile: reads a file from Export data (JSON) back into the user's account.
// It only adds: nothing the user has is removed, and importing the same file again changes nothing.
//   * copies: as many as the file has of each book – the ones the user already has count,
//   * shelves and ratings: the file wins only when it's newer than what the account has,
//   * lists: one with the same name gets the missing books, otherwise a new list is made (Favorites too).
// Books are found in the catalog by ISBN, or by title and author; a book that isn't there is added, like on Add book.
@Service
class ImportService(
	private val jsonMapper: JsonMapper,
	private val bookRepository: BookRepository,
	private val copyRepository: BookCopyRepository,
	private val visibilityRepository: CopyGroupVisibilityRepository,
	private val memberRepository: GroupMemberRepository,
	private val groupRepository: GroupRepository,
	private val statusRepository: UserBookStatusRepository,
	private val listRepository: BookListRepository,
	private val itemRepository: BookListItemRepository,
	private val reviewRepository: BookReviewRepository,
) {

	// All or nothing: one transaction, so a file that breaks halfway leaves the account as it was.
	@Transactional
	fun import(userId: UUID, file: InputStream): ImportResult {
		val data = read(file)
		return Import(userId).run(data)
	}

	private fun read(file: InputStream): ImportFile {
		val data = try {
			jsonMapper.readValue(file, ImportFile::class.java)
		} catch (e: JacksonException) {
			throw invalidFile()
		}
		if (data.format != UserExport.FORMAT) throw invalidFile()
		// A newer app's file may mean things this server doesn't know yet – better to say so than to guess.
		if (data.version == null || data.version > UserExport.VERSION) {
			throw ApiException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_VERSION", "This file is from a newer version of BookWorms")
		}
		val entries = data.copies.size + data.shelf.size + data.reviews.size + data.lists.sumOf { it.books.size + 1 }
		if (entries > MAX_ENTRIES) throw ApiException(HttpStatus.BAD_REQUEST, "IMPORT_TOO_BIG", "The file has too many entries")
		return data
	}

	private fun invalidFile() =
		ApiException(HttpStatus.BAD_REQUEST, "INVALID_IMPORT_FILE", "This isn't a file from BookWorms' Export data")

	// One import, with what it has found so far – so each book is looked up once, however many parts mention it.
	private inner class Import(private val userId: UUID) {
		private val books = mutableMapOf<String, Book?>()
		private var copiesAdded = 0
		private var shelfChanged = 0
		private var listsCreated = 0
		private var listBooksAdded = 0
		private var reviewsSaved = 0
		private var alreadyThere = 0
		private var skipped = 0

		fun run(data: ImportFile): ImportResult {
			importCopies(data.copies)
			data.shelf.forEach(::importStatus)
			data.lists.forEach(::importList)
			data.reviews.forEach(::importReview)
			return ImportResult(copiesAdded, shelfChanged, listsCreated, listBooksAdded, reviewsSaved, alreadyThere, skipped)
		}

		private fun importCopies(copies: List<ImportCopy>) {
			val owned = copyRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtDesc(userId)
				.groupingBy { it.book.id!! }.eachCount().toMutableMap()
			// In the file, how many copies of each book come before this one – so two copies in the file
			// mean two in the account, but a copy the user already has isn't added again.
			val seen = mutableMapOf<UUID, Int>()
			val myGroups = memberRepository.findById_UserIdOrderByJoinedAtAsc(userId).map { it.id.groupId }
			val groupByName = groupRepository.findAllById(myGroups).associate { it.name.lowercase() to it.id!! }

			for (copy in copies) {
				val book = book(copy.book)
				val description = copy.description?.trim()?.ifEmpty { null }
				if (book == null || (description?.length ?: 0) > MAX_DESCRIPTION) {
					skipped++
					continue
				}
				val inFile = seen.merge(book.id!!, 1, Int::plus)!!
				if (inFile <= (owned[book.id] ?: 0)) {
					alreadyThere++
					continue
				}
				val saved = copyRepository.saveAndFlush(
					BookCopy(book = book, ownerId = userId).also {
						it.availability = copy.availability
						it.description = description
					},
				)
				// Seen in the user's groups with the same names as in the file – a copy hidden from all groups stays hidden.
				val groups = copy.visibleInGroups.mapNotNull { groupByName[it.lowercase()] }.toSet()
				visibilityRepository.saveAll(groups.map { CopyGroupVisibility(CopyGroupVisibilityId(saved.id!!, it)) })
				owned.merge(book.id!!, 1, Int::plus)
				copiesAdded++
			}
		}

		private fun importStatus(entry: ImportShelfEntry) {
			val book = book(entry.book) ?: run {
				skipped++
				return
			}
			val row = statusRepository.findByIdOrNull(UserBookId(userId, book.id!!))
			when {
				row == null -> {
					statusRepository.save(UserBookStatus(UserBookId(userId, book.id!!), entry.status))
					shelfChanged++
				}
				row.deletedAt == null && (row.status == entry.status || !isNewer(entry.changedAt, row.updatedAt)) -> alreadyThere++
				else -> {
					row.status = entry.status
					row.deletedAt = null
					row.updatedAt = Instant.now()
					shelfChanged++
				}
			}
		}

		private fun importList(entry: ImportList) {
			val list = when (entry.type) {
				ListType.FAVORITES -> listRepository.findByOwnerIdAndType(userId, ListType.FAVORITES)
					?: newList(FAVORITES_NAME, null, ListType.FAVORITES)
				ListType.CUSTOM -> {
					val name = entry.name?.trim().orEmpty()
					val description = entry.description?.trim()?.ifEmpty { null }
					if (name.isEmpty() || name.length > MAX_LIST_NAME || (description?.length ?: 0) > MAX_LIST_DESCRIPTION) {
						skipped += 1 + entry.books.size
						return
					}
					listRepository.findByOwnerIdAndDeletedAtIsNullOrderByCreatedAtAsc(userId)
						.firstOrNull { it.type == ListType.CUSTOM && it.name.equals(name, ignoreCase = true) }
						?.also { alreadyThere++ }
						?: newList(name, description, ListType.CUSTOM)
				}
			}
			val onList = itemRepository.findById_ListId(list.id!!).map { it.id.bookId }.toMutableSet()
			var position = itemRepository.lastPosition(list.id!!)
			for (item in entry.books.sortedBy { it.position }) {
				val book = book(item.book)
				val note = item.note?.trim()?.ifEmpty { null }
				if (book == null || (note?.length ?: 0) > MAX_NOTE) {
					skipped++
					continue
				}
				if (!onList.add(book.id!!)) {
					alreadyThere++
					continue
				}
				itemRepository.save(BookListItem(BookListItemId(list.id!!, book.id!!), ++position).also { it.note = note })
				list.updatedAt = Instant.now()
				listBooksAdded++
			}
		}

		private fun newList(name: String, description: String?, type: ListType): BookList {
			listsCreated++
			return listRepository.saveAndFlush(BookList(userId, name, type).also { it.description = description })
		}

		private fun importReview(entry: ImportReview) {
			val book = book(entry.book)
			val rating = entry.stars?.let { (it * 2).roundToInt() }
			val content = entry.content?.trim()?.ifEmpty { null }
			// A review an admin hid isn't brought back – importing mustn't be a way around them.
			// Stars, a comment or both; neither is nothing to import.
			if (book == null || entry.hidden || (rating == null && content == null) || (rating != null && rating !in 2..10) ||
				(content?.length ?: 0) > RateBookRequest.MAX_CONTENT
			) {
				skipped++
				return
			}
			val review = reviewRepository.findByBookIdAndUserId(book.id!!, userId)
			when {
				review == null -> {
					reviewRepository.save(BookReview(book.id!!, userId, rating?.toShort(), content, entry.hasSpoilers && content != null))
					reviewsSaved++
				}
				// An admin hid the one in the account – it stays as it is.
				review.isHidden || !isNewer(entry.updatedAt, review.updatedAt) -> alreadyThere++
				else -> {
					review.rating = rating?.toShort()
					review.content = content
					review.hasSpoilers = entry.hasSpoilers && content != null
					review.updatedAt = Instant.now()
					reviewsSaved++
				}
			}
		}

		// The catalog's book for this entry, or null when the entry can't be used (it's then skipped).
		private fun book(entry: ImportBook): Book? {
			val key = entry.id ?: listOf(entry.isbn, entry.title?.lowercase(), entry.authors?.lowercase()).toString()
			return books.getOrPut(key) { findOrAdd(entry) }
		}

		private fun findOrAdd(entry: ImportBook): Book? {
			val title = entry.title?.trim().orEmpty()
			val authors = entry.authors?.trim()?.ifEmpty { null }
			val publisher = entry.publisher?.trim()?.ifEmpty { null }
			if (title.isEmpty() || title.length > MAX_TITLE || (authors?.length ?: 0) > MAX_AUTHORS) return null
			val isbn = try {
				entry.isbn?.let { toIsbn13(it) }
			} catch (e: ApiException) {
				return null
			}
			val found = when {
				isbn != null -> bookRepository.findByIsbn(isbn)
				authors != null -> bookRepository.findFirstByIsbnIsNullAndTitleIgnoreCaseAndAuthorsIgnoreCase(title, authors)
				else -> bookRepository.findFirstByIsbnIsNullAndTitleIgnoreCaseAndAuthorsIsNull(title)
			}
			return found ?: bookRepository.save(
				Book(
					source = BookSource.MANUAL,
					title = title,
					authors = authors,
					isbn = isbn,
					publisher = publisher?.takeIf { it.length <= MAX_PUBLISHER },
					publishedYear = entry.publishedYear?.takeIf { it in 1..Short.MAX_VALUE }?.toShort(),
					createdBy = userId,
				),
			)
		}

		// No date in the file = we can't tell, so the account keeps what it has.
		private fun isNewer(inFile: Instant?, inAccount: Instant): Boolean = inFile != null && inFile.isAfter(inAccount)
	}

	private companion object {
		// The same limits as when the user adds things in the app (and the database's columns).
		const val MAX_TITLE = 500
		const val MAX_AUTHORS = 1000
		const val MAX_PUBLISHER = 255
		const val MAX_LIST_NAME = 30
		const val MAX_LIST_DESCRIPTION = 500
		const val MAX_NOTE = 1000
		// Plenty for a real library; keeps one request from running for minutes.
		const val MAX_ENTRIES = 10_000
		// The same as in ShelfService – the app shows its own, translated name.
		const val FAVORITES_NAME = "Favorites"
	}
}
