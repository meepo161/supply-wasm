import { apiClient, createIdempotencyKey } from '../../api/client';
import type { CursorPage } from '../../api/types';
import type {
  AddProjectMemberRequest,
  CloseProjectRequest,
  CloseProjectRiskRequest,
  ContractCommandRequest,
  ContractScheduleDto,
  ContractSettingsDto,
  CreateProjectMilestoneRequest,
  CreateProjectRequest,
  CreateProjectRiskRequest,
  CreateProjectStageRequest,
  HandoffProjectSpecRequest,
  OpenProjectRequest,
  ProjectDemandSummaryDto,
  ProjectDocumentSummaryDto,
  ProjectDto,
  ProjectHistoryEntryDto,
  ProjectMilestoneCommandRequest,
  ProjectMilestoneDto,
  ProjectMilestoneStatus,
  ProjectPlanSummaryDto,
  ProjectRiskDto,
  ProjectRiskStatus,
  ProjectStageCommandRequest,
  ProjectStageDto,
  ProjectStageStatus,
  ProjectStatus,
  ProjectSummaryDto,
  ProjectSupplyOverviewDto,
  TaskDto,
  TaskStatus,
  UpdateProjectMilestoneRequest,
  UpdateProjectRiskRequest,
  UpdateProjectStageRequest,
} from './projectsTypes';

export interface ListProjectsParams {
  status?: ProjectStatus | '';
  search?: string;
  cursor?: string | null;
  limit?: number;
}

