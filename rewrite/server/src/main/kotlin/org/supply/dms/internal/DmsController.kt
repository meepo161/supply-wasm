package org.supply.dms.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.supply.dms.api.CreateDocumentLinkRequest
import org.supply.dms.api.CreateDocumentRequest
import org.supply.dms.api.CreateDocumentTemplateRequest
import org.supply.dms.api.DocumentDownloadLogDto
import org.supply.dms.api.DocumentDto
import org.supply.dms.api.DocumentLinkDto
import org.supply.dms.api.DocumentTemplateDto
import org.supply.dms.api.DocumentVersionDto
import org.supply.dms.api.DocumentVersionHistoryDto
import org.supply.dms.api.UpdateDocumentRequest
import org.supply.dms.api.VersionTransitionRequest
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard
import java.nio.charset.StandardCharsets

/**
 * Контроллер вертикального среза DMS:
 * F004–F005, F129–F139, F158–F159 (docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1")
class DmsController(
    private val dmsService: DmsService,
    private val permissionGuard: PermissionGuard
) {

    // --- F129: POST /api/v1/documents ---
    @PostMapping("/documents")
    fun createDocument(
        @Valid @RequestBody request: CreateDocumentRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DocumentDto>> {
        val principal = permissionGuard.currentSubject()
        val created = dmsService.create(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest),
            idempotencyKey = idempotencyKey
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // --- F130: GET /api/v1/documents ---
    @GetMapping("/documents")
    fun listDocuments(
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) docType: String?,
        @RequestParam(required = false) confidentiality: String?,
        @RequestParam(required = false) search: String?,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<PageResponse<DocumentDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = dmsService.list(
                principal = principal,
                status = status,
                docType = docType,
                confidentiality = confidentiality,
                search = search,
                sort = sort,
                cursor = cursor,
                limit = limit
            )
        )
    }

    // --- F158: GET /api/v1/documents/templates ---
    @GetMapping("/documents/templates")
    fun listTemplatesAlias(): ApiResponse<List<DocumentTemplateDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = dmsService.listTemplates())
    }

    // --- F159: POST /api/v1/documents/templates ---
    @PostMapping("/documents/templates")
    fun createTemplateAlias(
        @Valid @RequestBody request: CreateDocumentTemplateRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DocumentTemplateDto>> {
        val principal = permissionGuard.requirePermission("documents", "manage")
        val created = dmsService.createTemplate(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // --- F004: GET /api/v1/document-templates ---
    @GetMapping("/document-templates")
    fun listTemplates(): ApiResponse<List<DocumentTemplateDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = dmsService.listTemplates())
    }

    // --- F005: POST /api/v1/document-templates ---
    @PostMapping("/document-templates")
    fun createTemplate(
        @Valid @RequestBody request: CreateDocumentTemplateRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DocumentTemplateDto>> {
        val principal = permissionGuard.requirePermission("documents", "manage")
        val created = dmsService.createTemplate(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // --- F131: GET /api/v1/documents/{id} ---
    @GetMapping("/documents/{id}")
    fun getDocument(@PathVariable id: Long): ApiResponse<DocumentDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = dmsService.get(id, principal))
    }

    // --- F132: POST /api/v1/documents/{id}/update ---
    @PostMapping("/documents/{id}/update")
    fun updateDocument(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateDocumentRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DocumentDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = dmsService.update(
                id = id,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // --- F133: POST /api/v1/documents/{id}/versions ---
    @PostMapping("/documents/{id}/versions", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun uploadVersion(
        @PathVariable id: Long,
        @RequestPart("file") file: MultipartFile,
        @RequestParam(required = false) changeReason: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DocumentVersionDto>> {
        val principal = permissionGuard.currentSubject()
        val version = file.inputStream.use { stream ->
            dmsService.uploadVersion(
                documentId = id,
                originalFileName = file.originalFilename,
                contentType = file.contentType,
                changeReason = changeReason,
                inputStream = stream,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = version))
    }

    // --- F134: POST /api/v1/documents/{id}/versions/{versionId}/approve ---
    @PostMapping("/documents/{id}/versions/{versionId}/approve")
    fun approveVersion(
        @PathVariable id: Long,
        @PathVariable versionId: Long,
        @Valid @RequestBody request: VersionTransitionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DocumentVersionDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = dmsService.approve(
                documentId = id,
                versionId = versionId,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // --- F135: POST /api/v1/documents/{id}/versions/{versionId}/activate ---
    @PostMapping("/documents/{id}/versions/{versionId}/activate")
    fun activateVersion(
        @PathVariable id: Long,
        @PathVariable versionId: Long,
        @Valid @RequestBody request: VersionTransitionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DocumentVersionDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = dmsService.activate(
                documentId = id,
                versionId = versionId,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // --- F136: POST /api/v1/documents/{id}/versions/{versionId}/cancel ---
    @PostMapping("/documents/{id}/versions/{versionId}/cancel")
    fun cancelVersion(
        @PathVariable id: Long,
        @PathVariable versionId: Long,
        @Valid @RequestBody request: VersionTransitionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DocumentVersionDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = dmsService.cancel(
                documentId = id,
                versionId = versionId,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // --- F137: POST /api/v1/documents/{id}/links ---
    @PostMapping("/documents/{id}/links")
    fun addLink(
        @PathVariable id: Long,
        @Valid @RequestBody request: CreateDocumentLinkRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DocumentLinkDto>> {
        val principal = permissionGuard.currentSubject()
        val link = dmsService.addLink(
            documentId = id,
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = link))
    }

    // --- F138: DELETE /api/v1/documents/{id}/links/{linkId} ---
    @DeleteMapping("/documents/{id}/links/{linkId}")
    fun removeLink(
        @PathVariable id: Long,
        @PathVariable linkId: Long,
        httpRequest: HttpServletRequest
    ): ApiResponse<DocumentLinkDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = dmsService.removeLink(
                documentId = id,
                linkId = linkId,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // --- F139: GET /api/v1/document-versions/{versionId}/download ---
    @GetMapping("/document-versions/{versionId}/download")
    fun downloadVersion(
        @PathVariable versionId: Long,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ByteArray> {
        val principal = permissionGuard.currentSubject()
        val downloaded = dmsService.download(
            versionId = versionId,
            ipAddress = httpRequest.remoteAddr,
            userAgent = httpRequest.getHeader(HttpHeaders.USER_AGENT),
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        val mediaType = runCatching { MediaType.parseMediaType(downloaded.mimeType) }
            .getOrDefault(MediaType.APPLICATION_OCTET_STREAM)
        val contentDisposition = ContentDisposition.attachment()
            .filename(downloaded.fileName, StandardCharsets.UTF_8)
            .build()
        return ResponseEntity.ok()
            .contentType(mediaType)
            .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition.toString())
            .header("X-Content-Type-Options", "nosniff")
            .body(downloaded.content)
    }

    // --- Version lifecycle history ---
    @GetMapping("/documents/{id}/versions/{versionId}/history")
    fun versionHistory(
        @PathVariable id: Long,
        @PathVariable versionId: Long
    ): ApiResponse<List<DocumentVersionHistoryDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = dmsService.versionHistory(id, versionId, principal))
    }

    // --- Document download audit log ---
    @GetMapping("/documents/{id}/downloads")
    fun downloadLog(@PathVariable id: Long): ApiResponse<List<DocumentDownloadLogDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = dmsService.downloadLog(id, principal))
    }
}
