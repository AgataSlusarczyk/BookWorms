package com.bookworms.server.export

import com.bookworms.server.common.ApiException
import com.bookworms.server.common.userId
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.time.ZoneOffset

// Export data on Profile. The answer is a file to save: "bookworms-export-2026-12-08.json" or ".csv".
@RestController
class ExportController(
	private val exportService: ExportService,
) {

	// format = json (everything, for a backup or another app) or csv (the user's books as a table).
	@GetMapping("/me/export")
	fun export(
		@AuthenticationPrincipal jwt: Jwt,
		@RequestParam(defaultValue = "json") format: String,
	): ResponseEntity<*> =
		when (format.lowercase()) {
			"json" -> file("json", MediaType.APPLICATION_JSON).body(exportService.export(jwt.userId()))
			"csv" -> file("csv", CSV).body(exportService.exportCsv(jwt.userId()).toByteArray(Charsets.UTF_8))
			else -> throw ApiException(HttpStatus.BAD_REQUEST, "UNKNOWN_FORMAT", "Format must be json or csv")
		}

	private fun file(extension: String, type: MediaType): ResponseEntity.BodyBuilder {
		val name = "bookworms-export-${LocalDate.now(ZoneOffset.UTC)}.$extension"
		return ResponseEntity.ok()
			.contentType(type)
			.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
	}

	private companion object {
		val CSV = MediaType("text", "csv", Charsets.UTF_8)
	}
}
