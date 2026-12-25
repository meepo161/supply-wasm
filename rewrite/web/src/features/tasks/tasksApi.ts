import { apiClient, createIdempotencyKey } from '../../api/client';
import type { CursorPage, EntityId } from '../../api/types';
import type {
  AssignTaskRequest,
  BlockTaskRequest,
  CancelTaskRequest,
  CreateTaskRequest,
  ReopenTaskRequest,
  ReviewTaskRequest,
  SubmitResultRequest,
  TaskCommandRequest,
  TaskDto,
  TaskListQuery,
} from './types';

function encodeId(id: EntityId): string {
  return encodeURIComponent(id);
}

/**
 * Клиент задач (F334–F347, /api/v1/tasks).
 */
export const tasksApi = {
  listTasks(query: TaskListQuery = {}, signal?: AbortSignal): Promise<CursorPage<TaskDto>> {
    const cleanQuery: Record<string, string | number | boolean | null | undefined> = {
      status: query.status,
      area: query.area,
      projectId: query.projectId,
      assigneeId: query.assigneeId,
      search: query.search?.trim() ? query.search.trim() : undefined,
      overdueOnly: query.overdueOnly ? true : undefined,
      cursor: query.cursor ?? undefined,
      limit: query.limit ?? 50,
    };
    return apiClient.getList<TaskDto>('/tasks', cleanQuery, { signal });
  },

  getTask(id: EntityId, signal?: AbortSignal): Promise<TaskDto> {
    return apiClient.get<TaskDto>(`/tasks/${encodeId(id)}`, { signal });
  },

  createTask(request: CreateTaskRequest, idempotencyKey?: string): Promise<TaskDto> {
    return apiClient.post<TaskDto>('/tasks', request, {
      idempotencyKey: idempotencyKey ?? createIdempotencyKey(),
    });
  },

  assignTask(id: EntityId, request: AssignTaskRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/assign`, request);
  },

  acceptTask(id: EntityId, request: TaskCommandRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/accept`, request);
  },

  startTask(id: EntityId, request: TaskCommandRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/start`, request);
  },

  submitResult(id: EntityId, request: SubmitResultRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/result`, request);
  },

  sendToReview(id: EntityId, request: TaskCommandRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/send-to-review`, request);
  },

  reviewTask(id: EntityId, request: ReviewTaskRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/review`, request);
  },

  closeTask(id: EntityId, request: TaskCommandRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/close`, request);
  },

  blockTask(id: EntityId, request: BlockTaskRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/block`, request);
  },

  unblockTask(id: EntityId, request: TaskCommandRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/unblock`, request);
  },

  reopenTask(id: EntityId, request: ReopenTaskRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/reopen`, request);
  },

  cancelTask(id: EntityId, request: CancelTaskRequest): Promise<TaskDto> {
    return apiClient.post<TaskDto>(`/tasks/${encodeId(id)}/cancel`, request);
  },
};
