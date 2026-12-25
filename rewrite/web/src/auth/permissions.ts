import type { UserDto } from '../api/types';

/**
 * Совместимость с серверным SubjectPrincipal.hasPermission:
 * поддерживает точное совпадение и маски '*', '*:*', '<resource>:*', '*:<action>'.
 */
export function permissionMatches(granted: readonly string[], required: string): boolean {
  if (granted.includes('*:*') || granted.includes('*') || granted.includes(required)) {
    return true;
  }
  const sepIndex = required.indexOf(':');
  if (sepIndex <= 0) {
    return false;
  }
  const resource = required.slice(0, sepIndex);
  const action = required.slice(sepIndex + 1);
  return granted.includes(`${resource}:*`) || granted.includes(`*:${action}`);
}

export function hasPermission(user: UserDto | null, permission: string): boolean {
  if (!user) return false;
  return permissionMatches(user.permissions, permission);
}

export function hasAnyPermission(user: UserDto | null, permissions: readonly string[]): boolean {
  if (!user) return false;
  if (permissions.length === 0) return true;
  return permissions.some((p) => permissionMatches(user.permissions, p));
}

export function canAccessSupplyDemandsTab(permissions: readonly string[]): boolean {
  return [
    'demands:create',
    'demands:read_any',
    'suppliers:read',
    'suppliers:offer',
    'suppliers:order',
  ].some((p) => permissionMatches(permissions, p));
}

export function canAccessSupplyOrdersTab(permissions: readonly string[]): boolean {
  return permissionMatches(permissions, 'suppliers:read');
}

export function canAccessSupplyInvoicesTab(permissions: readonly string[]): boolean {
  return (
    permissionMatches(permissions, 'invoices:read') ||
    permissionMatches(permissions, 'invoices:manage')
  );
}
