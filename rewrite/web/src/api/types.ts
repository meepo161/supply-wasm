/**
 * Нормативные типы API v1 по docs/rewrite/09_API_SPECIFICATION.md.
 * Идентификаторы bigint и точные количества передаются десятичными строками
 * без локального форматирования. Календарные даты — YYYY-MM-DD, моменты — UTC с Z.
 */

export type EntityId = string;
export type DecimalString = string;
export type IsoDateString = string;
export type IsoDateTimeString = string;

export interface ApiSuccessEnvelope<T> {
  success: true;
  data: T;
}

export interface ApiErrorBody {
  code: string;
  message: string;
  details?: Record<string, unknown>;
}

export interface ApiErrorEnvelope {
  success: false;
  error: ApiErrorBody;
  traceId?: string;
}

export type ApiEnvelope<T> = ApiSuccessEnvelope<T> | ApiErrorEnvelope;

export interface CursorPage<T> {
  items: T[];
  nextCursor: string | null;
}

export interface ListQueryParams {
  limit?: number;
  cursor?: string | null;
  sort?: string;
  [key: string]: string | number | boolean | null | undefined;
}

export interface UserDto {
  id: EntityId | number;
  login: string;
  fullName: string;
  email?: string | null;
  departmentId?: EntityId | number | null;
  active: boolean;
  createdAt?: IsoDateTimeString | null;
  version: EntityId | number;
  permissions: string[];
  roleIds: Array<EntityId | number>;
}

export interface BootstrapStatusDto {
  required: boolean;
}

export interface BootstrapRequest {
  login: string;
  password: string;
  fullName: string;
}

export interface LoginRequest {
  login: string;
  password: string;
  rememberMe: boolean;
}

export interface LoginResponse {
  user: UserDto;
  csrfToken?: string | null;
}

export interface MeResponse {
  user: UserDto;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}
