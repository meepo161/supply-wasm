package org.supply.dms.internal

import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.Record
import org.jooq.SortField
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

@Repository
class DmsRepository(private val dsl: DSLContext) {

    data class DocumentRow(
        val id: Long,
        val number: String,
        val name: String,
        val docType: String,
        val description: String?,
        val authorId: Long?,
        val ownerId: Long,
        val status: String,
        val confidentiality: String,
        val retentionUntil: LocalDate?,
        val currentVersionId: Long?,
        val createdBy: Long,
        val createdAt: OffsetDateTime,
        val updatedAt: OffsetDateTime,
        val version: Long
    )

    data class DocumentVersionRow(
        val id: Long,
        val documentId: Long,
        val versionNumber: Int,
        val status: String,
        val changeReason: String?,
        val fileId: Long?,
        val fileName: String,
        val mimeType: String?,
        val sizeBytes: Long?,
        val sha256: String?,
        val approvedBy: Long?,
        val approvedAt: OffsetDateTime?,
        val createdBy: Long,
        val createdAt: OffsetDateTime,
        val version: Long
    )

    data class DocumentLinkRow(
        val id: Long,
        val documentId: Long,
        val linkType: String,
        val targetId: Long,
        val createdBy: Long,
        val createdAt: OffsetDateTime
    )

    data class DocumentVersionHistoryRow(
        val id: Long,
        val versionId: Long,
        val action: String,
        val fromStatus: String?,
        val toStatus: String?,
        val reason: String?,
        val changedBy: Long,
        val createdAt: OffsetDateTime
    )

    data class DocumentDownloadLogRow(
        val id: Long,
        val versionId: Long,
        val userId: Long,
        val ipAddress: String?,
        val userAgent: String?,
        val downloadedAt: OffsetDateTime
    )

    data class DocumentTemplateRow(
        val id: Long,
        val code: String,
        val name: String,
        val docType: String,
        val confidentiality: String,
        val description: String?,
        val active: Boolean,
        val createdBy: Long,
        val createdAt: OffsetDateTime
    )

    data class CommandRecord(
        val id: UUID,
        val actorId: Long,
        val operation: String,
        val clientKey: String,
        val digest: String,
        val status: Int,
        val resultJson: String
    )

    fun userExists(userId: Long): Boolean =
        dsl.fetchExists(
            DSL.selectOne()
                .from(IAM_USERS)
                .where(DSL.field(DSL.name("id"), Long::class.javaObjectType).eq(userId))
        )

    fun generateNumber(year: Int): String {
        val lockKey = year * 10000L + 3L
        dsl.execute("SELECT pg_advisory_xact_lock(?)", lockKey)
        val prefix = "D-$year-"
        val maxNumber = dsl.select(DOC_NUMBER)
            .from(DMS_DOCUMENTS)
            .where(DOC_NUMBER.like("$prefix%"))
            .orderBy(DOC_NUMBER.desc())
            .limit(1)
            .fetchOne(DOC_NUMBER)
        val nextIndex = maxNumber?.removePrefix(prefix)?.toIntOrNull()?.plus(1) ?: 1
        return "$prefix${nextIndex.toString().padStart(5, '0')}"
    }

