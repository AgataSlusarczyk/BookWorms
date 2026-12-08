package com.bookworms.server.profilebooks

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

// "Books that made me" on profiles. Agata and Marek are friends; Maja isn't anyone's friend.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ProfileBookFlowTest(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val bookRepository: BookRepository,
) {

	private lateinit var agata: String
	private lateinit var marek: String
	private lateinit var maja: String
	private lateinit var agataId: String
	private lateinit var books: List<UUID>

	@BeforeEach
	fun prepare() {
		cleanDatabase()
		books = listOf("Solaris", "Dune", "The Hobbit", "Lalka", "Emma", "Ulysses").map { title ->
			bookRepository.save(Book(BookSource.MANUAL, title, "Someone", null)).id!!
		}
		agata = registerAndLogIn("Agata", "agata")
		marek = registerAndLogIn("Marek", "marek")
		maja = registerAndLogIn("Maja", "maja")
		agataId = field(mockMvc.get("/me") { bearer(agata) }, "id")
		val marekId = field(mockMvc.get("/me") { bearer(marek) }, "id")
		mockMvc.post("/friends/requests") { bearer(agata); json("""{"userId": "$marekId"}""") }
			.andExpect { status { isCreated() } }
		val requestId = field(mockMvc.get("/friends/requests") { bearer(marek) }, "id")
		mockMvc.post("/friends/requests/$requestId/accept") { bearer(marek) }.andExpect { status { isNoContent() } }
	}

	// The other test classes share this database, so everything this test made goes away – children first.
	@AfterEach
	fun cleanDatabase() {
		for (table in listOf("profile_books", "friendships", "books", "users")) {
			jdbc.update("delete from $table")
		}
	}

	@Test
	fun `nothing picked yet is an empty list`() {
		mockMvc.get("/me/profile-books") { bearer(agata) }.andExpect {
			status { isOk() }
			jsonPath("$.length()") { value(0) }
		}
	}

	@Test
	fun `picked books come back in the order given, and friends see them`() {
		pick(agata, books[2], books[0], books[1]).andExpect {
			status { isOk() }
			jsonPath("$.length()") { value(3) }
			jsonPath("$[0].title") { value("The Hobbit") }
			jsonPath("$[1].title") { value("Solaris") }
			jsonPath("$[2].title") { value("Dune") }
		}
		mockMvc.get("/friends/$agataId/profile-books") { bearer(marek) }.andExpect {
			status { isOk() }
			jsonPath("$.length()") { value(3) }
			jsonPath("$[0].title") { value("The Hobbit") }
		}
	}

	@Test
	fun `picking again replaces the old books, also when they swap places`() {
		pick(agata, books[0], books[1], books[2])
		pick(agata, books[1], books[0]).andExpect {
			status { isOk() }
			jsonPath("$.length()") { value(2) }
			jsonPath("$[0].title") { value("Dune") }
			jsonPath("$[1].title") { value("Solaris") }
		}
		pick(agata).andExpect { jsonPath("$.length()") { value(0) } }
		mockMvc.get("/me/profile-books") { bearer(agata) }.andExpect { jsonPath("$.length()") { value(0) } }
	}

	@Test
	fun `more than 5, the same book twice or a book that doesn't exist is refused, and the old books stay`() {
		pick(agata, books[0])
		pick(agata, *books.toTypedArray()).andExpect {
			status { isBadRequest() }
			jsonPath("$.code") { value("TOO_MANY_BOOKS") }
		}
		pick(agata, books[1], books[1]).andExpect {
			status { isBadRequest() }
			jsonPath("$.code") { value("DUPLICATE_BOOK") }
		}
		pick(agata, books[1], UUID.randomUUID()).andExpect {
			status { isNotFound() }
			jsonPath("$.code") { value("BOOK_NOT_FOUND") }
		}
		mockMvc.get("/me/profile-books") { bearer(agata) }.andExpect {
			jsonPath("$.length()") { value(1) }
			jsonPath("$[0].title") { value("Solaris") }
		}
	}

	@Test
	fun `someone who isn't a friend sees nothing, and all of it needs logging in`() {
		pick(agata, books[0])
		mockMvc.get("/friends/$agataId/profile-books") { bearer(maja) }.andExpect {
			status { isNotFound() }
			jsonPath("$.code") { value("FRIEND_NOT_FOUND") }
		}
		mockMvc.get("/me/profile-books").andExpect { status { isUnauthorized() } }
		mockMvc.put("/me/profile-books") { json("""{"bookIds": []}""") }.andExpect { status { isUnauthorized() } }
	}

	private fun pick(token: String, vararg bookIds: UUID) =
		mockMvc.put("/me/profile-books") {
			bearer(token)
			json("""{"bookIds": [${bookIds.joinToString { "\"$it\"" }}]}""")
		}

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
