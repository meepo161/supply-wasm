import type { StatusTone } from '../../components/common/StatusBadge';

// --- Enums mirroring rewrite/server/src/main/kotlin/org/supply/planning/api/PlanningDtos.kt ---

export type ProjectStatus =
  | 'DRAFT'
  | 'PLANNED'
  | 'IN_PROGRESS'
  | 'ON_HOLD'
  | 'COMPLETED'
  | 'CLOSED'
  | 'CANCELLED';

export type ProjectType =
  | 'ORDER_DEVELOPMENT'
  | 'REPEAT_PRODUCTION'
  | 'MODERNIZATION'
  | 'INTERNAL';

export type ProjectPriority = 'LOW' | 'NORMAL' | 'HIGH' | 'CRITICAL';

export type ProjectStageStatus = 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED' | 'CANCELLED';

export type ProjectMilestoneStatus = 'PLANNED' | 'REACHED' | 'MISSED' | 'CANCELLED';

export type ProjectRiskCategory =
  | 'TECHNICAL'
  | 'SUPPLY'
  | 'SCHEDULE'
  | 'FINANCIAL'
  | 'ORGANIZATIONAL'
  | 'OTHER';

export type ProjectRiskLevel = 'LOW' | 'MEDIUM' | 'HIGH';

export type ProjectRiskCriticality = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type ProjectRiskStatus = 'OPEN' | 'MITIGATING' | 'CLOSED' | 'ACCEPTED';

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

export type ContractStatus = 'ON_TRACK' | 'SOON' | 'OVERDUE' | 'CLOSED';

export type ContractAction = 'REPORT' | 'REOPEN' | 'MOVE';

// --- Projects DTOs (F243-F256) ---

export interface ProjectMemberDto {
  userId: string;
  fullName: string;
  addedAt?: string | null;
  addedBy?: string | null;
}

export interface ProjectDto {
  id: string;
  number: string;
  name: string;
  fullName?: string | null;
  description?: string | null;
  projectType?: ProjectType | null;
  customer?: string | null;
  ownerId: string;
  departmentId?: string | null;
  plannedStartAt?: string | null;
  plannedEndAt?: string | null;
  priority: ProjectPriority;
  status: ProjectStatus;
  openingReason?: string | null;
  openedBy?: string | null;
  openedAt?: string | null;
  createdAt?: string | null;
  createdBy: string;
  version: string;
  members: ProjectMemberDto[];
}

export interface CreateProjectRequest {
  name: string;
  fullName?: string | null;
  description?: string | null;
  projectType?: ProjectType | null;
  customer?: string | null;
  ownerId: string;
  departmentId?: string | null;
  priority?: ProjectPriority | null;
  plannedStartAt?: string | null;
  plannedEndAt?: string | null;
}

export interface OpenProjectRequest {
  openingReason: string;
  version: string;
  plannedStartAt?: string | null;
  plannedEndAt?: string | null;
}

export interface CloseProjectRequest {
  version: string;
  reason?: string | null;
}

export interface AddProjectMemberRequest {
  userId: string;
}

export interface ProjectHistoryEntryDto {
  id: string;
  action: string;
  title: string;
  userId?: string | null;
  userName?: string | null;
  payload: Record<string, string>;
  createdAt: string;
}

export interface ProjectSummaryDto {
  projectId: string;
  taskCount: number;
  openTaskCount: number;
  completedTaskCount: number;
  demandCount: number;
  documentCount: number;
  memberCount: number;
  isMember: boolean;
  canManageMembers: boolean;
}

export interface ProjectDemandSummaryDto {
  id: string;
  number: string;
  title: string;
  status: string;
  createdAt?: string | null;
}

export interface ProjectSupplyOverviewDto {
  projectId: string;
  integrationAvailable: boolean;
  totalDemands: number;
  coveredLines: number;
  totalLines: number;
  openPurchaseOrders: number;
  note?: string | null;
}

export interface HandoffProjectSpecRequest {
  title?: string | null;
  note?: string | null;
  bomRevisionId?: string | null;
  version?: string | null;
}

export interface ProjectDocumentSummaryDto {
  id: string;
  number: string;
  title: string;
  status: string;
  docType?: string | null;
  updatedAt?: string | null;
}

// --- Project Plan DTOs (F221-F242) ---

export interface ProjectMilestoneDto {
  id: string;
  projectId: string;
  stageId?: string | null;
  name: string;
  description?: string | null;
  plannedAt?: string | null;
  actualAt?: string | null;
  status: ProjectMilestoneStatus;
  responsibleId?: string | null;
  note?: string | null;
  createdAt: string;
  createdBy: string;
  version: string;
}

export interface CreateProjectMilestoneRequest {
  name: string;
  stageId?: string | null;
  description?: string | null;
  plannedAt?: string | null;
  responsibleId?: string | null;
}