export const projectsApi = {
  // --- Projects (F243-F256) ---
  listProjects(params: ListProjectsParams = {}, signal?: AbortSignal): Promise<CursorPage<ProjectDto>> {
    return apiClient.getList<ProjectDto>(
      '/projects',
      {
        status: params.status || undefined,
        search: params.search?.trim() || undefined,
        cursor: params.cursor || undefined,
        limit: params.limit ?? 30,
      },
      { signal },
    );
  },

  createProject(body: CreateProjectRequest, idempotencyKey?: string): Promise<ProjectDto> {
    return apiClient.post<ProjectDto>('/projects', body, {
      idempotencyKey: idempotencyKey ?? createIdempotencyKey(),
    });
  },

  getProject(id: string, signal?: AbortSignal): Promise<ProjectDto> {
    return apiClient.get<ProjectDto>(`/projects/${encodeURIComponent(id)}`, { signal });
  },

  openProject(id: string, body: OpenProjectRequest, idempotencyKey?: string): Promise<ProjectDto> {
    return apiClient.post<ProjectDto>(`/projects/${encodeURIComponent(id)}/open`, body, {
      idempotencyKey: idempotencyKey ?? createIdempotencyKey(),
    });
  },

  closeProject(id: string, body: CloseProjectRequest, idempotencyKey?: string): Promise<ProjectDto> {
    return apiClient.post<ProjectDto>(`/projects/${encodeURIComponent(id)}/close`, body, {
      idempotencyKey: idempotencyKey ?? createIdempotencyKey(),
    });
  },

  getProjectSummary(id: string, signal?: AbortSignal): Promise<ProjectSummaryDto> {
    return apiClient.get<ProjectSummaryDto>(`/projects/${encodeURIComponent(id)}/summary`, { signal });
  },

  getProjectHistory(id: string, limit?: number, signal?: AbortSignal): Promise<ProjectHistoryEntryDto[]> {
    return apiClient.get<ProjectHistoryEntryDto[]>(`/projects/${encodeURIComponent(id)}/history`, {
      query: limit ? { limit } : undefined,
      signal,
    });
  },

  getProjectTasks(id: string, status?: TaskStatus | '', signal?: AbortSignal): Promise<TaskDto[]> {
    return apiClient.get<TaskDto[]>(`/projects/${encodeURIComponent(id)}/tasks`, {
      query: status ? { status } : undefined,
      signal,
    });
  },

  getProjectDemands(id: string, signal?: AbortSignal): Promise<ProjectDemandSummaryDto[]> {
    return apiClient.get<ProjectDemandSummaryDto[]>(`/projects/${encodeURIComponent(id)}/demands`, {
      signal,
    });
  },

  getProjectSupplyOverview(id: string, signal?: AbortSignal): Promise<ProjectSupplyOverviewDto> {
    return apiClient.get<ProjectSupplyOverviewDto>(
      `/projects/${encodeURIComponent(id)}/supply-overview`,
      { signal },
    );
  },

  handoffSpecification(
    id: string,
    body: HandoffProjectSpecRequest,
  ): Promise<ProjectDemandSummaryDto> {
    return apiClient.post<ProjectDemandSummaryDto>(
      `/projects/${encodeURIComponent(id)}/handoff-specification`,
      body,
    );
  },

  getProjectDocuments(id: string, signal?: AbortSignal): Promise<ProjectDocumentSummaryDto[]> {
    return apiClient.get<ProjectDocumentSummaryDto[]>(`/projects/${encodeURIComponent(id)}/documents`, {
      signal,
    });
  },

  addMember(id: string, body: AddProjectMemberRequest): Promise<ProjectDto> {
    return apiClient.post<ProjectDto>(`/projects/${encodeURIComponent(id)}/members`, body);
  },

  removeMember(id: string, userId: string): Promise<ProjectDto> {
    return apiClient.delete<ProjectDto>(
      `/projects/${encodeURIComponent(id)}/members/${encodeURIComponent(userId)}`,
    );
  },

  // --- Stages (F221-F222, F228-F233) ---
  listStages(
    projectId: string,
    status?: ProjectStageStatus | '',
    signal?: AbortSignal,
  ): Promise<ProjectStageDto[]> {
    return apiClient.get<ProjectStageDto[]>(`/projects/${encodeURIComponent(projectId)}/stages`, {
      query: status ? { status } : undefined,
      signal,
    });
  },

  createStage(projectId: string, body: CreateProjectStageRequest): Promise<ProjectStageDto> {
    return apiClient.post<ProjectStageDto>(
      `/projects/${encodeURIComponent(projectId)}/stages`,
      body,
    );
  },

  updateStage(id: string, body: UpdateProjectStageRequest): Promise<ProjectStageDto> {
    return apiClient.put<ProjectStageDto>(`/project-stages/${encodeURIComponent(id)}`, body);
  },

  startStage(id: string, body: ProjectStageCommandRequest): Promise<ProjectStageDto> {
    return apiClient.post<ProjectStageDto>(
      `/project-stages/${encodeURIComponent(id)}/start`,
      body,
    );
  },

  completeStage(id: string, body: ProjectStageCommandRequest): Promise<ProjectStageDto> {
    return apiClient.post<ProjectStageDto>(
      `/project-stages/${encodeURIComponent(id)}/complete`,
      body,
    );
  },

  cancelStage(id: string, body: ProjectStageCommandRequest): Promise<ProjectStageDto> {
    return apiClient.post<ProjectStageDto>(
      `/project-stages/${encodeURIComponent(id)}/cancel`,
      body,
    );
  },

  deleteStage(id: string, version: string): Promise<void> {
    return apiClient.delete<void>(`/project-stages/${encodeURIComponent(id)}`, {
      query: { version },
    });
  },

  // --- Milestones (F223-F224, F234-F237) ---
  listMilestones(
    projectId: string,
    params: { stageId?: string; status?: ProjectMilestoneStatus | '' } = {},
    signal?: AbortSignal,
  ): Promise<ProjectMilestoneDto[]> {
    return apiClient.get<ProjectMilestoneDto[]>(
      `/projects/${encodeURIComponent(projectId)}/milestones`,
      {
        query: {
          stageId: params.stageId || undefined,
          status: params.status || undefined,
        },
        signal,
      },
    );
  },

  createMilestone(
    projectId: string,
    body: CreateProjectMilestoneRequest,
  ): Promise<ProjectMilestoneDto> {
    return apiClient.post<ProjectMilestoneDto>(
      `/projects/${encodeURIComponent(projectId)}/milestones`,
      body,
    );
  },

  updateMilestone(id: string, body: UpdateProjectMilestoneRequest): Promise<ProjectMilestoneDto> {
    return apiClient.put<ProjectMilestoneDto>(
      `/project-milestones/${encodeURIComponent(id)}`,
      body,
    );
  },

  reachMilestone(id: string, body: ProjectMilestoneCommandRequest): Promise<ProjectMilestoneDto> {
    return apiClient.post<ProjectMilestoneDto>(
      `/project-milestones/${encodeURIComponent(id)}/reach`,
      body,
    );
  },

  missMilestone(id: string, body: ProjectMilestoneCommandRequest): Promise<ProjectMilestoneDto> {
    return apiClient.post<ProjectMilestoneDto>(
      `/project-milestones/${encodeURIComponent(id)}/miss`,
      body,
    );
  },

  deleteMilestone(id: string, version: string): Promise<void> {
    return apiClient.delete<void>(`/project-milestones/${encodeURIComponent(id)}`, {
      query: { version },
    });
  },

  // --- Risks (F225-F226, F238-F242) ---
  listRisks(
    projectId: string,
    status?: ProjectRiskStatus | '',
    signal?: AbortSignal,
  ): Promise<ProjectRiskDto[]> {
    return apiClient.get<ProjectRiskDto[]>(`/projects/${encodeURIComponent(projectId)}/risks`, {
      query: status ? { status } : undefined,
      signal,
    });
  },

  createRisk(projectId: string, body: CreateProjectRiskRequest): Promise<ProjectRiskDto> {
    return apiClient.post<ProjectRiskDto>(`/projects/${encodeURIComponent(projectId)}/risks`, body);
  },

  updateRisk(id: string, body: UpdateProjectRiskRequest): Promise<ProjectRiskDto> {
    return apiClient.put<ProjectRiskDto>(`/project-risks/${encodeURIComponent(id)}`, body);
  },

  mitigateRisk(id: string, body: ProjectMilestoneCommandRequest): Promise<ProjectRiskDto> {
    return apiClient.post<ProjectRiskDto>(`/project-risks/${encodeURIComponent(id)}/mitigate`, body);
  },

  reopenRisk(id: string, body: ProjectMilestoneCommandRequest): Promise<ProjectRiskDto> {
    return apiClient.post<ProjectRiskDto>(`/project-risks/${encodeURIComponent(id)}/reopen`, body);
  },

  closeRisk(id: string, body: CloseProjectRiskRequest): Promise<ProjectRiskDto> {
    return apiClient.post<ProjectRiskDto>(`/project-risks/${encodeURIComponent(id)}/close`, body);
  },

  deleteRisk(id: string, version: string): Promise<void> {
    return apiClient.delete<void>(`/project-risks/${encodeURIComponent(id)}`, {
      query: { version },
    });
  },

  // --- Plan summary (F227) ---
  getPlanSummary(projectId: string, signal?: AbortSignal): Promise<ProjectPlanSummaryDto> {
    return apiClient.get<ProjectPlanSummaryDto>(
      `/projects/${encodeURIComponent(projectId)}/plan-summary`,
      { signal },
    );
  },

  // --- Contract schedules (F082-F085) ---
  listSchedules(signal?: AbortSignal): Promise<ContractScheduleDto[]> {
    return apiClient.get<ContractScheduleDto[]>('/project-schedules', { signal });
  },

  getSchedule(projectId: string, signal?: AbortSignal): Promise<ContractScheduleDto> {
    return apiClient.get<ContractScheduleDto>(
      `/project-schedules/${encodeURIComponent(projectId)}`,
      { signal },
    );
  },

  saveSchedule(projectId: string, body: ContractSettingsDto): Promise<ContractScheduleDto> {
    return apiClient.post<ContractScheduleDto>(
      `/project-schedules/${encodeURIComponent(projectId)}`,
      body,
    );
  },

  applyPointCommand(
    projectId: string,
    position: number,
    body: ContractCommandRequest,
  ): Promise<ContractScheduleDto> {
    return apiClient.post<ContractScheduleDto>(
      `/project-schedules/${encodeURIComponent(projectId)}/points/${position}`,
      body,
    );
  },
};
