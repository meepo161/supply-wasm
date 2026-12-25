package org.supply.dms.api

import jakarta.validation.constraints.NotBlank

/**
 * Публичные DTO и перечисления вертикального среза DMS
 * (F004–F005, F129–F139, F158–F159, docs/rewrite/09_API_SPECIFICATION.md).
 * Идентификаторы bigint и версии сериализуются десятичными строками.
 */

enum class DocumentType {
    TECHNICAL_SPECIFICATION, CONTRACT, INVOICE, COMMERCIAL_OFFER,
    ORDER, WAYBILL, ACT, PRODUCT_PASSPORT, MANUAL, DRAWING,
    SPECIFICATION, TEST_PROTOCOL, MEMO, ORDER_DOC, REPORT,
    CERTIFICATE, PHOTO, OTHER
}

enum class DocumentStatus {
    DRAFT, ON_APPROVAL, APPROVED, ACTIVE, REPLACED, ARCHIVED, REJECTED
}

enum class DocumentConfidentiality {
    PUBLIC, INTERNAL, CONFIDENTIAL, SECRET
}

enum class DocumentVersionStatus {
    DRAFT, APPROVED, ACTIVE, REPLACED, CANCELLED
}

enum class DocumentLinkType {
    PROJECT, TASK, PRODUCT_MODEL, BOM_REVISION, DEMAND, NOMENCLATURE
}

data class DocumentVersionDto(
    val id: String,
    val documentId: String,
    val versionNumber: Int,
    val status: DocumentVersionStatus,
    val changeReason: String?,
    val fileId: String?,
    val fileName: String,
    val mimeType: String?,
    val sizeBytes: String?,
    val sha256: String?,
    val approvedBy: String?,
    val approvedAt: String?,
    val createdBy: String,
    val createdAt: String,
    val version: String
)

data class DocumentLinkDto(
    val id: String,
    val documentId: String,
    val linkType: DocumentLinkType,
    val targetId: String,
    val createdBy: String,
    val createdAt: String
)

data class DocumentDto(
    val id: String,
    val number: String,
    val name: String,
    val docType: DocumentType,
    val description: String?,
    val authorId: String?,
    val ownerId: String,
    val status: DocumentStatus,
    val confidentiality: DocumentConfidentiality,
    val retentionUntil: String?,
    val currentVersionId: String?,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String,
    val versions: List<DocumentVersionDto> = emptyList(),
    val links: List<DocumentLinkDto> = emptyList()
)

data class DocumentVersionHistoryDto(
    val id: String,
    val versionId: String,
    val action: String,
    val fromStatus: String?,
    val toStatus: String?,
    val reason: String?,
    val changedBy: String,
    val createdAt: String
)

data class DocumentDownloadLogDto(
    val id: String,
    val versionId: String,
    val userId: String,
    val ipAddress: String?,
    val userAgent: String?,
    val downloadedAt: String
)

data class DocumentTemplateDto(
    val id: String,
    val code: String,
    val name: String,
    val docType: DocumentType,
    val confidentiality: DocumentConfidentiality,
    val description: String?,
    val active: Boolean,
    val createdBy: String,
    val createdAt: String
)

data class CreateDocumentRequest(
    @field:NotBlank(message = "Название документа обязательно")
    val name: String,
    val docType: DocumentType,
    val description: String? = null,
    val ownerId: String? = null,
    val confidentiality: DocumentConfidentiality = DocumentConfidentiality.INTERNAL,
    val retentionUntil: String? = null
)

data class UpdateDocumentRequest(
    val version: String,
    val name: String? = null,
    val description: String? = null,
    val confidentiality: DocumentConfidentiality? = null,
    val retentionUntil: String? = null
)

data class CreateDocumentLinkRequest(
    val linkType: DocumentLinkType,
    val targetId: String
)

data class VersionTransitionRequest(
    val version: String,
    val reason: String? = null
)

data class CreateDocumentTemplateRequest(
    @field:NotBlank(message = "Код шаблона обязателен")
    val code: String,
    @field:NotBlank(message = "Название шаблона обязательно")
    val name: String,
    val docType: DocumentType,
    val confidentiality: DocumentConfidentiality = DocumentConfidentiality.INTERNAL,
    val description: String? = null
)
