package com.bookworms.server.export

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class CsvTest {

	@Test
	fun `plain text stays as it is`() {
		assertEquals("Solaris", Csv.cell("Solaris"))
		assertEquals("Stanisław Lem", Csv.cell("Stanisław Lem"))
		assertEquals("", Csv.cell(null))
		assertEquals("", Csv.cell(""))
	}

	@Test
	fun `commas, quotes and new lines are put in quotes`() {
		assertEquals("\"Pratchett, Gaiman\"", Csv.cell("Pratchett, Gaiman"))
		assertEquals("\"The \"\"Best\"\" one\"", Csv.cell("The \"Best\" one"))
		assertEquals("\"two\nlines\"", Csv.cell("two\nlines"))
	}

	@Test
	fun `what a spreadsheet would run as a formula becomes text`() {
		assertEquals("'=HYPERLINK(1)", Csv.cell("=HYPERLINK(1)"))
		assertEquals("'+1", Csv.cell("+1"))
		assertEquals("'-1", Csv.cell("-1"))
		assertEquals("'@SUM(A1)", Csv.cell("@SUM(A1)"))
		assertEquals("\"'=1+1, great\"", Csv.cell("=1+1, great"))
	}

	@Test
	fun `a file starts with the BOM and its lines end with CRLF`() {
		assertEquals("﻿a,b\r\n1,\r\n", Csv.write(listOf("a", "b"), listOf(listOf("1", null))))
	}
}
