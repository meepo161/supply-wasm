package org.supply.assistant.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import org.supply.assistant.api.AssistantAttachmentDto
import org.supply.assistant.api.AssistantConfirmDraftResponseDto
import org.supply.assistant.api.AssistantConversationDetailDto
import org.supply.assistant.api.AssistantConversationSummaryDto
import org.supply.assistant.api.AssistantDraftDto
import org.supply.assistant.api.AssistantExecutionStepDto
import org.supply.assistant.api.AssistantMessageDto
import org.supply.assistant.api.AssistantProviderType
import org.supply.assistant.api.AssistantRole
import org.supply.assistant.api.AssistantSettingsDto
import java.time.OffsetDateTime
import java.time.ZoneOffset

data class OAuthSessionRecord(
    val id: Long,
    val state: String,
    val userId: Long,
    val status: String,
    val expiresAt: OffsetDateTime
)

data class OAuthDeviceSessionRecord(
    val id: Long,
    val deviceAuthId: String,
    val userCode: String,
    val verificationUrl: String,
    val intervalSeconds: Int,
    val userId: Long,
    val status: String,
    val expiresAt: OffsetDateTime
)

data class DraftExecutionRecord(
    val id: Long,
    val draftId: String,
    val actorId: Long,
    val conversationId: Long?,
    val idempotencyKey: String?,
    val requestDigest: String,
    val status: String,
    val summary: String,
    val createdSupplierId: Long?,
    val createdNomenclatureCount: Int,
    val createdDemandNumber: String?,
    val navigationTarget: String?,
    val resultJson: String
)

