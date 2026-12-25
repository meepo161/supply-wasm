import type { CursorPage, EntityId, IsoDateTimeString, UserDto } from '../../api/types';

export type { CursorPage, UserDto };

export interface DepartmentDto {
  id: EntityId;
  code: string;
  name: string;
  parentId?: EntityId | null;
  headId?: EntityId | null;
  version: EntityId;
}

export interface CreateDepartmentRequest {
  code: string;
  name: string;
  parentId?: EntityId | null;
  headId?: EntityId | null;
}

export interface UpdateDepartmentRequest {
  name: string;
  parentId?: EntityId | null;
  headId?: EntityId | null;
  version: EntityId;
}

export interface PermissionDto {
  id: EntityId;
  roleId: EntityId;
  resource: string;
  action: string;
  scope?: string | null;
  createdAt?: IsoDateTimeString | null;
}

export interface CreatePermissionRequest {
  resource: string;
  action: string;
  scope?: string | null;
}

export interface CreatePermissionWithRoleRequest extends CreatePermissionRequest {
  roleId: EntityId;
}

export interface RoleDto {
  id: EntityId;
  code: string;
  name: string;
  description?: string | null;
  version: EntityId;
  permissions: PermissionDto[];
}

export interface CreateRoleRequest {
  code: string;
  name: string;
  description?: string | null;
  permissions: CreatePermissionRequest[];
}

export interface UpdateRoleRequest {
  code: string;
  name: string;
  description?: string | null;
  permissions: CreatePermissionRequest[];
  version: EntityId;
}

export interface UserOptionDto {
  id: EntityId;
  fullName: string;
}

export interface CreateUserRequest {
  login: string;
  password: string;
  fullName: string;
  email?: string | null;
  departmentId?: EntityId | null;
  roleIds: EntityId[];
}

export interface UpdateUserRequest {
  fullName: string;
  email?: string | null;
  departmentId?: EntityId | null;
  roleIds?: EntityId[];
  version: EntityId;
}

export interface SetUserActiveRequest {
  active: boolean;
  version: EntityId;
}

export interface AdminResetPasswordRequest {
  newPassword: string;
  version: EntityId;
}

export interface AuditLogEntryDto {
  id: EntityId;
  userId?: EntityId | null;
  userLogin?: string | null;
  action: string;
  entityType: string;
  entityId: EntityId;
  payload?: string | null;
  createdAt: IsoDateTimeString;
}
