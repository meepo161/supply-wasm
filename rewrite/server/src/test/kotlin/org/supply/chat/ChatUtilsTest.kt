package org.supply.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockMultipartFile
import org.supply.chat.internal.ChatBlobStorage
import org.supply.chat.internal.ChatParsing
import org.supply.platform.error.AppException
import org.supply.platform.error.ValidationException
import java.nio.file.Files

class ChatUtilsTest {

    @Test
    fun `extracts lowercase unique mentions`() {
        val mentions = ChatParsing.extractMentionLogins("Привет @Ivan.Petrov и @ivan.petrov, проверь @QA_user!")
        assertEquals(setOf("ivan.petrov", "qa_user"), mentions)
    }

    @Test
    fun `builds canonical direct and saved keys`() {
        assertEquals("direct:2:9", ChatParsing.directKey(9, 2))
        assertEquals("direct:2:9", ChatParsing.directKey(2, 9))
        assertEquals("saved:42", ChatParsing.savedKey(42))
    }

    @Test
    fun `rejects empty and executable attachments`() {
        val tmpDir = Files.createTempDirectory("chat-blob-test").toFile()
        try {
            val storage = ChatBlobStorage(tmpDir.absolutePath)
            val emptyFile = MockMultipartFile("files", "empty.txt", "text/plain", ByteArray(0))
            assertThrows(ValidationException::class.java) { storage.store(emptyFile) }

            val exeFile = MockMultipartFile("files", "virus.exe", "application/octet-stream", "MZ".toByteArray())
            val ex = assertThrows(AppException::class.java) { storage.store(exeFile) }
            assertEquals(415, ex.status.value())

            val okFile = MockMultipartFile("files", "note.txt", "text/plain", "Привет".toByteArray())
            val stored = storage.store(okFile)
            assertEquals("note.txt", stored.fileName)
            assertEquals(64, stored.sha256.length)
            assertTrue(stored.sizeBytes > 0)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun `builds snippet around search query`() {
        val text = "А".repeat(60) + " важный счёт №123 " + "Б".repeat(60)
        val snippet = ChatParsing.buildSnippet(text, "счёт", maxLen = 100)
        assertTrue(snippet.contains("счёт"))
        assertTrue(snippet.startsWith("…"))
    }
}
