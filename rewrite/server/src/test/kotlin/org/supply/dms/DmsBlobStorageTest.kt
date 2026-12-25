package org.supply.dms

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.http.HttpStatus
import org.supply.dms.internal.DmsBlobStorage
import org.supply.dms.internal.LocalFsDmsBlobStorage
import org.supply.platform.error.AppException
import org.supply.platform.error.ValidationException
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Path

class DmsBlobStorageTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `store read and delete roundtrip computes sha256 and size`() {
        val storage = LocalFsDmsBlobStorage(tempDir.toString())
        val payload = "Техническое задание v1".toByteArray(StandardCharsets.UTF_8)

        val stored = storage.store("dms/test-blob-1", ByteArrayInputStream(payload))

        assertEquals(payload.size.toLong(), stored.sizeBytes)
        assertEquals(DmsBlobStorage.computeSha256(payload), stored.sha256)
        assertArrayEquals(payload, storage.read("dms/test-blob-1"))

        storage.deleteQuietly("dms/test-blob-1")
        assertThrows(java.nio.file.NoSuchFileException::class.java) {
            storage.read("dms/test-blob-1")
        }
    }

    @Test
    fun `store rejects empty file and oversize file`() {
        val storage = LocalFsDmsBlobStorage(tempDir.toString())

        assertThrows(ValidationException::class.java) {
            storage.store("dms/empty", ByteArrayInputStream(ByteArray(0)))
        }

        val ex = assertThrows(AppException::class.java) {
            storage.store("dms/too-big", ByteArrayInputStream(ByteArray(1024)), maxBytes = 100)
        }
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, ex.status)
    }

    @Test
    fun `store rejects path traversal keys`() {
        val storage = LocalFsDmsBlobStorage(tempDir.toString())
        assertThrows(ValidationException::class.java) {
            storage.store("../escape", ByteArrayInputStream("x".toByteArray()))
        }
        assertThrows(ValidationException::class.java) {
            storage.store("/abs/path", ByteArrayInputStream("x".toByteArray()))
        }
    }

    @Test
    fun `validateFileName strips directories and rejects blanks`() {
        assertEquals("spec.pdf", DmsBlobStorage.validateFileName("C:\\tmp\\dir\\spec.pdf"))
        assertEquals("drawing.png", DmsBlobStorage.validateFileName("/var/data/drawing.png"))
        assertThrows(ValidationException::class.java) { DmsBlobStorage.validateFileName("   ") }
        assertThrows(ValidationException::class.java) { DmsBlobStorage.validateFileName("..") }
    }

    @Test
    fun `normalizeMimeType rejects executable extensions and mime types`() {
        assertEquals("application/pdf", DmsBlobStorage.normalizeMimeType("doc.pdf", "application/pdf; charset=utf-8"))
        assertEquals("application/octet-stream", DmsBlobStorage.normalizeMimeType("doc.bin", null))

        val extEx = assertThrows(AppException::class.java) {
            DmsBlobStorage.normalizeMimeType("payload.exe", "application/octet-stream")
        }
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, extEx.status)

        val mimeEx = assertThrows(AppException::class.java) {
            DmsBlobStorage.normalizeMimeType("script.txt", "application/x-sh")
        }
        assertEquals(HttpStatus.UNSUPPORTED_MEDIA_TYPE, mimeEx.status)
    }
}
