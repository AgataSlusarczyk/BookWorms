package com.bookworms.server.friends

import com.bookworms.server.TestcontainersConfiguration
import com.bookworms.server.books.Book
import com.bookworms.server.books.BookRepository
import com.bookworms.server.books.BookSource
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.util.UUID

// A friend's profile: Read, and the shelves and lists shown to friends.
// Marek shares his books; Agata is his friend; Maja isn't.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class FriendProfileFlowTest(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val bookRepository: BookRepository,
) {

	private lateinit var agata: String
	private lateinit var marek: String
	private lateinit var maja: String
	private lateinit var marekId: String
	private lateinit var solaris: UUID
	private lateinit var dune: UUID
	private lateinit var hobbit: UUID

	@BeforeEach
	fun prepare() {
		cleanDatabase()
		solaris = bookRepository.save(Book(BookSource.MANUAL, "Solaris", "Stanisław Lem", "9788308049461")).id!!
		dune = bookRepository.save(Book(BookSource.MANUAL, "Dune", "Frank Herbert", "9788381884850")).id!!
		hobbit = bookRepository.save(Book(BookSource.MANUAL, "The Hobbit", "J.R.R. Tolkien", "9780261102217")).id!!
		agata = registerAndLogIn("Agata", "agata")
		marek = registerAndLogIn("Marek", "marek")
		maja = registerAndLogIn("Maja", "maja")
		marekId = field(mockMvc.get("/me") { bearer(marek) }, "id")
		makeFriends()
	}

	// The other test classes share this database, so everything this test made goes away – children first.
	@AfterEach
	fun cleanDatabase() {
		for (table in listOf(
			"shelf_friend_visibility", "user_book_status", "book_list_items", "book_lists",
			"friendships", "books", "users",
		)) {
			jdbc.update("delete from $table")
		}
	}

	@Test
	fun `read shows a friend's read books, the newest first, without the hidden ones`() {
		setStatus(marek, solaris, "READ")
		setStatus(marek, hobbit, "READ")
		setStatus(marek, dune, "TO_READ")
		mockMvc.get("/friends/$marekId/read") { bearer(agata) }.andExpect {
			status { isOk() }
			jsonPath("$.length()") { value(2) }
			jsonPath("$[0].book.title") { value("The Hobbit") }
			jsonPath("$[1].book.title") { value("Solaris") }
			jsonPath("$[0].addedAt") { exists() }
		}

		mockMvc.put("/me/shelf/$hobbit/hidden") { bearer(marek); json("""{"hidden": true}""") }.andExpect {
			status { isOk() }
			jsonPath("$.status") { value("READ") }
			jsonPath("$.hiddenFromFriends") { value(true) }
		}
		mockMvc.get("/friends/$marekId/read") { bearer(agata) }.andExpect {
			jsonPath("$.length()") { value(1) }
			jsonPath("$[0].book.title") { value("Solaris") }
		}
		// Marek still has it on his own shelf, with the switch on.
		mockMvc.get("/me/shelf/$hobbit") { bearer(marek) }.andExpect { jsonPath("$.hiddenFromFriends") { value(true) } }

		mockMvc.put("/me/shelf/$hobbit/hidden") { bearer(marek); json("""{"hidden": false}""") }
		mockMvc.get("/friends/$marekId/read") { bearer(agata) }.andExpect { jsonPath("$.length()") { value(2) } }
	}

	@Test
	fun `a book without a status can't be hidden`() {
		mockMvc.put("/me/shelf/$solaris/hidden") { bearer(marek); json("""{"hidden": true}""") }.andExpect {
			status { isOk() }
			jsonPath("$.status") { doesNotExist() }
			jsonPath("$.hiddenFromFriends") { value(false) }
		}
	}

	@Test
	fun `someone who isn't a friend sees nothing`() {
		val majaId = field(mockMvc.get("/me") { bearer(maja) }, "id")
		for (path in listOf("read", "lists", "shelves/TO_READ", "lists/${UUID.randomUUID()}")) {
			mockMvc.get("/friends/$marekId/$path") { bearer(maja) }.andExpect {
				status { isNotFound() }
				jsonPath("$.code") { value("FRIEND_NOT_FOUND") }
			}
		}
		mockMvc.get("/friends/$majaId/read") { bearer(agata) }.andExpect { status { isNotFound() } }
	}

	@Test
	fun `shelves are private until switched on`() {
		setStatus(marek, solaris, "TO_READ")
		mockMvc.get("/me/shelf/visibility") { bearer(marek) }.andExpect { jsonPath("$.visibleToFriends.length()") { value(0) } }
		mockMvc.get("/friends/$marekId/lists") { bearer(agata) }.andExpect {
			status { isOk() }
			jsonPath("$.shelves.length()") { value(0) }
			jsonPath("$.lists.length()") { value(0) }
		}
		mockMvc.get("/friends/$marekId/shelves/TO_READ") { bearer(agata) }.andExpect {
			status { isNotFound() }
			jsonPath("$.code") { value("SHELF_NOT_FOUND") }
		}

		setVisibility("TO_READ", true).andExpect { jsonPath("$.visibleToFriends[0]") { value("TO_READ") } }
		// Twice is fine.
		setVisibility("TO_READ", true).andExpect { jsonPath("$.visibleToFriends.length()") { value(1) } }
		mockMvc.get("/friends/$marekId/lists") { bearer(agata) }.andExpect {
			jsonPath("$.shelves.length()") { value(1) }
			jsonPath("$.shelves[0].shelf") { value("TO_READ") }
			jsonPath("$.shelves[0].bookCount") { value(1) }
		}
		mockMvc.get("/friends/$marekId/shelves/TO_READ") { bearer(agata) }.andExpect {
			jsonPath("$.length()") { value(1) }
			jsonPath("$[0].book.title") { value("Solaris") }
		}
		// Only that one shelf.
		mockMvc.get("/friends/$marekId/shelves/READING") { bearer(agata) }.andExpect { status { isNotFound() } }

		setVisibility("TO_READ", false).andExpect { jsonPath("$.visibleToFriends.length()") { value(0) } }
		mockMvc.get("/friends/$marekId/shelves/TO_READ") { bearer(agata) }.andExpect { status { isNotFound() } }
	}

	@Test
	fun `a shown Favorites shelf leaves out the books hidden from friends`() {
		// Switched on before the first heart – Favorites doesn't exist yet.
		setVisibility("FAVORITES", true)
		mockMvc.get("/friends/$marekId/lists") { bearer(agata) }.andExpect { jsonPath("$.shelves[0].bookCount") { value(0) } }

		mockMvc.put("/me/shelf/$solaris/favorite") { bearer(marek) }.andExpect { status { isOk() } }
		mockMvc.put("/me/shelf/$dune/favorite") { bearer(marek) }.andExpect { status { isOk() } }
		setStatus(marek, dune, "READ")
		mockMvc.put("/me/shelf/$dune/hidden") { bearer(marek); json("""{"hidden": true}""") }

		mockMvc.get("/friends/$marekId/shelves/FAVORITES") { bearer(agata) }.andExpect {
			jsonPath("$.length()") { value(1) }
			jsonPath("$[0].book.title") { value("Solaris") }
		}
		mockMvc.get("/friends/$marekId/lists") { bearer(agata) }.andExpect { jsonPath("$.shelves[0].bookCount") { value(1) } }
	}

	@Test
	fun `only lists switched to visible are on a friend's profile`() {
		val secret = listId(createList("""{"name": "Secret"}"""))
		val sciFi = listId(createList("""{"name": "Sci-fi", "description": "Space", "visibleToFriends": true}"""))
		mockMvc.put("/me/lists/$sciFi/books/$solaris") { bearer(marek) }.andExpect { status { isNoContent() } }

		mockMvc.get("/me/lists") { bearer(marek) }.andExpect {
			jsonPath("$[0].name") { value("Sci-fi") }
			jsonPath("$[0].visibleToFriends") { value(true) }
			jsonPath("$[1].visibleToFriends") { value(false) }
		}
		mockMvc.get("/friends/$marekId/lists") { bearer(agata) }.andExpect {
			jsonPath("$.lists.length()") { value(1) }
			jsonPath("$.lists[0].name") { value("Sci-fi") }
			jsonPath("$.lists[0].bookCount") { value(1) }
		}
		mockMvc.get("/friends/$marekId/lists/$sciFi") { bearer(agata) }.andExpect {
			status { isOk() }
			jsonPath("$.description") { value("Space") }
			jsonPath("$.books.length()") { value(1) }
			jsonPath("$.books[0].book.title") { value("Solaris") }
		}
		mockMvc.get("/friends/$marekId/lists/$secret") { bearer(agata) }.andExpect {
			status { isNotFound() }
			jsonPath("$.code") { value("LIST_NOT_FOUND") }
		}
		// Agata's own list id under Marek's profile doesn't work either.
		val own = listId(mockMvc.post("/me/lists") { bearer(agata); json("""{"name": "Mine", "visibleToFriends": true}""") })
		mockMvc.get("/friends/$marekId/lists/$own") { bearer(agata) }.andExpect { status { isNotFound() } }

		// Edit list switches it; leaving the field out keeps it as it was.
		updateList(secret, """{"name": "Secret", "visibleToFriends": true}""").andExpect {
			jsonPath("$.visibleToFriends") { value(true) }
		}
		updateList(secret, """{"name": "Not so secret"}""").andExpect { jsonPath("$.visibleToFriends") { value(true) } }
		mockMvc.get("/friends/$marekId/lists/$secret") { bearer(agata) }.andExpect { status { isOk() } }

		updateList(sciFi, """{"name": "Sci-fi", "visibleToFriends": false}""")
		mockMvc.get("/friends/$marekId/lists/$sciFi") { bearer(agata) }.andExpect { status { isNotFound() } }
		mockMvc.get("/friends/$marekId/lists") { bearer(agata) }.andExpect {
			jsonPath("$.lists.length()") { value(1) }
			jsonPath("$.lists[0].name") { value("Not so secret") }
		}
	}

	private fun makeFriends() {
		mockMvc.post("/friends/requests") { bearer(agata); json("""{"userId": "$marekId"}""") }
			.andExpect { status { isCreated() } }
		val requestId = field(mockMvc.get("/friends/requests") { bearer(marek) }, "id")
		mockMvc.post("/friends/requests/$requestId/accept") { bearer(marek) }.andExpect { status { isNoContent() } }
	}

	private fun setStatus(token: String, bookId: UUID, status: String) {
		mockMvc.put("/me/shelf/$bookId/status") { bearer(token); json("""{"status": "$status"}""") }
			.andExpect { status { isOk() } }
	}

	private fun setVisibility(shelf: String, visible: Boolean) =
		mockMvc.put("/me/shelf/visibility/$shelf") { bearer(marek); json("""{"visibleToFriends": $visible}""") }
			.andExpect { status { isOk() } }

	private fun createList(body: String) =
		mockMvc.post("/me/lists") { bearer(marek); json(body) }.andExpect { status { isCreated() } }

	private fun updateList(listId: String, body: String) =
		mockMvc.put("/me/lists/$listId") { bearer(marek); json(body) }.andExpect { status { isOk() } }

	private fun listId(result: ResultActionsDsl): String = field(result, "id")

	private fun registerAndLogIn(name: String, username: String): String {
		val email = "$username@example.com"
		mockMvc.post("/auth/register") {
			json("""{"name": "$name", "username": "$username", "email": "$email", "password": "secret-password"}""")
		}.andExpect { status { isCreated() } }
		val body = mockMvc.post("/auth/login") {
			json("""{"email": "$email", "password": "secret-password"}""")
		}.andReturn().response.contentAsString
		return Regex(""""token":"([^"]+)"""").find(body)!!.groupValues[1]
	}

	// The first "name": "value" in the answer.
	private fun field(result: ResultActionsDsl, name: String): String =
		Regex(""""$name":"([^"]+)"""").find(result.andReturn().response.contentAsString)!!.groupValues[1]

	private fun MockHttpServletRequestDsl.json(body: String) {
		contentType = MediaType.APPLICATION_JSON
		content = body
	}

	private fun MockHttpServletRequestDsl.bearer(token: String) {
		header("Authorization", "Bearer $token")
	}
}
