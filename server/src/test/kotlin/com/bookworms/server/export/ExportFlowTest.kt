package com.bookworms.server.export

import com.bookworms.server.TestcontainersConfiguration
import org.hamcrest.Matchers.endsWith
import org.hamcrest.Matchers.matchesPattern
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
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Export data on Profile. Agata owns Solaris, has it on her shelves, a list and Favorites, rated it
// and lent it to Marek. They're friends and in one group. Marek owns Dune, which isn't Agata's business.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class ExportFlowTest(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jdbc: JdbcTemplate,
) {

	private lateinit var agata: String
	private lateinit var marek: String
	private lateinit var solarisCopy: String

	@BeforeEach
	fun prepare() {
		cleanDatabase()
		agata = registerAndLogIn("Agata", "agata@example.com")
		marek = registerAndLogIn("Marek", "marek@example.com")

		val code = field(post(agata, "/groups", """{"name": "Czytelnia"}"""), "inviteCode")
		post(marek, "/groups/join", """{"code": "$code"}""")

		// Added after Marek joined, so it's visible in the group.
		val copy = post(agata, "/me/copies", """{"isbn": "9788308049461", "title": "Solaris", "authors": "Stanisław Lem"}""")
		solarisCopy = field(copy, "id")
		val solaris = Regex(""""book":\{"id":"([^"]+)"""").find(copy.andReturn().response.contentAsString)!!.groupValues[1]
		post(marek, "/me/copies", """{"isbn": "9788381884850", "title": "Dune", "authors": "Frank Herbert"}""")

		put(agata, "/me/shelf/$solaris/status", """{"status": "READ"}""")
		put(agata, "/me/shelf/$solaris/favorite")
		// A comma in the name and a formula in the review – both must stay plain text in the CSV.
		val list = field(post(agata, "/me/lists", """{"name": "Lem, and more"}"""), "id")
		put(agata, "/me/lists/$list/books/$solaris")
		put(agata, "/books/$solaris/review", """{"rating": 4, "content": "=1+1, great"}""")

		val request = field(post(marek, "/copies/$solarisCopy/requests"), "id")
		post(agata, "/requests/$request/accept")

		post(agata, "/friends/requests", """{"userId": "${field(mockMvc.get("/me") { bearer(marek) }, "id")}"}""")
		val friendRequest = field(mockMvc.get("/friends/requests") { bearer(marek) }, "id")
		post(marek, "/friends/requests/$friendRequest/accept")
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
	fun `export needs logging in`() {
		mockMvc.get("/me/export").andExpect { status { isUnauthorized() } }
	}

	@Test
	fun `JSON has everything that is the user's, as a file to save`() {
		val body = mockMvc.get("/me/export?format=json") { bearer(agata) }.andExpect {
			status { isOk() }
			content { contentTypeCompatibleWith(MediaType.APPLICATION_JSON) }
			header { string("Content-Disposition", matchesPattern("""attachment; filename="bookworms-export-\d{4}-\d{2}-\d{2}\.json"""")) }
			jsonPath("$.format") { value("bookworms-export") }
			jsonPath("$.version") { value(1) }
			jsonPath("$.exportedAt") { exists() }
			jsonPath("$.profile.name") { value("Agata") }
			jsonPath("$.profile.username") { value("agata") }
			jsonPath("$.profile.email") { value("agata@example.com") }

			jsonPath("$.copies.length()") { value(1) }
			jsonPath("$.copies[0].book.title") { value("Solaris") }
			jsonPath("$.copies[0].book.isbn") { value("9788308049461") }
			jsonPath("$.copies[0].availability") { value("AVAILABLE") }
			jsonPath("$.copies[0].visibleInGroups[0]") { value("Czytelnia") }

			jsonPath("$.shelf[0].status") { value("READ") }
			jsonPath("$.lists.length()") { value(2) }
			jsonPath("$.lists[?(@.type == 'FAVORITES')].books[0].book.title") { value("Solaris") }
			jsonPath("$.lists[?(@.type == 'CUSTOM')].name") { value("Lem, and more") }
			jsonPath("$.reviews[0].stars") { value(4.0) }
			jsonPath("$.reviews[0].content") { value("=1+1, great") }

			jsonPath("$.loans.length()") { value(1) }
			jsonPath("$.loans[0].role") { value("LENDER") }
			jsonPath("$.loans[0].otherPerson") { value("Marek") }
			jsonPath("$.loans[0].status") { value("BORROWED") }
			jsonPath("$.borrowRequests.length()") { value(0) }

			jsonPath("$.groups[0].name") { value("Czytelnia") }
			jsonPath("$.groups[0].role") { value("ADMIN") }
			jsonPath("$.friends[0].username") { value("marek") }
		}.andReturn().response.contentAsString

		// Nothing secret, and nothing of other people beyond their names.
		assertFalse(body.contains("password", ignoreCase = true))
		assertFalse(body.contains("inviteCode"))
		assertFalse(body.contains("marek@example.com"))
		assertFalse(body.contains("Dune"))
	}

	@Test
	fun `the borrower sees the same loan from their side`() {
		mockMvc.get("/me/export") { bearer(marek) }.andExpect {
			status { isOk() }
			jsonPath("$.copies[0].book.title") { value("Dune") }
			jsonPath("$.loans[0].role") { value("BORROWER") }
			jsonPath("$.loans[0].otherPerson") { value("Agata") }
			jsonPath("$.borrowRequests[0].book.title") { value("Solaris") }
			jsonPath("$.borrowRequests[0].owner") { value("Agata") }
			jsonPath("$.borrowRequests[0].status") { value("ACCEPTED") }
			jsonPath("$.groups[0].role") { value("MEMBER") }
			jsonPath("$.reviews.length()") { value(0) }
		}
	}

	@Test
	fun `a removed copy isn't in the file`() {
		// The loan has to end first – a lent copy can't be removed.
		val loan = Regex(""""id":"([^"]+)"""").find(
			mockMvc.get("/me/lent") { bearer(agata) }.andReturn().response.contentAsString,
		)!!.groupValues[1]
		post(agata, "/borrowings/$loan/return")
		mockMvc.delete("/copies/$solarisCopy") { bearer(agata) }.andExpect { status { is2xxSuccessful() } }

		mockMvc.get("/me/export") { bearer(agata) }.andExpect {
			jsonPath("$.copies.length()") { value(0) }
			// The loan is history – it stays, now returned.
			jsonPath("$.loans[0].status") { value("RETURNED") }
			jsonPath("$.loans[0].returnedAt") { exists() }
		}
	}

	@Test
	fun `CSV is one row per book, safe to open in a spreadsheet`() {
		val response = mockMvc.get("/me/export?format=csv") { bearer(agata) }.andExpect {
			status { isOk() }
			content { contentTypeCompatibleWith("text/csv") }
			header { string("Content-Disposition", endsWith(""".csv"""")) }
		}.andReturn().response
		val csv = response.contentAsByteArray.toString(Charsets.UTF_8)

		assertTrue(csv.startsWith("﻿"), "starts with the BOM, for Excel")
		val lines = csv.removePrefix("﻿").split("\r\n").filter { it.isNotEmpty() }
		assertEquals(ExportService.CSV_HEADER.joinToString(","), lines[0])
		assertEquals(2, lines.size, "a header and Solaris – not Marek's Dune")
		val solaris = lines[1]
		assertTrue(solaris.startsWith("Solaris,Stanisław Lem,9788308049461,"), solaris)
		assertTrue(solaris.contains(",READ,yes,4,"), solaris)
		// The formula gets an apostrophe; fields with commas get quotes.
		assertTrue(solaris.contains(""""'=1+1, great""""), solaris)
		assertTrue(solaris.contains(""","Lem, and more","""), solaris)
		assertTrue(solaris.contains(",1,AVAILABLE,"), solaris)
	}

	@Test
	fun `an unknown format is refused`() {
		mockMvc.get("/me/export?format=xml") { bearer(agata) }.andExpect {
			status { isBadRequest() }
			jsonPath("$.code") { value("UNKNOWN_FORMAT") }
		}
	}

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

	// The first such field in the answer.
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
