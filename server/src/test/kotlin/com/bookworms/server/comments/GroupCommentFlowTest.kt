package com.bookworms.server.comments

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
import java.util.UUID

// Group discussions on Book details. Agata makes "Czytelnia" and Marek joins it in every test.
// Zosia is never in it.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class GroupCommentFlowTest(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jdbc: JdbcTemplate,
	@Autowired private val bookRepository: BookRepository,
) {

	private lateinit var agata: String
	private lateinit var marek: String
	private lateinit var zosia: String
	private lateinit var group: String
	private lateinit var solaris: UUID

	@BeforeEach
	fun prepare() {
		cleanDatabase()
		solaris = bookRepository.save(Book(BookSource.MANUAL, "Solaris", "Stanisław Lem", "9788308049461")).id!!
		agata = registerAndLogIn("Agata", "agata@example.com")
		marek = registerAndLogIn("Marek", "marek@example.com")
		zosia = registerAndLogIn("Zosia", "zosia@example.com")
		val created = mockMvc.post("/groups") { bearer(agata); json("""{"name": "Czytelnia"}""") }
		group = field(created, "id")
		val code = field(created, "inviteCode")
		mockMvc.post("/groups/join") { bearer(marek); json("""{"code": "$code"}""") }.andExpect { status { isOk() } }
	}

	// The other test classes share this database, so everything this test made goes away – children first.
	@AfterEach
	fun cleanDatabase() {
		for (table in listOf("group_book_comments", "copy_group_visibility", "group_members", "groups", "books", "users")) {
			jdbc.update("delete from $table")
		}
	}

	@Test
	fun `members write several comments, the newest first, and every group of mine shows up`() {
		comment(agata, "  Slow start.  ").andExpect {
			status { isCreated() }
			jsonPath("$.content") { value("Slow start.") }
			jsonPath("$.author.name") { value("Agata") }
		}
		comment(agata, "But the ending!")
		comment(marek, "Agreed.", hasSpoilers = true)

		mockMvc.get("/books/$solaris/group-comments") { bearer(marek) }.andExpect {
			status { isOk() }
			jsonPath("$.length()") { value(1) }
			jsonPath("$[0].groupId") { value(group) }
			jsonPath("$[0].groupName") { value("Czytelnia") }
			jsonPath("$[0].comments.length()") { value(3) }
			jsonPath("$[0].comments[0].content") { value("Agreed.") }
			jsonPath("$[0].comments[0].hasSpoilers") { value(true) }
			jsonPath("$[0].comments[2].content") { value("Slow start.") }
		}
		// Zosia has no groups, so there's nothing for her.
		mockMvc.get("/books/$solaris/group-comments") { bearer(zosia) }.andExpect {
			status { isOk() }
			jsonPath("$.length()") { value(0) }
		}
	}

	@Test
	fun `replies go under the comment, and an answer to a reply goes there too`() {
		val first = field(comment(agata, "Who finished it?"), "id")
		val reply = field(comment(marek, "Me!", parentId = first), "id")
		comment(agata, "And?", parentId = reply).andExpect { status { isCreated() } }

		mockMvc.get("/books/$solaris/group-comments") { bearer(agata) }.andExpect {
			jsonPath("$[0].comments.length()") { value(1) }
			jsonPath("$[0].comments[0].replies.length()") { value(2) }
			// Replies: the oldest first, like a conversation.
			jsonPath("$[0].comments[0].replies[0].content") { value("Me!") }
			jsonPath("$[0].comments[0].replies[1].content") { value("And?") }
		}
	}

	@Test
	fun `someone outside the group, or a reply to a comment that isn't there, gets 404`() {
		comment(zosia, "Hi!").andExpect {
			status { isNotFound() }
			jsonPath("$.code") { value("GROUP_NOT_FOUND") }
		}
		comment(agata, "Hi!", parentId = UUID.randomUUID().toString()).andExpect {
			status { isNotFound() }
			jsonPath("$.code") { value("COMMENT_NOT_FOUND") }
		}
		mockMvc.post("/groups/$group/books/${UUID.randomUUID()}/comments") {
			bearer(agata)
			json("""{"content": "Hi!"}""")
		}.andExpect { jsonPath("$.code") { value("BOOK_NOT_FOUND") } }
	}

	@Test
	fun `an empty comment returns 400, and reading needs logging in`() {
		comment(agata, "   ").andExpect { status { isBadRequest() } }
		mockMvc.get("/books/$solaris/group-comments").andExpect { status { isUnauthorized() } }
	}

	private fun comment(token: String, content: String, hasSpoilers: Boolean = false, parentId: String? = null) =
		mockMvc.post("/groups/$group/books/$solaris/comments") {
			bearer(token)
			val parent = parentId?.let { """, "parentId": "$it"""" }.orEmpty()
			json("""{"content": "$content", "hasSpoilers": $hasSpoilers$parent}""")
		}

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
