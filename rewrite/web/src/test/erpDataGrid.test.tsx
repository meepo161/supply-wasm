import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeProvider } from '@mui/material';
import { createErpTheme } from '../theme/createErpTheme';
import { ErpDataGrid, type ErpGridColumn } from '../components/datagrid/ErpDataGrid';
import { compareGridValues } from '../components/datagrid/sorting';
import { sanitizeColumnWidths } from '../components/datagrid/persistence';

interface SampleRow {
  id: string;
  name: string;
  qty: string;
  startDate: string;
}

const SAMPLE_ROWS: SampleRow[] = [
  { id: '1', name: 'Болт', qty: '10', startDate: '2026-05-01' },
  { id: '2', name: 'Гайка', qty: '2,5', startDate: '' },
  { id: '3', name: 'Шайба', qty: '2', startDate: '2026-03-10' },
];

const COLUMNS: ErpGridColumn<SampleRow>[] = [
  {
    id: 'name',
    header: 'Наименование',
    sortKind: 'text',
    sortValue: (r) => r.name,
    renderCell: (r) => r.name,
  },
  {
    id: 'qty',
    header: 'Кол-во',
    sortKind: 'number',
    sortValue: (r) => r.qty,
    renderCell: (r) => r.qty,
  },
  {
    id: 'startDate',
    header: 'Дата старта',
    sortKind: 'date',
    sortValue: (r) => r.startDate,
    renderCell: (r) => r.startDate || '—',
  },
];

describe('U006: ErpDataGrid сортировка и сохранение ширин', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('сортирует числа "10", "2,5", "2" как 2, 2.5, 10', () => {
    const values = ['10', '2,5', '2'];
    const asc = [...values].sort((a, b) => compareGridValues(a, b, 'number', false));
    expect(asc).toEqual(['2', '2,5', '10']);

    const desc = [...values].sort((a, b) => compareGridValues(a, b, 'number', true));
    expect(desc).toEqual(['10', '2,5', '2']);
  });

  it('отправляет пустой sortKey в конец в обоих направлениях', () => {
    const asc = [...SAMPLE_ROWS].sort((a, b) =>
      compareGridValues(a.startDate, b.startDate, 'date', false, a.id, b.id),
    );
    expect(asc.map((r) => r.id)).toEqual(['3', '1', '2']);

    const desc = [...SAMPLE_ROWS].sort((a, b) =>
      compareGridValues(a.startDate, b.startDate, 'date', true, a.id, b.id),
    );
    expect(desc.map((r) => r.id)).toEqual(['1', '3', '2']);
  });

  it('игнорирует повреждённые, отрицательные и бесконечные веса колонок', () => {
    const cleaned = sanitizeColumnWidths({
      valid: 180,
      neg: -50,
      zero: 0,
      inf: Number.POSITIVE_INFINITY,
      nan: Number.NaN,
      str: '200',
    });
    expect(cleaned).toEqual({ valid: 180 });
  });

  it('после сортировки открывает именно выбранный ID строки', async () => {
    const user = userEvent.setup();
    const onRowOpen = vi.fn();

    render(
      <ThemeProvider theme={createErpTheme('light')}>
        <ErpDataGrid
          tableId="test-grid"
          userId="1"
          rows={SAMPLE_ROWS}
          columns={COLUMNS}
          onRowOpen={onRowOpen}
        />
      </ThemeProvider>,
    );

    // Сортировка по «Кол-во» по возрастанию: 2 (id=3), 2,5 (id=2), 10 (id=1)
    await user.click(screen.getByRole('button', { name: 'Кол-во' }));

    const rows = screen.getAllByRole('row').slice(1);
    expect(rows[0]).toHaveAttribute('data-row-id', '3');
    expect(rows[1]).toHaveAttribute('data-row-id', '2');
    expect(rows[2]).toHaveAttribute('data-row-id', '1');

    await user.click(within(rows[0]).getByText('Шайба'));
    expect(onRowOpen).toHaveBeenCalledWith(SAMPLE_ROWS[2]);
  });
});
