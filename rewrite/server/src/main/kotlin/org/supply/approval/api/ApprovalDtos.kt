package org.supply.approval.api

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive

/**
 * Публичные DTO вертикального среза approval (F006–F016, F160–F162).
 * Идентификаторы bigint и версии сериализуются десятичными строками по docs/rewrite/09_API_SPECIFICATION.md.
 */

enum class ApprovalDecisionPolicy {
    ALL, ANY
}

enum class ApprovalAssigneeType {
    USER, ROLE
}

enum class ApprovalDecision {
    APPROVE, REJECT, RETURN
}

enum class ApprovalRouteStatus {
    ACTIVE, COMPLETED, REJECTED, RETURNED, CANCELLED
}

enum class ApprovalStageStatus {
    PENDING, ACTIVE, APPROVED, REJECTED, RETURNED, CANCELLED
}

data class ApprovalAssigneeRequest(
    @field:NotNull
    val type: ApprovalAssigneeType,
    val userId: String? = null,
    val roleId: String? = null
)

data class ApprovalTemplateStageRequest(
    @field:Positive
    val stageNo: Int,
    @field:NotBlank
    val name: String,
    @field:NotNull
    val decisionPolicy: ApprovalDecisionPolicy,
    @field:NotEmpty
    @field:Valid
    val assignees: List<ApprovalAssigneeRequest>
)

data class CreateApprovalTemplateRequest(
    @field:NotBlank
    val code: String,
    @field:NotBlank
    val name: String,
    @field:NotBlank
    val targetType: String,
    @field:NotEmpty
    @field:Valid
    val stages: List<ApprovalTemplateStageRequest>
)

data class ApprovalAssigneeDto(
    val id: String,
    val type: ApprovalAssigneeType,
    val userId: String?,
    val userFullName: String?,
    val roleId: String?,
    val roleName: String?
)

data class ApprovalTemplateStageDto(
    val id: String,
    val stageNo: Int,
    val name: String,
    val decisionPolicy: ApprovalDecisionPolicy,
    val assignees: List<ApprovalAssigneeDto>
)

data class ApprovalTemplateDto(
    val id: String,
    val code: String,
    val name: String,
    val targetType: String,
    val active: Boolean,
    val stages: List<ApprovalTemplateStageDto>,
    val createdAt: String,
    val createdBy: String,
    val version: String
)

data class StartApprovalRouteRequest(
    @field:NotBlank
    val templateId: String,
    @field:NotBlank
    val targetType: String,
    @field:NotBlank
    val targetId: String,
    val idempotencyKey: String? = null
)

data class SubmitApprovalDecisionRequest(
    @field:NotNull
    val decision: ApprovalDecision,
    val comment: String? = null
)

data class CancelApprovalRouteRequest(
    @field:NotBlank
    val reason: String
)

data class AddApprovalAssigneeRequest(
    @field:NotNull
    val type: ApprovalAssigneeType,
    val userId: String? = null,
    val roleId: String? = null
)

data class ApprovalStageDto(
    val id: String,
    val stageNo: Int,
    val name: String,
    val decisionPolicy: ApprovalDecisionPolicy,
    val status: ApprovalStageStatus,
    val assignees: List<ApprovalAssigneeDto>,
    val startedAt: String?,
    val completedAt: String?
)

data class ApprovalDecisionDto(
    val id: String,
    val stageId: String,
    val stageNo: Int,
    val decidedBy: String,
    val decidedByFullName: String?,
    val decision: ApprovalDecision,
    val comment: String?,
    val createdAt: String
)

data class ApprovalRouteDto(
    val id: String,
    val templateId: String,
    val targetType: String,
    val targetId: String,
    val targetVersion: String,
    val status: ApprovalRouteStatus,
    val currentStageNo: Int,
    val stages: List<ApprovalStageDto>,
    val decisions: List<ApprovalDecisionDto>,
    val startedBy: String,
    val startedAt: String,
    val completedAt: String?,
    val version: String
)

// --- F160–F162: Делегирование полномочий ---

data class CreateDelegationRequest(
    @field:NotBlank
    val delegateId: String,
    @field:NotBlank
    val endsAt: String,
    val startsAt: String? = null,
    val reason: String? = null
)

data class DelegationDto(
    val id: String,
    val delegatorId: String,
    val delegatorName: String,
    val delegateId: String,
    val delegateName: String,
    val startsAt: String,
    val endsAt: String,
    val reason: String?,
    val active: Boolean,
    val revokedAt: String?
)

data class RevokeDelegationResponse(
    val revoked: Boolean = true
)
