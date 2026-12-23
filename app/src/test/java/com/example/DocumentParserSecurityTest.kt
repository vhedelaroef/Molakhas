package com.example

import com.example.data.parser.DocumentParser
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class DocumentParserSecurityTest {

    @Test
    fun zip_entry_path_validation_rejects_traversal_and_absolute_paths() {
        listOf(
            "../evil.xhtml",
            "OEBPS/../../etc/passwd",
            "..\\windows\\win.ini",
            "/etc/shadow",
            "C:\\Users\\admin\\secret.xml",
            "OEBPS/ch1.xhtml\u0000.png",
            ""
        ).forEach { bad ->
            assertFalse("Expected isSafeZipEntryPath=false for $bad", DocumentParser.isSafeZipEntryPath(bad))
        }

        assertEquals("META-INF/container.xml", DocumentParser.normalizeZipEntryName("META-INF/container.xml"))
        assertEquals("OEBPS/ch1.xhtml", DocumentParser.normalizeZipEntryName("./OEBPS\\ch1.xhtml"))
        assertTrue(DocumentParser.isSafeZipEntryPath("word/document.xml"))
    }

    @Test
    fun readZipEntryBounded_stops_oversized_zip_bombs_before_exhausting_memory() {
        val smallPayload = "Hello EPUB".toByteArray(Charsets.UTF_8)
        val ok = DocumentParser.readZipEntryBounded(ByteArrayInputStream(smallPayload), 1024L)
        assertNotNull(ok)
        assertArrayEquals(smallPayload, ok)

        val oversizedPayload = ByteArray(2048) { 0x41 }
        val rejected = DocumentParser.readZipEntryBounded(ByteArrayInputStream(oversizedPayload), 1024L)
        assertNull("Oversized ZIP entry exceeding byte budget must be aborted and return null", rejected)
    }
}
