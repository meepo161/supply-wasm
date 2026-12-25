package org.supply.chat.internal

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.multipart.MultipartFile
import org.supply.platform.error.AppException
import org.supply.platform.error.ValidationException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.security.MessageDigest
import java.util.HexFormat
import java.util.UUID

data class StoredChatBlob(
    val objectKey: String,
    val sha256: String,
    val sizeBytes: Long,
    val fileName: String,
    val mimeType: String?
)

@Component
class ChatBlobStorage(
    @Value("\${supply.chat.storage-dir:\${java.io.tmpdir}/supply-rewrite-chat-blobs}")
    storageDir: String
) {
    private val rootDir: Path = Paths.get(storageDir).toAbsolutePath().normalize()

    fun store(file: MultipartFile): StoredChatBlob {
        if (file.isEmpty) {
            throw ValidationException("Файл вложения пуст")
        }
        val size = file.size
        if (size > MAX_FILE_SIZE_BYTES) {
            throw AppException(
                status = HttpStatus.PAYLOAD_TOO_LARGE,
                code = "FILE_TOO_LARGE",
                message = "Размер файла превышает допустимый предел (25 МБ)",
                details = mapOf("maxBytes" to MAX_FILE_SIZE_BYTES)
            )
        }
        val rawName = file.originalFilename?.trim().orEmpty()
        val safeName = sanitizeFileName(rawName)
        val ext = safeName.substringAfterLast('.', "").lowercase()
        if (ext in FORBIDDEN_EXTENSIONS) {
            throw AppException(
                status = HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                code = "UNSUPPORTED_FILE_TYPE",
                message = "Загрузка исполняемых файлов запрещена",
                details = mapOf("extension" to ext)
            )
        }

        val bytes = file.bytes
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sha256 = HexFormat.of().formatHex(digest)
        val objectKey = "chat/${UUID.randomUUID()}_$safeName"
        val targetPath = rootDir.resolve(objectKey).normalize()
        require(targetPath.startsWith(rootDir)) { "Недопустимый путь сохранения файла" }

        Files.createDirectories(targetPath.parent)
        Files.write(targetPath, bytes)

        return StoredChatBlob(
            objectKey = objectKey,
            sha256 = sha256,
            sizeBytes = bytes.size.toLong(),
            fileName = safeName,
            mimeType = file.contentType?.takeIf { it.isNotBlank() }
        )
    }

    private fun sanitizeFileName(raw: String): String {
        val base = raw.replace('\\', '/').substringAfterLast('/').ifBlank { "attachment.bin" }
        val cleaned = base.replace(Regex("[\\r\\n\\t\\x00]"), "_").trim()
        return cleaned.take(255).ifBlank { "attachment.bin" }
    }

    companion object {
        const val MAX_MESSAGE_FILES = 5
        const val MAX_FILE_SIZE_BYTES = 25L * 1024 * 1024
        const val MAX_MESSAGE_AGGREGATE_SIZE_BYTES = 50L * 1024 * 1024
        private val FORBIDDEN_EXTENSIONS = setOf(
            "exe", "bat", "cmd", "sh", "ps1", "msi", "dll", "com", "scr", "vbs", "jar"
        )
    }
}
