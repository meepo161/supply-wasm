export type BomRevisionStatus = 'DRAFT' | 'APPROVED' | 'ACTIVE' | 'REPLACED' | 'CANCELLED';

export type ProductionOrderStatus =
  | 'DRAFT'
  | 'PLANNED'
  | 'IN_PROGRESS'
  | 'ON_HOLD'
  | 'COMPLETED'
  | 'CLOSED'
  | 'CANCELLED';

export type ProductionStageStatus = 'PENDING' | 'IN_PROGRESS' | 'COMPLETED' | 'SKIPPED';
export type ProductInstanceStatus = 'BUILT' | 'ACCEPTED' | 'SHIPPED';
export type InstanceTestResult = 'GOOD' | 'NOT_GOOD';
export type InstanceRemarkSeverity = 'INFO' | 'MINOR' | 'MAJOR' | 'CRITICAL' | 'BLOCKER';
export type InstanceRemarkStatus = 'OPEN' | 'RESOLVED';
export type ProductionMaterialStatus = 'PENDING' | 'ALLOCATED' | 'PARTIAL' | 'FULFILLED' | 'CANCELLED';
export type EngineeringChangeStatus = 'PENDING' | 'APPROVED' | 'REJECTED';
export type NonconformitySeverity = 'MINOR' | 'MAJOR' | 'CRITICAL';
export type NonconformityStatus =
  | 'REGISTERED'
  | 'UNDER_REVIEW'
  | 'ACTION_PLANNED'
  | 'IN_REWORK'
  | 'VERIFIED'
  | 'CLOSED'
  | 'REJECTED';

export interface ProductModelDto {
  id: string;
  code: string;
  name: string;
  description: string | null;
  nomenclatureId: string | null;
  active: boolean;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  version: string;
}

export interface BomRevisionDto {
  id: string;
  productModelId: string;
  revisionNumber: string;
  name: string;
  description: string | null;
  status: BomRevisionStatus;
  effectiveFrom: string | null;
  effectiveTo: string | null;
  approvedBy: string | null;
  approvedAt: string | null;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  version: string;
}

export interface BomLineDto {
  id: string;
  revisionId: string;
  parentLineId: string | null;
  parentNomenclatureId: string | null;
  childNomenclatureId: string;
  childNomenclatureCode?: string | null;
  childNomenclatureName?: string | null;
  substituteOfLineId: string | null;
  level: number;
  sortOrder: number;
  quantity: string;
  unit: string;
  consumptionRate: string | null;
  lossPct: string;
  isOptional: boolean;
  notes: string | null;
}

export interface BomExplodeTotalDto {
  nomenclatureId: string;
  nomenclatureCode?: string | null;
  nomenclatureName?: string | null;
  unit: string;
  requiredQuantity: string;
  availableStock: string;
  deficitQuantity: string;
}

export interface BomExplodeReportDto {
  revisionId: string;
  productModelId: string;
  releaseQuantity: string;
  lines: Array<{
    lineId: string;
    parentLineId: string | null;
    level: number;
    nomenclatureId: string;
    nomenclatureCode?: string | null;
    nomenclatureName?: string | null;
    unit: string;
    quantityPerParent: string;
    parentQuantity: string;
    requiredQuantity: string;
    consumptionRate: string | null;
    lossPct: string;
  }>;
  totals: BomExplodeTotalDto[];
}

export interface ProductionOrderStageDto {
  id: string;
  orderId: string;
  stageType: string;
  name: string;
  sequence: number;
  status: ProductionStageStatus;
  plannedStartAt: string | null;
  plannedEndAt: string | null;
  actualStartAt: string | null;
  actualEndAt: string | null;
  notes: string | null;
}

export interface ProductionOrderDto {
  id: string;
  number: string;
  projectId: string;
  productModelId: string;
  bomRevisionId: string;
  plannedQuantity: number;
  actualQuantity: number | null;
  status: ProductionOrderStatus;
  responsibleId: string;
  departmentId: string | null;
  plannedStartAt: string | null;
  plannedEndAt: string | null;
  actualStartAt: string | null;
  actualEndAt: string | null;
  cancelReason: string | null;
  notes: string | null;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  version: string;
  stages: ProductionOrderStageDto[];
}

export interface ProductInstanceDto {
  id: string;
  orderId: string;
  productModelId: string;
  bomRevisionId: string;
  serialNumber: string;
  status: ProductInstanceStatus;
  acceptedBy: string | null;
  acceptedAt: string | null;
  shippedBy: string | null;
  shippedAt: string | null;
  shippedNote: string | null;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  version: string;
}

export interface InstanceTestDto {
  id: string;
  instanceId: string;
  testName: string;
  result: InstanceTestResult;
  notes: string | null;
  testedBy: string;
  testedAt: string;
  resolved: boolean;
  resolvedAt: string | null;
}

export interface InstanceRemarkDto {
  id: string;
  instanceId: string;
  title: string;
  description: string | null;
  severity: InstanceRemarkSeverity;
  blocking: boolean;
  status: InstanceRemarkStatus;
  createdBy: string;
  createdAt: string;
  resolvedBy: string | null;
  resolvedAt: string | null;
  resolutionNote: string | null;
}

export interface InstanceSoftwareDto {
  id: string;
  instanceId: string;
  name: string;
  version: string;
  checksum: string | null;
  notes: string | null;
  installedBy: string;
  installedAt: string;
}

export interface ProductInstanceDetailDto {
  instance: ProductInstanceDto;
  orderNumber: string | null;
  productModelCode: string | null;
  productModelName: string | null;
  components: Array<{
    id: string;
    nomenclatureId: string;
    nomenclatureName?: string | null;
    quantity: string;
    unit: string;
  }>;
  software: InstanceSoftwareDto[];
  tests: InstanceTestDto[];
  remarks: InstanceRemarkDto[];
}

export interface ProductionOrderMaterialDto {
  id: string;
  orderId: string;
  nomenclatureId: string;
  nomenclatureCode?: string | null;
  nomenclatureName?: string | null;
  bomLineId: string | null;
  unit: string;
  requiredQuantity: string;
  allocatedQuantity: string;
  consumedQuantity: string;
  reservationId: string | null;
  status: ProductionMaterialStatus;
  version: string;
}

export interface NonconformityDto {
  id: string;
  number: string;
  objectType: string;
  objectId: string;
  title: string;
  description: string | null;
  severity: NonconformitySeverity;
  status: NonconformityStatus;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  version: string;
}
