export type AssistantRole = 'USER' | 'ASSISTANT';

export type AssistantProviderType = 'LOCAL_OLLAMA' | 'CHATGPT_OAUTH';

export type AssistantActionKind =
  | 'CREATE_TASK'
  | 'CREATE_PROJECT'
  | 'CREATE_WAREHOUSE'
  | 'CREATE_LOCATION'
  | 'CREATE_RESERVATION'
  | 'CREATE_RECEIPT'
  | 'CREATE_ISSUE'
  | 'CREATE_TRANSFER'
  | 'CREATE_SUPPLIER_CLAIM'
  | 'CREATE_DOCUMENT'
  | 'CREATE_PRODUCTION_ORDER'
  | 'APPROVAL_DECISION';

export interface AssistantAttachmentDto {
  fileName: string;
  mimeType?: string | null;
  sizeBytes: number;
}

export interface AssistantUploadDto {
  fileName: string;
  mimeType?: string | null;
  base64Data: string;
}

export interface AssistantDraftSupplierDto {
  name: string;
  inn?: string | null;
  kpp?: string | null;
  existingSupplierId?: number | null;
  createIfMissing?: boolean;
}

export interface AssistantDraftLineDto {
  code: string;
  name: string;
  unit: string;
  quantity: string;
  unitPrice?: string | null;
  existingNomenclatureId?: number | null;
  inStockQty?: string | null;
  createIfMissing?: boolean;
}

export interface AssistantActionDto {
  kind: AssistantActionKind;
  label: string;
  params: Record<string, string>;
}

export interface AssistantDraftDto {
  draftId: string;
  title: string;
  summary: string;
  invoiceNumber?: string | null;
  invoiceDate?: string | null;
  supplier?: AssistantDraftSupplierDto | null;
  lines?: AssistantDraftLineDto[];
  createDemand?: boolean;
  demandNote?: string | null;
  actions?: AssistantActionDto[];
  executed?: boolean;
  executionSummary?: string | null;
}

export interface AssistantMessageDto {
  role: AssistantRole;
  content: string;
  toolUsed?: string | null;
  attachments?: AssistantAttachmentDto[];
  draft?: AssistantDraftDto | null;
  navigationTarget?: string | null;
}

export interface AssistantChatRequestDto {
  messages: AssistantMessageDto[];
  attachments?: AssistantUploadDto[];
  conversationId?: number | null;
  screenContext?: string | null;
}

export interface AssistantChatResponseDto {
  reply: string;
  model: string;
  toolUsed?: string | null;
  draft?: AssistantDraftDto | null;
  conversationId?: number | null;
}

export interface AssistantExecutionStepDto {
  stepNo: number;
  stepKind: string;
  label: string;
  status: 'SUCCEEDED' | 'FAILED' | 'SKIPPED' | string;
  entityType?: string | null;
  entityId?: string | null;
  message?: string | null;
}

export interface AssistantConfirmDraftRequestDto {
  draft: AssistantDraftDto;
  idempotencyKey?: string | null;
  conversationId?: number | null;
}

export interface AssistantConfirmDraftResponseDto {
  summary: string;
  createdSupplierId?: number | null;
  createdNomenclatureCount: number;
  createdDemandNumber?: string | null;
  navigationTarget?: string | null;
  executionId?: number | null;
  replayed?: boolean;
  steps?: AssistantExecutionStepDto[];
}

export interface AssistantConversationSummaryDto {
  id: number;
  title: string;
  updatedAt: string;
}

export interface AssistantConversationDetailDto {
  id: number;
  title: string;
  messages: AssistantMessageDto[];
}

export interface AssistantStatusDto {
  available: boolean;
  model: string;
  reason?: string | null;
  provider: AssistantProviderType;
}

export interface AssistantSettingsDto {
  enabled: boolean;
  provider: AssistantProviderType;
  baseUrl: string;
  model: string;
  timeoutSeconds: number;
  oauthBaseUrl: string;
  oauthAuthUrl: string;
  oauthTokenUrl: string;
  oauthClientId?: string | null;
  oauthRedirectUri: string;
  oauthModel: string;
  oauthConnected: boolean;
  version: number;
}

export interface UpdateAssistantSettingsRequest {
  enabled?: boolean;
  provider?: AssistantProviderType;
  baseUrl?: string;
  model?: string;
  timeoutSeconds?: number;
  oauthBaseUrl?: string;
  oauthAuthUrl?: string;
  oauthTokenUrl?: string;
  oauthClientId?: string | null;
  oauthRedirectUri?: string;
  oauthModel?: string;
  version?: number;
}

export interface AssistantModelsResponseDto {
  models: string[];
  provider: AssistantProviderType;
}

export interface AssistantOAuthStartResponseDto {
  authorizeUrl: string;
  state: string;
}

export interface AssistantOAuthExchangeRequestDto {
  code: string;
  state?: string | null;
}

export interface AssistantDeviceCodeStartResponseDto {
  userCode: string;
  verificationUrl: string;
  deviceAuthId: string;
  intervalSeconds: number;
}

export interface AssistantDeviceCodePollRequestDto {
  deviceAuthId: string;
  userCode: string;
}

export interface AssistantDeviceCodePollResponseDto {
  status: string;
  message?: string | null;
  settings?: AssistantSettingsDto | null;
}
