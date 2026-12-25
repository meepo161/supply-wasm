package org.supply.chat

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.TestPropertySource
import org.springframework.transaction.annotation.Transactional
import org.supply.chat.api.AddSystemEventRequest
import org.supply.chat.api.ChatWorkspaceFilter
import org.supply.chat.api.ChatWorkspaceKind
import org.supply.chat.api.ConversationDialogStateRequest
import org.supply.chat.api.ConversationKind
import org.supply.chat.api.CreateConversationRequest
import org.supply.chat.api.CreatePollRequest
import org.supply.chat.api.EditMessageRequest
import org.supply.chat.api.ForwardMessageRequest
import org.supply.chat.api.MarkChatReadRequest
import org.supply.chat.api.PresenceStatus
import org.supply.chat.api.PushSubscriptionRequest
import org.supply.chat.api.ScheduledMessageRequest
import org.supply.chat.api.SendChatMessageRequest
import org.supply.chat.api.UpdateConversationRequest
import org.supply.chat.api.VotePollRequest
import org.supply.chat.internal.ChatWorkspaceService
import org.supply.chat.internal.ConversationService
import org.supply.chat.internal.NotificationAndPushService
import org.supply.chat.internal.PushDeliveryResult
import org.supply.chat.internal.PushTransport
import org.supply.chat.internal.TaskChatService
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.ServiceUnavailableException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/**
 * Интеграционный тест вертикального среза `chat` (F068–F081, F086–F113, F183–F186, F272–F274, F348–F349, B003, B004)
 * на изолированной БД supply_rewrite_test с полным откатом транзакции.
 */
@SpringBootTest
@Transactional
@TestPropertySource(properties = ["supply.chat.storage-dir=\${java.io.tmpdir}/supply-rewrite-chat-test"])
class ChatIntegrationTest {

    @Autowired private lateinit var dsl: DSLContext
    @Autowired private lateinit var taskChatService: TaskChatService
    @Autowired private lateinit var conversationService: ConversationService
    @Autowired private lateinit var workspaceService: ChatWorkspaceService
    @Autowired private lateinit var notificationService: NotificationAndPushService

