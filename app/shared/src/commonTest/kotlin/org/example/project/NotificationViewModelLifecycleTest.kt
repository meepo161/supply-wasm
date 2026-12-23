package org.example.project

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.example.project.data.ApiResult
import org.example.project.data.ConversationRepository
import org.example.project.data.NotificationRepository
import org.example.project.data.TaskRepository
import org.example.project.dto.*
import org.example.project.ui.notifications.NotificationViewModel
import kotlin.test.Test
import kotlin.test.assertEquals

class NotificationViewModelLifecycleTest {

    @Test
    fun `close cancels notification stream subscription`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val repository = BlockingNotificationRepository()
        val viewModel = NotificationViewModel(
            repository,
            EmptyTaskRepository,
            EmptyConversationRepository,
            UserDto(1, "user", "User"),
            coroutineScope = scope
        )

        assertEquals(1, repository.activeSubscriptions)
        viewModel.close()

        assertEquals(0, repository.activeSubscriptions)
        scope.cancel()
    }
}

private class BlockingNotificationRepository : NotificationRepository {
    var activeSubscriptions = 0

    override suspend fun listNotifications(limit: Int, after: Long?, before: Long?) =
        ApiResult.Success(NotificationPageDto(emptyList()))

    override suspend fun markRead(id: Long) = error("unused")
    override fun observeNotifications(after: Long?): Flow<NotificationDto> = flow {
        activeSubscriptions++
        try {
            awaitCancellation()
        } finally {
            activeSubscriptions--
        }
    }
}

private object EmptyTaskRepository : TaskRepository {
    override suspend fun list() = error("unused")
    override suspend fun get(id: Long) = error("unused")
    override suspend fun create(request: CreateTaskRequest) = error("unused")
    override suspend fun assign(id: Long, request: AssignTaskRequest) = error("unused")
    override suspend fun accept(id: Long, request: TaskCommandRequest) = error("unused")
    override suspend fun submitResult(id: Long, request: SubmitResultRequest) = error("unused")
    override suspend fun sendToReview(id: Long, request: TaskCommandRequest) = error("unused")
    override suspend fun review(id: Long, request: ReviewTaskRequest) = error("unused")
    override suspend fun close(id: Long, request: TaskCommandRequest) = error("unused")
    override suspend fun block(id: Long, request: BlockTaskRequest) = error("unused")
    override suspend fun unblock(id: Long, request: TaskCommandRequest) = error("unused")
    override suspend fun reopen(id: Long, request: ReopenTaskRequest) = error("unused")
    override suspend fun cancel(id: Long, request: CancelTaskRequest) = error("unused")
}

private object EmptyConversationRepository : ConversationRepository {
    override suspend fun list() = error("unused")
    override suspend fun get(id: Long) = error("unused")
    override suspend fun create(request: CreateConversationRequest) = error("unused")
    override suspend fun getOrCreateProjectChat(projectId: Long) = error("unused")
    override suspend fun listMessages(conversationId: Long, after: Long?, before: Long?, limit: Int) = error("unused")
    override suspend fun sendMessage(conversationId: Long, request: SendChatMessageRequest, file: org.example.project.data.AttachmentFileData?) = error("unused")
    override fun observeMessages(conversationId: Long, after: Long?): Flow<ConversationMessageDto> = flow { awaitCancellation() }
}
