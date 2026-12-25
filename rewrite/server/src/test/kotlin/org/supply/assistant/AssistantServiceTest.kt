package org.supply.assistant

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.supply.assistant.api.AssistantActionDto
import org.supply.assistant.api.AssistantActionKind
import org.supply.assistant.api.AssistantChatRequestDto
import org.supply.assistant.api.AssistantConfirmDraftRequestDto
import org.supply.assistant.api.AssistantDeviceCodePollRequestDto
import org.supply.assistant.api.AssistantDomainPort
import org.supply.assistant.api.AssistantDraftDto
import org.supply.assistant.api.AssistantDraftLineDto
import org.supply.assistant.api.AssistantDraftSupplierDto
import org.supply.assistant.api.AssistantMessageDto
import org.supply.assistant.api.AssistantOAuthExchangeRequestDto
import org.supply.assistant.api.AssistantRole
import org.supply.assistant.api.AssistantSettingsDto
import org.supply.assistant.api.AssistantStepResult
import org.supply.assistant.api.UpdateAssistantSettingsRequest
import org.supply.assistant.internal.AssistantRepository
import org.supply.assistant.internal.AssistantService
import org.supply.assistant.internal.DraftExecutionRecord
import org.supply.assistant.internal.OAuthDeviceSessionRecord
import org.supply.assistant.internal.OAuthSessionRecord
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

class AssistantServiceTest {

    private lateinit var clock: Clock
    private lateinit var objectMapper: ObjectMapper
    private lateinit var fakeRepo: InMemoryAssistantRepository
    private lateinit var fakeDomain: FakeAssistantDomainPort
    private lateinit var recordedAudits: MutableList<AuditEvent>
    private lateinit var service: AssistantService

    private val admin = SubjectPrincipal(
        userId = 1L,
        login = "admin",
        fullName = "Администратор",
        email = "admin@example.local",
        departmentId = null,
        active = true,
        version = 0L,
        roleIds = setOf(1L),
        permissions = setOf("*:*"),
        sessionId = UUID.randomUUID(),
        csrfToken = "csrf-admin"
    )

    private val regularUser = SubjectPrincipal(
        userId = 2L,
        login = "user",
        fullName = "Обычный Пользователь",
        email = "user@example.local",
        departmentId = null,
        active = true,
        version = 0L,
        roleIds = setOf(2L),
        permissions = setOf("tasks:read"),
        sessionId = UUID.randomUUID(),
        csrfToken = "csrf-user"
    )

