package com.bookworms.server.stats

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
import org.springframework.test.web.servlet.MockHttpServletRequestDsl
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.time.LocalDate
import java.time.ZoneOffset

// The Statistics screen. Agata, Marek and Ola are in one group, so they can borrow each other's books.
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class StatsFlowTest(
	@Autowired private val mockMvc: MockMvc,
	@Autowired private val jdbc: JdbcTemplate,
) {

	private lateinit var agata: String
	private lateinit var marek: String
	private lateinit var ola: String

	@BeforeEach
	fun prepare() {
		cleanDatabase()
		agata = registerAndLogIn("Agata", "agata@example.com")
		marek = registerAndLogIn("Marek", "marek@example.com")
		ola = registerAndLogIn("Ola", "ola@example.com")
		val created = mockMvc.post("/groups") { bearer(agata); json("""{"name": "Czytelnia"}""") }
		val code = Regex(""""inviteCode":"([^"]+)"""").find(created.andReturn().response.contentAsString)!!.groupValues[1]
		for (token in listOf(marek, ola)) {
			mockMvc.post("/groups/join") { bearer(token); json("""{"code": "$code"}""") }.andExpect { status { isOk() } }
		}
	}

	// The other test classes share this database, so everything this test made goes away – children first.
	@AfterEach
	fun cleanDatabase() {
		for (table in listOf(
			"notifications", "availability_watchers", "borrowings", "borrow_requests", "copy_group_visibility", "book_copies",
			"group_members", "groups", "book_list_items", "book_lists", "user_book_status", "books", "users",
		)) {
			jdbc.update("delete from $table")
		}
	}

	@Test
	fun `someone new has only zeros, and this year is there anyway`() {
		mockMvc.get("/me/stats") { bearer(agata) }.andExpect {
			status { isOk() }
			jsonPath("$.reading.years.length()") { value(1) }
			jsonPath("$.reading.years[0].year") { value(LocalDate.now(ZoneOffset.UTC).year) }
			jsonPath("$.reading.years[0].total") { value(0) }
			jsonPath("$.reading.years[0].months.length()") { value(12) }
			jsonPath("$.reading.favoriteAuthor") { doesNotExist() }
			jsonPath("$.lending.lentTimes") { value(0) }
			jsonPath("$.lending.onTimePercent") { doesNotExist() }
			jsonPath("$.lending.mostBorrowed.length()") { value(0) }
			jsonPath("$.library.owned") { value(0) }
		}
	}

	@Test
	fun `read books go to the month they were marked in, and the author read most wins`() {
		val solaris = bookId(addCopy(agata, "Solaris", "Stanisław Lem"))
		val eden = bookId(addCopy(agata, "Eden", "Stanisław Lem"))
		val ubik = bookId(addCopy(agata, "Ubik", "Philip K. Dick"))
		addCopy(agata, "Dune", "Frank Herbert")
		for (book in listOf(solaris, eden, ubik)) setStatus(book, "READ")
		// Solaris was read in March 2024, Eden in March 2024 too, but late in the evening in Warsaw.
		jdbc.update("update user_book_status set updated_at = '2024-03-10T12:00:00Z' where book_id = ?::uuid", solaris)
		jdbc.update("update user_book_status set updated_at = '2024-02-29T23:30:00Z' where book_id = ?::uuid", eden)
		mockMvc.put("/me/shelf/$ubik/favorite") { bearer(agata) }.andExpect { status { isOk() } }

		// Every year from 2024 to this one, also the ones with nothing read – 2024 is the last.
		val thisYear = LocalDate.now(ZoneOffset.UTC).year
		val first2024 = thisYear - 2024
		mockMvc.get("/me/stats?zone=Europe/Warsaw") { bearer(agata) }.andExpect {
			status { isOk() }
			jsonPath("$.year") { doesNotExist() }
			jsonPath("$.reading.years.length()") { value(first2024 + 1) }
			jsonPath("$.reading.years[0].year") { value(thisYear) }
			jsonPath("$.reading.years[$first2024].year") { value(2024) }
			jsonPath("$.reading.years[$first2024].total") { value(2) }
			jsonPath("$.reading.years[$first2024].months[1]") { value(0) }
			jsonPath("$.reading.years[$first2024].months[2]") { value(2) }
			jsonPath("$.reading.years[$first2024].averagePerMonth") { value(0.2) }
			jsonPath("$.reading.years[0].total") { value(1) }
			jsonPath("$.reading.favorites") { value(1) }
			jsonPath("$.reading.favoriteAuthor.name") { value("Stanisław Lem") }
			jsonPath("$.reading.favoriteAuthor.books") { value(2) }
			jsonPath("$.library.owned") { value(4) }
			jsonPath("$.library.ownedRead") { value(3) }
			jsonPath("$.library.added") { doesNotExist() }
		}
		// In UTC, Eden was still February.
		mockMvc.get("/me/stats") { bearer(agata) }.andExpect {
			jsonPath("$.reading.years[$first2024].months[1]") { value(1) }
		}
	}

	@Test
	fun `a year narrows down the author, the loans and the added books, but not what's true right now`() {
		val solaris = addCopy(agata, "Solaris", "Stanisław Lem")
		val ubik = addCopy(agata, "Ubik", "Philip K. Dick")
		setStatus(bookId(solaris), "READ")
		setStatus(bookId(ubik), "READ")
		setStatus(bookId(addCopy(agata, "Dune", "Frank Herbert")), "READING")
		// Solaris was added, read and lent to Marek in 2025; Ubik is all this year.
		jdbc.update("update book_copies set created_at = '2025-05-01T12:00:00Z' where id = ?::uuid", solaris)
		jdbc.update("update user_book_status set updated_at = '2025-05-02T12:00:00Z' where book_id = ?::uuid", bookId(solaris))
		lendAndReturn(solaris, marek, agata)
		jdbc.update("update borrowings set created_at = '2025-06-01T12:00:00Z'")
		lend(ubik, ola, agata)

		mockMvc.get("/me/stats?year=2025") { bearer(agata) }.andExpect {
			status { isOk() }
			jsonPath("$.year") { value(2025) }
			jsonPath("$.reading.favoriteAuthor.name") { value("Stanisław Lem") }
			jsonPath("$.reading.reading") { value(1) }
			jsonPath("$.lending.lentTimes") { value(1) }
			jsonPath("$.lending.lentTo[0].person.name") { value("Marek") }
			jsonPath("$.lending.mostBorrowed[0].title") { value("Solaris") }
			// Ubik is with Ola right now, whatever year is shown.
			jsonPath("$.lending.lentNow") { value(1) }
			jsonPath("$.library.added") { value(1) }
			jsonPath("$.library.owned") { value(3) }
		}
		val thisYear = LocalDate.now(ZoneOffset.UTC).year
		mockMvc.get("/me/stats?year=$thisYear") { bearer(agata) }.andExpect {
			jsonPath("$.reading.favoriteAuthor.name") { value("Philip K. Dick") }
			jsonPath("$.lending.lentTimes") { value(1) }
			jsonPath("$.lending.lentTo[0].person.name") { value("Ola") }
			jsonPath("$.library.added") { value(2) }
		}
		// A year with nothing in it: zeros, no author.
		mockMvc.get("/me/stats?year=2020") { bearer(agata) }.andExpect {
			jsonPath("$.reading.favoriteAuthor") { doesNotExist() }
			jsonPath("$.lending.lentTimes") { value(0) }
			jsonPath("$.library.added") { value(0) }
		}
	}

	@Test
	fun `loans are counted on both sides, with the people and the books lent most`() {
		val solaris = addCopy(agata, "Solaris", "Stanisław Lem")
		val eden = addCopy(agata, "Eden", "Stanisław Lem")
		val ubik = addCopy(marek, "Ubik", "Philip K. Dick")

		lendAndReturn(solaris, marek, agata)
		lendAndReturn(solaris, marek, agata)
		lendAndReturn(solaris, ola, agata)
		lend(eden, marek, agata)
		// Agata gives Ubik back late once, then on time.
		lendAndReturn(ubik, agata, marek, late = true)
		lendAndReturn(ubik, agata, marek)

		mockMvc.get("/me/stats") { bearer(agata) }.andExpect {
			status { isOk() }
			jsonPath("$.lending.lentTimes") { value(4) }
			jsonPath("$.lending.borrowedTimes") { value(2) }
			jsonPath("$.lending.lentNow") { value(1) }
			jsonPath("$.lending.onTimePercent") { value(50) }
			jsonPath("$.lending.lentTo[0].person.name") { value("Marek") }
			jsonPath("$.lending.lentTo[0].count") { value(3) }
			jsonPath("$.lending.lentTo[1].person.name") { value("Ola") }
			jsonPath("$.lending.borrowedFrom[0].person.name") { value("Marek") }
			jsonPath("$.lending.borrowedFrom[0].count") { value(2) }
			jsonPath("$.lending.mostBorrowed[0].title") { value("Solaris") }
			jsonPath("$.lending.mostBorrowed[0].count") { value(3) }
			jsonPath("$.lending.mostBorrowed[1].title") { value("Eden") }
		}
		// Marek's side: he lent Ubik twice, borrowed three times and gave back two books, both on time.
		mockMvc.get("/me/stats") { bearer(marek) }.andExpect {
			jsonPath("$.lending.lentTimes") { value(2) }
			jsonPath("$.lending.borrowedTimes") { value(3) }
			jsonPath("$.lending.onTimePercent") { value(100) }
		}
	}

	@Test
	fun `statistics need logging in, and a wrong time zone returns 400`() {
		mockMvc.get("/me/stats").andExpect { status { isUnauthorized() } }
		mockMvc.get("/me/stats?zone=Nowhere/Town") { bearer(agata) }.andExpect {
			status { isBadRequest() }
			jsonPath("$.code") { value("INVALID_ZONE") }
		}
	}

	private fun lend(copyId: String, borrower: String, owner: String): String {
		val requestId = idOf(mockMvc.post("/copies/$copyId/requests") { bearer(borrower) }.andExpect { status { isCreated() } })
		mockMvc.post("/requests/$requestId/accept") { bearer(owner) }.andExpect { status { isOk() } }
		return jdbc.queryForObject("select id::text from borrowings where request_id = ?::uuid", String::class.java, requestId)!!
	}

	private fun lendAndReturn(copyId: String, borrower: String, owner: String, late: Boolean = false) {
		val loanId = lend(copyId, borrower, owner)
		if (late) jdbc.update("update borrowings set due_date = now() - interval '1 day' where id = ?::uuid", loanId)
		mockMvc.post("/borrowings/$loanId/return") { bearer(owner) }.andExpect { status { isOk() } }
	}

	private fun addCopy(token: String, title: String, authors: String): String =
		idOf(mockMvc.post("/me/copies") { bearer(token); json("""{"title": "$title", "authors": "$authors"}""") }
			.andExpect { status { isCreated() } })

	// The catalog book behind a copy.
	private fun bookId(copyId: String): String =
		jdbc.queryForObject("select book_id::text from book_copies where id = ?::uuid", String::class.java, copyId)!!

	private fun setStatus(bookId: String, status: String) =
		mockMvc.put("/me/shelf/$bookId/status") { bearer(agata); json("""{"status": "$status"}""") }
			.andExpect { status { isOk() } }

	private fun idOf(result: ResultActionsDsl): String =
		Regex(""""id":"([^"]+)"""").find(result.andReturn().response.contentAsString)!!.groupValues[1]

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