export interface UpdateProjectMilestoneRequest {
  name?: string | null;
  stageId?: string | null;
  description?: string | null;
  plannedAt?: string | null;
  responsibleId?: string | null;
  note?: string | null;
  version: string;
}

export interface ProjectMilestoneCommandRequest {
  version: string;
  note?: string | null;
}

export interface ProjectStageDto {
  id: string;
  projectId: string;
  name: string;
  description?: string | null;
  sequence: number;
  status: ProjectStageStatus;
  plannedStartAt?: string | null;
  plannedEndAt?: string | null;
  actualStartAt?: string | null;
  actualEndAt?: string | null;
  responsibleId?: string | null;
  completionCriteria?: string | null;
  cancelReason?: string | null;
  createdAt: string;
  createdBy: string;
  version: string;
  milestones: ProjectMilestoneDto[];
}

export interface CreateProjectStageRequest {
  name: string;
  description?: string | null;
  sequence?: number | null;
  plannedStartAt?: string | null;
  plannedEndAt?: string | null;
  responsibleId?: string | null;
  completionCriteria?: string | null;
}

export interface UpdateProjectStageRequest {
  name?: string | null;
  description?: string | null;
  sequence?: number | null;
  plannedStartAt?: string | null;
  plannedEndAt?: string | null;
  responsibleId?: string | null;
  completionCriteria?: string | null;
  version: string;
}

export interface ProjectStageCommandRequest {
  version: string;
  note?: string | null;
}

export interface ProjectRiskDto {
  id: string;
  projectId: string;
  title: string;
  description?: string | null;
  category: ProjectRiskCategory;
  probability: ProjectRiskLevel;
  impact: ProjectRiskLevel;
  criticality: ProjectRiskCriticality;
  status: ProjectRiskStatus;
  responsibleId?: string | null;
  responsePlan?: string | null;
  dueDate?: string | null;
  stageId?: string | null;
  taskId?: string | null;
  outcome?: string | null;
  closedAt?: string | null;
  closedBy?: string | null;
  createdAt: string;
  createdBy: string;
  version: string;
}

export interface CreateProjectRiskRequest {
  title: string;
  description?: string | null;
  category: ProjectRiskCategory;
  probability: ProjectRiskLevel;
  impact: ProjectRiskLevel;
  criticality: ProjectRiskCriticality;
  responsibleId?: string | null;
  responsePlan?: string | null;
  dueDate?: string | null;
  stageId?: string | null;
  taskId?: string | null;
}

export interface UpdateProjectRiskRequest {
  title?: string | null;
  description?: string | null;
  category?: ProjectRiskCategory | null;
  probability?: ProjectRiskLevel | null;
  impact?: ProjectRiskLevel | null;
  criticality?: ProjectRiskCriticality | null;
  responsibleId?: string | null;
  responsePlan?: string | null;
  dueDate?: string | null;
  stageId?: string | null;
  taskId?: string | null;
  version: string;
}

export interface CloseProjectRiskRequest {
  version: string;
  outcome: string;
  status: ProjectRiskStatus;
}

export interface ProjectPlanSummaryDto {
  projectId: string;
  stageCount: number;
  completedStageCount: number;
  currentStageId?: string | null;
  currentStageName?: string | null;
  milestoneCount: number;
  reachedMilestoneCount: number;
  nextMilestoneId?: string | null;
  nextMilestoneName?: string | null;
  nextMilestonePlannedAt?: string | null;
  openRiskCount: number;
  criticalRiskCount: number;
}

// --- Tasks DTOs (for project tasks tab) ---

export interface TaskDto {
  id: string;
  number: string;
  area: TaskArea;
  status: TaskStatus;
  type: TaskWorkType;
  title: string;
  description?: string | null;
  acceptanceCriteria?: string | null;
  result?: string | null;
  initiatorId: string;
  assigneeId?: string | null;
  reviewerId?: string | null;
  coexecutorIds: string[];
  observerIds: string[];
  projectId?: string | null;
  departmentId?: string | null;
  dueDate?: string | null;
  plannedStartAt?: string | null;
  priority: TaskPriority;
  blockedReason?: string | null;
  blockedBy?: string | null;
  blockedAt?: string | null;
  unblockResponsibleId?: string | null;
  closedAt?: string | null;
  createdAt?: string | null;
  createdBy: string;
  version: string;
}

// --- Contract Schedule DTOs (F082-F085) ---

export interface ContractSettingsDto {
  number: string;
  leadId: string;
  start: string;
  due: string;
  percentages: number[];
  warningDays: number;
  automatic: boolean;
  comment: string;
  version?: string | null;
  reason: string;
}

