package com.bookworms.server.export

import com.bookworms.server.TestcontainersConfiguration
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.multipart
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import kotlin.test.assertEquals

// Import data on Profile: a file from Export data goes back into an account. Agata has Solaris on her shelves,
// on a list, on Favorites and rated; Zosia is new and brings Agata's file over. Agata is in the group Czytelnia.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ImportFlowTest(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jdbc: JdbcTemplate,
) {

	private lateinit var agata: String
	private lateinit var zosia: String
	private lateinit var solaris: String

	@BeforeEach
	fun prepare() {
		cleanDatabase()
		agata = registerAndLogIn("Agata", "agata@example.com")
		zosia = registerAndLogIn("Zosia", "zosia@example.com")
		post(agata, "/groups", """{"name": "Czytelnia"}""")

		val copy = post(agata, "/me/copies", """{"isbn": "9788308049461", "title": "Solaris", "authors": "Stanisław Lem"}""")
		solaris = Regex(""""book":\{"id":"([^"]+)"""").find(copy.andReturn().response.contentAsString)!!.groupValues[1]
		mockMvc.put("/copies/${field(copy, "id")}/description") {
			bearer(agata)
			json("""{"description": "Signed by the author"}""")
		}
		put(agata, "/me/shelf/$solaris/status", """{"status": "READ"}""")
		put(agata, "/me/shelf/$solaris/favorite")
		val list = field(post(agata, "/me/lists", """{"name": "Sci-fi", "description": "Space"}"""), "id")
		put(agata, "/me/lists/$list/books/$solaris")
		put(agata, "/books/$solaris/review", """{"rating": 4, "content": "Great"}""")
	}

	// The other test classes share this database, so everything this test made goes away – children first.
	@AfterEach
	fun cleanDatabase() {
		for (table in listOf(
			"notifications", "availability_watchers", "borrowings", "borrow_requests", "book_reviews", "copy_group_visibility",
			"book_copies", "friendships", "group_invitations", "group_messages", "group_members", "groups", "book_list_items",
			"book_lists", "user_book_status", "book_genres", "books", "users",
		)) {
			jdbc.update("delete from $table")
		}
	}

	@Test
	fun `import needs logging in`() {
		mockMvc.multipart("/me/import") { file(file("{}")) }.andExpect { status { isUnauthorized() } }
	}

	@Test
	fun `a file from Export data brings everything over to another account`() {
		importFile(zosia, export(agata)).andExpect {
			status { isOk() }
			jsonPath("$.copiesAdded") { value(1) }
			jsonPath("$.shelfChanged") { value(1) }
			// Favorites and Sci-fi.
			jsonPath("$.listsCreated") { value(2) }
			jsonPath("$.listBooksAdded") { value(2) }
			jsonPath("$.reviewsSaved") { value(1) }
			jsonPath("$.added") { value(7) }
			jsonPath("$.skipped") { value(0) }
		}

		mockMvc.get("/me/export") { bearer(zosia) }.andExpect {
			// The same book from the catalog, not a new one.
			jsonPath("$.copies[0].book.id") { value(solaris) }
			jsonPath("$.copies[0].description") { value("Signed by the author") }
			// Zosia isn't in Czytelnia, so the copy is in none of her groups.
			jsonPath("$.copies[0].visibleInGroups.length()") { value(0) }
			jsonPath("$.shelf[0].status") { value("READ") }
			jsonPath("$.lists[?(@.type == 'FAVORITES')].books[0].book.title") { value("Solaris") }
			jsonPath("$.lists[?(@.type == 'CUSTOM')].name") { value("Sci-fi") }
			jsonPath("$.lists[?(@.type == 'CUSTOM')].description") { value("Space") }
			jsonPath("$.reviews[0].stars") { value(4.0) }
			jsonPath("$.reviews[0].content") { value("Great") }
			// Agata's loans, groups and friends are hers – they don't come over.
			jsonPath("$.groups.length()") { value(0) }
			jsonPath("$.profile.name") { value("Zosia") }
		}
		assertEquals(1, jdbc.queryForObject("select count(*) from books", Int::class.java))
	}

	@Test
	fun `importing the same file again changes nothing`() {
		val file = export(agata)
		importFile(agata, file).andExpect {
			jsonPath("$.added") { value(0) }
			// The copy, the status, the Sci-fi list and its book, the Favorites book and the review.
			jsonPath("$.alreadyThere") { value(6) }
		}
		importFile(zosia, file).andExpect { jsonPath("$.added") { value(7) } }
		importFile(zosia, file).andExpect { jsonPath("$.added") { value(0) } }
		mockMvc.get("/me/export") { bearer(zosia) }.andExpect {
			jsonPath("$.copies.length()") { value(1) }
			jsonPath("$.lists.length()") { value(2) }
		}
	}

	@Test
	fun `a list with the same name gets the missing books, and a copy goes to the groups named in the file`() {
		importFile(
			agata,
			exportFile(
				copies = """[{"book": ${dune()}, "visibleInGroups": ["czytelnia", "Some other group"]}]""",
				lists = """[{"name": "SCI-FI", "type": "CUSTOM", "books": [{"book": ${dune()}, "position": 1}]}]""",
			),
		).andExpect {
			jsonPath("$.copiesAdded") { value(1) }
			jsonPath("$.listsCreated") { value(0) }
			jsonPath("$.listBooksAdded") { value(1) }
		}

		mockMvc.get("/me/export") { bearer(agata) }.andExpect {
			jsonPath("$.lists.length()") { value(2) }
			jsonPath("$.lists[?(@.name == 'Sci-fi')].books.length()") { value(2) }
			// Dune wasn't in the catalog, so it was added as typed in by hand.
			jsonPath("$.copies[1].book.title") { value("Dune") }
			jsonPath("$.copies[1].visibleInGroups[0]") { value("Czytelnia") }
		}
	}

	@Test
	fun `the account keeps what is newer than the file`() {
		importFile(
			agata,
			exportFile(
				shelf = """[{"book": ${solarisJson()}, "status": "TO_READ", "changedAt": "2020-01-01T00:00:00Z"}]""",
				reviews = """[{"book": ${solarisJson()}, "stars": 1, "content": "Meh", "updatedAt": "2020-01-01T00:00:00Z"}]""",
			),
		).andExpect {
			jsonPath("$.added") { value(0) }
			jsonPath("$.alreadyThere") { value(2) }
		}
		importFile(
			agata,
			exportFile(shelf = """[{"book": ${solarisJson()}, "status": "READING", "changedAt": "2999-01-01T00:00:00Z"}]"""),
		).andExpect { jsonPath("$.shelfChanged") { value(1) } }

		mockMvc.get("/me/export") { bearer(agata) }.andExpect {
			jsonPath("$.shelf[0].status") { value("READING") }
			jsonPath("$.reviews[0].content") { value("Great") }
		}
	}

	@Test
	fun `a comment without stars goes out and comes back without stars`() {
		val dune = Regex(""""book":\{"id":"([^"]+)""").find(
			post(agata, "/me/copies", """{"isbn": "9788381884850", "title": "Dune", "authors": "Frank Herbert"}""")
				.andReturn().response.contentAsString,
		)!!.groupValues[1]
		put(agata, "/books/$dune/review/comment", """{"content": "Only words, no stars"}""")

		val file = export(agata)
		mockMvc.get("/me/export") { bearer(agata) }.andExpect {
			jsonPath("$.reviews[?(@.book.title == 'Dune')].stars") { value(null as Any?) }
			jsonPath("$.reviews[?(@.book.title == 'Dune')].content") { value("Only words, no stars") }
		}

		importFile(zosia, file).andExpect { jsonPath("$.reviewsSaved") { value(2) } }
		mockMvc.get("/me/export") { bearer(zosia) }.andExpect {
			jsonPath("$.reviews[?(@.book.title == 'Dune')].stars") { value(null as Any?) }
			jsonPath("$.reviews[?(@.book.title == 'Dune')].content") { value("Only words, no stars") }
		}
		// Neither stars nor words – nothing to import.
		importFile(zosia, exportFile(reviews = """[{"book": ${solarisJson()}}]""")).andExpect { jsonPath("$.skipped") { value(1) } }
	}

	@Test
	fun `entries that can't be used are skipped, the rest is imported`() {
		importFile(
			zosia,
			exportFile(
				copies = """[
					{"book": {"title": "  "}},
					{"book": {"title": "Broken", "isbn": "123"}},
					{"book": ${dune()}}
				]""",
				reviews = """[
					{"book": ${solarisJson()}, "stars": 5, "content": "Hidden by an admin", "hidden": true},
					{"book": ${solarisJson()}, "stars": 9}
				]""",
				lists = """[{"name": "${"a".repeat(31)}", "type": "CUSTOM", "books": [{"book": ${dune()}}]}]""",
			),
		).andExpect {
			status { isOk() }
			jsonPath("$.copiesAdded") { value(1) }
			jsonPath("$.reviewsSaved") { value(0) }
			// 2 copies, 2 reviews, the list and its book.
			jsonPath("$.skipped") { value(6) }
		}
	}

	@Test
	fun `a file that isn't from Export data is refused, and nothing changes`() {
		importFile(zosia, "not json at all").andExpect {
			status { isBadRequest() }
			jsonPath("$.code") { value("INVALID_IMPORT_FILE") }
		}
		importFile(zosia, """{"copies": []}""").andExpect { jsonPath("$.code") { value("INVALID_IMPORT_FILE") } }
		importFile(zosia, """{"format": "bookworms-export", "version": 1, "copies": [{"availability": "AVAILABLE"}]}""")
			.andExpect { jsonPath("$.code") { value("INVALID_IMPORT_FILE") } }
		importFile(zosia, """{"format": "bookworms-export", "version": 2}""").andExpect {
			status { isBadRequest() }
			jsonPath("$.code") { value("UNSUPPORTED_VERSION") }
		}
		mockMvc.get("/me/export") { bearer(zosia) }.andExpect { jsonPath("$.copies.length()") { value(0) } }
	}

	private fun dune() = """{"title": "Dune", "authors": "Frank Herbert", "isbn": "9788381884850"}"""

	private fun solarisJson() = """{"id": "$solaris", "title": "Solaris", "authors": "Stanisław Lem", "isbn": "9788308049461"}"""

	private fun exportFile(copies: String = "[]", shelf: String = "[]", lists: String = "[]", reviews: String = "[]") =
		"""{"format": "bookworms-export", "version": 1, "copies": $copies, "shelf": $shelf, "lists": $lists, "reviews": $reviews}"""

	private fun export(token: String): String =
		mockMvc.get("/me/export") { bearer(token) }.andReturn().response.getContentAsString(Charsets.UTF_8)

	private fun importFile(token: String, content: String) =
		mockMvc.multipart("/me/import") {
			file(file(content))
			bearer(token)
		}

	private fun file(content: String) =
		MockMultipartFile("file", "bookworms-export.json", "application/json", content.toByteArray(Charsets.UTF_8))

	private fun post(token: String, url: String, body: String? = null) =
		mockMvc.post(url) {
			bearer(token)
			if (body != null) json(body)
		}.andExpect { status { is2xxSuccessful() } }

	private fun put(token: String, url: String, body: String? = null) =
		mockMvc.put(url) {
			bearer(token)
			if (body != null) json(body)
		}.andExpect { status { is2xxSuccessful() } }

	private fun field(result: ResultActionsDsl, name: String): String =
		Regex(""""$name":"([^"]+)"""").find(result.andReturn().response.contentAsString)!!.groupValues[1]

	private fun registerAndLogIn(name: String, email: String): String {
		mockMvc.post("/auth/register") {
			json("""{"name": "$name", "username": "${email.substringBefore('@')}", "email": "$email", "password": "secret-password"}""")
		}.andExpect { status { isCreated() } }
		val body = mockMvc.post("/auth/login") {
			json("""{"email": "$email", "password": "secret-password"}""")
		}.andReturn().response.contentAsString
		return Regex(""""token":"([^"]+)"""").find(body)!!.groupValues[1]
	}

	private fun MockHttpServletRequestDsl.json(body: String) {
		contentType = MediaType.APPLICATION_JSON
		content = body
	}

	private fun MockHttpServletRequestDsl.bearer(token: String) {
		header("Authorization", "Bearer $token")
	}
}
