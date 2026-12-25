import type { NavDestinationId } from '../preferences/types';
import { permissionMatches } from '../auth/permissions';

export type NavGroup = 'work' | 'resources' | 'system';

export interface NavDestination {
  id: NavDestinationId;
  label: string;
  shortLabel: string;
  path: string;
  group: NavGroup;
  /** Логическое ИЛИ прав. Пустой массив = достаточно активной сессии. */
  anyPermissions: string[];
  showInBottomNav?: boolean;
}

export const NAV_GROUP_LABELS: Record<NavGroup, string> = {
  work: 'Работа',
  resources: 'Ресурсы',
  system: 'Служебное',
};

/**
 * Карта маршрутов и прав по docs/rewrite/08_UI_UX_SPECIFICATION.md.
 */
export const NAV_DESTINATIONS: readonly NavDestination[] = [
  // Группа «Работа»
  {
    id: 'home',
    label: 'Рабочий день',
    shortLabel: 'Главная',
    path: '/home',
    group: 'work',
    anyPermissions: [],
    showInBottomNav: true,
  },
  {
    id: 'tasks',
    label: 'Задачи',
    shortLabel: 'Задачи',
    path: '/tasks',
    group: 'work',
    anyPermissions: [],
    showInBottomNav: true,
  },
  {
    id: 'projects',
    label: 'Проекты',
    shortLabel: 'Проекты',
    path: '/projects',
    group: 'work',
    anyPermissions: [],
    showInBottomNav: true,
  },
  {
    id: 'chat',
    label: 'Чаты',
    shortLabel: 'Чаты',
    path: '/chat',
    group: 'work',
    anyPermissions: [],
    showInBottomNav: true,
  },
  {
    id: 'approvals',
    label: 'Согласования',
    shortLabel: 'Согласования',
    path: '/approvals',
    group: 'work',
    anyPermissions: [],
  },

  // Группа «Ресурсы»
  {
    id: 'wms',
    label: 'Склад (WMS)',
    shortLabel: 'Склад',
    path: '/wms',
    group: 'resources',
    anyPermissions: ['wms:read'],
  },
  {
    id: 'catalog',
    label: 'Каталог номенклатуры',
    shortLabel: 'Каталог',
    path: '/catalog',
    group: 'resources',
    anyPermissions: ['wms:read'],
  },
  {
    id: 'crm',
    label: 'Контрагенты',
    shortLabel: 'CRM',
    path: '/crm',
    group: 'resources',
    anyPermissions: ['suppliers:read'],
  },
  {
    id: 'production',
    label: 'Производство',
    shortLabel: 'Цех',
    path: '/production',
    group: 'resources',
    anyPermissions: ['production:read'],
  },
  {
    id: 'bom',
    label: 'Составы (BOM)',
    shortLabel: 'BOM',
    path: '/bom',
    group: 'resources',
    anyPermissions: ['bom:read_any'],
  },
  {
    id: 'demands',
    label: 'Снабжение',
    shortLabel: 'Снабжение',
    path: '/demands',
    group: 'resources',
    anyPermissions: [
      'demands:create',
      'demands:read_any',
      'suppliers:read',
      'suppliers:offer',
      'suppliers:order',
      'invoices:read',
      'invoices:manage',
    ],
  },
  {
    id: 'documents',
    label: 'Документы',
    shortLabel: 'Документы',
    path: '/documents',
    group: 'resources',
    anyPermissions: [],
  },
  {
    id: 'analytics',
    label: 'Аналитика',
    shortLabel: 'Аналитика',
    path: '/analytics',
    group: 'resources',
    anyPermissions: [],
  },
  {
    id: 'assistant',
    label: 'Помощник',
    shortLabel: 'Помощник',
    path: '/assistant',
    group: 'work',
    anyPermissions: [],
  },

  // Группа «Служебное»
  {
    id: 'notifications',
    label: 'Центр событий',
    shortLabel: 'События',
    path: '/notifications',
    group: 'system',
    anyPermissions: [],
  },
  {
    id: 'profile',
    label: 'Профиль и настройки',
    shortLabel: 'Профиль',
    path: '/profile',
    group: 'system',
    anyPermissions: [],
  },
  {
    id: 'admin',
    label: 'Администрирование',
    shortLabel: 'Админ',
    path: '/admin',
    group: 'system',
    anyPermissions: ['users:read_any', 'departments:read', 'roles:read', 'permissions:read'],
  },
];

export function getDestinationById(id: NavDestinationId): NavDestination | undefined {
  return NAV_DESTINATIONS.find((dest) => dest.id === id);
}

export function canAccessDestination(
  destination: NavDestination,
  permissions: readonly string[],
): boolean {
  if (destination.anyPermissions.length === 0) {
    return true;
  }
  return destination.anyPermissions.some((perm) => permissionMatches(permissions, perm));
}

export function getAccessibleDestinations(permissions: readonly string[]): NavDestination[] {
  return NAV_DESTINATIONS.filter((dest) => canAccessDestination(dest, permissions));
}