export interface ContractCommandRequest {
  version: string;
  action: ContractAction;
  note: string;
  date?: string | null;
}

export interface ContractPointDto {
  id: string;
  position: number;
  name: string;
  planned: string;
  actual?: string | null;
  author?: string | null;
  note?: string | null;
  automatic: boolean;
  files: number;
}

export interface ContractHistoryDto {
  position?: number | null;
  action: string;
  author: string;
  at: string;
  previous?: string | null;
  date?: string | null;
  note: string;
}

export interface ContractFactsDto {
  demands: number;
  covered: number;
  orders: number;
  completed: number;
  plannedUnits: number;
  shipped: number;
}

export interface ContractScheduleDto {
  projectId: string;
  projectName: string;
  customer?: string | null;
  lead: string;
  settings: ContractSettingsDto;
  version: string;
  canManage: boolean;
  canReport: boolean;
  status: ContractStatus;
  next?: number | null;
  points: ContractPointDto[];
  facts: ContractFactsDto;
  history: ContractHistoryDto[];
  weekStart: string;
  weekEnd: string;
  reportsThisWeek: number;
  pendingThisWeek: number;
}

// --- Russian labels and tone helpers ---

export const PROJECT_STATUS_META: Record<ProjectStatus, { label: string; tone: StatusTone }> = {
  DRAFT: { label: 'Черновик', tone: 'neutral' },
  PLANNED: { label: 'Запланирован', tone: 'info' },
  IN_PROGRESS: { label: 'В работе', tone: 'info' },
  ON_HOLD: { label: 'Пауза', tone: 'warning' },
  COMPLETED: { label: 'Завершён', tone: 'success' },
  CLOSED: { label: 'Закрыт', tone: 'success' },
  CANCELLED: { label: 'Отменён', tone: 'error' },
};

export const PROJECT_TYPE_LABELS: Record<ProjectType, string> = {
  ORDER_DEVELOPMENT: 'Разработка под заказ',
  REPEAT_PRODUCTION: 'Повторное производство',
  MODERNIZATION: 'Модернизация',
  INTERNAL: 'Внутренний проект',
};

export const PROJECT_PRIORITY_META: Record<ProjectPriority, { label: string; tone: StatusTone }> = {
  LOW: { label: 'Низкий', tone: 'neutral' },
  NORMAL: { label: 'Обычный', tone: 'info' },
  HIGH: { label: 'Высокий', tone: 'warning' },
  CRITICAL: { label: 'Критический', tone: 'error' },
};

export const STAGE_STATUS_META: Record<ProjectStageStatus, { label: string; tone: StatusTone }> = {
  PLANNED: { label: 'Запланирован', tone: 'neutral' },
  IN_PROGRESS: { label: 'В работе', tone: 'info' },
  COMPLETED: { label: 'Завершён', tone: 'success' },
  CANCELLED: { label: 'Отменён', tone: 'error' },
};

export const MILESTONE_STATUS_META: Record<ProjectMilestoneStatus, { label: string; tone: StatusTone }> = {
  PLANNED: { label: 'Запланирована', tone: 'neutral' },
  REACHED: { label: 'Достигнута', tone: 'success' },
  MISSED: { label: 'Сорвана', tone: 'error' },
  CANCELLED: { label: 'Отменена', tone: 'warning' },
};

export const RISK_CATEGORY_LABELS: Record<ProjectRiskCategory, string> = {
  TECHNICAL: 'Технический',
  SUPPLY: 'Снабжение',
  SCHEDULE: 'Сроки',
  FINANCIAL: 'Финансовый',
  ORGANIZATIONAL: 'Организационный',
  OTHER: 'Прочее',
};

export const RISK_LEVEL_LABELS: Record<ProjectRiskLevel, string> = {
  LOW: 'Низкая',
  MEDIUM: 'Средняя',
  HIGH: 'Высокая',
};

export const RISK_CRITICALITY_META: Record<ProjectRiskCriticality, { label: string; tone: StatusTone }> = {
  LOW: { label: 'Низкая', tone: 'neutral' },
  MEDIUM: { label: 'Средняя', tone: 'info' },
  HIGH: { label: 'Высокая', tone: 'warning' },
  CRITICAL: { label: 'Критическая', tone: 'error' },
};

export const RISK_STATUS_META: Record<ProjectRiskStatus, { label: string; tone: StatusTone }> = {
  OPEN: { label: 'Открыт', tone: 'warning' },
  MITIGATING: { label: 'Снижается', tone: 'info' },
  CLOSED: { label: 'Закрыт', tone: 'success' },
  ACCEPTED: { label: 'Принят', tone: 'neutral' },
};

