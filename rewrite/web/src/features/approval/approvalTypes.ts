export type ApprovalDecisionPolicy = 'ALL' | 'ANY';
export type ApprovalAssigneeType = 'USER' | 'ROLE';
export type ApprovalDecision = 'APPROVE' | 'REJECT' | 'RETURN';
export type ApprovalRouteStatus = 'ACTIVE' | 'COMPLETED' | 'REJECTED' | 'RETURNED' | 'CANCELLED';
export type ApprovalStageStatus = 'PENDING' | 'ACTIVE' | 'APPROVED' | 'REJECTED' | 'RETURNED' | 'CANCELLED';

export interface ApprovalAssigneeDto {
  id: string;
  type: ApprovalAssigneeType;
  userId: string | null;
  userFullName: string | null;
  roleId: string | null;
  roleName: string | null;
}

export interface ApprovalTemplateStageDto {
  id: string;
  stageNo: number;
  name: string;
  decisionPolicy: ApprovalDecisionPolicy;
  assignees: ApprovalAssigneeDto[];
}

export interface ApprovalTemplateDto {
  id: string;
  code: string;
  name: string;
  targetType: string;
  active: boolean;
  stages: ApprovalTemplateStageDto[];
  createdAt: string;
  createdBy: string;
  version: string;
}

export interface ApprovalStageDto {
  id: string;
  stageNo: number;
  name: string;
  decisionPolicy: ApprovalDecisionPolicy;
  status: ApprovalStageStatus;
  assignees: ApprovalAssigneeDto[];
  startedAt: string | null;
  completedAt: string | null;
}

export interface ApprovalDecisionDto {
  id: string;
  stageId: string;
  stageNo: number;
  decidedBy: string;
  decidedByFullName: string | null;
  decision: ApprovalDecision;
  comment: string | null;
  createdAt: string;
}

export interface ApprovalRouteDto {
  id: string;
  templateId: string;
  targetType: string;
  targetId: string;
  targetVersion: string;
  status: ApprovalRouteStatus;
  currentStageNo: number;
  stages: ApprovalStageDto[];
  decisions: ApprovalDecisionDto[];
  startedBy: string;
  startedAt: string;
  completedAt: string | null;
  version: string;
}

export interface ApprovalAssigneeRequest {
  type: ApprovalAssigneeType;
  userId?: string | null;
  roleId?: string | null;
}

export interface CreateApprovalTemplateRequest {
  code: string;
  name: string;
  targetType: string;
  stages: Array<{
    stageNo: number;
    name: string;
    decisionPolicy: ApprovalDecisionPolicy;
    assignees: ApprovalAssigneeRequest[];
  }>;
}

export interface StartApprovalRouteRequest {
  templateId: string;
  targetType: string;
  targetId: string;
  idempotencyKey?: string;
}

export interface SubmitApprovalDecisionRequest {
  decision: ApprovalDecision;
  comment?: string;
}

export interface CancelApprovalRouteRequest {
  reason: string;
}

export interface DelegationDto {
  id: string;
  delegatorId: string;
  delegatorName: string;
  delegateId: string;
  delegateName: string;
  startsAt: string;
  endsAt: string;
  reason: string | null;
  active: boolean;
  revokedAt: string | null;
}

export interface CreateDelegationRequest {
  delegateId: string;
  endsAt: string;
  startsAt?: string;
  reason?: string;
}
