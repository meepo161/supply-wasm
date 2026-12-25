package org.supply.dms.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.exception.DataAccessException
import org.springframework.stereotype.Service
import org.supply.dms.api.CreateDocumentLinkRequest
import org.supply.dms.api.CreateDocumentRequest
import org.supply.dms.api.CreateDocumentTemplateRequest
import org.supply.dms.api.DocumentConfidentiality
import org.supply.dms.api.DocumentDownloadLogDto
import org.supply.dms.api.DocumentDto
import org.supply.dms.api.DocumentLinkDto
import org.supply.dms.api.DocumentLinkType
import org.supply.dms.api.DocumentStatus
import org.supply.dms.api.DocumentTemplateDto
import org.supply.dms.api.DocumentType
import org.supply.dms.api.DocumentVersionDto
import org.supply.dms.api.DocumentVersionHistoryDto
import org.supply.dms.api.DocumentVersionStatus
import org.supply.dms.api.UpdateDocumentRequest
import org.supply.dms.api.VersionTransitionRequest
import org.supply.platform.api.PageResponse
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.idempotency.IdempotencyPort
import org.supply.platform.security.SubjectPrincipal
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.nio.file.NoSuchFileException
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.util.Base64
import java.util.UUID

@Service
class DmsService(
    private val repository: DmsRepository,
    private val blobStorage: DmsBlobStorage,
    private val auditPort: AuditPort,
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) {

    data class DownloadedDocument(
        val fileName: String,
        val mimeType: String,
        val sizeBytes: Long?,
        val content: ByteArray
    )

    // --- F129: POST /api/v1/documents ---

    fun create(
        request: CreateDocumentRequest,
        principal: SubjectPrincipal,
        traceId: String,
        idempotencyKey: String? = null
    ): DocumentDto {
        val name = request.name.trim()
        if (name.isBlank()) {
            throw ValidationException("Название документа обязательно", details = mapOf("name" to "required"))
        }
        val ownerId = request.ownerId?.let { parseLongId(it, "ownerId") } ?: principal.userId
        if (ownerId != principal.userId && !principal.hasPermission("documents", "manage")) {
            throw ForbiddenException(
                message = "Недостаточно прав для назначения другого владельца: documents:manage",
                details = mapOf("resource" to "documents", "action" to "manage")
            )
        }
        if (!repository.userExists(ownerId)) {
            throw NotFoundException("Пользователь не найден", details = mapOf("ownerId" to ownerId.toString()))
        }
        val retentionUntil = parseRetentionDate(request.retentionUntil)
        val normalizedKey = normalizeIdempotencyKey(idempotencyKey)
        val opName = "dms.document.create"
        val digest = normalizedKey?.let {
            val bodyJson = objectMapper.writeValueAsString(request)
            IdempotencyPort.computeDigest("POST", "/api/v1/documents", bodyJson)
        }

        if (normalizedKey != null && digest != null) {
            val existing = repository.findCommand(principal.userId, opName, normalizedKey)
            if (existing != null) {
                if (existing.digest != digest) {
                    throw ConflictException(
                        message = "Ключ идемпотентности уже использован с другими параметрами запроса",
                        code = "IDEMPOTENCY_CONFLICT"
                    )
                }
                return objectMapper.readValue(existing.resultJson, DocumentDto::class.java)
            }
        }

        val now = nowUtc()
        return dsl.transactionResult { _ ->
            val number = repository.generateNumber(now.year)
            val id = repository.insertDocument(
                number = number,
                name = name,
                docType = request.docType.name,
                description = request.description?.trim()?.ifEmpty { null },
                authorId = principal.userId,
                ownerId = ownerId,
                confidentiality = request.confidentiality.name,
                retentionUntil = retentionUntil,
                createdBy = principal.userId,
                now = now
            )
            val dto = loadFull(id)
            if (normalizedKey != null && digest != null) {
                repository.saveCommand(
                    actorId = principal.userId,
                    operation = opName,
                    clientKey = normalizedKey,
                    digest = digest,
                    status = 201,
                    resultJson = objectMapper.writeValueAsString(dto),
                    now = now
                )
            }
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "DOCUMENT_CREATE",
                    entityType = "DOCUMENT",
                    entityId = id,
                    traceId = traceId,
                    details = mapOf(
                        "number" to number,
                        "name" to name,
                        "docType" to request.docType.name,
                        "ownerId" to ownerId.toString()
                    )
                )
            )
            dto
        }
    }

    // --- F130: GET /api/v1/documents ---

    fun list(
        principal: SubjectPrincipal,
        status: String? = null,
        docType: String? = null,
        confidentiality: String? = null,
        search: String? = null,
        sort: String? = null,
        cursor: String? = null,
        limit: Int = 50
    ): PageResponse<DocumentDto> {
        if (limit !in 1..200) {
            throw ValidationException("Параметр limit должен быть в диапазоне 1..200", details = mapOf("limit" to limit))
        }
        val normalizedStatus = status?.trim()?.takeIf { it.isNotEmpty() }?.also {
            if (DocumentStatus.entries.none { e -> e.name == it }) {
                throw ValidationException("Недопустимый статус документа", details = mapOf("status" to it))
            }
        }
        val normalizedType = docType?.trim()?.takeIf { it.isNotEmpty() }?.also {
            if (DocumentType.entries.none { e -> e.name == it }) {
                throw ValidationException("Недопустимый тип документа", details = mapOf("docType" to it))
            }
        }
        val normalizedConf = confidentiality?.trim()?.takeIf { it.isNotEmpty() }?.also {
            if (DocumentConfidentiality.entries.none { e -> e.name == it }) {
                throw ValidationException("Недопустимый уровень конфиденциальности", details = mapOf("confidentiality" to it))
            }
        }

        val rawSort = sort?.trim()?.takeIf { it.isNotEmpty() } ?: "-createdAt"
        val descending = rawSort.startsWith("-")
        val sortKey = rawSort.removePrefix("-").removePrefix("+")
        if (sortKey !in ALLOWED_SORTS) {
            throw ValidationException(
                "Недопустимое поле сортировки: $sortKey",
                details = mapOf("sort" to rawSort, "allowed" to ALLOWED_SORTS.toList())
            )
        }

        val filterFingerprint = listOf(
            sortKey,
            if (descending) "desc" else "asc",
            normalizedStatus.orEmpty(),
            normalizedType.orEmpty(),
            normalizedConf.orEmpty(),
            search?.trim().orEmpty()
        ).joinToString("|")

        val decoded = cursor?.takeIf { it.isNotBlank() }?.let { decodeCursor(it, filterFingerprint) }

        val rows = repository.listDocuments(
            userId = principal.userId,
            hasReadAny = principal.hasPermission("documents", "read_any"),
            status = normalizedStatus,
            docType = normalizedType,
            confidentiality = normalizedConf,
            search = search,
            sortKey = sortKey,
            descending = descending,
            cursorId = decoded?.id,
            cursorSortText = decoded?.sortText,
            cursorSortTime = decoded?.sortTime,
            limitPlusOne = limit + 1
        )

        val hasMore = rows.size > limit
        val pageRows = if (hasMore) rows.take(limit) else rows
        val nextCursor = if (hasMore && pageRows.isNotEmpty()) {
            val last = pageRows.last()
            encodeCursor(
                filterFingerprint = filterFingerprint,
                id = last.id,
                sortText = if (sortKey == "number") last.number else null,
                sortTime = if (sortKey == "createdAt") last.createdAt else null
            )
        } else {
            null
        }

        return PageResponse(
            items = pageRows.map { it.toDto() },
            nextCursor = nextCursor
        )
    }

    // --- F131: GET /api/v1/documents/{id} ---

    fun get(id: Long, principal: SubjectPrincipal): DocumentDto {
        loadReadable(id, principal)
        return loadFull(id)
    }

    // --- F132: POST /api/v1/documents/{id}/update ---

    fun update(
        id: Long,
        request: UpdateDocumentRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): DocumentDto {
        val document = loadReadable(id, principal)
        requireManage(document, principal)
        val expectedVersion = parseVersion(request.version)
        val trimmedName = request.name?.let {
            val t = it.trim()
            if (t.isBlank()) {
                throw ValidationException("Название документа не должно быть пустым", details = mapOf("name" to "blank"))
            }
            t
        }
        val retentionUntil = parseRetentionDate(request.retentionUntil)
        val clearRetention = request.retentionUntil != null && request.retentionUntil.isBlank()
        val now = nowUtc()

        return dsl.transactionResult { _ ->
            val updated = repository.updateDocument(
                id = id,
                name = trimmedName,
                description = request.description?.trim(),
                confidentiality = request.confidentiality?.name,
                retentionUntil = retentionUntil,
                clearRetention = clearRetention,
                expectedVersion = expectedVersion,
                now = now
            )
            if (updated == 0) {
                val current = repository.findDocumentById(id)
                throw ConflictException(
                    message = "Документ был изменён другим пользователем",
                    code = "VERSION_CONFLICT",
                    details = mapOf("version" to (current?.version?.toString() ?: "unknown"))
                )
            }
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "DOCUMENT_UPDATE",
                    entityType = "DOCUMENT",
                    entityId = id,
                    traceId = traceId,
                    details = mapOf(
                        "name" to trimmedName,
                        "confidentiality" to request.confidentiality?.name,
                        "retentionUntil" to request.retentionUntil
                    )
                )
            )
            loadFull(id)
        }
    }

    // --- F133: POST /api/v1/documents/{id}/versions ---

    fun uploadVersion(
        documentId: Long,
        originalFileName: String?,
        contentType: String?,
        changeReason: String?,
        inputStream: InputStream,
        principal: SubjectPrincipal,
        traceId: String
    ): DocumentVersionDto {
        val document = loadReadable(documentId, principal)
        requireManage(document, principal)
        val reason = changeReason?.trim()?.ifEmpty { null }
        val fileName = DmsBlobStorage.validateFileName(originalFileName)
        val mimeType = DmsBlobStorage.normalizeMimeType(fileName, contentType)

        val objectKey = "dms/${UUID.randomUUID()}"
        val stored = blobStorage.store(objectKey, inputStream)
        val now = nowUtc()

        try {
            return dsl.transactionResult { _ ->
                val locked = repository.lockDocument(documentId)
                    ?: throw NotFoundException("Документ не найден", details = mapOf("documentId" to documentId.toString()))
                requireManage(locked, principal)

                val versionNumber = repository.nextVersionNumber(documentId)
                val replacement = versionNumber > 1
                if (replacement && reason == null) {
                    throw ValidationException(
                        message = "Причина изменения обязательна для новой версии документа",
                        details = mapOf("changeReason" to "required")
                    )
                }

                val blobId = repository.insertBlob(
                    objectKey = stored.objectKey,
                    sha256 = stored.sha256,
                    sizeBytes = stored.sizeBytes,
                    state = "READY",
                    now = now
                )
                val fileId = repository.insertFile(
                    blobId = blobId,
                    fileName = fileName,
                    mimeType = mimeType,
                    uploadedBy = principal.userId,
                    now = now
                )
                val versionId = repository.insertVersion(
                    documentId = documentId,
                    versionNumber = versionNumber,
                    changeReason = reason,
                    fileId = fileId,
                    fileName = fileName,
                    mimeType = mimeType,
                    sizeBytes = stored.sizeBytes,
                    sha256 = stored.sha256,
                    createdBy = principal.userId,
                    now = now
                )
                repository.addHistory(
                    versionId = versionId,
                    action = if (replacement) "FILE_REPLACED" else "CREATED",
                    fromStatus = null,
                    toStatus = "DRAFT",
                    reason = reason,
                    changedBy = principal.userId,
                    now = now
                )
                repository.touchDocument(documentId, now)
                auditPort.record(
                    AuditEvent(
                        userId = principal.userId,
                        action = "DOCUMENT_VERSION_UPLOAD",
                        entityType = "DOCUMENT",
                        entityId = documentId,
                        traceId = traceId,
                        details = mapOf(
                            "versionId" to versionId.toString(),
                            "versionNumber" to versionNumber,
                            "fileName" to fileName,
                            "sizeBytes" to stored.sizeBytes.toString(),
                            "sha256" to stored.sha256
                        )
                    )
                )
                repository.findVersion(documentId, versionId)!!.toDto()
            }
        } catch (ex: Exception) {
            blobStorage.deleteQuietly(stored.objectKey)
            if (ex is DataAccessException && ex.sqlState() == "23505") {
                throw ConflictException(
                    message = "Версия документа была создана параллельно",
                    code = "VERSION_CONFLICT"
                )
            }
            throw ex
        }
    }

    // --- F134: POST /api/v1/documents/{id}/versions/{versionId}/approve ---

    fun approve(
        documentId: Long,
        versionId: Long,
        request: VersionTransitionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): DocumentVersionDto {
        loadReadable(documentId, principal)
        if (!principal.hasPermission("documents", "approve")) {
            throw ForbiddenException(
                message = "Недостаточно прав: documents:approve",
                details = mapOf("resource" to "documents", "action" to "approve")
            )
        }
        val expectedVersion = parseVersion(request.version)
        val existing = repository.findVersion(documentId, versionId)
            ?: throw NotFoundException("Версия документа не найдена", details = mapOf("versionId" to versionId.toString()))
        val now = nowUtc()

        return dsl.transactionResult { _ ->
            val updated = repository.approveVersion(documentId, versionId, principal.userId, expectedVersion, now)
            if (updated == 0) {
                val current = repository.findVersion(documentId, versionId) ?: existing
                throw ConflictException(
                    message = "Версия не находится в статусе DRAFT или была изменена параллельно",
                    code = "VERSION_CONFLICT",
                    details = mapOf("status" to current.status, "version" to current.version.toString())
                )
            }
            repository.addHistory(
                versionId = versionId,
                action = "APPROVED",
                fromStatus = "DRAFT",
                toStatus = "APPROVED",
                reason = request.reason?.trim()?.ifEmpty { null },
                changedBy = principal.userId,
                now = now
            )
            repository.recordVersionApproval(documentId, now)
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "DOCUMENT_VERSION_APPROVE",
                    entityType = "DOCUMENT",
                    entityId = documentId,
                    traceId = traceId,
                    details = mapOf("versionId" to versionId.toString(), "reason" to request.reason)
                )
            )
            repository.findVersion(documentId, versionId)!!.toDto()
        }
    }

    // --- F135: POST /api/v1/documents/{id}/versions/{versionId}/activate ---

    fun activate(
        documentId: Long,
        versionId: Long,
        request: VersionTransitionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): DocumentVersionDto {
        loadReadable(documentId, principal)
        if (!principal.hasPermission("documents", "activate")) {
            throw ForbiddenException(
                message = "Недостаточно прав: documents:activate",
                details = mapOf("resource" to "documents", "action" to "activate")
            )
        }
        val expectedVersion = parseVersion(request.version)
        val existing = repository.findVersion(documentId, versionId)
            ?: throw NotFoundException("Версия документа не найдена", details = mapOf("versionId" to versionId.toString()))
        val now = nowUtc()

        return dsl.transactionResult { _ ->
            repository.lockDocument(documentId)
                ?: throw NotFoundException("Документ не найден", details = mapOf("documentId" to documentId.toString()))
            val replacedIds = repository.replaceActiveVersions(documentId, versionId)
            val updated = repository.activateVersion(documentId, versionId, expectedVersion)
            if (updated == 0) {
                val current = repository.findVersion(documentId, versionId) ?: existing
                throw ConflictException(
                    message = "Версия не находится в статусе APPROVED или была изменена параллельно",
                    code = "VERSION_CONFLICT",
                    details = mapOf("status" to current.status, "version" to current.version.toString())
                )
            }
            replacedIds.forEach { replacedId ->
                repository.addHistory(
                    versionId = replacedId,
                    action = "REPLACED",
                    fromStatus = "ACTIVE",
                    toStatus = "REPLACED",
                    reason = request.reason?.trim()?.ifEmpty { null },
                    changedBy = principal.userId,
                    now = now
                )
            }
            repository.addHistory(
                versionId = versionId,
                action = "ACTIVATED",
                fromStatus = "APPROVED",
                toStatus = "ACTIVE",
                reason = request.reason?.trim()?.ifEmpty { null },
                changedBy = principal.userId,
                now = now
            )
            repository.setCurrentVersion(documentId, versionId, "ACTIVE", now)
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "DOCUMENT_VERSION_ACTIVATE",
                    entityType = "DOCUMENT",
                    entityId = documentId,
                    traceId = traceId,
                    details = mapOf(
                        "versionId" to versionId.toString(),
                        "replacedVersionIds" to replacedIds.joinToString(",")
                    )
                )
            )
            repository.findVersion(documentId, versionId)!!.toDto()
        }
    }

    // --- F136: POST /api/v1/documents/{id}/versions/{versionId}/cancel ---

    fun cancel(
        documentId: Long,
        versionId: Long,
        request: VersionTransitionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): DocumentVersionDto {
        val document = loadReadable(documentId, principal)
        requireManage(document, principal)
        val expectedVersion = parseVersion(request.version)
        val existing = repository.findVersion(documentId, versionId)
            ?: throw NotFoundException("Версия документа не найдена", details = mapOf("versionId" to versionId.toString()))
        val now = nowUtc()

        return dsl.transactionResult { _ ->
            val updated = repository.cancelVersion(documentId, versionId, expectedVersion)
            if (updated == 0) {
                val current = repository.findVersion(documentId, versionId) ?: existing
                throw ConflictException(
                    message = "Версия не находится в статусе DRAFT или была изменена параллельно",
                    code = "VERSION_CONFLICT",
                    details = mapOf("status" to current.status, "version" to current.version.toString())
                )
            }
            repository.addHistory(
                versionId = versionId,
                action = "CANCELLED",
                fromStatus = "DRAFT",
                toStatus = "CANCELLED",
                reason = request.reason?.trim()?.ifEmpty { null },
                changedBy = principal.userId,
                now = now
            )
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "DOCUMENT_VERSION_CANCEL",
                    entityType = "DOCUMENT",
                    entityId = documentId,
                    traceId = traceId,
                    details = mapOf("versionId" to versionId.toString(), "reason" to request.reason)
                )
            )
            repository.findVersion(documentId, versionId)!!.toDto()
        }
    }

    // --- F137: POST /api/v1/documents/{id}/links ---

    fun addLink(
        documentId: Long,
        request: CreateDocumentLinkRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): DocumentLinkDto {
        val document = loadReadable(documentId, principal)
        requireManage(document, principal)
        val targetId = parseLongId(request.targetId, "targetId")
        validateLinkTarget(request.linkType, targetId, principal)
        val now = nowUtc()

        try {
            return dsl.transactionResult { _ ->
                val linkId = repository.insertLink(
                    documentId = documentId,
                    linkType = request.linkType.name,
                    targetId = targetId,
                    createdBy = principal.userId,
                    now = now
                )
                auditPort.record(
                    AuditEvent(
                        userId = principal.userId,
                        action = "DOCUMENT_LINK_ADD",
                        entityType = "DOCUMENT",
                        entityId = documentId,
                        traceId = traceId,
                        details = mapOf(
                            "linkId" to linkId.toString(),
                            "linkType" to request.linkType.name,
                            "targetId" to targetId.toString()
                        )
                    )
                )
                repository.findLink(documentId, linkId)!!.toDto()
            }
        } catch (ex: DataAccessException) {
            if (ex.sqlState() != "23505") throw ex
            throw ConflictException(
                message = "Документ уже связан с этим объектом",
                code = "LINK_ALREADY_EXISTS"
            )
        }
    }

    // --- F138: DELETE /api/v1/documents/{id}/links/{linkId} ---

    fun removeLink(
        documentId: Long,
        linkId: Long,
        principal: SubjectPrincipal,
        traceId: String
    ): DocumentLinkDto {
        val document = loadReadable(documentId, principal)
        requireManage(document, principal)
        val link = repository.findLink(documentId, linkId)
            ?: throw NotFoundException("Связь документа не найдена", details = mapOf("linkId" to linkId.toString()))

        return dsl.transactionResult { _ ->
            if (repository.deleteLink(documentId, linkId) == 0) {
                throw NotFoundException("Связь документа не найдена", details = mapOf("linkId" to linkId.toString()))
            }
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "DOCUMENT_LINK_REMOVE",
                    entityType = "DOCUMENT",
                    entityId = documentId,
                    traceId = traceId,
                    details = mapOf(
                        "linkId" to linkId.toString(),
                        "linkType" to link.linkType,
                        "targetId" to link.targetId.toString()
                    )
                )
            )
            link.toDto()
        }
    }

    // --- F139: GET /api/v1/document-versions/{versionId}/download ---

    fun download(
        versionId: Long,
        ipAddress: String?,
        userAgent: String?,
        principal: SubjectPrincipal,
        traceId: String
    ): DownloadedDocument {
        val version = repository.findVersionById(versionId)
            ?: throw NotFoundException("Версия документа не найдена", details = mapOf("versionId" to versionId.toString()))
        val document = repository.findDocumentById(version.documentId)
            ?: throw NotFoundException("Версия документа не найдена", details = mapOf("versionId" to versionId.toString()))

        if (!canRead(document, principal)) {
            throw NotFoundException("Версия документа не найдена", details = mapOf("versionId" to versionId.toString()))
        }
        if (!canDownload(document, principal)) {
            throw ForbiddenException(
                message = "Недостаточно прав для скачивания: documents:download",
                details = mapOf("resource" to "documents", "action" to "download")
            )
        }
        val fileId = version.fileId
            ?: throw NotFoundException("Файл версии не найден", details = mapOf("versionId" to versionId.toString()))
        val objectKey = repository.findBlobObjectKeyByFileId(fileId)
            ?: throw NotFoundException("Файл версии не найден", details = mapOf("versionId" to versionId.toString()))

        val content = try {
            blobStorage.read(objectKey)
        } catch (ex: NoSuchFileException) {
            throw NotFoundException("Файл версии отсутствует в хранилище", details = mapOf("versionId" to versionId.toString()))
        }

        val now = nowUtc()
        dsl.transaction { _ ->
            repository.logDownload(versionId, principal.userId, ipAddress, userAgent, now)
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "DOCUMENT_DOWNLOAD",
                    entityType = "DOCUMENT_VERSION",
                    entityId = versionId,
                    traceId = traceId,
                    details = mapOf(
                        "documentId" to version.documentId.toString(),
                        "versionNumber" to version.versionNumber,
                        "fileName" to version.fileName,
                        "sha256" to version.sha256
                    )
                )
            )
        }

        return DownloadedDocument(
            fileName = version.fileName,
            mimeType = version.mimeType ?: "application/octet-stream",
            sizeBytes = version.sizeBytes,
            content = content
        )
    }

    // --- History & Download log reads ---

    fun versionHistory(documentId: Long, versionId: Long, principal: SubjectPrincipal): List<DocumentVersionHistoryDto> {
        loadReadable(documentId, principal)
        repository.findVersion(documentId, versionId)
            ?: throw NotFoundException("Версия документа не найдена", details = mapOf("versionId" to versionId.toString()))
        return repository.listVersionHistory(versionId).map { it.toDto() }
    }

    fun downloadLog(documentId: Long, principal: SubjectPrincipal): List<DocumentDownloadLogDto> {
        val document = loadReadable(documentId, principal)
        if (document.ownerId != principal.userId &&
            !principal.hasPermission("documents", "manage") &&
            !principal.hasPermission("documents", "read_any")
        ) {
            throw ForbiddenException(
                message = "Журнал скачиваний доступен только владельцу или уполномоченному пользователю"
            )
        }
        return repository.listDownloadsForDocument(documentId).map { it.toDto() }
    }

    // --- F004 / F158: GET document templates ---

    fun listTemplates(): List<DocumentTemplateDto> =
        repository.listTemplates().map { it.toDto() }

    // --- F005 / F159: POST document templates ---

    fun createTemplate(
        request: CreateDocumentTemplateRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): DocumentTemplateDto {
        val code = request.code.trim().uppercase()
        val name = request.name.trim()
        if (code.isBlank() || name.isBlank()) {
            throw ValidationException(
                message = "Код и название шаблона обязательны",
                details = mapOf("code" to code, "name" to name)
            )
        }
        val now = nowUtc()
        return try {
            val row = dsl.transactionResult { _ ->
                val created = repository.insertTemplate(
                    code = code,
                    name = name,
                    docType = request.docType.name,
                    confidentiality = request.confidentiality.name,
                    description = request.description?.trim()?.ifEmpty { null },
                    createdBy = principal.userId,
                    now = now
                )
                auditPort.record(
                    AuditEvent(
                        userId = principal.userId,
                        action = "DOCUMENT_TEMPLATE_CREATE",
                        entityType = "DOCUMENT_TEMPLATE",
                        entityId = created.id,
                        traceId = traceId,
                        details = mapOf("code" to code, "name" to name, "docType" to request.docType.name)
                    )
                )
                created
            }
            row.toDto()
        } catch (ex: DataAccessException) {
            if (ex.sqlState() == "23505") {
                throw ConflictException(
                    message = "Шаблон документа с кодом $code уже существует",
                    code = "TEMPLATE_CODE_EXISTS"
                )
            }
            throw ex
        }
    }

    // --- Helpers ---

    private fun validateLinkTarget(linkType: DocumentLinkType, targetId: Long, principal: SubjectPrincipal) {
        val exists = repository.linkTargetExists(linkType.name, targetId)
        if (exists == false) {
            throw NotFoundException(
                message = "Целевой объект связи не найден",
                details = mapOf("linkType" to linkType.name, "targetId" to targetId.toString())
            )
        }
        val allowed = when (linkType) {
            DocumentLinkType.PROJECT ->
                principal.hasPermission("projects", "read_any") || repository.canReadProject(targetId, principal.userId)
            DocumentLinkType.TASK ->
                principal.hasPermission("tasks", "read_any") || repository.canReadTask(targetId, principal.userId)
            DocumentLinkType.PRODUCT_MODEL, DocumentLinkType.BOM_REVISION ->
                principal.hasPermission("bom", "read_any")
            DocumentLinkType.DEMAND ->
                principal.hasPermission("demands", "read_any")
            DocumentLinkType.NOMENCLATURE ->
                principal.hasPermission("wms", "manage")
        }
        if (!allowed) {
            throw ForbiddenException(
                message = "Доступ к связанному объекту запрещён",
                details = mapOf("linkType" to linkType.name, "targetId" to targetId.toString())
            )
        }
    }

    private fun loadReadable(id: Long, principal: SubjectPrincipal): DmsRepository.DocumentRow {
        val document = repository.findDocumentById(id)
            ?: throw NotFoundException("Документ не найден", details = mapOf("id" to id.toString()))
        if (!canRead(document, principal)) {
            throw NotFoundException("Документ не найден", details = mapOf("id" to id.toString()))
        }
        return document
    }

    private fun canRead(document: DmsRepository.DocumentRow, principal: SubjectPrincipal): Boolean =
        document.confidentiality == "PUBLIC" ||
            document.confidentiality == "INTERNAL" ||
            document.ownerId == principal.userId ||
            principal.hasPermission("documents", "read_any")

    private fun canDownload(document: DmsRepository.DocumentRow, principal: SubjectPrincipal): Boolean =
        canRead(document, principal) && (
            document.ownerId == principal.userId ||
                principal.hasPermission("documents", "download") ||
                principal.hasPermission("documents", "read_any")
            )

    private fun requireManage(document: DmsRepository.DocumentRow, principal: SubjectPrincipal) {
        if (document.ownerId != principal.userId && !principal.hasPermission("documents", "manage")) {
            throw ForbiddenException(
                message = "Изменять документ может только владелец или пользователь с правом documents:manage",
                details = mapOf("resource" to "documents", "action" to "manage")
            )
        }
    }

    private fun loadFull(id: Long): DocumentDto {
        val document = repository.findDocumentById(id)
            ?: throw NotFoundException("Документ не найден", details = mapOf("id" to id.toString()))
        val versions = repository.listVersions(id).map { it.toDto() }
        val links = repository.listLinks(id).map { it.toDto() }
        return document.toDto(versions, links)
    }

    private fun parseRetentionDate(value: String?): LocalDate? {
        if (value.isNullOrBlank()) return null
        return try {
            LocalDate.parse(value.trim())
        } catch (_: DateTimeParseException) {
            throw ValidationException(
                message = "Неверный формат даты хранения (ожидается YYYY-MM-DD)",
                details = mapOf("retentionUntil" to "invalid")
            )
        }
    }

    private fun parseLongId(raw: String, field: String): Long =
        raw.trim().toLongOrNull()?.takeIf { it > 0 }
            ?: throw ValidationException(
                message = "Некорректный идентификатор $field",
                details = mapOf(field to "invalid")
            )

    private fun parseVersion(raw: String): Long =
        raw.trim().toLongOrNull()?.takeIf { it >= 0 }
            ?: throw ValidationException(
                message = "Некорректная версия документа",
                details = mapOf("version" to "invalid")
            )

    private fun normalizeIdempotencyKey(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return try {
            UUID.fromString(trimmed).toString()
        } catch (_: IllegalArgumentException) {
            throw ValidationException(
                message = "Заголовок Idempotency-Key должен быть корректным UUID",
                details = mapOf("Idempotency-Key" to "invalid_uuid")
            )
        }
    }

    private fun nowUtc(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    private data class DecodedCursor(
        val id: Long,
        val sortText: String?,
        val sortTime: OffsetDateTime?
    )

    private fun encodeCursor(
        filterFingerprint: String,
        id: Long,
        sortText: String?,
        sortTime: OffsetDateTime?
    ): String {
        val payload = listOf(
            filterFingerprint,
            id.toString(),
            sortText.orEmpty(),
            sortTime?.toInstant()?.toString().orEmpty()
        ).joinToString("\u001f")
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(payload.toByteArray(StandardCharsets.UTF_8))
    }

    private fun decodeCursor(raw: String, expectedFingerprint: String): DecodedCursor {
        val parts = try {
            String(Base64.getUrlDecoder().decode(raw), StandardCharsets.UTF_8).split('\u001f')
        } catch (_: IllegalArgumentException) {
            throw ValidationException("Некорректный курсор пагинации", details = mapOf("cursor" to "invalid"))
        }
        if (parts.size != 4 || parts[0] != expectedFingerprint) {
            throw ValidationException(
                "Курсор не соответствует текущим параметрам фильтрации и сортировки",
                details = mapOf("cursor" to "mismatch")
            )
        }
        val id = parts[1].toLongOrNull()
            ?: throw ValidationException("Некорректный курсор пагинации", details = mapOf("cursor" to "invalid"))
        val sortText = parts[2].takeIf { it.isNotEmpty() }
        val sortTime = parts[3].takeIf { it.isNotEmpty() }?.let {
            try {
                OffsetDateTime.parse(it)
            } catch (_: DateTimeParseException) {
                throw ValidationException("Некорректный курсор пагинации", details = mapOf("cursor" to "invalid"))
            }
        }
        return DecodedCursor(id = id, sortText = sortText, sortTime = sortTime)
    }

    private fun DmsRepository.DocumentRow.toDto(
        versions: List<DocumentVersionDto> = emptyList(),
        links: List<DocumentLinkDto> = emptyList()
    ): DocumentDto = DocumentDto(
        id = id.toString(),
        number = number,
        name = name,
        docType = DocumentType.valueOf(docType),
        description = description,
        authorId = authorId?.toString(),
        ownerId = ownerId.toString(),
        status = DocumentStatus.valueOf(status),
        confidentiality = DocumentConfidentiality.valueOf(confidentiality),
        retentionUntil = retentionUntil?.toString(),
        currentVersionId = currentVersionId?.toString(),
        createdBy = createdBy.toString(),
        createdAt = createdAt.toInstant().toString(),
        updatedAt = updatedAt.toInstant().toString(),
        version = version.toString(),
        versions = versions,
        links = links
    )

    private fun DmsRepository.DocumentVersionRow.toDto(): DocumentVersionDto = DocumentVersionDto(
        id = id.toString(),
        documentId = documentId.toString(),
        versionNumber = versionNumber,
        status = DocumentVersionStatus.valueOf(status),
        changeReason = changeReason,
        fileId = fileId?.toString(),
        fileName = fileName,
        mimeType = mimeType,
        sizeBytes = sizeBytes?.toString(),
        sha256 = sha256,
        approvedBy = approvedBy?.toString(),
        approvedAt = approvedAt?.toInstant()?.toString(),
        createdBy = createdBy.toString(),
        createdAt = createdAt.toInstant().toString(),
        version = version.toString()
    )

    private fun DmsRepository.DocumentLinkRow.toDto(): DocumentLinkDto = DocumentLinkDto(
        id = id.toString(),
        documentId = documentId.toString(),
        linkType = DocumentLinkType.valueOf(linkType),
        targetId = targetId.toString(),
        createdBy = createdBy.toString(),
        createdAt = createdAt.toInstant().toString()
    )

    private fun DmsRepository.DocumentVersionHistoryRow.toDto(): DocumentVersionHistoryDto = DocumentVersionHistoryDto(
        id = id.toString(),
        versionId = versionId.toString(),
        action = action,
        fromStatus = fromStatus,
        toStatus = toStatus,
        reason = reason,
        changedBy = changedBy.toString(),
        createdAt = createdAt.toInstant().toString()
    )

    private fun DmsRepository.DocumentDownloadLogRow.toDto(): DocumentDownloadLogDto = DocumentDownloadLogDto(
        id = id.toString(),
        versionId = versionId.toString(),
        userId = userId.toString(),
        ipAddress = ipAddress,
        userAgent = userAgent,
        downloadedAt = downloadedAt.toInstant().toString()
    )

    private fun DmsRepository.DocumentTemplateRow.toDto(): DocumentTemplateDto = DocumentTemplateDto(
        id = id.toString(),
        code = code,
        name = name,
        docType = DocumentType.valueOf(docType),
        confidentiality = DocumentConfidentiality.valueOf(confidentiality),
        description = description,
        active = active,
        createdBy = createdBy.toString(),
        createdAt = createdAt.toInstant().toString()
    )

    companion object {
        private val ALLOWED_SORTS = setOf("id", "createdAt", "number")
    }
}