@Repository
class AssistantRepository(
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper
) {

    // --- Settings ---

    fun getSettings(): AssistantSettingsDto {
        val row = dsl.select(
            S_ENABLED, S_PROVIDER, S_BASE_URL, S_MODEL, S_TIMEOUT,
            S_OAUTH_BASE_URL, S_OAUTH_AUTH_URL, S_OAUTH_TOKEN_URL,
            S_OAUTH_CLIENT_ID, S_OAUTH_REDIRECT_URI, S_OAUTH_MODEL,
            S_OAUTH_CONNECTED, S_VERSION
        )
            .from(SETTINGS)
            .where(S_ID.eq(1L))
            .fetchOne()

        if (row == null) {
            dsl.insertInto(SETTINGS).set(S_ID, 1L).onConflictDoNothing().execute()
            return AssistantSettingsDto()
        }

        return AssistantSettingsDto(
            enabled = row.get(S_ENABLED) ?: true,
            provider = runCatching {
                AssistantProviderType.valueOf(row.get(S_PROVIDER) ?: "LOCAL_OLLAMA")
            }.getOrDefault(AssistantProviderType.LOCAL_OLLAMA),
            baseUrl = row.get(S_BASE_URL) ?: "http://127.0.0.1:18080",
            model = row.get(S_MODEL) ?: "qwen4-35b-a3b-ud-iq4_xs",
            timeoutSeconds = row.get(S_TIMEOUT) ?: 120L,
            oauthBaseUrl = row.get(S_OAUTH_BASE_URL) ?: "https://chatgpt.com/backend-api/codex",
            oauthAuthUrl = row.get(S_OAUTH_AUTH_URL) ?: "https://auth.openai.com/oauth/authorize",
            oauthTokenUrl = row.get(S_OAUTH_TOKEN_URL) ?: "https://auth.openai.com/oauth/token",
            oauthClientId = row.get(S_OAUTH_CLIENT_ID),
            oauthRedirectUri = row.get(S_OAUTH_REDIRECT_URI) ?: "http://localhost:1455/auth/callback",
            oauthModel = row.get(S_OAUTH_MODEL) ?: "gpt-5.1-codex-mini",
            oauthConnected = row.get(S_OAUTH_CONNECTED) ?: false,
            version = row.get(S_VERSION) ?: 0L
        )
    }

    fun updateSettings(
        updated: AssistantSettingsDto,
        expectedVersion: Long?,
        actorId: Long,
        now: OffsetDateTime
    ): Int {
        val cond = if (expectedVersion != null) {
            S_ID.eq(1L).and(S_VERSION.eq(expectedVersion))
        } else {
            S_ID.eq(1L)
        }
        return dsl.update(SETTINGS)
            .set(S_ENABLED, updated.enabled)
            .set(S_PROVIDER, updated.provider.name)
            .set(S_BASE_URL, updated.baseUrl)
            .set(S_MODEL, updated.model)
            .set(S_TIMEOUT, updated.timeoutSeconds)
            .set(S_OAUTH_BASE_URL, updated.oauthBaseUrl)
            .set(S_OAUTH_AUTH_URL, updated.oauthAuthUrl)
            .set(S_OAUTH_TOKEN_URL, updated.oauthTokenUrl)
            .set(S_OAUTH_CLIENT_ID, updated.oauthClientId)
            .set(S_OAUTH_REDIRECT_URI, updated.oauthRedirectUri)
            .set(S_OAUTH_MODEL, updated.oauthModel)
            .set(S_OAUTH_CONNECTED, updated.oauthConnected)
            .set(S_VERSION, S_VERSION.plus(1L))
            .set(S_UPDATED_AT, now)
            .set(S_UPDATED_BY, actorId)
            .where(cond)
            .execute()
    }

    fun setOAuthConnected(connected: Boolean, actorId: Long, now: OffsetDateTime) {
        dsl.update(SETTINGS)
            .set(S_OAUTH_CONNECTED, connected)
            .set(S_VERSION, S_VERSION.plus(1L))
            .set(S_UPDATED_AT, now)
            .set(S_UPDATED_BY, actorId)
            .where(S_ID.eq(1L))
            .execute()
    }

    // --- OAuth Auth Code Sessions ---

    fun createOAuthSession(state: String, userId: Long, expiresAt: OffsetDateTime) {
        dsl.insertInto(OAUTH_SESSIONS)
            .set(OS_STATE, state)
            .set(OS_USER_ID, userId)
            .set(OS_STATUS, "PENDING")
            .set(OS_EXPIRES_AT, expiresAt)
            .execute()
    }

    fun findOAuthSession(state: String): OAuthSessionRecord? =
        dsl.select(OS_ID, OS_STATE, OS_USER_ID, OS_STATUS, OS_EXPIRES_AT)
            .from(OAUTH_SESSIONS)
            .where(OS_STATE.eq(state))
            .fetchOne()
            ?.let {
                OAuthSessionRecord(
                    id = it.get(OS_ID)!!,
                    state = it.get(OS_STATE)!!,
                    userId = it.get(OS_USER_ID)!!,
                    status = it.get(OS_STATUS)!!,
                    expiresAt = it.get(OS_EXPIRES_AT)!!
                )
            }

    fun completeOAuthSession(id: Long, status: String, now: OffsetDateTime) {
        dsl.update(OAUTH_SESSIONS)
            .set(OS_STATUS, status)
            .set(OS_COMPLETED_AT, now)
            .where(OS_ID.eq(id))
            .execute()
    }

    fun revokePendingOAuthSessions(now: OffsetDateTime) {
        dsl.update(OAUTH_SESSIONS)
            .set(OS_STATUS, "REVOKED")
            .set(OS_COMPLETED_AT, now)
            .where(OS_STATUS.eq("PENDING"))
            .execute()
        dsl.update(OAUTH_DEVICE_SESSIONS)
            .set(ODS_STATUS, "REVOKED")
            .set(ODS_COMPLETED_AT, now)
            .where(ODS_STATUS.eq("PENDING"))
            .execute()
    }

    // --- OAuth Device Code Sessions ---

    fun createDeviceSession(
        deviceAuthId: String,
        userCode: String,
        verificationUrl: String,
        intervalSeconds: Int,
        userId: Long,
        expiresAt: OffsetDateTime
    ) {
        dsl.insertInto(OAUTH_DEVICE_SESSIONS)
            .set(ODS_AUTH_ID, deviceAuthId)
            .set(ODS_USER_CODE, userCode)
            .set(ODS_VERIFY_URL, verificationUrl)
            .set(ODS_INTERVAL, intervalSeconds)
            .set(ODS_USER_ID, userId)
            .set(ODS_STATUS, "PENDING")
            .set(ODS_EXPIRES_AT, expiresAt)
            .execute()
    }

    fun findDeviceSession(deviceAuthId: String, userCode: String): OAuthDeviceSessionRecord? =
        dsl.select(
            ODS_ID, ODS_AUTH_ID, ODS_USER_CODE, ODS_VERIFY_URL,
            ODS_INTERVAL, ODS_USER_ID, ODS_STATUS, ODS_EXPIRES_AT
        )
            .from(OAUTH_DEVICE_SESSIONS)
            .where(ODS_AUTH_ID.eq(deviceAuthId).and(ODS_USER_CODE.eq(userCode)))
            .fetchOne()
            ?.let {
                OAuthDeviceSessionRecord(
                    id = it.get(ODS_ID)!!,
                    deviceAuthId = it.get(ODS_AUTH_ID)!!,
                    userCode = it.get(ODS_USER_CODE)!!,
                    verificationUrl = it.get(ODS_VERIFY_URL)!!,
                    intervalSeconds = it.get(ODS_INTERVAL)!!,
                    userId = it.get(ODS_USER_ID)!!,
                    status = it.get(ODS_STATUS)!!,
                    expiresAt = it.get(ODS_EXPIRES_AT)!!
                )
            }

    fun updateDeviceSessionStatus(id: Long, status: String, now: OffsetDateTime) {
        dsl.update(OAUTH_DEVICE_SESSIONS)
            .set(ODS_STATUS, status)
            .set(ODS_COMPLETED_AT, now)
            .where(ODS_ID.eq(id))
            .execute()
    }

    // --- Conversations (platform.assistant_conversations / assistant_messages from V2) ---

    fun listConversations(userId: Long): List<AssistantConversationSummaryDto> =
        dsl.select(CONV_ID, CONV_TITLE, CONV_UPDATED_AT)
            .from(CONVERSATIONS)
            .where(CONV_USER_ID.eq(userId))
            .orderBy(CONV_UPDATED_AT.desc(), CONV_ID.desc())
            .fetch()
            .map {
                AssistantConversationSummaryDto(
                    id = it.get(CONV_ID)!!,
                    title = it.get(CONV_TITLE)!!,
                    updatedAt = it.get(CONV_UPDATED_AT)!!.toInstant().toString()
                )
            }

    fun findConversationOwner(conversationId: Long): Pair<Long, String>? =
        dsl.select(CONV_USER_ID, CONV_TITLE)
            .from(CONVERSATIONS)
            .where(CONV_ID.eq(conversationId))
            .fetchOne()
            ?.let { Pair(it.get(CONV_USER_ID)!!, it.get(CONV_TITLE)!!) }

    fun getConversationDetail(conversationId: Long, userId: Long): AssistantConversationDetailDto? {
        val conv = dsl.select(CONV_ID, CONV_TITLE)
            .from(CONVERSATIONS)
            .where(CONV_ID.eq(conversationId).and(CONV_USER_ID.eq(userId)))
            .fetchOne() ?: return null

        val messages = dsl.select(MSG_ROLE, MSG_CONTENT, MSG_TOOL_USED, MSG_ATTACHMENTS_JSON, MSG_DRAFT_JSON)
            .from(MESSAGES)
            .where(MSG_CONV_ID.eq(conversationId))
            .orderBy(MSG_ID.asc())
            .fetch()
            .map { row ->
                val role = runCatching {
                    AssistantRole.valueOf(row.get(MSG_ROLE) ?: "ASSISTANT")
                }.getOrDefault(AssistantRole.ASSISTANT)
                val attachmentsJson = row.get(MSG_ATTACHMENTS_JSON)
                val attachments: List<AssistantAttachmentDto> = if (!attachmentsJson.isNullOrBlank()) {
                    runCatching<List<AssistantAttachmentDto>> {
                        objectMapper.readValue(
                            attachmentsJson,
                            objectMapper.typeFactory.constructCollectionType(
                                List::class.java,
                                AssistantAttachmentDto::class.java
                            )
                        )
                    }.getOrNull() ?: emptyList()
                } else {
                    emptyList()
                }
                val draftJson = row.get(MSG_DRAFT_JSON)
                val draft = if (!draftJson.isNullOrBlank()) {
                    runCatching {
                        objectMapper.readValue(draftJson, AssistantDraftDto::class.java)
                    }.getOrNull()
                } else {
                    null
                }
                AssistantMessageDto(
                    role = role,
                    content = row.get(MSG_CONTENT) ?: "",
                    toolUsed = row.get(MSG_TOOL_USED),
                    attachments = attachments,
                    draft = draft
                )
            }

        return AssistantConversationDetailDto(
            id = conv.get(CONV_ID)!!,
            title = conv.get(CONV_TITLE)!!,
            messages = messages
        )
    }

    fun createConversation(userId: Long, title: String, now: OffsetDateTime): Long =
        dsl.insertInto(CONVERSATIONS)
            .set(CONV_USER_ID, userId)
            .set(CONV_TITLE, title)
            .set(CONV_CREATED_AT, now)
            .set(CONV_UPDATED_AT, now)
            .returning(CONV_ID)
            .fetchOne()!!
            .get(CONV_ID)!!

    fun touchConversation(conversationId: Long, now: OffsetDateTime) {
        dsl.update(CONVERSATIONS)
            .set(CONV_UPDATED_AT, now)
            .where(CONV_ID.eq(conversationId))
            .execute()
    }

    fun appendMessage(
        conversationId: Long,
        role: AssistantRole,
        content: String,
        toolUsed: String? = null,
        attachments: List<AssistantAttachmentDto> = emptyList(),
        draft: AssistantDraftDto? = null,
        now: OffsetDateTime
    ) {
        val attachmentsJson = if (attachments.isNotEmpty()) {
            objectMapper.writeValueAsString(attachments)
        } else {
            null
        }
        val draftJson = draft?.let { objectMapper.writeValueAsString(it) }

        dsl.insertInto(MESSAGES)
            .set(MSG_CONV_ID, conversationId)
            .set(MSG_ROLE, role.name)
            .set(MSG_CONTENT, content)
            .set(MSG_TOOL_USED, toolUsed)
            .set(MSG_ATTACHMENTS_JSON, attachmentsJson)
            .set(MSG_DRAFT_JSON, draftJson)
            .set(MSG_CREATED_AT, now)
            .execute()
        touchConversation(conversationId, now)
    }

    fun deleteConversation(conversationId: Long, userId: Long): Boolean {
        val owner = dsl.select(CONV_ID)
            .from(CONVERSATIONS)
            .where(CONV_ID.eq(conversationId).and(CONV_USER_ID.eq(userId)))
            .fetchOne() ?: return false

        val id = owner.get(CONV_ID)!!
        // Clear FK reference from draft_executions before deleting conversation if any
        dsl.update(DRAFT_EXECUTIONS)
            .setNull(DE_CONV_ID)
            .where(DE_CONV_ID.eq(id))
            .execute()
        dsl.deleteFrom(MESSAGES)
            .where(MSG_CONV_ID.eq(id))
            .execute()
        return dsl.deleteFrom(CONVERSATIONS)
            .where(CONV_ID.eq(id).and(CONV_USER_ID.eq(userId)))
            .execute() > 0
    }

    fun markDraftExecutedInConversation(
        conversationId: Long,
        draftId: String,
        executionSummary: String,
        now: OffsetDateTime
    ) {
        val rows = dsl.select(MSG_ID, MSG_DRAFT_JSON)
            .from(MESSAGES)
            .where(MSG_CONV_ID.eq(conversationId).and(MSG_DRAFT_JSON.isNotNull))
            .orderBy(MSG_ID.desc())
            .fetch()

        for (row in rows) {
            val raw = row.get(MSG_DRAFT_JSON) ?: continue
            val parsed = runCatching { objectMapper.readValue(raw, AssistantDraftDto::class.java) }.getOrNull()
                ?: continue
            if (parsed.draftId == draftId) {
                val updated = parsed.copy(executed = true, executionSummary = executionSummary)
                dsl.update(MESSAGES)
                    .set(MSG_DRAFT_JSON, objectMapper.writeValueAsString(updated))
                    .where(MSG_ID.eq(row.get(MSG_ID)!!))
                    .execute()
                touchConversation(conversationId, now)
                break
            }
        }
    }

    // --- Draft Execution Registry (server-side once-only guarantee) ---

    fun findDraftExecutionByDraftId(draftId: String): DraftExecutionRecord? =
        dsl.select(
            DE_ID, DE_DRAFT_ID, DE_ACTOR_ID, DE_CONV_ID, DE_IDEM_KEY, DE_DIGEST,
            DE_STATUS, DE_SUMMARY, DE_SUPPLIER_ID, DE_NOM_COUNT, DE_DEMAND_NO,
            DE_NAV_TARGET, DE_RESULT_JSON
        )
            .from(DRAFT_EXECUTIONS)
            .where(DE_DRAFT_ID.eq(draftId))
            .forUpdate()
            .fetchOne()
            ?.toRecord()

    fun findDraftExecutionByIdempotencyKey(actorId: Long, idempotencyKey: String): DraftExecutionRecord? =
        dsl.select(
            DE_ID, DE_DRAFT_ID, DE_ACTOR_ID, DE_CONV_ID, DE_IDEM_KEY, DE_DIGEST,
            DE_STATUS, DE_SUMMARY, DE_SUPPLIER_ID, DE_NOM_COUNT, DE_DEMAND_NO,
            DE_NAV_TARGET, DE_RESULT_JSON
        )
            .from(DRAFT_EXECUTIONS)
            .where(DE_ACTOR_ID.eq(actorId).and(DE_IDEM_KEY.eq(idempotencyKey)))
            .forUpdate()
            .fetchOne()
            ?.toRecord()

    fun insertDraftExecution(
        draftId: String,
        actorId: Long,
        conversationId: Long?,
        idempotencyKey: String?,
        requestDigest: String,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(DRAFT_EXECUTIONS)
            .set(DE_DRAFT_ID, draftId)
            .set(DE_ACTOR_ID, actorId)
            .set(DE_CONV_ID, conversationId)
            .set(DE_IDEM_KEY, idempotencyKey)
            .set(DE_DIGEST, requestDigest)
            .set(DE_STATUS, "IN_PROGRESS")
            .set(DE_CREATED_AT, now)
            .returning(DE_ID)
            .fetchOne()!!
            .get(DE_ID)!!

    fun insertExecutionStep(executionId: Long, step: AssistantExecutionStepDto, now: OffsetDateTime) {
        dsl.insertInto(DRAFT_EXECUTION_STEPS)
            .set(DS_EXEC_ID, executionId)
            .set(DS_STEP_NO, step.stepNo)
            .set(DS_STEP_KIND, step.stepKind)
            .set(DS_LABEL, step.label)
            .set(DS_STATUS, step.status)
            .set(DS_ENTITY_TYPE, step.entityType)
            .set(DS_ENTITY_ID, step.entityId)
            .set(DS_MESSAGE, step.message)
            .set(DS_CREATED_AT, now)
            .execute()
    }

    fun listExecutionSteps(executionId: Long): List<AssistantExecutionStepDto> =
        dsl.select(DS_STEP_NO, DS_STEP_KIND, DS_LABEL, DS_STATUS, DS_ENTITY_TYPE, DS_ENTITY_ID, DS_MESSAGE)
            .from(DRAFT_EXECUTION_STEPS)
            .where(DS_EXEC_ID.eq(executionId))
            .orderBy(DS_STEP_NO.asc())
            .fetch()
            .map {
                AssistantExecutionStepDto(
                    stepNo = it.get(DS_STEP_NO)!!,
                    stepKind = it.get(DS_STEP_KIND)!!,
                    label = it.get(DS_LABEL)!!,
                    status = it.get(DS_STATUS)!!,
                    entityType = it.get(DS_ENTITY_TYPE),
                    entityId = it.get(DS_ENTITY_ID),
                    message = it.get(DS_MESSAGE)
                )
            }

    fun completeDraftExecution(
        executionId: Long,
        status: String,
        response: AssistantConfirmDraftResponseDto,
        now: OffsetDateTime
    ) {
        val resultJson = objectMapper.writeValueAsString(response)
        dsl.update(DRAFT_EXECUTIONS)
            .set(DE_STATUS, status)
            .set(DE_SUMMARY, response.summary)
            .set(DE_SUPPLIER_ID, response.createdSupplierId)
            .set(DE_NOM_COUNT, response.createdNomenclatureCount)
            .set(DE_DEMAND_NO, response.createdDemandNumber)
            .set(DE_NAV_TARGET, response.navigationTarget)
            .set(DE_RESULT_JSON, JSONB.valueOf(resultJson))
            .set(DE_COMPLETED_AT, now)
            .where(DE_ID.eq(executionId))
            .execute()
    }

    private fun org.jooq.Record.toRecord(): DraftExecutionRecord = DraftExecutionRecord(
        id = get(DE_ID)!!,
        draftId = get(DE_DRAFT_ID)!!,
        actorId = get(DE_ACTOR_ID)!!,
        conversationId = get(DE_CONV_ID),
        idempotencyKey = get(DE_IDEM_KEY),
        requestDigest = get(DE_DIGEST)!!,
        status = get(DE_STATUS)!!,
        summary = get(DE_SUMMARY) ?: "",
        createdSupplierId = get(DE_SUPPLIER_ID),
        createdNomenclatureCount = get(DE_NOM_COUNT) ?: 0,
        createdDemandNumber = get(DE_DEMAND_NO),
        navigationTarget = get(DE_NAV_TARGET),
        resultJson = get(DE_RESULT_JSON)?.data() ?: "{}"
    )

    companion object {
        private val SETTINGS = DSL.table(DSL.name("assistant", "settings"))
        private val S_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val S_ENABLED = DSL.field(DSL.name("enabled"), Boolean::class.javaObjectType)
        private val S_PROVIDER = DSL.field(DSL.name("provider"), String::class.java)
        private val S_BASE_URL = DSL.field(DSL.name("base_url"), String::class.java)
        private val S_MODEL = DSL.field(DSL.name("model"), String::class.java)
        private val S_TIMEOUT = DSL.field(DSL.name("timeout_seconds"), Long::class.javaObjectType)
        private val S_OAUTH_BASE_URL = DSL.field(DSL.name("oauth_base_url"), String::class.java)
        private val S_OAUTH_AUTH_URL = DSL.field(DSL.name("oauth_auth_url"), String::class.java)
        private val S_OAUTH_TOKEN_URL = DSL.field(DSL.name("oauth_token_url"), String::class.java)
        private val S_OAUTH_CLIENT_ID = DSL.field(DSL.name("oauth_client_id"), String::class.java)
        private val S_OAUTH_REDIRECT_URI = DSL.field(DSL.name("oauth_redirect_uri"), String::class.java)
        private val S_OAUTH_MODEL = DSL.field(DSL.name("oauth_model"), String::class.java)
        private val S_OAUTH_CONNECTED = DSL.field(DSL.name("oauth_connected"), Boolean::class.javaObjectType)
        private val S_VERSION = DSL.field(DSL.name("version"), Long::class.javaObjectType)
        private val S_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)
        private val S_UPDATED_BY = DSL.field(DSL.name("updated_by"), Long::class.javaObjectType)

        private val OAUTH_SESSIONS = DSL.table(DSL.name("assistant", "oauth_sessions"))
        private val OS_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val OS_STATE = DSL.field(DSL.name("state"), String::class.java)
        private val OS_USER_ID = DSL.field(DSL.name("user_id"), Long::class.javaObjectType)
        private val OS_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val OS_EXPIRES_AT = DSL.field(DSL.name("expires_at"), OffsetDateTime::class.java)
        private val OS_COMPLETED_AT = DSL.field(DSL.name("completed_at"), OffsetDateTime::class.java)

        private val OAUTH_DEVICE_SESSIONS = DSL.table(DSL.name("assistant", "oauth_device_sessions"))
        private val ODS_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val ODS_AUTH_ID = DSL.field(DSL.name("device_auth_id"), String::class.java)
        private val ODS_USER_CODE = DSL.field(DSL.name("user_code"), String::class.java)
        private val ODS_VERIFY_URL = DSL.field(DSL.name("verification_url"), String::class.java)
        private val ODS_INTERVAL = DSL.field(DSL.name("interval_seconds"), Int::class.javaObjectType)
        private val ODS_USER_ID = DSL.field(DSL.name("user_id"), Long::class.javaObjectType)
        private val ODS_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val ODS_EXPIRES_AT = DSL.field(DSL.name("expires_at"), OffsetDateTime::class.java)
        private val ODS_COMPLETED_AT = DSL.field(DSL.name("completed_at"), OffsetDateTime::class.java)

        private val CONVERSATIONS = DSL.table(DSL.name("platform", "assistant_conversations"))
        private val CONV_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val CONV_USER_ID = DSL.field(DSL.name("user_id"), Long::class.javaObjectType)
        private val CONV_TITLE = DSL.field(DSL.name("title"), String::class.java)
        private val CONV_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val CONV_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)

        private val MESSAGES = DSL.table(DSL.name("platform", "assistant_messages"))
        private val MSG_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val MSG_CONV_ID = DSL.field(DSL.name("conversation_id"), Long::class.javaObjectType)
        private val MSG_ROLE = DSL.field(DSL.name("role"), String::class.java)
        private val MSG_CONTENT = DSL.field(DSL.name("content"), String::class.java)
        private val MSG_TOOL_USED = DSL.field(DSL.name("tool_used"), String::class.java)
        private val MSG_ATTACHMENTS_JSON = DSL.field(DSL.name("attachments_json"), String::class.java)
        private val MSG_DRAFT_JSON = DSL.field(DSL.name("draft_json"), String::class.java)
        private val MSG_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val DRAFT_EXECUTIONS = DSL.table(DSL.name("assistant", "draft_executions"))
        private val DE_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val DE_DRAFT_ID = DSL.field(DSL.name("draft_id"), String::class.java)
        private val DE_ACTOR_ID = DSL.field(DSL.name("actor_id"), Long::class.javaObjectType)
        private val DE_CONV_ID = DSL.field(DSL.name("conversation_id"), Long::class.javaObjectType)
        private val DE_IDEM_KEY = DSL.field(DSL.name("idempotency_key"), String::class.java)
        private val DE_DIGEST = DSL.field(DSL.name("request_digest"), String::class.java)
        private val DE_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val DE_SUMMARY = DSL.field(DSL.name("summary"), String::class.java)
        private val DE_SUPPLIER_ID = DSL.field(DSL.name("created_supplier_id"), Long::class.javaObjectType)
        private val DE_NOM_COUNT = DSL.field(DSL.name("created_nomenclature_count"), Int::class.javaObjectType)
        private val DE_DEMAND_NO = DSL.field(DSL.name("created_demand_number"), String::class.java)
        private val DE_NAV_TARGET = DSL.field(DSL.name("navigation_target"), String::class.java)
        private val DE_RESULT_JSON = DSL.field(DSL.name("result_json"), JSONB::class.java)
        private val DE_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val DE_COMPLETED_AT = DSL.field(DSL.name("completed_at"), OffsetDateTime::class.java)

        private val DRAFT_EXECUTION_STEPS = DSL.table(DSL.name("assistant", "draft_execution_steps"))
        private val DS_EXEC_ID = DSL.field(DSL.name("execution_id"), Long::class.javaObjectType)
        private val DS_STEP_NO = DSL.field(DSL.name("step_no"), Int::class.javaObjectType)
        private val DS_STEP_KIND = DSL.field(DSL.name("step_kind"), String::class.java)
        private val DS_LABEL = DSL.field(DSL.name("label"), String::class.java)
        private val DS_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val DS_ENTITY_TYPE = DSL.field(DSL.name("entity_type"), String::class.java)
        private val DS_ENTITY_ID = DSL.field(DSL.name("entity_id"), String::class.java)
        private val DS_MESSAGE = DSL.field(DSL.name("message"), String::class.java)
        private val DS_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        fun utcNow(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)
    }
}
