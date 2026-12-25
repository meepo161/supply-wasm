package org.supply.approval

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import org.jooq.DSLContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.supply.approval.api.ApprovalAssigneeRequest
import org.supply.approval.api.ApprovalAssigneeType
import org.supply.approval.api.ApprovalDecision
import org.supply.approval.api.ApprovalDecisionPolicy
import org.supply.approval.api.ApprovalTargetPort
import org.supply.approval.api.ApprovalTemplateStageRequest
import org.supply.approval.api.CancelApprovalRouteRequest
import org.supply.approval.api.CreateApprovalTemplateRequest
import org.supply.approval.api.CreateDelegationRequest
import org.supply.approval.api.StartApprovalRouteRequest
import org.supply.approval.api.SubmitApprovalDecisionRequest
import org.supply.approval.internal.ApprovalRepository
import org.supply.approval.internal.ApprovalService
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class ApprovalServiceTest {

    private val fixedClock: Clock = Clock.fixed(Instant.parse("2026-12-25T12:00:00Z"), ZoneOffset.UTC)
    private val objectMapper: ObjectMapper = ObjectMapper().registerKotlinModule()
    private val repository: ApprovalRepository = mock(ApprovalRepository::class.java)
    private val dsl: DSLContext = mock(DSLContext::class.java)
    private val auditPort = object : AuditPort {
        override fun record(event: AuditEvent) = Unit
    }

    private val stubDocPort = object : ApprovalTargetPort {
        override val targetType: String = "DOCUMENT"
        override fun ensureStartAllowed(targetId: Long, principal: SubjectPrincipal): Long = 0L
        override fun ensureReadAllowed(targetId: Long, principal: SubjectPrincipal) = Unit
        override fun currentTargetVersion(targetId: Long): Long = 0L
        override fun completeApproval(targetId: Long, expectedVersion: Long, decidedBy: Long) = Unit
    }

    private val service = ApprovalService(
        repository = repository,
        ports = listOf(stubDocPort),
        auditPort = auditPort,
        dsl = dsl,
        objectMapper = objectMapper,
        clock = fixedClock
    )

    private fun subject(userId: Long, permissions: Set<String> = emptySet()) = SubjectPrincipal(
        userId = userId,
        login = "user_$userId",
        fullName = "User $userId",
        email = null,
        departmentId = null,
        active = true,
        version = 0L,
        roleIds = emptySet(),
        permissions = permissions,
        sessionId = UUID.randomUUID(),
        csrfToken = "csrf-test"
    )

    @Test
    fun `createTemplate rejects missing permission`() {
        val request = CreateApprovalTemplateRequest(
            code = "TPL_1",
            name = "Шаблон",
            targetType = "DOCUMENT",
            stages = listOf(
                ApprovalTemplateStageRequest(
                    stageNo = 1,
                    name = "Этап 1",
                    decisionPolicy = ApprovalDecisionPolicy.ANY,
                    assignees = listOf(ApprovalAssigneeRequest(type = ApprovalAssigneeType.USER, userId = "1"))
                )
            )
        )
        assertThrows(ForbiddenException::class.java) {
            service.createTemplate(request, subject(1L), "trace-1")
        }
    }

    @Test
    fun `createTemplate rejects unsupported target type`() {
        val request = CreateApprovalTemplateRequest(
            code = "TPL_BAD",
            name = "Шаблон",
            targetType = "UNKNOWN_TYPE",
            stages = listOf(
                ApprovalTemplateStageRequest(
                    stageNo = 1,
                    name = "Этап 1",
                    decisionPolicy = ApprovalDecisionPolicy.ALL,
                    assignees = listOf(ApprovalAssigneeRequest(type = ApprovalAssigneeType.USER, userId = "1"))
                )
            )
        )
        val ex = assertThrows(ValidationException::class.java) {
            service.createTemplate(request, subject(1L, setOf("approvals:manage_templates")), "trace-1")
        }
        assertEquals("no_adapter", ex.details["targetType"])
    }

    @Test
    fun `startRoute rejects mismatched header and body idempotency keys`() {
        val request = StartApprovalRouteRequest(
            templateId = "1",
            targetType = "DOCUMENT",
            targetId = "10",
            idempotencyKey = "body-key"
        )
        val ex = assertThrows(ValidationException::class.java) {
            service.startRoute(request, subject(1L, setOf("approvals:start")), "trace-1", "header-key")
        }
        assertEquals("mismatch", ex.details["idempotencyKey"])
    }

    @Test
    fun `decide rejects REJECT and RETURN without comment`() {
        assertThrows(ValidationException::class.java) {
            service.decide(1L, SubmitApprovalDecisionRequest(ApprovalDecision.REJECT, "   "), subject(1L), "trace-1")
        }
        assertThrows(ValidationException::class.java) {
            service.decide(1L, SubmitApprovalDecisionRequest(ApprovalDecision.RETURN, null), subject(1L), "trace-1")
        }
    }

    @Test
    fun `cancelRoute rejects blank reason`() {
        assertThrows(ValidationException::class.java) {
            service.cancelRoute(1L, CancelApprovalRouteRequest("   "), subject(1L, setOf("approvals:cancel")), "trace-1")
        }
    }

    @Test
    fun `createDelegation rejects self delegation`() {
        val ex = assertThrows(ValidationException::class.java) {
            service.createDelegation(
                CreateDelegationRequest(
                    delegateId = "42",
                    endsAt = "2026-12-30T12:00:00Z"
                ),
                subject(42L),
                "trace-1"
            )
        }
        assertEquals("self", ex.details["delegateId"])
    }
}
