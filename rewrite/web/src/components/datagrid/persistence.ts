export type GridDensity = 'comfortable' | 'compact';

export interface PersistedGridState {
  schemaVersion: number;
  columnWidths: Record<string, number>;
  columnVisibility: Record<string, boolean>;
  densityOverride?: GridDensity;
}

const GRID_STORAGE_PREFIX = 'erp.v1.table-state';
const CURRENT_SCHEMA_VERSION = 1;
const MIN_COLUMN_WIDTH = 48;
const MAX_COLUMN_WIDTH = 1200;

export function getGridStorageKey(
  userId: string | number | null | undefined,
  tableId: string,
): string {
  const scope =
    userId !== null && userId !== undefined && String(userId).trim() !== ''
      ? String(userId).trim()
      : 'anonymous';
  return `${GRID_STORAGE_PREFIX}.${scope}.${tableId}`;
}

/**
 * Проверка и очистка весов/ширин колонок (U006):
 * повреждённые, отрицательные, нулевые и бесконечные значения игнорируются.
 */
export function sanitizeColumnWidths(raw: unknown): Record<string, number> {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    return {};
  }
  const result: Record<string, number> = {};
  for (const [colId, val] of Object.entries(raw as Record<string, unknown>)) {
    if (typeof val !== 'number' || !Number.isFinite(val) || val <= 0) {
      continue;
    }
    const clamped = Math.min(MAX_COLUMN_WIDTH, Math.max(MIN_COLUMN_WIDTH, Math.round(val)));
    result[colId] = clamped;
  }
  return result;
}

export function sanitizeColumnVisibility(raw: unknown): Record<string, boolean> {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) {
    return {};
  }
  const result: Record<string, boolean> = {};
  for (const [colId, val] of Object.entries(raw as Record<string, unknown>)) {
    if (typeof val === 'boolean') {
      result[colId] = val;
    }
  }
  return result;
}

export function loadGridState(
  userId: string | number | null | undefined,
  tableId: string,
): PersistedGridState {
  const empty: PersistedGridState = {
    schemaVersion: CURRENT_SCHEMA_VERSION,
    columnWidths: {},
    columnVisibility: {},
  };
  if (typeof window === 'undefined' || !window.localStorage) {
    return empty;
  }
  try {
    const rawText = window.localStorage.getItem(getGridStorageKey(userId, tableId));
    if (!rawText) return empty;
    const parsed = JSON.parse(rawText) as Partial<PersistedGridState>;
    if (!parsed || typeof parsed !== 'object') return empty;

    // Несовместимая версия схемы — вернуть безопасное пустое состояние
    if (parsed.schemaVersion !== CURRENT_SCHEMA_VERSION) {
      return empty;
    }

    const densityOverride =
      parsed.densityOverride === 'compact' || parsed.densityOverride === 'comfortable'
        ? parsed.densityOverride
        : undefined;

    return {
      schemaVersion: CURRENT_SCHEMA_VERSION,
      columnWidths: sanitizeColumnWidths(parsed.columnWidths),
      columnVisibility: sanitizeColumnVisibility(parsed.columnVisibility),
      densityOverride,
    };
  } catch {
    return empty;
  }
}

export function saveGridState(
  userId: string | number | null | undefined,
  tableId: string,
  state: PersistedGridState,
): void {
  if (typeof window === 'undefined' || !window.localStorage) {
    return;
  }
  try {
    const payload: PersistedGridState = {
      schemaVersion: CURRENT_SCHEMA_VERSION,
      columnWidths: sanitizeColumnWidths(state.columnWidths),
      columnVisibility: sanitizeColumnVisibility(state.columnVisibility),
      densityOverride: state.densityOverride,
    };
    window.localStorage.setItem(getGridStorageKey(userId, tableId), JSON.stringify(payload));
  } catch {
    // Ignore storage quota errors
  }
}

export function clearGridState(
  userId: string | number | null | undefined,
  tableId: string,
): void {
  if (typeof window === 'undefined' || !window.localStorage) {
    return;
  }
  try {
    window.localStorage.removeItem(getGridStorageKey(userId, tableId));
  } catch {
    // Ignore
  }
}