    private fun seedUser(suffix: String): SubjectPrincipal {
        val login = "chat_${suffix}_${UUID.randomUUID().toString().take(8)}"
        val fullName = "Тест $suffix"
        val id = dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), login)
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "synthetic-hash")
            .set(DSL.field(DSL.name("full_name"), String::class.java), fullName)
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!
        return SubjectPrincipal(
            userId = id,
            login = login,
            fullName = fullName,
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = emptySet(),
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf"
        )
    }

    private fun seedWorkType(): String {
        val code = "CHATWT_${UUID.randomUUID().toString().take(6)}"
        dsl.insertInto(DSL.table(DSL.name("planning", "task_work_types")))
            .set(DSL.field(DSL.name("code"), String::class.java), code)
            .set(DSL.field(DSL.name("name"), String::class.java), "Тестовый тип работ")
            .onConflictDoNothing()
            .execute()
        return code
    }

    private fun seedProject(ownerId: Long): Long =
        dsl.insertInto(DSL.table(DSL.name("planning", "projects")))
            .set(DSL.field(DSL.name("number"), String::class.java), "PRJ-CH-${UUID.randomUUID().toString().take(6)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Проект для чата")
            .set(DSL.field(DSL.name("owner_id"), Long::class.javaObjectType), ownerId)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), ownerId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedTask(initiatorId: Long, assigneeId: Long, projectId: Long? = null): Long {
        val wt = seedWorkType()
        return dsl.insertInto(DSL.table(DSL.name("planning", "tasks")))
            .set(DSL.field(DSL.name("number"), String::class.java), "TSK-CH-${UUID.randomUUID().toString().take(6)}")
            .set(DSL.field(DSL.name("area"), String::class.java), "PERSONAL")
            .set(DSL.field(DSL.name("status"), String::class.java), "NEW")
            .set(DSL.field(DSL.name("work_type"), String::class.java), wt)
            .set(DSL.field(DSL.name("title"), String::class.java), "Согласовать поставку")
            .set(DSL.field(DSL.name("initiator_id"), Long::class.javaObjectType), initiatorId)
            .set(DSL.field(DSL.name("assignee_id"), Long::class.javaObjectType), assigneeId)
            .set(DSL.field(DSL.name("project_id"), Long::class.javaObjectType), projectId)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), initiatorId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!
    }

    @Test
    fun `task chat full lifecycle, access control, idempotency, mentions, and event replay`() {
        val alice = seedUser("alice")
        val bob = seedUser("bob")
        val stranger = seedUser("stranger")
        val taskId = seedTask(alice.userId, bob.userId)
        val taskId2 = seedTask(alice.userId, bob.userId)

        // Stranger denied
        assertThrows(ForbiddenException::class.java) {
            taskChatService.listMessages(taskId, null, null, 50, stranger)
        }

        // Send message with idempotency and mention
        val idem = "idem-${UUID.randomUUID()}"
        val m1 = taskChatService.sendMessage(
            taskId,
            SendChatMessageRequest(content = "Привет @${bob.login}, проверь спецификацию", idempotencyKey = idem),
            alice
        )
        val m1Repeat = taskChatService.sendMessage(
            taskId,
            SendChatMessageRequest(content = "Привет @${bob.login}, проверь спецификацию", idempotencyKey = idem),
            alice
        )
        assertEquals(m1.id, m1Repeat.id)
        assertTrue(m1.mentionedUserIds.contains(bob.userId.toString()))

        // Mention notification created for Bob
        val bobNotifs = notificationService.listNotifications(null, null, 50, bob)
        assertEquals(1L, bobNotifs.unreadCount)
        assertEquals("TASK_CHAT_MENTION", bobNotifs.items.first().type)

        // System event
        val sys = taskChatService.addSystemEvent(taskId, AddSystemEventRequest("Статус обновлён"), alice)
        assertEquals("SYSTEM", sys.type.name)

        // Edit + version conflict
        val edited = taskChatService.editMessage(taskId, m1.id.toLong(), EditMessageRequest("Обновлённый текст", "0"), alice)
        assertEquals("1", edited.version)
        assertNotNull(edited.editedAt)
        assertThrows(ConflictException::class.java) {
            taskChatService.editMessage(taskId, m1.id.toLong(), EditMessageRequest("Устаревшая версия", "0"), alice)
        }

        // Reactions
        val rxAdded = taskChatService.addReaction(taskId, m1.id.toLong(), "👍", bob)
        assertEquals(1, rxAdded.first().count)
        val rxRemoved = taskChatService.removeReaction(taskId, m1.id.toLong(), "👍", bob)
        assertTrue(rxRemoved.isEmpty())

        // Pin & search & list
        assertTrue(taskChatService.setDialogPinned(taskId, true, alice))
        val search = taskChatService.searchMessages(taskId, "Обновлённый", 20, bob)
        assertEquals(1, search.size)
        val list = taskChatService.listTaskChats(null, "PINNED", 50, alice)
        assertTrue(list.any { it.taskId == taskId.toString() })

        // Forward to another task
        val fwd = taskChatService.forwardMessage(taskId, m1.id.toLong(), ForwardMessageRequest(taskId2.toString(), "Пересылаю"), alice)
        assertEquals(taskId2.toString(), fwd.taskId)

        // Mark read
        val readId = taskChatService.markRead(taskId, MarkChatReadRequest(sys.id), bob)
        assertEquals(sys.id.toLong(), readId)

        // Revoke
        val revoked = taskChatService.revokeMessage(taskId, m1.id.toLong(), null, alice)
        assertNotNull(revoked.revokedAt)
        assertEquals("Сообщение удалено", revoked.content)

        // Event replay (F081)
        val events = taskChatService.replayEvents(taskId, 0L, null, bob)
        assertTrue(events.size >= 4)
        val afterFirst = taskChatService.replayEvents(taskId, events.first().seq.toLong(), null, bob)
        assertEquals(events.size - 1, afterFirst.size)
    }

    @Test
    fun `conversations, messenger features, polls, threads, scheduled B004, workspace, and presence`() {
        val alice = seedUser("conv_a")
        val bob = seedUser("conv_b")
        val carol = seedUser("conv_c")

        // Saved messages (F086)
        val saved = conversationService.getOrCreateSavedMessages(alice)
        assertTrue(saved.isSavedMessages)
        assertEquals(saved.id, conversationService.getOrCreateSavedMessages(alice).id)

        // Direct conversation deduplication (F102)
        val (d1, created1) = conversationService.create(
            CreateConversationRequest(kind = ConversationKind.DIRECT, participantIds = listOf(bob.userId.toString())),
            alice
        )
        assertTrue(created1)
        val (d2, created2) = conversationService.create(
            CreateConversationRequest(kind = ConversationKind.DIRECT, participantIds = listOf(alice.userId.toString())),
            bob
        )
        assertFalse(created2)
        assertEquals(d1.id, d2.id)

        // Group conversation & title update with version conflict
        val (group, _) = conversationService.create(
            CreateConversationRequest(
                kind = ConversationKind.GROUP,
                title = "Закупка 2027",
                participantIds = listOf(bob.userId.toString(), carol.userId.toString())
            ),
            alice
        )
        val gid = group.id.toLong()
        val updated = conversationService.updateConversation(gid, UpdateConversationRequest("Закупка Q1", "0"), alice)
        assertEquals("Закупка Q1", updated.title)
        assertThrows(ConflictException::class.java) {
            conversationService.updateConversation(gid, UpdateConversationRequest("Конфликт", "0"), alice)
        }

        // Send message, pin, reaction toggle, thread reply
        val msg = conversationService.sendMessage(gid, SendChatMessageRequest("Обсудим поставщика"), alice)
        val pinned = conversationService.pinMessage(gid, msg.id.toLong(), alice)
        assertEquals(1, pinned.size)
        val unpinned = conversationService.unpinMessage(gid, msg.id.toLong(), alice)
        assertTrue(unpinned.isEmpty())

        val r1 = conversationService.toggleReaction(gid, msg.id.toLong(), "✅", bob)
        assertEquals(1, r1.first().count)
        val r2 = conversationService.toggleReaction(gid, msg.id.toLong(), "✅", bob)
        assertTrue(r2.isEmpty())

        val reply = conversationService.sendThreadReply(gid, msg.id.toLong(), SendChatMessageRequest("Ответ в треде"), bob)
        assertEquals(msg.id, reply.threadRootId)
        assertEquals(1, conversationService.listThreadMessages(gid, msg.id.toLong(), alice).size)

        // Poll create & vote (single choice)
        val pollMsg = conversationService.createPoll(
            gid,
            CreatePollRequest(question = "Утвердить смету?", options = listOf("Да", "Нет"), isMultiple = false),
            alice
        )
        val poll = pollMsg.poll!!
        assertThrows(ValidationException::class.java) {
            conversationService.votePoll(gid, poll.id.toLong(), VotePollRequest(poll.options.map { it.id }), bob)
        }
        val voted = conversationService.votePoll(gid, poll.id.toLong(), VotePollRequest(listOf(poll.options.first().id)), bob)
        assertEquals(1, voted.poll!!.totalVotes)

        // Scheduled message + B004 dispatch
        val pastTime = OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1).toString()
        conversationService.scheduleOrSendSilent(
            gid,
            ScheduledMessageRequest(content = "Отложенное напоминание", scheduledFor = pastTime),
            alice
        )
        assertEquals(1, conversationService.listScheduledMessages(gid, alice).size)
        val report = conversationService.dispatchDueScheduledMessages(50)
        assertEquals(1, report.delivered)
        assertEquals(0, conversationService.listScheduledMessages(gid, alice).size)

        // AI summary (local extractive)
        val summary = conversationService.summarizeConversation(gid, alice)
        assertTrue(summary.messageCount >= 2)

        // Presence (F099–F100)
        val presence = conversationService.updatePresence(PresenceStatus.AWAY, alice)
        assertEquals(PresenceStatus.AWAY, presence.status)

        // Project chat (F112)
        val projectId = seedProject(alice.userId)
        val pChat = conversationService.ensureProjectChat(projectId, alice)
        assertEquals(projectId.toString(), pChat.projectId)

        // Unified workspace (F348–F349)
        workspaceService.updateState(
            ChatWorkspaceKind.CONVERSATION,
            gid,
            ConversationDialogStateRequest(pinned = true),
            alice
        )
        val ws = workspaceService.listWorkspace(ChatWorkspaceKind.CONVERSATION, ChatWorkspaceFilter.PINNED, null, null, 50, alice)
        assertTrue(ws.items.any { it.id == gid.toString() })

        // Leave conversation revokes access
        conversationService.leaveConversation(gid, carol)
        assertThrows(ForbiddenException::class.java) {
            conversationService.get(gid, carol)
        }
    }

    @Test
    fun `push disabled returns 503 and B003 handles 200, 410 gone, and 503 retry`() {
        val user = seedUser("push")
        assertFalse(notificationService.getPushPublicKey().enabled)
        assertThrows(ServiceUnavailableException::class.java) {
            notificationService.subscribePush(
                PushSubscriptionRequest("https://push.example/1", "p256dh", "auth"),
                user
            )
        }

        // Seed 3 subscriptions directly to test B003 delivery behavior via recording adapter
        fun insertSub(endpoint: String): Long =
            dsl.insertInto(DSL.table(DSL.name("chat", "chat_push_subscriptions")))
                .set(DSL.field(DSL.name("user_id"), Long::class.javaObjectType), user.userId)
                .set(DSL.field(DSL.name("endpoint"), String::class.java), endpoint)
                .set(DSL.field(DSL.name("p256dh"), String::class.java), "k")
                .set(DSL.field(DSL.name("auth"), String::class.java), "a")
                .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
                .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
                .fetchOne()!!
                .value1()!!

        val sOk = insertSub("https://push.example/ok-${UUID.randomUUID()}")
        val sGone = insertSub("https://push.example/gone-${UUID.randomUUID()}")
        val sRetry = insertSub("https://push.example/retry-${UUID.randomUUID()}")

        val notif = notificationService.createNotification(
            userId = user.userId,
            type = "TEST",
            entityType = "CONVERSATION",
            entityId = 123L,
            title = "СЕКРЕТНАЯ КАРТОЧКА НЕ ДОЛЖНА УТЕЧЬ"
        )
        assertEquals(1L, notificationService.listNotifications(null, null, 50, user).unreadCount)

        val capturedPayloads = mutableListOf<String>()
        val fakeTransport = object : PushTransport {
            override fun isEnabled(): Boolean = true
            override fun publicKey(): String = "pub"
            override fun send(endpoint: String, p256dh: String, auth: String, payloadJson: String): PushDeliveryResult {
                capturedPayloads += payloadJson
                return when {
                    endpoint.contains("/ok-") -> PushDeliveryResult(201, true)
                    endpoint.contains("/gone-") -> PushDeliveryResult(410, false, "Gone")
                    else -> PushDeliveryResult(503, false, "Unavailable")
                }
            }
        }

        val report = notificationService.dispatchPendingPush(batchSize = 50, transport = fakeTransport)
        assertEquals(3, report.processed)
        assertEquals(1, report.sent)
        assertEquals(1, report.disabledGone)
        assertEquals(1, report.retried)

        // Verify confidential title was NOT leaked in push payload
        assertTrue(capturedPayloads.none { it.contains("СЕКРЕТНАЯ КАРТОЧКА") })

        // Verify 410 disabled subscription
        val goneActive = dsl.select(DSL.field(DSL.name("active"), Boolean::class.javaObjectType))
            .from(DSL.table(DSL.name("chat", "chat_push_subscriptions")))
            .where(DSL.field(DSL.name("id"), Long::class.javaObjectType).eq(sGone))
            .fetchOne(0, Boolean::class.javaObjectType)
        assertEquals(false, goneActive)

        // Mark read & mark all read (F184, F185)
        val marked = notificationService.markRead(notif.id.toLong(), user)
        assertTrue(marked.isRead)
        assertEquals(0, notificationService.markAllRead(user))
        assertTrue(sOk > 0 && sRetry > 0)
    }
}
