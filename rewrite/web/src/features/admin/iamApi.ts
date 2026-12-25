import { apiClient } from '../../api/client';
import type {
  AdminResetPasswordRequest,
  AuditLogEntryDto,
  CreateDepartmentRequest,
  CreatePermissionWithRoleRequest,
  CreateRoleRequest,
  CreateUserRequest,
  CursorPage,
  DepartmentDto,
  PermissionDto,
  RoleDto,
  SetUserActiveRequest,
  UpdateDepartmentRequest,
  UpdateRoleRequest,
  UpdateUserRequest,
  UserDto,
  UserOptionDto,
} from './types';

export const iamApi = {
  // Users
  listUsers(params: { cursor?: string | null; limit?: number; search?: string; active?: boolean } = {}): Promise<CursorPage<UserDto>> {
    return apiClient.getList<UserDto>('/users', params);
  },
  listUserOptions(): Promise<UserOptionDto[]> {
    return apiClient.get<UserOptionDto[]>('/users/options');
  },
  createUser(body: CreateUserRequest): Promise<UserDto> {
    return apiClient.post<UserDto>('/users', body);
  },
  updateUser(id: string, body: UpdateUserRequest): Promise<UserDto> {
    return apiClient.put<UserDto>(`/users/${id}`, body);
  },
  setUserActive(id: string, body: SetUserActiveRequest): Promise<UserDto> {
    return apiClient.put<UserDto>(`/users/${id}/active`, body);
  },
  resetUserPassword(id: string, body: AdminResetPasswordRequest): Promise<UserDto> {
    return apiClient.post<UserDto>(`/users/${id}/reset-password`, body);
  },

  // Departments
  listDepartments(params: { cursor?: string | null; limit?: number } = {}): Promise<CursorPage<DepartmentDto>> {
    return apiClient.getList<DepartmentDto>('/departments', params);
  },
  createDepartment(body: CreateDepartmentRequest): Promise<DepartmentDto> {
    return apiClient.post<DepartmentDto>('/departments', body);
  },
  updateDepartment(id: string, body: UpdateDepartmentRequest): Promise<DepartmentDto> {
    return apiClient.put<DepartmentDto>(`/departments/${id}`, body);
  },

  // Roles
  listRoles(params: { cursor?: string | null; limit?: number } = {}): Promise<CursorPage<RoleDto>> {
    return apiClient.getList<RoleDto>('/roles', params);
  },
  createRole(body: CreateRoleRequest): Promise<RoleDto> {
    return apiClient.post<RoleDto>('/roles', body);
  },
  updateRole(id: string, body: UpdateRoleRequest): Promise<RoleDto> {
    return apiClient.put<RoleDto>(`/roles/${id}`, body);
  },
  deleteRole(id: string): Promise<void> {
    return apiClient.delete<void>(`/roles/${id}`);
  },

  // Permissions
  listPermissions(params: { roleId?: string; cursor?: string | null; limit?: number } = {}): Promise<CursorPage<PermissionDto>> {
    return apiClient.getList<PermissionDto>('/permissions', params);
  },
  createPermission(body: CreatePermissionWithRoleRequest): Promise<PermissionDto> {
    return apiClient.post<PermissionDto>('/permissions', body);
  },
  deletePermission(id: string): Promise<void> {
    return apiClient.delete<void>(`/permissions/${id}`);
  },

  // Audit
  listAudit(params: {
    entityType?: string;
    action?: string;
    userId?: string;
    cursor?: string | null;
    limit?: number;
  } = {}): Promise<CursorPage<AuditLogEntryDto>> {
    return apiClient.getList<AuditLogEntryDto>('/audit', params);
  },
};
