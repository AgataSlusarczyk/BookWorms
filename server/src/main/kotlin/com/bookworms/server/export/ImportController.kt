package com.bookworms.server.export

import com.bookworms.server.common.userId
import com.bookworms.server.export.dto.ImportResult
import org.springframework.http.MediaType
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

// Import data on Profile: a JSON file from Export data, sent back to add its books, shelves, lists and ratings.
@RestController
class ImportController(
	private val importService: ImportService,
) {

	// The file as a form ("multipart/form-data"), in the part called "file" – like a profile photo, up to 5 MB.
	// 400 INVALID_IMPORT_FILE when it isn't an export file, UNSUPPORTED_VERSION when it's from a newer app.
	@PostMapping("/me/import", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
	fun import(@AuthenticationPrincipal jwt: Jwt, @RequestPart("file") file: MultipartFile): ImportResult =
		file.inputStream.use { importService.import(jwt.userId(), it) }
}