export const TASK_STATUS_META: Record<TaskStatus, { label: string; tone: StatusTone }> = {
  NEW: { label: 'Новая', tone: 'neutral' },
  ASSIGNED: { label: 'Назначена', tone: 'info' },
  IN_PROGRESS: { label: 'В работе', tone: 'info' },
  BLOCKED: { label: 'Заблокирована', tone: 'error' },
  ON_REVIEW: { label: 'На приёмке', tone: 'warning' },
  REWORK: { label: 'На доработке', tone: 'warning' },
  CLOSED: { label: 'Закрыта', tone: 'success' },
  CANCELLED: { label: 'Отменена', tone: 'neutral' },
};

export const CONTRACT_STATUS_META: Record<ContractStatus, { label: string; tone: StatusTone }> = {
  OVERDUE: { label: 'Просрочен', tone: 'error' },
  SOON: { label: 'Скоро срок', tone: 'warning' },
  ON_TRACK: { label: 'В графике', tone: 'info' },
  CLOSED: { label: 'Закрыт', tone: 'success' },
};

export const CONTRACT_POINT_NAMES = ['Старт', 'Защита', 'Закупка', 'Сборка', 'Отгрузка'] as const;

export const CONTRACT_DEFAULT_PERCENTAGES = [0, 20, 45, 80, 100];

export const CONTRACT_ACTION_LABELS: Record<ContractAction, string> = {
  REPORT: 'Отметить выполнение',
  REOPEN: 'Снять отметку',
  MOVE: 'Перенести план',
};

// Priority per docs/rewrite/08 U016: OVERDUE -> SOON -> ON_TRACK -> CLOSED
export const CONTRACT_STATUS_ORDER: Record<ContractStatus, number> = {
  OVERDUE: 0,
  SOON: 1,
  ON_TRACK: 2,
  CLOSED: 3,
};

export const UNASSIGNED_LEAD_LABEL = 'Не назначен';

export function formatLeadName(lead?: string | null): string {
  const trimmed = (lead ?? '').trim();
  return trimmed.length > 0 ? trimmed : UNASSIGNED_LEAD_LABEL;
}

/** Formats YYYY-MM-DD without timezone shift. */
export function formatDateRu(value?: string | null): string {
  if (!value) return '—';
  const datePart = value.slice(0, 10);
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(datePart);
  if (!match) return value;
  return `${match[3]}.${match[2]}.${match[1]}`;
}

export function formatDateTimeRu(value?: string | null): string {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return new Intl.DateTimeFormat('ru-RU', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date);
}

export function sortContractSchedules(items: ContractScheduleDto[]): ContractScheduleDto[] {
  return [...items].sort((a, b) => {
    const statusDiff = CONTRACT_STATUS_ORDER[a.status] - CONTRACT_STATUS_ORDER[b.status];
    if (statusDiff !== 0) return statusDiff;
    const dueA = a.settings.due || '9999-12-31';
    const dueB = b.settings.due || '9999-12-31';
    if (dueA !== dueB) return dueA.localeCompare(dueB);
    return a.projectId.localeCompare(b.projectId, 'ru', { numeric: true });
  });
}

export interface LeadSummaryRow {
  lead: string;
  total: number;
  overdue: number;
  soon: number;
  onTrack: number;
  closed: number;
}

export function buildLeadSummary(items: ContractScheduleDto[]): LeadSummaryRow[] {
  const map = new Map<string, LeadSummaryRow>();
  for (const item of items) {
    const lead = formatLeadName(item.lead);
    let row = map.get(lead);
    if (!row) {
      row = { lead, total: 0, overdue: 0, soon: 0, onTrack: 0, closed: 0 };
      map.set(lead, row);
    }
    row.total += 1;
    if (item.status === 'OVERDUE') row.overdue += 1;
    else if (item.status === 'SOON') row.soon += 1;
    else if (item.status === 'ON_TRACK') row.onTrack += 1;
    else if (item.status === 'CLOSED') row.closed += 1;
  }
  return Array.from(map.values()).sort((a, b) => {
    if (b.overdue !== a.overdue) return b.overdue - a.overdue;
    if (b.soon !== a.soon) return b.soon - a.soon;
    return a.lead.localeCompare(b.lead, 'ru');
  });
}

export function validateContractPercentages(percentages: number[]): string | null {
  if (percentages.length !== 5) {
    return 'Укажите ровно 5 процентов для точек графика';
  }
  if (percentages.some((p) => !Number.isInteger(p) || p < 0 || p > 100)) {
    return 'Каждый процент должен быть целым числом от 0 до 100';
  }
  if (percentages[0] !== 0 || percentages[4] !== 100) {
    return 'Первая точка должна иметь 0%, последняя — 100%';
  }
  for (let i = 1; i < percentages.length; i += 1) {
    if (percentages[i] < percentages[i - 1]) {
      return 'Проценты точек графика должны быть неубывающими';
    }
  }
  return null;
}
