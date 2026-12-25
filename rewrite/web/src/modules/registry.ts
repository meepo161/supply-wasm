import type { NavDestinationId } from '../preferences/types';
import { permissionMatches } from '../auth/permissions';
import type { UiModuleDefinition } from './types';

const moduleMap = new Map<string, UiModuleDefinition>();

/**
 * Регистрирует UI-модуль в реестре оболочки.
 * Повторная регистрация с тем же id заменяет предыдущее описание
 * (удобно для постепенной замены заглушек реальными экранами и для тестов).
 */
export function registerUiModule(definition: UiModuleDefinition): void {
  moduleMap.set(definition.id, definition);
}

/**
 * Пакетная регистрация нескольких UI-модулей.
 */
export function registerUiModules(definitions: readonly UiModuleDefinition[]): void {
  for (const def of definitions) {
    registerUiModule(def);
  }
}

export function getUiModuleById(id: NavDestinationId | string): UiModuleDefinition | undefined {
  return moduleMap.get(id);
}

export function getRegisteredUiModules(): UiModuleDefinition[] {
  return Array.from(moduleMap.values()).sort(
    (a, b) => (a.order ?? 100) - (b.order ?? 100),
  );
}

export function getAccessibleUiModules(permissions: readonly string[]): UiModuleDefinition[] {
  return getRegisteredUiModules().filter((mod) =>
    mod.anyPermissions.length === 0
      ? true
      : mod.anyPermissions.some((perm) => permissionMatches(permissions, perm)),
  );
}

export function clearUiModuleRegistry(): void {
  moduleMap.clear();
}