    @BeforeEach
    fun setUp() {
        clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC)
        objectMapper = ObjectMapper().registerKotlinModule()
        fakeRepo = InMemoryAssistantRepository(objectMapper)
        fakeDomain = FakeAssistantDomainPort()
        recordedAudits = mutableListOf()
        val auditPort = object : AuditPort {
            override fun record(event: AuditEvent) {
                recordedAudits += event
            }
        }
        service = AssistantService(fakeRepo, fakeDomain, auditPort, objectMapper, clock)
    }

    @Test
    fun `F018 status reflects enabled and disabled state`() {
        val enabled = service.status()
        assertTrue(enabled.available)
        assertTrue(enabled.model.contains("локальный режим"))

        service.updateSettings(admin, UpdateAssistantSettingsRequest(enabled = false), "t1")
        val disabled = service.status()
        assertFalse(disabled.available)
    }

    @Test
    fun `F019-F021 admin-only guard and optimistic version conflict`() {
        assertThrows(ForbiddenException::class.java) { service.listModels(regularUser) }
        assertThrows(ForbiddenException::class.java) { service.getSettings(regularUser) }
        assertThrows(ForbiddenException::class.java) {
            service.updateSettings(regularUser, UpdateAssistantSettingsRequest(model = "x"), "t1")
        }

        val models = service.listModels(admin)
        assertTrue(models.models.isNotEmpty())

        assertThrows(ValidationException::class.java) {
            service.updateSettings(admin, UpdateAssistantSettingsRequest(timeoutSeconds = 999), "t2")
        }

        val updated = service.updateSettings(admin, UpdateAssistantSettingsRequest(model = "test-model", version = 0L), "t3")
        assertEquals("test-model", updated.model)
        assertEquals(1L, updated.version)

        assertThrows(ConflictException::class.java) {
            service.updateSettings(admin, UpdateAssistantSettingsRequest(model = "stale", version = 0L), "t4")
        }
    }

    @Test
    fun `F017 F022-F026 offline OAuth and device flows validate state and disconnect`() {
        val start = service.startOAuth(admin, "t1")
        assertTrue(start.authorizeUrl.contains("mode=offline"))

        // Error param rejected
        assertThrows(ValidationException::class.java) {
            service.exchangeOAuthCode(
                admin,
                AssistantOAuthExchangeRequestDto(code = "abc", state = start.state),
                "t2",
                errorParam = "access_denied"
            )
        }

        // Wrong user rejected
        assertThrows(ForbiddenException::class.java) {
            service.exchangeOAuthCode(
                regularUser,
                AssistantOAuthExchangeRequestDto(code = "abc", state = start.state),
                "t3"
            )
        }

        // Valid exchange connects offline
        val connected = service.exchangeOAuthCode(
            admin,
            AssistantOAuthExchangeRequestDto(code = "code-123", state = start.state),
            "t4"
        )
        assertTrue(connected.oauthConnected)

        // Reuse rejected
        assertThrows(ValidationException::class.java) {
            service.exchangeOAuthCode(
                admin,
                AssistantOAuthExchangeRequestDto(code = "code-123", state = start.state),
                "t5"
            )
        }

        // Device flow
        val dev = service.startDeviceCodeOAuth(admin, "t6")
        val poll = service.pollDeviceCodeOAuth(
            admin,
            AssistantDeviceCodePollRequestDto(dev.deviceAuthId, dev.userCode),
            "t7"
        )
        assertEquals("APPROVED", poll.status)
        assertTrue(poll.settings?.oauthConnected == true)

        // Disconnect
        val disc = service.disconnectOAuth(admin, "t8")
        assertFalse(disc.oauthConnected)

        // Audit never stores token keys
        assertTrue(recordedAudits.all { ev -> ev.details.keys.none { it.lowercase().contains("token") } })
    }

    @Test
    fun `F030 chat creates draft without executing any writes and F027-F029 enforce ownership`() {
        val resp = service.chat(
            regularUser,
            AssistantChatRequestDto(
                messages = listOf(AssistantMessageDto(role = AssistantRole.USER, content = "Создай задачу Проверить склад"))
            )
        )
        assertNotNull(resp.conversationId)
        assertNotNull(resp.draft)
        assertFalse(resp.draft!!.executed)
        assertEquals(0, fakeDomain.executedActions.size)
        assertEquals(0, fakeDomain.createdSuppliers.size)

        val convId = resp.conversationId!!
        assertEquals(1, service.listConversations(regularUser).size)
        assertThrows(NotFoundException::class.java) { service.getConversation(admin, convId) }
        assertThrows(NotFoundException::class.java) { service.deleteConversation(admin, convId, "t1") }

        service.deleteConversation(regularUser, convId, "t2")
        assertThrows(NotFoundException::class.java) { service.deleteConversation(regularUser, convId, "t3") }
    }

    @Test
    fun `F031 confirm-draft enforces idempotency replay and conflict detection`() {
        val draft = AssistantDraftDto(
            draftId = "drf-001",
            title = "Поставка",
            summary = "Создать поставщика и позицию",
            supplier = AssistantDraftSupplierDto(name = "ООО Тест", inn = "7701234567"),
            lines = listOf(AssistantDraftLineDto(code = "MAT-1", name = "Болт М6", unit = "шт")),
            actions = listOf(
                AssistantActionDto(
                    kind = AssistantActionKind.CREATE_TASK,
                    label = "Создать задачу",
                    params = mapOf("title" to "Принять поставку")
                )
            )
        )

        // Header/body mismatch -> 400
        assertThrows(ValidationException::class.java) {
            service.confirmDraft(
                admin,
                AssistantConfirmDraftRequestDto(draft = draft, idempotencyKey = "body-key"),
                headerIdempotencyKey = "header-key",
                traceId = "t1"
            )
        }

        // First execution succeeds
        val first = service.confirmDraft(
            admin,
            AssistantConfirmDraftRequestDto(draft = draft),
            headerIdempotencyKey = "idem-1",
            traceId = "t2"
        )
        assertFalse(first.replayed)
        assertNotNull(first.createdSupplierId)
        assertEquals(1, first.createdNomenclatureCount)
        assertEquals(3, first.steps.size)
        assertEquals(1, fakeDomain.createdSuppliers.size)
        assertEquals(1, fakeDomain.createdNomenclature.size)
        assertEquals(1, fakeDomain.executedActions.size)

        // Replay with same key & payload returns cached result with NO duplicate writes
        val replay = service.confirmDraft(
            admin,
            AssistantConfirmDraftRequestDto(draft = draft.copy(executed = false)),
            headerIdempotencyKey = "idem-1",
            traceId = "t3"
        )
        assertTrue(replay.replayed)
        assertEquals(first.executionId, replay.executionId)
        assertEquals(1, fakeDomain.createdSuppliers.size)
        assertEquals(1, fakeDomain.createdNomenclature.size)
        assertEquals(1, fakeDomain.executedActions.size)

        // Replay without header key still caught by server-side draftId registry
        val replayByDraftId = service.confirmDraft(
            admin,
            AssistantConfirmDraftRequestDto(draft = draft),
            headerIdempotencyKey = null,
            traceId = "t4"
        )
        assertTrue(replayByDraftId.replayed)
        assertEquals(1, fakeDomain.createdSuppliers.size)

        // Same key with different payload -> 409 Conflict
        assertThrows(ConflictException::class.java) {
            service.confirmDraft(
                admin,
                AssistantConfirmDraftRequestDto(draft = draft.copy(title = "Изменённый заголовок")),
                headerIdempotencyKey = "idem-1",
                traceId = "t5"
            )
        }
    }

    @Test
    fun `F031 returns NO_CHANGES when supplier and nomenclature already exist`() {
        fakeDomain.existingSuppliers["7700000000"] = 42L
        fakeDomain.existingNomenclature["EXIST-1"] = 99L

        val draft = AssistantDraftDto(
            draftId = "drf-existing",
            title = "Повторная накладная",
            summary = "Все объекты уже есть",
            supplier = AssistantDraftSupplierDto(name = "ООО Есть", inn = "7700000000"),
            lines = listOf(AssistantDraftLineDto(code = "EXIST-1", name = "Уже есть"))
        )
        val resp = service.confirmDraft(admin, AssistantConfirmDraftRequestDto(draft = draft), "idem-ex", "t1")
        assertNull(resp.createdSupplierId)
        assertEquals(0, resp.createdNomenclatureCount)
        assertTrue(resp.steps.all { it.status == "SKIPPED" })
    }

    private class FakeAssistantDomainPort : AssistantDomainPort {
        val existingSuppliers = mutableMapOf<String, Long>()
        val existingNomenclature = mutableMapOf<String, Long>()
        val createdSuppliers = mutableListOf<AssistantDraftSupplierDto>()
        val createdNomenclature = mutableListOf<AssistantDraftLineDto>()
        val executedActions = mutableListOf<AssistantActionDto>()

        override fun findSupplierByInnOrName(inn: String?, name: String): Long? =
            inn?.let { existingSuppliers[it] } ?: existingSuppliers[name.lowercase()]

        override fun createSupplier(actor: SubjectPrincipal, supplier: AssistantDraftSupplierDto): Long {
            createdSuppliers += supplier
            val id = 100L + createdSuppliers.size
            supplier.inn?.let { existingSuppliers[it] = id }
            return id
        }

        override fun findNomenclatureByCode(code: String): Long? = existingNomenclature[code]

        override fun createNomenclature(actor: SubjectPrincipal, line: AssistantDraftLineDto): Long {
            createdNomenclature += line
            val id = 200L + createdNomenclature.size
            existingNomenclature[line.code] = id
            return id
        }

        override fun executeAction(actor: SubjectPrincipal, action: AssistantActionDto): AssistantStepResult {
            executedActions += action
            return AssistantStepResult(
                status = "SUCCEEDED",
                entityType = action.kind.name,
                entityId = executedActions.size.toString(),
                message = "Выполнено: ${action.label}",
                navigationTarget = "/tasks/${executedActions.size}"
            )
        }

        override fun searchEntities(actor: SubjectPrincipal, query: String): List<String> = emptyList()
    }

    private class InMemoryAssistantRepository(
        private val om: ObjectMapper
    ) : AssistantRepository(
        dsl = org.jooq.impl.DSL.using(org.jooq.SQLDialect.POSTGRES),
        objectMapper = om
    ) {
        private var settings = AssistantSettingsDto()
        private val oauthSessions = mutableMapOf<String, OAuthSessionRecord>()
        private val deviceSessions = mutableMapOf<String, OAuthDeviceSessionRecord>()
        private val conversations = mutableMapOf<Long, Pair<Long, String>>()
        private val messages = mutableMapOf<Long, MutableList<AssistantMessageDto>>()
        private val executions = mutableMapOf<Long, DraftExecutionRecord>()
        private val steps = mutableMapOf<Long, MutableList<org.supply.assistant.api.AssistantExecutionStepDto>>()
        private var seq = 1L

        override fun getSettings(): AssistantSettingsDto = settings

        override fun updateSettings(
            updated: AssistantSettingsDto,
            expectedVersion: Long?,
            actorId: Long,
            now: OffsetDateTime
        ): Int {
            if (expectedVersion != null && settings.version != expectedVersion) return 0
            settings = updated.copy(version = settings.version + 1L)
            return 1
        }

        override fun setOAuthConnected(connected: Boolean, actorId: Long, now: OffsetDateTime) {
            settings = settings.copy(oauthConnected = connected, version = settings.version + 1L)
        }

        override fun createOAuthSession(state: String, userId: Long, expiresAt: OffsetDateTime) {
            oauthSessions[state] = OAuthSessionRecord(seq++, state, userId, "PENDING", expiresAt)
        }

        override fun findOAuthSession(state: String): OAuthSessionRecord? = oauthSessions[state]

        override fun completeOAuthSession(id: Long, status: String, now: OffsetDateTime) {
            val entry = oauthSessions.entries.firstOrNull { it.value.id == id } ?: return
            oauthSessions[entry.key] = entry.value.copy(status = status)
        }

        override fun revokePendingOAuthSessions(now: OffsetDateTime) {
            oauthSessions.replaceAll { _, v -> if (v.status == "PENDING") v.copy(status = "REVOKED") else v }
            deviceSessions.replaceAll { _, v -> if (v.status == "PENDING") v.copy(status = "REVOKED") else v }
        }

        override fun createDeviceSession(
            deviceAuthId: String,
            userCode: String,
            verificationUrl: String,
            intervalSeconds: Int,
            userId: Long,
            expiresAt: OffsetDateTime
        ) {
            deviceSessions["$deviceAuthId:$userCode"] = OAuthDeviceSessionRecord(
                seq++, deviceAuthId, userCode, verificationUrl, intervalSeconds, userId, "PENDING", expiresAt
            )
        }

        override fun findDeviceSession(deviceAuthId: String, userCode: String): OAuthDeviceSessionRecord? =
            deviceSessions["$deviceAuthId:$userCode"]

        override fun updateDeviceSessionStatus(id: Long, status: String, now: OffsetDateTime) {
            val entry = deviceSessions.entries.firstOrNull { it.value.id == id } ?: return
            deviceSessions[entry.key] = entry.value.copy(status = status)
        }

        override fun listConversations(userId: Long): List<org.supply.assistant.api.AssistantConversationSummaryDto> =
            conversations.filter { it.value.first == userId }.map {
                org.supply.assistant.api.AssistantConversationSummaryDto(it.key, it.value.second, "2026-12-25T10:00:00Z")
            }

        override fun findConversationOwner(conversationId: Long): Pair<Long, String>? = conversations[conversationId]

        override fun getConversationDetail(conversationId: Long, userId: Long): org.supply.assistant.api.AssistantConversationDetailDto? {
            val conv = conversations[conversationId] ?: return null
            if (conv.first != userId) return null
            return org.supply.assistant.api.AssistantConversationDetailDto(
                id = conversationId,
                title = conv.second,
                messages = messages[conversationId].orEmpty()
            )
        }

        override fun createConversation(userId: Long, title: String, now: OffsetDateTime): Long {
            val id = seq++
            conversations[id] = userId to title
            messages[id] = mutableListOf()
            return id
        }

        override fun appendMessage(
            conversationId: Long,
            role: AssistantRole,
            content: String,
            toolUsed: String?,
            attachments: List<org.supply.assistant.api.AssistantAttachmentDto>,
            draft: AssistantDraftDto?,
            now: OffsetDateTime
        ) {
            messages.getOrPut(conversationId) { mutableListOf() } += AssistantMessageDto(
                role = role,
                content = content,
                toolUsed = toolUsed,
                attachments = attachments,
                draft = draft
            )
        }

        override fun deleteConversation(conversationId: Long, userId: Long): Boolean {
            val conv = conversations[conversationId] ?: return false
            if (conv.first != userId) return false
            conversations.remove(conversationId)
            messages.remove(conversationId)
            return true
        }

        override fun markDraftExecutedInConversation(
            conversationId: Long,
            draftId: String,
            executionSummary: String,
            now: OffsetDateTime
        ) {
            val list = messages[conversationId] ?: return
            for (i in list.indices) {
                val d = list[i].draft
                if (d != null && d.draftId == draftId) {
                    list[i] = list[i].copy(draft = d.copy(executed = true, executionSummary = executionSummary))
                    break
                }
            }
        }

        override fun findDraftExecutionByDraftId(draftId: String): DraftExecutionRecord? =
            executions.values.firstOrNull { it.draftId == draftId }

        override fun findDraftExecutionByIdempotencyKey(actorId: Long, idempotencyKey: String): DraftExecutionRecord? =
            executions.values.firstOrNull { it.actorId == actorId && it.idempotencyKey == idempotencyKey }

        override fun insertDraftExecution(
            draftId: String,
            actorId: Long,
            conversationId: Long?,
            idempotencyKey: String?,
            requestDigest: String,
            now: OffsetDateTime
        ): Long {
            val id = seq++
            executions[id] = DraftExecutionRecord(
                id = id,
                draftId = draftId,
                actorId = actorId,
                conversationId = conversationId,
                idempotencyKey = idempotencyKey,
                requestDigest = requestDigest,
                status = "IN_PROGRESS",
                summary = "",
                createdSupplierId = null,
                createdNomenclatureCount = 0,
                createdDemandNumber = null,
                navigationTarget = null,
                resultJson = "{}"
            )
            steps[id] = mutableListOf()
            return id
        }

        override fun insertExecutionStep(
            executionId: Long,
            step: org.supply.assistant.api.AssistantExecutionStepDto,
            now: OffsetDateTime
        ) {
            steps.getOrPut(executionId) { mutableListOf() } += step
        }

        override fun listExecutionSteps(executionId: Long): List<org.supply.assistant.api.AssistantExecutionStepDto> =
            steps[executionId].orEmpty()

        override fun completeDraftExecution(
            executionId: Long,
            status: String,
            response: org.supply.assistant.api.AssistantConfirmDraftResponseDto,
            now: OffsetDateTime
        ) {
            val existing = executions[executionId] ?: return
            executions[executionId] = existing.copy(
                status = status,
                summary = response.summary,
                createdSupplierId = response.createdSupplierId,
                createdNomenclatureCount = response.createdNomenclatureCount,
                createdDemandNumber = response.createdDemandNumber,
                navigationTarget = response.navigationTarget,
                resultJson = om.writeValueAsString(response)
            )
        }
    }
}