    fun insertDocument(
        number: String,
        name: String,
        docType: String,
        description: String?,
        authorId: Long,
        ownerId: Long,
        confidentiality: String,
        retentionUntil: LocalDate?,
        createdBy: Long,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(DMS_DOCUMENTS)
            .set(DOC_NUMBER, number)
            .set(DOC_NAME, name)
            .set(DOC_TYPE, docType)
            .set(DOC_DESCRIPTION, description)
            .set(DOC_AUTHOR_ID, authorId)
            .set(DOC_OWNER_ID, ownerId)
            .set(DOC_STATUS, "DRAFT")
            .set(DOC_CONFIDENTIALITY, confidentiality)
            .set(DOC_RETENTION_UNTIL, retentionUntil)
            .set(DOC_CREATED_BY, createdBy)
            .set(DOC_CREATED_AT, now)
            .set(DOC_UPDATED_AT, now)
            .set(DOC_VERSION, 0L)
            .returningResult(DOC_ID)
            .fetchOne()!!
            .value1()!!

    fun findDocumentById(id: Long): DocumentRow? =
        dsl.selectFrom(DMS_DOCUMENTS)
            .where(DOC_ID.eq(id))
            .fetchOne()
            ?.let(::mapDocument)

    fun lockDocument(id: Long): DocumentRow? =
        dsl.selectFrom(DMS_DOCUMENTS)
            .where(DOC_ID.eq(id))
            .forUpdate()
            .fetchOne()
            ?.let(::mapDocument)

    fun listDocuments(
        userId: Long,
        hasReadAny: Boolean,
        status: String?,
        docType: String?,
        confidentiality: String?,
        search: String?,
        sortKey: String,
        descending: Boolean,
        cursorId: Long?,
        cursorSortText: String?,
        cursorSortTime: OffsetDateTime?,
        limitPlusOne: Int
    ): List<DocumentRow> {
        var condition: Condition = if (hasReadAny) {
            DSL.noCondition()
        } else {
            DOC_CONFIDENTIALITY.`in`("PUBLIC", "INTERNAL").or(DOC_OWNER_ID.eq(userId))
        }

        if (!status.isNullOrBlank()) {
            condition = condition.and(DOC_STATUS.eq(status))
        }
        if (!docType.isNullOrBlank()) {
            condition = condition.and(DOC_TYPE.eq(docType))
        }
        if (!confidentiality.isNullOrBlank()) {
            condition = condition.and(DOC_CONFIDENTIALITY.eq(confidentiality))
        }
        if (!search.isNullOrBlank()) {
            val pattern = "%${search.trim()}%"
            condition = condition.and(
                DOC_NUMBER.containsIgnoreCase(search.trim())
                    .or(DOC_NAME.containsIgnoreCase(search.trim()))
                    .or(DOC_DESCRIPTION.likeIgnoreCase(pattern))
            )
        }

        if (cursorId != null) {
            val cursorCond = when (sortKey) {
                "number" -> if (descending) {
                    DOC_NUMBER.lt(cursorSortText).or(DOC_NUMBER.eq(cursorSortText).and(DOC_ID.lt(cursorId)))
                } else {
                    DOC_NUMBER.gt(cursorSortText).or(DOC_NUMBER.eq(cursorSortText).and(DOC_ID.gt(cursorId)))
                }
                "createdAt" -> if (descending) {
                    DOC_CREATED_AT.lt(cursorSortTime).or(DOC_CREATED_AT.eq(cursorSortTime).and(DOC_ID.lt(cursorId)))
                } else {
                    DOC_CREATED_AT.gt(cursorSortTime).or(DOC_CREATED_AT.eq(cursorSortTime).and(DOC_ID.gt(cursorId)))
                }
                else -> if (descending) DOC_ID.lt(cursorId) else DOC_ID.gt(cursorId)
            }
            condition = condition.and(cursorCond)
        }

        val orderBy: List<SortField<*>> = when (sortKey) {
            "number" -> if (descending) listOf(DOC_NUMBER.desc(), DOC_ID.desc()) else listOf(DOC_NUMBER.asc(), DOC_ID.asc())
            "createdAt" -> if (descending) listOf(DOC_CREATED_AT.desc(), DOC_ID.desc()) else listOf(DOC_CREATED_AT.asc(), DOC_ID.asc())
            else -> if (descending) listOf(DOC_ID.desc()) else listOf(DOC_ID.asc())
        }

        return dsl.selectFrom(DMS_DOCUMENTS)
            .where(condition)
            .orderBy(orderBy)
            .limit(limitPlusOne)
            .fetch(::mapDocument)
    }

    fun updateDocument(
        id: Long,
        name: String?,
        description: String?,
        confidentiality: String?,
        retentionUntil: LocalDate?,
        clearRetention: Boolean,
        expectedVersion: Long,
        now: OffsetDateTime
    ): Int {
        var step = dsl.update(DMS_DOCUMENTS)
            .set(DOC_UPDATED_AT, now)
            .set(DOC_VERSION, DOC_VERSION.plus(1L))
        if (name != null) step = step.set(DOC_NAME, name)
        if (description != null) step = step.set(DOC_DESCRIPTION, description)
        if (confidentiality != null) step = step.set(DOC_CONFIDENTIALITY, confidentiality)
        if (retentionUntil != null || clearRetention) step = step.set(DOC_RETENTION_UNTIL, retentionUntil)
        return step
            .where(DOC_ID.eq(id).and(DOC_VERSION.eq(expectedVersion)))
            .execute()
    }

    fun touchDocument(id: Long, now: OffsetDateTime): Int =
        dsl.update(DMS_DOCUMENTS)
            .set(DOC_UPDATED_AT, now)
            .set(DOC_VERSION, DOC_VERSION.plus(1L))
            .where(DOC_ID.eq(id))
            .execute()

    fun recordVersionApproval(id: Long, now: OffsetDateTime): Int =
        dsl.update(DMS_DOCUMENTS)
            .set(DOC_STATUS, DSL.`when`(DOC_CURRENT_VERSION_ID.isNull, "APPROVED").otherwise(DOC_STATUS))
            .set(DOC_UPDATED_AT, now)
            .set(DOC_VERSION, DOC_VERSION.plus(1L))
            .where(DOC_ID.eq(id))
            .execute()

    fun setCurrentVersion(id: Long, currentVersionId: Long, status: String, now: OffsetDateTime): Int =
        dsl.update(DMS_DOCUMENTS)
            .set(DOC_CURRENT_VERSION_ID, currentVersionId)
            .set(DOC_STATUS, status)
            .set(DOC_UPDATED_AT, now)
            .set(DOC_VERSION, DOC_VERSION.plus(1L))
            .where(DOC_ID.eq(id))
            .execute()

    fun nextVersionNumber(documentId: Long): Int =
        (dsl.select(DSL.coalesce(DSL.max(VER_NUMBER), 0))
            .from(DMS_DOCUMENT_VERSIONS)
            .where(VER_DOCUMENT_ID.eq(documentId))
            .fetchOne(0, Int::class.java) ?: 0) + 1

    fun insertBlob(
        objectKey: String,
        sha256: String,
        sizeBytes: Long,
        state: String,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(PLATFORM_BLOB)
            .set(BLOB_OBJECT_KEY, objectKey)
            .set(BLOB_SHA256, sha256)
            .set(BLOB_SIZE_BYTES, sizeBytes)
            .set(BLOB_STATE, state)
            .set(BLOB_CREATED_AT, now)
            .returningResult(BLOB_ID)
            .fetchOne()!!
            .value1()!!

    fun insertFile(
        blobId: Long,
        fileName: String,
        mimeType: String?,
        uploadedBy: Long,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(DMS_DOCUMENT_FILES)
            .set(FILE_BLOB_ID, blobId)
            .set(FILE_NAME, fileName)
            .set(FILE_MIME_TYPE, mimeType)
            .set(FILE_UPLOADED_BY, uploadedBy)
            .set(FILE_UPLOADED_AT, now)
            .returningResult(FILE_ID)
            .fetchOne()!!
            .value1()!!

    fun findBlobObjectKeyByFileId(fileId: Long): String? =
        dsl.select(BLOB_OBJECT_KEY)
            .from(DMS_DOCUMENT_FILES)
            .join(PLATFORM_BLOB).on(BLOB_ID.eq(FILE_BLOB_ID))
            .where(FILE_ID.eq(fileId).and(BLOB_STATE.eq("READY")))
            .fetchOne(BLOB_OBJECT_KEY)

    fun insertVersion(
        documentId: Long,
        versionNumber: Int,
        changeReason: String?,
        fileId: Long,
        fileName: String,
        mimeType: String?,
        sizeBytes: Long,
        sha256: String,
        createdBy: Long,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(DMS_DOCUMENT_VERSIONS)
            .set(VER_DOCUMENT_ID, documentId)
            .set(VER_NUMBER, versionNumber)
            .set(VER_STATUS, "DRAFT")
            .set(VER_CHANGE_REASON, changeReason)
            .set(VER_FILE_ID, fileId)
            .set(VER_FILE_NAME, fileName)
            .set(VER_MIME_TYPE, mimeType)
            .set(VER_SIZE_BYTES, sizeBytes)
            .set(VER_SHA256, sha256)
            .set(VER_CREATED_BY, createdBy)
            .set(VER_CREATED_AT, now)
            .set(VER_VERSION, 0L)
            .returningResult(VER_ID)
            .fetchOne()!!
            .value1()!!

    fun findVersionById(versionId: Long): DocumentVersionRow? =
        dsl.selectFrom(DMS_DOCUMENT_VERSIONS)
            .where(VER_ID.eq(versionId))
            .fetchOne()
            ?.let(::mapVersion)

    fun findVersion(documentId: Long, versionId: Long): DocumentVersionRow? =
        dsl.selectFrom(DMS_DOCUMENT_VERSIONS)
            .where(VER_ID.eq(versionId).and(VER_DOCUMENT_ID.eq(documentId)))
            .fetchOne()
            ?.let(::mapVersion)

    fun listVersions(documentId: Long): List<DocumentVersionRow> =
        dsl.selectFrom(DMS_DOCUMENT_VERSIONS)
            .where(VER_DOCUMENT_ID.eq(documentId))
            .orderBy(VER_NUMBER.asc())
            .fetch(::mapVersion)

    fun approveVersion(
        documentId: Long,
        versionId: Long,
        approvedBy: Long,
        expectedVersion: Long,
        now: OffsetDateTime
    ): Int =
        dsl.update(DMS_DOCUMENT_VERSIONS)
            .set(VER_STATUS, "APPROVED")
            .set(VER_APPROVED_BY, approvedBy)
            .set(VER_APPROVED_AT, now)
            .set(VER_VERSION, VER_VERSION.plus(1L))
            .where(
                VER_ID.eq(versionId)
                    .and(VER_DOCUMENT_ID.eq(documentId))
                    .and(VER_STATUS.eq("DRAFT"))
                    .and(VER_VERSION.eq(expectedVersion))
            )
            .execute()

    fun replaceActiveVersions(documentId: Long, exceptVersionId: Long): List<Long> =
        dsl.update(DMS_DOCUMENT_VERSIONS)
            .set(VER_STATUS, "REPLACED")
            .set(VER_VERSION, VER_VERSION.plus(1L))
            .where(
                VER_DOCUMENT_ID.eq(documentId)
                    .and(VER_STATUS.eq("ACTIVE"))
                    .and(VER_ID.ne(exceptVersionId))
            )
            .returningResult(VER_ID)
            .fetch(VER_ID)
            .filterNotNull()

    fun activateVersion(documentId: Long, versionId: Long, expectedVersion: Long): Int =
        dsl.update(DMS_DOCUMENT_VERSIONS)
            .set(VER_STATUS, "ACTIVE")
            .set(VER_VERSION, VER_VERSION.plus(1L))
            .where(
                VER_ID.eq(versionId)
                    .and(VER_DOCUMENT_ID.eq(documentId))
                    .and(VER_STATUS.eq("APPROVED"))
                    .and(VER_VERSION.eq(expectedVersion))
            )
            .execute()

    fun cancelVersion(documentId: Long, versionId: Long, expectedVersion: Long): Int =
        dsl.update(DMS_DOCUMENT_VERSIONS)
            .set(VER_STATUS, "CANCELLED")
            .set(VER_VERSION, VER_VERSION.plus(1L))
            .where(
                VER_ID.eq(versionId)
                    .and(VER_DOCUMENT_ID.eq(documentId))
                    .and(VER_STATUS.eq("DRAFT"))
                    .and(VER_VERSION.eq(expectedVersion))
            )
            .execute()

    fun addHistory(
        versionId: Long,
        action: String,
        fromStatus: String?,
        toStatus: String?,
        reason: String?,
        changedBy: Long,
        now: OffsetDateTime
    ) {
        dsl.insertInto(DMS_DOCUMENT_VERSION_HISTORY)
            .set(HIST_VERSION_ID, versionId)
            .set(HIST_ACTION, action)
            .set(HIST_FROM_STATUS, fromStatus)
            .set(HIST_TO_STATUS, toStatus)
            .set(HIST_REASON, reason)
            .set(HIST_CHANGED_BY, changedBy)
            .set(HIST_CREATED_AT, now)
            .execute()
    }

    fun listVersionHistory(versionId: Long): List<DocumentVersionHistoryRow> =
        dsl.selectFrom(DMS_DOCUMENT_VERSION_HISTORY)
            .where(HIST_VERSION_ID.eq(versionId))
            .orderBy(HIST_CREATED_AT.asc(), HIST_ID.asc())
            .fetch { r ->
                DocumentVersionHistoryRow(
                    id = r.get(HIST_ID)!!,
                    versionId = r.get(HIST_VERSION_ID)!!,
                    action = r.get(HIST_ACTION)!!,
                    fromStatus = r.get(HIST_FROM_STATUS),
                    toStatus = r.get(HIST_TO_STATUS),
                    reason = r.get(HIST_REASON),
                    changedBy = r.get(HIST_CHANGED_BY)!!,
                    createdAt = r.get(HIST_CREATED_AT)!!
                )
            }

    fun insertLink(
        documentId: Long,
        linkType: String,
        targetId: Long,
        createdBy: Long,
        now: OffsetDateTime
    ): Long {
        val column = when (linkType) {
            "PROJECT" -> LINK_PROJECT_ID
            "TASK" -> LINK_TASK_ID
            "PRODUCT_MODEL" -> LINK_PRODUCT_MODEL_ID
            "BOM_REVISION" -> LINK_BOM_REVISION_ID
            "DEMAND" -> LINK_DEMAND_ID
            "NOMENCLATURE" -> LINK_NOMENCLATURE_ID
            else -> throw IllegalArgumentException("Unsupported link type: $linkType")
        }
        return dsl.insertInto(DMS_DOCUMENT_LINKS)
            .set(LINK_DOCUMENT_ID, documentId)
            .set(column, targetId)
            .set(LINK_CREATED_BY, createdBy)
            .set(LINK_CREATED_AT, now)
            .returningResult(LINK_ID)
            .fetchOne()!!
            .value1()!!
    }

    fun findLink(documentId: Long, linkId: Long): DocumentLinkRow? =
        dsl.fetchOne("$LINK_SELECT WHERE document_id = ? AND id = ?", documentId, linkId)
            ?.let(::mapLink)

    fun listLinks(documentId: Long): List<DocumentLinkRow> =
        dsl.fetch("$LINK_SELECT WHERE document_id = ? ORDER BY id", documentId)
            .map(::mapLink)

    fun deleteLink(documentId: Long, linkId: Long): Int =
        dsl.deleteFrom(DMS_DOCUMENT_LINKS)
            .where(LINK_DOCUMENT_ID.eq(documentId).and(LINK_ID.eq(linkId)))
            .execute()

    fun linkTargetExists(linkType: String, targetId: Long): Boolean? =
        when (linkType) {
            "PROJECT" -> dsl.fetchExists(
                DSL.selectOne().from(PLANNING_PROJECTS).where(ID_FIELD.eq(targetId))
            )
            "TASK" -> dsl.fetchExists(
                DSL.selectOne().from(PLANNING_TASKS).where(ID_FIELD.eq(targetId))
            )
            "NOMENCLATURE" -> dsl.fetchExists(
                DSL.selectOne().from(CATALOG_NOMENCLATURE).where(ID_FIELD.eq(targetId))
            )
            // Deferred modules (production, procurement) are not yet migrated into rewrite DB
            "PRODUCT_MODEL", "BOM_REVISION", "DEMAND" -> null
            else -> false
        }

    fun canReadProject(projectId: Long, userId: Long): Boolean =
        dsl.fetchExists(
            DSL.selectOne()
                .from(PLANNING_PROJECTS)
                .where(
                    DSL.field(DSL.name("planning", "projects", "id"), Long::class.javaObjectType).eq(projectId)
                        .and(
                            DSL.field(DSL.name("planning", "projects", "owner_id"), Long::class.javaObjectType).eq(userId)
                                .or(
                                    DSL.exists(
                                        DSL.selectOne()
                                            .from(PLANNING_PROJECT_MEMBERS)
                                            .where(
                                                DSL.field(DSL.name("planning", "project_members", "project_id"), Long::class.javaObjectType).eq(projectId)
                                                    .and(DSL.field(DSL.name("planning", "project_members", "user_id"), Long::class.javaObjectType).eq(userId))
                                            )
                                    )
                                )
                        )
                )
        )

    fun canReadTask(taskId: Long, userId: Long): Boolean {
        val task = dsl.select(
            DSL.field(DSL.name("created_by"), Long::class.javaObjectType),
            DSL.field(DSL.name("assignee_id"), Long::class.javaObjectType),
            DSL.field(DSL.name("reviewer_id"), Long::class.javaObjectType),
            DSL.field(DSL.name("project_id"), Long::class.javaObjectType)
        )
            .from(PLANNING_TASKS)
            .where(ID_FIELD.eq(taskId))
            .fetchOne() ?: return false
        val createdBy = task.value1()
        val assigneeId = task.value2()
        val reviewerId = task.value3()
        val projectId = task.value4()
        if (createdBy == userId || assigneeId == userId || reviewerId == userId) {
            return true
        }
        return projectId != null && canReadProject(projectId, userId)
    }

    fun logDownload(
        versionId: Long,
        userId: Long,
        ipAddress: String?,
        userAgent: String?,
        now: OffsetDateTime
    ) {
        dsl.insertInto(DMS_DOCUMENT_DOWNLOAD_LOG)
            .set(DL_VERSION_ID, versionId)
            .set(DL_USER_ID, userId)
            .set(DL_IP_ADDRESS, ipAddress?.take(64))
            .set(DL_USER_AGENT, userAgent)
            .set(DL_DOWNLOADED_AT, now)
            .execute()
    }

    fun listDownloadsForDocument(documentId: Long, limit: Int = 200): List<DocumentDownloadLogRow> =
        dsl.select(
            DL_ID,
            DL_VERSION_ID,
            DL_USER_ID,
            DL_IP_ADDRESS,
            DL_USER_AGENT,
            DL_DOWNLOADED_AT
        )
            .from(DMS_DOCUMENT_DOWNLOAD_LOG)
            .join(DMS_DOCUMENT_VERSIONS).on(VER_ID.eq(DL_VERSION_ID))
            .where(VER_DOCUMENT_ID.eq(documentId))
            .orderBy(DL_DOWNLOADED_AT.desc(), DL_ID.desc())
            .limit(limit)
            .fetch { r ->
                DocumentDownloadLogRow(
                    id = r.get(DL_ID)!!,
                    versionId = r.get(DL_VERSION_ID)!!,
                    userId = r.get(DL_USER_ID)!!,
                    ipAddress = r.get(DL_IP_ADDRESS),
                    userAgent = r.get(DL_USER_AGENT),
                    downloadedAt = r.get(DL_DOWNLOADED_AT)!!
                )
            }

    fun listTemplates(): List<DocumentTemplateRow> =
        dsl.selectFrom(DMS_DOCUMENT_TEMPLATES)
            .orderBy(TPL_CODE.asc(), TPL_ID.asc())
            .fetch(::mapTemplate)

    fun insertTemplate(
        code: String,
        name: String,
        docType: String,
        confidentiality: String,
        description: String?,
        createdBy: Long,
        now: OffsetDateTime
    ): DocumentTemplateRow {
        val id = dsl.insertInto(DMS_DOCUMENT_TEMPLATES)
            .set(TPL_CODE, code)
            .set(TPL_NAME, name)
            .set(TPL_DOC_TYPE, docType)
            .set(TPL_CONFIDENTIALITY, confidentiality)
            .set(TPL_DESCRIPTION, description)
            .set(TPL_ACTIVE, true)
            .set(TPL_CREATED_BY, createdBy)
            .set(TPL_CREATED_AT, now)
            .returningResult(TPL_ID)
            .fetchOne()!!
            .value1()!!
        return dsl.selectFrom(DMS_DOCUMENT_TEMPLATES)
            .where(TPL_ID.eq(id))
            .fetchOne()!!
            .let(::mapTemplate)
    }

    fun findCommand(actorId: Long, operation: String, clientKey: String): CommandRecord? =
        dsl.select(CMD_ID, CMD_ACTOR_ID, CMD_OPERATION, CMD_CLIENT_KEY, CMD_DIGEST, CMD_STATUS, CMD_RESULT)
            .from(PLATFORM_COMMAND)
            .where(
                CMD_ACTOR_ID.eq(actorId)
                    .and(CMD_OPERATION.eq(operation))
                    .and(CMD_CLIENT_KEY.eq(clientKey))
            )
            .fetchOne { r ->
                CommandRecord(
                    id = r.get(CMD_ID)!!,
                    actorId = r.get(CMD_ACTOR_ID)!!,
                    operation = r.get(CMD_OPERATION)!!,
                    clientKey = r.get(CMD_CLIENT_KEY)!!,
                    digest = r.get(CMD_DIGEST)!!,
                    status = r.get(CMD_STATUS)!!,
                    resultJson = r.get(CMD_RESULT)!!.data()
                )
            }

    fun saveCommand(
        actorId: Long,
        operation: String,
        clientKey: String,
        digest: String,
        status: Int,
        resultJson: String,
        now: OffsetDateTime
    ): UUID =
        dsl.insertInto(PLATFORM_COMMAND)
            .set(CMD_ACTOR_ID, actorId)
            .set(CMD_OPERATION, operation)
            .set(CMD_CLIENT_KEY, clientKey)
            .set(CMD_DIGEST, digest)
            .set(CMD_STATUS, status)
            .set(CMD_RESULT, JSONB.valueOf(resultJson))
            .set(CMD_CREATED_AT, now)
            .returningResult(CMD_ID)
            .fetchOne()!!
            .value1()!!

    private fun mapDocument(r: Record): DocumentRow = DocumentRow(
        id = r.get(DOC_ID)!!,
        number = r.get(DOC_NUMBER)!!,
        name = r.get(DOC_NAME)!!,
        docType = r.get(DOC_TYPE)!!,
        description = r.get(DOC_DESCRIPTION),
        authorId = r.get(DOC_AUTHOR_ID),
        ownerId = r.get(DOC_OWNER_ID)!!,
        status = r.get(DOC_STATUS)!!,
        confidentiality = r.get(DOC_CONFIDENTIALITY)!!,
        retentionUntil = r.get(DOC_RETENTION_UNTIL.name, LocalDate::class.java),
        currentVersionId = r.get(DOC_CURRENT_VERSION_ID),
        createdBy = r.get(DOC_CREATED_BY)!!,
        createdAt = r.get(DOC_CREATED_AT)!!,
        updatedAt = r.get(DOC_UPDATED_AT)!!,
        version = r.get(DOC_VERSION)!!
    )

    private fun mapVersion(r: Record): DocumentVersionRow = DocumentVersionRow(
        id = r.get(VER_ID)!!,
        documentId = r.get(VER_DOCUMENT_ID)!!,
        versionNumber = r.get(VER_NUMBER)!!,
        status = r.get(VER_STATUS)!!,
        changeReason = r.get(VER_CHANGE_REASON),
        fileId = r.get(VER_FILE_ID),
        fileName = r.get(VER_FILE_NAME)!!,
        mimeType = r.get(VER_MIME_TYPE),
        sizeBytes = r.get(VER_SIZE_BYTES),
        sha256 = r.get(VER_SHA256),
        approvedBy = r.get(VER_APPROVED_BY),
        approvedAt = r.get(VER_APPROVED_AT),
        createdBy = r.get(VER_CREATED_BY)!!,
        createdAt = r.get(VER_CREATED_AT)!!,
        version = r.get(VER_VERSION)!!
    )

    private fun mapLink(r: Record): DocumentLinkRow = DocumentLinkRow(
        id = r.get("id", Long::class.javaObjectType)!!,
        documentId = r.get("document_id", Long::class.javaObjectType)!!,
        linkType = r.get("link_type", String::class.java)!!,
        targetId = r.get("target_id", Long::class.javaObjectType)!!,
        createdBy = r.get("created_by", Long::class.javaObjectType)!!,
        createdAt = r.get("created_at", OffsetDateTime::class.java)!!
    )

    private fun mapTemplate(r: Record): DocumentTemplateRow = DocumentTemplateRow(
        id = r.get(TPL_ID)!!,
        code = r.get(TPL_CODE)!!,
        name = r.get(TPL_NAME)!!,
        docType = r.get(TPL_DOC_TYPE)!!,
        confidentiality = r.get(TPL_CONFIDENTIALITY)!!,
        description = r.get(TPL_DESCRIPTION),
        active = r.get(TPL_ACTIVE)!!,
        createdBy = r.get(TPL_CREATED_BY)!!,
        createdAt = r.get(TPL_CREATED_AT)!!
    )

    companion object {
        private val ID_FIELD = DSL.field(DSL.name("id"), Long::class.javaObjectType)

        private val IAM_USERS = DSL.table(DSL.name("iam", "users"))
        private val PLANNING_PROJECTS = DSL.table(DSL.name("planning", "projects"))
        private val PLANNING_PROJECT_MEMBERS = DSL.table(DSL.name("planning", "project_members"))
        private val PLANNING_TASKS = DSL.table(DSL.name("planning", "tasks"))
        private val CATALOG_NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))

        private val PLATFORM_BLOB = DSL.table(DSL.name("platform", "blob"))
        private val BLOB_ID = DSL.field(DSL.name("platform", "blob", "id"), Long::class.javaObjectType)
        private val BLOB_OBJECT_KEY = DSL.field(DSL.name("platform", "blob", "object_key"), String::class.java)
        private val BLOB_SHA256 = DSL.field(DSL.name("platform", "blob", "sha256"), String::class.java)
        private val BLOB_SIZE_BYTES = DSL.field(DSL.name("platform", "blob", "size_bytes"), Long::class.javaObjectType)
        private val BLOB_STATE = DSL.field(DSL.name("platform", "blob", "state"), String::class.java)
        private val BLOB_CREATED_AT = DSL.field(DSL.name("platform", "blob", "created_at"), OffsetDateTime::class.java)

        private val PLATFORM_COMMAND = DSL.table(DSL.name("platform", "command"))
        private val CMD_ID = DSL.field(DSL.name("platform", "command", "id"), UUID::class.java)
        private val CMD_ACTOR_ID = DSL.field(DSL.name("platform", "command", "actor_id"), Long::class.javaObjectType)
        private val CMD_OPERATION = DSL.field(DSL.name("platform", "command", "operation"), String::class.java)
        private val CMD_CLIENT_KEY = DSL.field(DSL.name("platform", "command", "client_key"), String::class.java)
        private val CMD_DIGEST = DSL.field(DSL.name("platform", "command", "digest"), String::class.java)
        private val CMD_STATUS = DSL.field(DSL.name("platform", "command", "status"), Int::class.javaObjectType)
        private val CMD_RESULT = DSL.field(DSL.name("platform", "command", "result"), JSONB::class.java)
        private val CMD_CREATED_AT = DSL.field(DSL.name("platform", "command", "created_at"), OffsetDateTime::class.java)

        private val DMS_DOCUMENTS = DSL.table(DSL.name("dms", "documents"))
        private val DOC_ID = DSL.field(DSL.name("dms", "documents", "id"), Long::class.javaObjectType)
        private val DOC_NUMBER = DSL.field(DSL.name("dms", "documents", "number"), String::class.java)
        private val DOC_NAME = DSL.field(DSL.name("dms", "documents", "name"), String::class.java)
        private val DOC_TYPE = DSL.field(DSL.name("dms", "documents", "doc_type"), String::class.java)
        private val DOC_DESCRIPTION = DSL.field(DSL.name("dms", "documents", "description"), String::class.java)
        private val DOC_AUTHOR_ID = DSL.field(DSL.name("dms", "documents", "author_id"), Long::class.javaObjectType)
        private val DOC_OWNER_ID = DSL.field(DSL.name("dms", "documents", "owner_id"), Long::class.javaObjectType)
        private val DOC_STATUS = DSL.field(DSL.name("dms", "documents", "status"), String::class.java)
        private val DOC_CONFIDENTIALITY = DSL.field(DSL.name("dms", "documents", "confidentiality"), String::class.java)
        private val DOC_RETENTION_UNTIL = DSL.field(DSL.name("dms", "documents", "retention_until"), LocalDate::class.java)
        private val DOC_CURRENT_VERSION_ID = DSL.field(DSL.name("dms", "documents", "current_version_id"), Long::class.javaObjectType)
        private val DOC_CREATED_BY = DSL.field(DSL.name("dms", "documents", "created_by"), Long::class.javaObjectType)
        private val DOC_CREATED_AT = DSL.field(DSL.name("dms", "documents", "created_at"), OffsetDateTime::class.java)
        private val DOC_UPDATED_AT = DSL.field(DSL.name("dms", "documents", "updated_at"), OffsetDateTime::class.java)
        private val DOC_VERSION = DSL.field(DSL.name("dms", "documents", "version"), Long::class.javaObjectType)

        private val DMS_DOCUMENT_FILES = DSL.table(DSL.name("dms", "document_files"))
        private val FILE_ID = DSL.field(DSL.name("dms", "document_files", "id"), Long::class.javaObjectType)
        private val FILE_BLOB_ID = DSL.field(DSL.name("dms", "document_files", "blob_id"), Long::class.javaObjectType)
        private val FILE_NAME = DSL.field(DSL.name("dms", "document_files", "file_name"), String::class.java)
        private val FILE_MIME_TYPE = DSL.field(DSL.name("dms", "document_files", "mime_type"), String::class.java)
        private val FILE_UPLOADED_BY = DSL.field(DSL.name("dms", "document_files", "uploaded_by"), Long::class.javaObjectType)
        private val FILE_UPLOADED_AT = DSL.field(DSL.name("dms", "document_files", "uploaded_at"), OffsetDateTime::class.java)

        private val DMS_DOCUMENT_VERSIONS = DSL.table(DSL.name("dms", "document_versions"))
        private val VER_ID = DSL.field(DSL.name("dms", "document_versions", "id"), Long::class.javaObjectType)
        private val VER_DOCUMENT_ID = DSL.field(DSL.name("dms", "document_versions", "document_id"), Long::class.javaObjectType)
        private val VER_NUMBER = DSL.field(DSL.name("dms", "document_versions", "version_number"), Int::class.javaObjectType)
        private val VER_STATUS = DSL.field(DSL.name("dms", "document_versions", "status"), String::class.java)
        private val VER_CHANGE_REASON = DSL.field(DSL.name("dms", "document_versions", "change_reason"), String::class.java)
        private val VER_FILE_ID = DSL.field(DSL.name("dms", "document_versions", "file_id"), Long::class.javaObjectType)
        private val VER_FILE_NAME = DSL.field(DSL.name("dms", "document_versions", "file_name"), String::class.java)
        private val VER_MIME_TYPE = DSL.field(DSL.name("dms", "document_versions", "mime_type"), String::class.java)
        private val VER_SIZE_BYTES = DSL.field(DSL.name("dms", "document_versions", "size_bytes"), Long::class.javaObjectType)
        private val VER_SHA256 = DSL.field(DSL.name("dms", "document_versions", "sha256"), String::class.java)
        private val VER_APPROVED_BY = DSL.field(DSL.name("dms", "document_versions", "approved_by"), Long::class.javaObjectType)
        private val VER_APPROVED_AT = DSL.field(DSL.name("dms", "document_versions", "approved_at"), OffsetDateTime::class.java)
        private val VER_CREATED_BY = DSL.field(DSL.name("dms", "document_versions", "created_by"), Long::class.javaObjectType)
        private val VER_CREATED_AT = DSL.field(DSL.name("dms", "document_versions", "created_at"), OffsetDateTime::class.java)
        private val VER_VERSION = DSL.field(DSL.name("dms", "document_versions", "version"), Long::class.javaObjectType)

        private val DMS_DOCUMENT_LINKS = DSL.table(DSL.name("dms", "document_links"))
        private val LINK_ID = DSL.field(DSL.name("dms", "document_links", "id"), Long::class.javaObjectType)
        private val LINK_DOCUMENT_ID = DSL.field(DSL.name("dms", "document_links", "document_id"), Long::class.javaObjectType)
        private val LINK_PROJECT_ID = DSL.field(DSL.name("dms", "document_links", "project_id"), Long::class.javaObjectType)
        private val LINK_TASK_ID = DSL.field(DSL.name("dms", "document_links", "task_id"), Long::class.javaObjectType)
        private val LINK_PRODUCT_MODEL_ID = DSL.field(DSL.name("dms", "document_links", "product_model_id"), Long::class.javaObjectType)
        private val LINK_BOM_REVISION_ID = DSL.field(DSL.name("dms", "document_links", "bom_revision_id"), Long::class.javaObjectType)
        private val LINK_DEMAND_ID = DSL.field(DSL.name("dms", "document_links", "demand_id"), Long::class.javaObjectType)
        private val LINK_NOMENCLATURE_ID = DSL.field(DSL.name("dms", "document_links", "nomenclature_id"), Long::class.javaObjectType)
        private val LINK_CREATED_BY = DSL.field(DSL.name("dms", "document_links", "created_by"), Long::class.javaObjectType)
        private val LINK_CREATED_AT = DSL.field(DSL.name("dms", "document_links", "created_at"), OffsetDateTime::class.java)

        private val DMS_DOCUMENT_VERSION_HISTORY = DSL.table(DSL.name("dms", "document_version_history"))
        private val HIST_ID = DSL.field(DSL.name("dms", "document_version_history", "id"), Long::class.javaObjectType)
        private val HIST_VERSION_ID = DSL.field(DSL.name("dms", "document_version_history", "version_id"), Long::class.javaObjectType)
        private val HIST_ACTION = DSL.field(DSL.name("dms", "document_version_history", "action"), String::class.java)
        private val HIST_FROM_STATUS = DSL.field(DSL.name("dms", "document_version_history", "from_status"), String::class.java)
        private val HIST_TO_STATUS = DSL.field(DSL.name("dms", "document_version_history", "to_status"), String::class.java)
        private val HIST_REASON = DSL.field(DSL.name("dms", "document_version_history", "reason"), String::class.java)
        private val HIST_CHANGED_BY = DSL.field(DSL.name("dms", "document_version_history", "changed_by"), Long::class.javaObjectType)
        private val HIST_CREATED_AT = DSL.field(DSL.name("dms", "document_version_history", "created_at"), OffsetDateTime::class.java)

        private val DMS_DOCUMENT_DOWNLOAD_LOG = DSL.table(DSL.name("dms", "document_download_log"))
        private val DL_ID = DSL.field(DSL.name("dms", "document_download_log", "id"), Long::class.javaObjectType)
        private val DL_VERSION_ID = DSL.field(DSL.name("dms", "document_download_log", "version_id"), Long::class.javaObjectType)
        private val DL_USER_ID = DSL.field(DSL.name("dms", "document_download_log", "user_id"), Long::class.javaObjectType)
        private val DL_IP_ADDRESS = DSL.field(DSL.name("dms", "document_download_log", "ip_address"), String::class.java)
        private val DL_USER_AGENT = DSL.field(DSL.name("dms", "document_download_log", "user_agent"), String::class.java)
        private val DL_DOWNLOADED_AT = DSL.field(DSL.name("dms", "document_download_log", "downloaded_at"), OffsetDateTime::class.java)

        private val DMS_DOCUMENT_TEMPLATES = DSL.table(DSL.name("dms", "document_templates"))
        private val TPL_ID = DSL.field(DSL.name("dms", "document_templates", "id"), Long::class.javaObjectType)
        private val TPL_CODE = DSL.field(DSL.name("dms", "document_templates", "code"), String::class.java)
        private val TPL_NAME = DSL.field(DSL.name("dms", "document_templates", "name"), String::class.java)
        private val TPL_DOC_TYPE = DSL.field(DSL.name("dms", "document_templates", "doc_type"), String::class.java)
        private val TPL_CONFIDENTIALITY = DSL.field(DSL.name("dms", "document_templates", "confidentiality"), String::class.java)
        private val TPL_DESCRIPTION = DSL.field(DSL.name("dms", "document_templates", "description"), String::class.java)
        private val TPL_ACTIVE = DSL.field(DSL.name("dms", "document_templates", "active"), Boolean::class.javaObjectType)
        private val TPL_CREATED_BY = DSL.field(DSL.name("dms", "document_templates", "created_by"), Long::class.javaObjectType)
        private val TPL_CREATED_AT = DSL.field(DSL.name("dms", "document_templates", "created_at"), OffsetDateTime::class.java)

        private const val LINK_SELECT = """
            SELECT id, document_id,
                CASE
                    WHEN project_id IS NOT NULL THEN 'PROJECT'
                    WHEN task_id IS NOT NULL THEN 'TASK'
                    WHEN product_model_id IS NOT NULL THEN 'PRODUCT_MODEL'
                    WHEN bom_revision_id IS NOT NULL THEN 'BOM_REVISION'
                    WHEN demand_id IS NOT NULL THEN 'DEMAND'
                    ELSE 'NOMENCLATURE'
                END AS link_type,
                COALESCE(project_id, task_id, product_model_id, bom_revision_id, demand_id, nomenclature_id) AS target_id,
                created_by, created_at
            FROM dms.document_links
        """
    }
}
