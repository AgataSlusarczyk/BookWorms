package com.bookworms.server.export

// Writes CSV the way RFC 4180 says, in a form Excel, Google Sheets and Numbers all open well.
object Csv {

	// Without it Excel reads the file as the old Windows code page and Polish letters break.
	const val BOM = "﻿"

	// Commas, quotes and new lines inside a field don't break the table. Lines end with \r\n, as the RFC says.
	fun write(header: List<String>, rows: List<List<String?>>): String =
		buildString {
			append(BOM)
			for (row in listOf(header) + rows) {
				row.joinTo(this, ",") { cell(it) }
				append("\r\n")
			}
		}

	fun cell(value: String?): String {
		if (value.isNullOrEmpty()) return ""
		// Titles and notes are typed by users. A spreadsheet would run "=HYPERLINK(…)" as a formula,
		// so such a field starts with an apostrophe and stays plain text (OWASP's advice for CSV injection).
		val safe = if (value.first() in FORMULA_STARTS) "'$value" else value
		return if (safe.any { it in NEEDS_QUOTES }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
	}

	private const val FORMULA_STARTS = "=+-@\t\r"
	private const val NEEDS_QUOTES = ",\"\r\n"
}
