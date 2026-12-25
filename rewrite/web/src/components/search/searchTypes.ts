import { permissionMatches } from '../../auth/permissions';

export type SearchResultKind =
  | 'TASK'
  | 'MESSAGE'
  | 'PROJECT'
  | 'DOCUMENT'
  | 'NOMENCLATURE'
  | 'PURCHASE_ORDER'
  | 'DEMAND'
  | 'USER'
  | 'SUPPLIER'
  | 'RECEIPT'
  | 'PRODUCTION_ORDER';

export interface SearchResultItem {
  id: string;
  kind: SearchResultKind;
  title: string;
  subtitle?: string;
  /** Для MESSAGE: родительская задача; при отсутствии открывается по id */
  parentId?: string;
}

export const SEARCH_KIND_LABELS: Record<SearchResultKind, string> = {
  TASK: 'Задача',
  MESSAGE: 'Сообщение',
  PROJECT: 'Проект',
  DOCUMENT: 'Документ',
  NOMENCLATURE: 'Номенклатура',
  PURCHASE_ORDER: 'Заказ',
  DEMAND: 'Потребность',
  USER: 'Пользователь',
  SUPPLIER: 'Поставщик',
  RECEIPT: 'Приёмка',
  PRODUCTION_ORDER: 'Производство',
};

/**
 * Проверка доступности результата глобального поиска по правам (U004):
 * - USER доступен при users:read_any
 * - NOMENCLATURE и RECEIPT доступны при wms:read
 * - PRODUCTION_ORDER доступен при production:read
 */
export function isSearchResultAccessible(
  kind: SearchResultKind,
  permissions: readonly string[],
): boolean {
  switch (kind) {
    case 'USER':
      return permissionMatches(permissions, 'users:read_any');
    case 'NOMENCLATURE':
    case 'RECEIPT':
      return permissionMatches(permissions, 'wms:read');
    case 'PRODUCTION_ORDER':
      return permissionMatches(permissions, 'production:read');
    case 'DEMAND':
    case 'PURCHASE_ORDER':
    case 'SUPPLIER':
      return [
        'demands:create',
        'demands:read_any',
        'suppliers:read',
        'suppliers:offer',
        'suppliers:order',
        'invoices:read',
        'invoices:manage',
      ].some((p) => permissionMatches(permissions, p));
    default:
      return true;
  }
}

export function resolveSearchTargetPath(item: SearchResultItem): string {
  switch (item.kind) {
    case 'TASK':
      return `/tasks/${item.id}`;
    case 'MESSAGE':
      return `/tasks/${item.parentId ?? item.id}`;
    case 'PROJECT':
      return `/projects/${item.id}`;
    case 'DOCUMENT':
      return `/documents/${item.id}`;
    case 'NOMENCLATURE':
      return `/wms/nomenclature/${item.id}`;
    case 'RECEIPT':
      return `/wms`;
    case 'PURCHASE_ORDER':
    case 'DEMAND':
    case 'SUPPLIER':
      return `/demands`;
    case 'USER':
      return `/admin`;
    case 'PRODUCTION_ORDER':
      return `/production/${item.id}`;
    default:
      return '/home';
  }
}
