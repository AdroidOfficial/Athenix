package com.example.athenix_apps.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfExporterTest {

    @Test
    fun generateFileName_endsWithPdf() {
        val fileName = PdfExporter.generateFileName()
        assertTrue("File name should end with .pdf", fileName.endsWith(".pdf"))
        assertTrue("File name should start with scan_", fileName.startsWith("scan_"))
    }

    @Test
    fun sanitizeFileName_removesIllegalChars() {
        val input = "test\\file:name*?.pdf"
        val expected = "testfilename.pdf"
        val result = PdfExporter.sanitizeFileName(input)
        assertEquals(expected, result)
    }

    @Test
    fun sanitizeFileName_keepsValidChars() {
        val input = "my_document-123.pdf"
        val expected = "my_document-123.pdf"
        val result = PdfExporter.sanitizeFileName(input)
        assertEquals(expected, result)
    }

    @Test
    fun sanitizeFileName_trimsWhitespace() {
        val input = "  document.pdf  "
        val expected = "document.pdf"
        val result = PdfExporter.sanitizeFileName(input)
        assertEquals(expected, result)
    }

    @Test
    fun sanitizeFileName_removesAllIllegalChars() {
        val input = "a\\b/c:d*e?f\"g<h>i|j.pdf"
        val expected = "abcdefghij.pdf"
        val result = PdfExporter.sanitizeFileName(input)
        assertEquals(expected, result)
    }
}