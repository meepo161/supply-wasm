export interface AnalyticsSummaryDto {
  totalTasks: number;
  openTasks: number;
  overdueTasks: number;
  totalProjects: number;
  activeProjects: number;
  totalDemands: number;
  pendingDemands: number;
  totalPurchaseOrders: number;
  activeProductionOrders: number;
  lowStockCount: number;
}

export type CalendarEventKind = 'TASK_DUE' | 'PROJECT_DEADLINE' | 'MILESTONE';

export interface CalendarEventDto {
  kind: CalendarEventKind;
  entityId: number;
  number: string;
  title: string;
  date: string;
  status: string;
}

export type ExportDomain = 'tasks' | 'projects' | 'stock';

export interface CsvImportRequest {
  csvContent: string;
}

export interface CsvImportResultDto {
  importedCount: number;
  skippedCount: number;
  errors: string[];
}

export interface ImportBatchDto {
  id: number;
  domain: string;
  actorId: number;
  importedCount: number;
  skippedCount: number;
  errorCount: number;
  createdAt: string;
}

export interface DepartmentQueueDto {
  departmentId: number;
  departmentName: string;
  openTasks: number;
  overdueTasks: number;
  inProgressOrders: number;
}

export type SearchResultType =
  | 'PROJECT'
  | 'TASK'
  | 'USER'
  | 'DOCUMENT'
  | 'NOMENCLATURE'
  | 'MESSAGE'
  | 'PURCHASE_ORDER'
  | 'SUPPLIER'
  | 'DEMAND'
  | 'RECEIPT'
  | 'PRODUCTION_ORDER';

export interface SearchResultItemDto {
  type: SearchResultType;
  id: number;
  number?: string | null;
  title: string;
  subtitle?: string | null;
  status?: string | null;
  parentId?: number | null;
}

export interface SearchGroupDto {
  type: SearchResultType;
  items: SearchResultItemDto[];
  hasMore: boolean;
}

export interface SearchResponse {
  query: string;
  limit: number;
  groups: SearchGroupDto[];
}
