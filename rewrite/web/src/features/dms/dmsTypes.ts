export type DocumentType =
  | 'TECHNICAL_SPECIFICATION'
  | 'CONTRACT'
  | 'INVOICE'
  | 'COMMERCIAL_OFFER'
  | 'ORDER'
  | 'WAYBILL'
  | 'ACT'
  | 'PRODUCT_PASSPORT'
  | 'MANUAL'
  | 'DRAWING'
  | 'SPECIFICATION'
  | 'TEST_PROTOCOL'
  | 'MEMO'
  | 'ORDER_DOC'
  | 'REPORT'
  | 'CERTIFICATE'
  | 'PHOTO'
  | 'OTHER';

export type DocumentStatus =
  | 'DRAFT'
  | 'ON_APPROVAL'
  | 'APPROVED'
  | 'ACTIVE'
  | 'REPLACED'
  | 'ARCHIVED'
  | 'REJECTED';

export type DocumentConfidentiality = 'PUBLIC' | 'INTERNAL' | 'CONFIDENTIAL' | 'SECRET';

export type DocumentVersionStatus = 'DRAFT' | 'APPROVED' | 'ACTIVE' | 'REPLACED' | 'CANCELLED';

export type DocumentLinkType =
  | 'PROJECT'
  | 'TASK'
  | 'PRODUCT_MODEL'
  | 'BOM_REVISION'
  | 'DEMAND'
  | 'NOMENCLATURE';

export interface DocumentVersionDto {
  id: string;
  documentId: string;
  versionNumber: number;
  status: DocumentVersionStatus;
  changeReason?: string | null;
  fileId?: string | null;
  fileName: string;
  mimeType?: string | null;
  sizeBytes?: string | null;
  sha256?: string | null;
  approvedBy?: string | null;
  approvedAt?: string | null;
  createdBy: string;
  createdAt: string;
  version: string;
}

export interface DocumentLinkDto {
  id: string;
  documentId: string;
  linkType: DocumentLinkType;
  targetId: string;
  createdBy: string;
  createdAt: string;
}

export interface DocumentDto {
  id: string;
  number: string;
  name: string;
  docType: DocumentType;
  description?: string | null;
  authorId?: string | null;
  ownerId: string;
  status: DocumentStatus;
  confidentiality: DocumentConfidentiality;
  retentionUntil?: string | null;
  currentVersionId?: string | null;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  version: string;
  versions: DocumentVersionDto[];
  links: DocumentLinkDto[];
}

export interface DocumentVersionHistoryDto {
  id: string;
  versionId: string;
  action: string;
  fromStatus?: string | null;
  toStatus?: string | null;
  reason?: string | null;
  changedBy: string;
  createdAt: string;
}

export interface DocumentDownloadLogDto {
  id: string;
  versionId: string;
  userId: string;
  ipAddress?: string | null;
  userAgent?: string | null;
  downloadedAt: string;
}

export interface DocumentTemplateDto {
  id: string;
  code: string;
  name: string;
  docType: DocumentType;
  confidentiality: DocumentConfidentiality;
  description?: string | null;
  active: boolean;
  createdBy: string;
  createdAt: string;
}

export interface CreateDocumentRequest {
  name: string;
  docType: DocumentType;
  description?: string | null;
  ownerId?: string | null;
  confidentiality?: DocumentConfidentiality;
  retentionUntil?: string | null;
}

export interface UpdateDocumentRequest {
  version: string;
  name?: string | null;
  description?: string | null;
  confidentiality?: DocumentConfidentiality | null;
  retentionUntil?: string | null;
}

export interface CreateDocumentLinkRequest {
  linkType: DocumentLinkType;
  targetId: string;
}

export interface VersionTransitionRequest {
  version: string;
  reason?: string | null;
}

export interface CreateDocumentTemplateRequest {
  code: string;
  name: string;
  docType: DocumentType;
  confidentiality?: DocumentConfidentiality;
  description?: string | null;
}

export interface DocumentListParams {
  status?: string;
  docType?: string;
  confidentiality?: string;
  search?: string;
  sort?: string;
  cursor?: string | null;
  limit?: number;
}

export const DOC_TYPE_LABELS: Record<DocumentType, string> = {
  TECHNICAL_SPECIFICATION: 'Техническое задание',
  CONTRACT: 'Договор',
  INVOICE: 'Счёт',
  COMMERCIAL_OFFER: 'Коммерческое предложение',
  ORDER: 'Заказ',
  WAYBILL: 'Накладная',
  ACT: 'Акт',
  PRODUCT_PASSPORT: 'Паспорт изделия',
  MANUAL: 'Руководство',
  DRAWING: 'Чертёж',
  SPECIFICATION: 'Спецификация',
  TEST_PROTOCOL: 'Протокол испытаний',
  MEMO: 'Служебная записка',
  ORDER_DOC: 'Приказ',
  REPORT: 'Отчёт',
  CERTIFICATE: 'Сертификат',
  PHOTO: 'Фотография',
  OTHER: 'Прочее',
};

export const DOC_STATUS_LABELS: Record<DocumentStatus, string> = {
  DRAFT: 'Черновик',
  ON_APPROVAL: 'На согласовании',
  APPROVED: 'Утверждён',
  ACTIVE: 'Действует',
  REPLACED: 'Заменён',
  ARCHIVED: 'В архиве',
  REJECTED: 'Отклонён',
};

export const CONFIDENTIALITY_LABELS: Record<DocumentConfidentiality, string> = {
  PUBLIC: 'Публичный',
  INTERNAL: 'Внутренний',
  CONFIDENTIAL: 'Конфиденциальный',
  SECRET: 'Секретный',
};

export const VERSION_STATUS_LABELS: Record<DocumentVersionStatus, string> = {
  DRAFT: 'Черновик',
  APPROVED: 'Утверждена',
  ACTIVE: 'Действует',
  REPLACED: 'Заменена',
  CANCELLED: 'Отменена',
};

export const LINK_TYPE_LABELS: Record<DocumentLinkType, string> = {
  PROJECT: 'Проект',
  TASK: 'Задача',
  PRODUCT_MODEL: 'Модель изделия',
  BOM_REVISION: 'Ревизия BOM',
  DEMAND: 'Потребность',
  NOMENCLATURE: 'Номенклатура',
};

export const HISTORY_ACTION_LABELS: Record<string, string> = {
  CREATED: 'Создана',
  FILE_REPLACED: 'Загружена новая версия',
  STATUS_CHANGED: 'Смена статуса',
  APPROVED: 'Утверждена',
  ACTIVATED: 'Активирована',
  REPLACED: 'Заменена',
  CANCELLED: 'Отменена',
};
