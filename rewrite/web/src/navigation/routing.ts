import {
  canAccessDestination,
  getDestinationById,
  NAV_DESTINATIONS,
} from './destinations';
import type { NavDestinationId, StartRouteId } from '../preferences/types';

export interface ParsedAppRoute {
  destinationId: NavDestinationId;
  /** Положительный ID карточки (например, #/wms/nomenclature/5 -> "5") */
  entityId?: string;
  /** Тип под-карточки, если указан */
  subResource?: string;
  /** Был ли сделан редирект со старого маршрута или сбрасывался невалидный ID */
  redirectedFrom?: string;
}

/**
 * Проверяет, что идентификатор является строго положительным целым числом.
 * По U002: для 0 и нечислового ID карточка не открывается, остаётся раздел.
 */
export function parsePositiveId(raw: string | undefined | null): string | undefined {
  if (!raw) return undefined;
  const trimmed = raw.trim();
  if (!/^[1-9]\d*$/.test(trimmed)) {
    return undefined;
  }
  return trimmed;
}

/**
 * Разрешение стартового маршрута с учётом прав пользователя.
 */
export function resolveStartRoute(
  preferred: StartRouteId | undefined,
  permissions: readonly string[],
): NavDestinationId {
  if (preferred) {
    const dest = getDestinationById(preferred);
    if (dest && canAccessDestination(dest, permissions)) {
      return dest.id;
    }
  }
  return 'home';
}

/**
 * Парсинг пути после #/ по правилам U002 (docs/rewrite/08_UI_UX_SPECIFICATION.md):
 * - Старые #/suppliers и #/purchase-orders ведут в demands.
 * - #/wms/nomenclature/:id -> положительный ID восстанавливает карточку; 0 или нечисловой -> остаётся склад.
 * - Неизвестный адрес или отозванное право -> разрешённый старт без запроса закрытой карточки.
 */
export function parseAppRoute(
  pathname: string,
  permissions: readonly string[],
  fallbackStart: StartRouteId = 'home',
): ParsedAppRoute {
  const cleaned = pathname.replace(/^#/, '').split('?')[0];
  const segments = cleaned.split('/').filter(Boolean);

  if (segments.length === 0) {
    return { destinationId: resolveStartRoute(fallbackStart, permissions) };
  }

  const head = segments[0].toLowerCase();

  // Совместимость со старыми маршрутами
  if (head === 'suppliers' || head === 'purchase-orders') {
    const demandsDest = getDestinationById('demands');
    if (demandsDest && canAccessDestination(demandsDest, permissions)) {
      return { destinationId: 'demands', redirectedFrom: pathname };
    }
    return { destinationId: resolveStartRoute(fallbackStart, permissions), redirectedFrom: pathname };
  }

  const matched = NAV_DESTINATIONS.find((dest) => dest.id === head);
  if (!matched || !canAccessDestination(matched, permissions)) {
    return {
      destinationId: resolveStartRoute(fallbackStart, permissions),
      redirectedFrom: pathname,
    };
  }

  // Особая ветка #/wms/nomenclature/:id (U002)
  if (matched.id === 'wms' && segments[1]?.toLowerCase() === 'nomenclature') {
    const validId = parsePositiveId(segments[2]);
    if (validId) {
      return {
        destinationId: 'wms',
        subResource: 'nomenclature',
        entityId: validId,
      };
    }
    return {
      destinationId: 'wms',
      redirectedFrom: segments[2] ? pathname : undefined,
    };
  }

  // Общий случай #/<destination>/:id
  if (segments.length >= 2) {
    const validId = parsePositiveId(segments[1]);
    if (validId) {
      return {
        destinationId: matched.id,
        entityId: validId,
      };
    }
  }

  return { destinationId: matched.id };
}
