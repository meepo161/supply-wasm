package org.supply.dms.internal

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.supply.platform.error.AppException
import org.supply.platform.error.ValidationException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.HexFormat
import java.util.Locale

data class StoredBlob(
    val objectKey: String,
    val sizeBytes: Long,
    val sha256: String
)

interface DmsBlobStorage {
    fun store(objectKey: String, input: InputStream, maxBytes: Long = MAX_FILE_BYTES): StoredBlob
    fun read(objectKey: String): ByteArray
    fun deleteQuietly(objectKey: String)

    companion object {
        const val MAX_FILE_BYTES: Long = 25L * 1024L * 1024L

        fun validateFileName(rawName: String?): String {
            val trimmed = rawName?.trim()?.substringAfterLast('/')?.substringAfterLast('\\') ?: ""
            if (trimmed.isBlank()) {
                throw ValidationException(
                    message = "Имя файла обязательно",
                    details = mapOf("file" to "filename_required")
                )
            }
            if (trimmed.length > 500 || trimmed.contains('\u0000') || trimmed == "." || trimmed == "..") {
                throw ValidationException(
                    message = "Недопустимое имя файла",
                    details = mapOf("file" to "invalid_filename")
                )
            }
            return trimmed
        }

        fun normalizeMimeType(fileName: String, contentType: String?): String {
            val cleaned = contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext in FORBIDDEN_EXTENSIONS) {
                throw AppException(
                    status = HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    code = "UNSUPPORTED_MEDIA_TYPE",
                    message = "Загрузка исполняемых файлов запрещена",
                    details = mapOf("extension" to ext)
                )
            }
            if (!cleaned.isNullOrBlank() && cleaned in FORBIDDEN_MIME_TYPES) {
                throw AppException(
                    status = HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    code = "UNSUPPORTED_MEDIA_TYPE",
                    message = "Недопустимый тип содержимого файла",
                    details = mapOf("mimeType" to cleaned)
                )
            }
            return if (!cleaned.isNullOrBlank()) cleaned else "application/octet-stream"
        }

        fun computeSha256(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return HexFormat.of().formatHex(digest)
        }

        private val FORBIDDEN_EXTENSIONS = setOf(
            "exe", "bat", "cmd", "sh", "ps1", "msi", "dll", "com", "scr", "vbs", "js", "jar"
        )

        private val FORBIDDEN_MIME_TYPES = setOf(
            "application/x-msdownload",
            "application/x-sh",
            "application/x-bat",
            "application/x-csh",
            "application/x-dosexec"
        )
    }
}

@Component
class LocalFsDmsBlobStorage(
    @Value("\${supply.dms.storage-dir:./rewrite-dms-storage}") storageDir: String
) : DmsBlobStorage {

    private val rootDir: Path = Path.of(storageDir).toAbsolutePath().normalize()

    override fun store(objectKey: String, input: InputStream, maxBytes: Long): StoredBlob {
        val target = resolveSafe(objectKey)
        Files.createDirectories(target.parent)
        val tmp = Files.createTempFile(target.parent, ".dms-upload-", ".tmp")
        val md = MessageDigest.getInstance("SHA-256")
        var total = 0L
        try {
            Files.newOutputStream(tmp).use { out ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) {
                        throw AppException(
                            status = HttpStatus.PAYLOAD_TOO_LARGE,
                            code = "FILE_TOO_LARGE",
                            message = "Размер файла превышает допустимый предел (${maxBytes / (1024 * 1024)} МБ)",
                            details = mapOf("maxBytes" to maxBytes)
                        )
                    }
                    md.update(buffer, 0, read)
                    out.write(buffer, 0, read)
                }
            }
            if (total == 0L) {
                throw ValidationException(
                    message = "Файл не должен быть пустым",
                    details = mapOf("file" to "empty")
                )
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            return StoredBlob(
                objectKey = objectKey,
                sizeBytes = total,
                sha256 = HexFormat.of().formatHex(md.digest())
            )
        } catch (ex: Exception) {
            runCatching { Files.deleteIfExists(tmp) }
            throw ex
        }
    }

    override fun read(objectKey: String): ByteArray {
        val target = resolveSafe(objectKey)
        if (!Files.isRegularFile(target)) {
            throw NoSuchFileException(objectKey)
        }
        return Files.readAllBytes(target)
    }

    override fun deleteQuietly(objectKey: String) {
        runCatching {
            val target = resolveSafe(objectKey)
            Files.deleteIfExists(target)
        }
    }

    private fun resolveSafe(objectKey: String): Path {
        val normalized = objectKey.trim().replace('\\', '/')
        if (normalized.isBlank() || normalized.startsWith("/") || normalized.contains("..")) {
            throw ValidationException(
                message = "Некорректный ключ хранения файла",
                details = mapOf("objectKey" to "invalid")
            )
        }
        val resolved = rootDir.resolve(normalized).normalize()
        if (!resolved.startsWith(rootDir)) {
            throw ValidationException(
                message = "Ключ хранения выходит за пределы каталога",
                details = mapOf("objectKey" to "traversal")
            )
        }
        return resolved
    }
}
