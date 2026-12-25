import type { EntityId, IsoDateString, IsoDateTimeString } from '../../api/types';

export type TaskArea = 'PERSONAL' | 'PROJECT' | 'DEPARTMENT';

export type TaskStatus =
  | 'NEW'
  | 'ASSIGNED'
  | 'IN_PROGRESS'
  | 'BLOCKED'
  | 'ON_REVIEW'
  | 'REWORK'
  | 'CLOSED'
  | 'CANCELLED';

export type TaskPriority = 'LOW' | 'NORMAL' | 'HIGH' | 'CRITICAL';

export type TaskWorkType = 'GENERAL' | 'REVIEWED';

export type TaskParticipantRole =
  | 'INITIATOR'
  | 'ASSIGNEE'
  | 'COEXECUTOR'
  | 'OBSERVER'
  | 'REVIEWER';

export type ReviewDecision = 'ACCEPT' | 'RETURN';

export interface TaskDto {
  id: EntityId;
  number: string;
  area: TaskArea;
  status: TaskStatus;
  type: TaskWorkType;
  title: string;
  description?: string | null;
  acceptanceCriteria?: string | null;
  result?: string | null;
  initiatorId: EntityId;
  assigneeId?: EntityId | null;
  reviewerId?: EntityId | null;
  coexecutorIds: EntityId[];
  observerIds: EntityId[];
  projectId?: EntityId | null;
  departmentId?: EntityId | null;
  dueDate?: IsoDateString | null;
  plannedStartAt?: IsoDateString | null;
  priority: TaskPriority;
  blockedReason?: string | null;
  blockedBy?: EntityId | null;
  blockedAt?: IsoDateTimeString | null;
  unblockResponsibleId?: EntityId | null;
  closedAt?: IsoDateTimeString | null;
  createdAt?: IsoDateTimeString | null;
  createdBy: EntityId;
  version: string;
}

export interface CreateTaskRequest {
  title: string;
  description?: string | null;
  area: TaskArea;
  type: TaskWorkType;
  projectId?: EntityId | null;
  departmentId?: EntityId | null;
  assigneeId?: EntityId | null;
  reviewerId?: EntityId | null;
  coexecutorIds?: EntityId[];
  observerIds?: EntityId[];
  dueDate?: IsoDateString | null;
  plannedStartAt?: IsoDateString | null;
  priority?: TaskPriority;
  acceptanceCriteria?: string | null;
}

export interface AssignTaskRequest {
  assigneeId: EntityId;
  version: string;
}

export interface TaskCommandRequest {
  version: string;
}

export interface SubmitResultRequest {
  result: string;
  version: string;
}

export interface ReviewTaskRequest {
  decision: ReviewDecision;
  reason?: string | null;
  version: string;
}

export interface BlockTaskRequest {
  reason: string;
  unblockResponsibleId?: EntityId | null;
  version: string;
}

export interface ReopenTaskRequest {
  reason: string;
  version: string;
}

export interface CancelTaskRequest {
  reason: string;
  version: string;
}

export interface TaskListQuery {
  status?: TaskStatus;
  area?: TaskArea;
  projectId?: string;
  assigneeId?: string;
  search?: string;
  overdueOnly?: boolean;
  cursor?: string | null;
  limit?: number;
}

export type TaskStatusBucket =
  | 'ALL'
  | 'ACTIVE'
  | 'ON_REVIEW'
  | 'BLOCKED_REWORK'
  | 'DONE';

export interface TaskFilters {
  bucket: TaskStatusBucket;
  status: TaskStatus | '';
  area: TaskArea | '';
  mineOnly: boolean;
  overdueOnly: boolean;
  search: string;
}

export type TaskActionKey =
  | 'assign'
  | 'accept'
  | 'start'
  | 'submitResult'
  | 'sendToReview'
  | 'review'
  | 'close'
  | 'block'
  | 'unblock'
  | 'reopen'
  | 'cancel';

export interface TaskShareParseResult {
  kind: 'internal' | 'external' | 'invalid';
  taskId?: string;
  url?: string;
  error?: string;
}
