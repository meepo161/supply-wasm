export type SortKind = 'text' | 'number' | 'date';

export function parseNumericSortKey(value: unknown): number | null {
  if (value === null || value === undefined) return null;
  if (typeof value === 'number') {
    return Number.isFinite(value) ? value : null;
  }
  const str = String(value).trim();
  if (str === '' || str === '—' || str === '-') return null;
  // Поддержка пробелов-разделителей разрядов и десятичной запятой ("2,5" -> 2.5)
  const normalized = str.replace(/\s+/g, '').replace(',', '.');
  const num = Number(normalized);
  return Number.isFinite(num) ? num : null;
}

export function isEmptySortValue(value: unknown): boolean {
  if (value === null || value === undefined) return true;
  if (typeof value === 'string') {
    const trimmed = value.trim();
    return trimmed === '' || trimmed === '—';
  }
  return false;
}

/**
 * Единый компаратор для ErpDataGrid (U006):
 * - Пустые значения (в т.ч. пустой sortKey) всегда отправляются в конец списка в обоих направлениях.
 * - Числа "10", "2,5", "2" сортируются как 2, 2.5, 10.
 * - Вторичный ключ — стабильный строковый ID.
 */
export function compareGridValues(
  aValue: unknown,
  bValue: unknown,
  kind: SortKind,
  desc: boolean,
  aId?: string,
  bId?: string,
): number {
  const aEmpty = isEmptySortValue(aValue);
  const bEmpty = isEmptySortValue(bValue);

  if (aEmpty && bEmpty) {
    return compareTieBreaker(aId, bId);
  }
  // Пустые значения всегда последние в обоих направлениях
  if (aEmpty) return 1;
  if (bEmpty) return -1;

  let cmp = 0;
  if (kind === 'number') {
    const aNum = parseNumericSortKey(aValue);
    const bNum = parseNumericSortKey(bValue);
    if (aNum === null && bNum === null) {
      cmp = 0;
    } else if (aNum === null) {
      return 1;
    } else if (bNum === null) {
      return -1;
    } else {
      cmp = aNum - bNum;
    }
  } else if (kind === 'date') {
    const aStr = String(aValue).trim();
    const bStr = String(bValue).trim();
    cmp = aStr.localeCompare(bStr, 'ru');
  } else {
    cmp = String(aValue).localeCompare(String(bValue), 'ru', { sensitivity: 'base' });
  }

  if (cmp === 0) {
    return compareTieBreaker(aId, bId);
  }
  return desc ? -cmp : cmp;
}

function compareTieBreaker(aId?: string, bId?: string): number {
  if (!aId && !bId) return 0;
  if (!aId) return 1;
  if (!bId) return -1;
  return aId.localeCompare(bId, undefined, { numeric: true });
}
