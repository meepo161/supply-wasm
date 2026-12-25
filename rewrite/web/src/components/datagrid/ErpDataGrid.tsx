import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import {
  flexRender,
  getCoreRowModel,
  useReactTable,
  type ColumnDef,
  type ColumnSizingState,
  type SortingState,
  type VisibilityState,
} from '@tanstack/react-table';
import { useVirtualizer } from '@tanstack/react-virtual';
import {
  Box,
  Button,
  Checkbox,
  FormControl,
  IconButton,
  InputAdornment,
  Menu,
  MenuItem,
  Pagination,
  Paper,
  Select,
  Stack,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import SearchIcon from '@mui/icons-material/Search';
import ViewColumnOutlinedIcon from '@mui/icons-material/ViewColumnOutlined';
import DensitySmallOutlinedIcon from '@mui/icons-material/DensitySmallOutlined';
import DensityMediumOutlinedIcon from '@mui/icons-material/DensityMediumOutlined';
import RestartAltOutlinedIcon from '@mui/icons-material/RestartAltOutlined';
import ArrowUpwardIcon from '@mui/icons-material/ArrowUpward';
import ArrowDownwardIcon from '@mui/icons-material/ArrowDownward';
import { StateBanner } from '../common/StateBanner';
import {
  clearGridState,
  loadGridState,
  saveGridState,
  type GridDensity,
} from './persistence';
import { compareGridValues, type SortKind } from './sorting';

export interface ErpGridColumn<T extends { id: string }> {
  id: string;
  header: string;
  width?: number;
  minWidth?: number;
  align?: 'left' | 'right' | 'center';
  sortKind?: SortKind;
  sortable?: boolean;
  /** Значение для сортировки и поиска; если пусто, строка идёт последней при сортировке */
  sortValue?: (row: T) => unknown;
  searchValue?: (row: T) => string;
  renderCell: (row: T) => ReactNode;
}

export interface ErpDataGridProps<T extends { id: string }> {
  tableId: string;
  userId?: string | number | null;
  rows: readonly T[];
  columns: readonly ErpGridColumn<T>[];
  /** Плотность профиля (U005 -> U006). Индивидуальный выбор таблицы имеет приоритет. */
  profileCompactTables?: boolean;
  loading?: boolean;
  error?: string | null;
  errorTraceId?: string;
  onRetry?: () => void;
  /** Открытие выбранной записи (клик / Enter / кнопка контекстного действия) */
  onRowOpen?: (row: T) => void;
  /** Действие при долгом нажатии / контекстном действии (доступно и с клавиатуры) */
  onRowAction?: (row: T) => void;
  rowActionLabel?: string;
  selectedId?: string | null;
  onSelectId?: (id: string | null) => void;
  /** Начальный размер страницы; 0 = режим «Все» с виртуализацией */
  defaultPageSize?: number;
  searchPlaceholder?: string;
  emptyTitle?: string;
  emptyDescription?: string;
  /** Максимальная высота области прокрутки для виртуализации */
  maxHeight?: number;
  toolbarExtra?: ReactNode;
}

const PAGE_SIZE_OPTIONS = [10, 25, 50, 0] as const;

export function ErpDataGrid<T extends { id: string }>({
  tableId,
  userId,
  rows,
  columns,
  profileCompactTables = false,
  loading = false,
  error = null,
  errorTraceId,
  onRetry,
  onRowOpen,
  onRowAction,
  rowActionLabel = 'Открыть действия',
  selectedId,
  onSelectId,
  defaultPageSize = 25,
  searchPlaceholder = 'Поиск по таблице…',
  emptyTitle,
  emptyDescription,
  maxHeight = 460,
  toolbarExtra,
}: ErpDataGridProps<T>) {
  const initialPersisted = useMemo(() => loadGridState(userId, tableId), [userId, tableId]);

  const [searchQuery, setSearchQuery] = useState('');
  const [sorting, setSorting] = useState<SortingState>([]);
  const [columnVisibility, setColumnVisibility] = useState<VisibilityState>(
    initialPersisted.columnVisibility,
  );
  const [columnSizing, setColumnSizing] = useState<ColumnSizingState>(
    initialPersisted.columnWidths,
  );
  const [densityOverride, setDensityOverride] = useState<GridDensity | undefined>(
    initialPersisted.densityOverride,
  );
  const [pageSize, setPageSize] = useState<number>(defaultPageSize);
  const [page, setPage] = useState<number>(1);
  const [columnsAnchorEl, setColumnsAnchorEl] = useState<HTMLElement | null>(null);
  const longPressTimerRef = useRef<number | null>(null);

  // Перезагрузка сохранённого состояния при смене пользователя или идентификатора таблицы
  useEffect(() => {
    const next = loadGridState(userId, tableId);
    setColumnVisibility(next.columnVisibility);
    setColumnSizing(next.columnWidths);
    setDensityOverride(next.densityOverride);
    setPage(1);
  }, [userId, tableId]);

  // Сохранение ширин, видимости и плотности
  useEffect(() => {
    saveGridState(userId, tableId, {
      schemaVersion: 1,
      columnWidths: columnSizing,
      columnVisibility,
      densityOverride,
    });
  }, [userId, tableId, columnSizing, columnVisibility, densityOverride]);

  const effectiveDensity: GridDensity =
    densityOverride ?? (profileCompactTables ? 'compact' : 'comfortable');

  const rowHeight = effectiveDensity === 'compact' ? 34 : 44;

  // Фильтрация по поисковой строке (сброс на 1-ю страницу)
  const filteredRows = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return rows;
    return rows.filter((row) =>
      columns.some((col) => {
        if (col.searchValue) {
          return col.searchValue(row).toLowerCase().includes(q);
        }
        if (col.sortValue) {
          const val = col.sortValue(row);
          return val !== null && val !== undefined && String(val).toLowerCase().includes(q);
        }
        return false;
      }),
    );
  }, [rows, columns, searchQuery]);

  // Типизированная сортировка с пустыми значениями в конце и вторичным ключом id
  const sortedRows = useMemo(() => {
    if (sorting.length === 0) return [...filteredRows];
    const activeSort = sorting[0];
    const colDef = columns.find((c) => c.id === activeSort.id);
    if (!colDef || !colDef.sortValue) return [...filteredRows];
    const kind: SortKind = colDef.sortKind ?? 'text';
    const copy = [...filteredRows];
    copy.sort((a, b) =>
      compareGridValues(
        colDef.sortValue!(a),
        colDef.sortValue!(b),
        kind,
        activeSort.desc,
        a.id,
        b.id,
      ),
    );
    return copy;
  }, [filteredRows, sorting, columns]);

  // Сброс страницы при смене поиска или сортировки
  useEffect(() => {
    setPage(1);
  }, [searchQuery, sorting, pageSize]);

  const pageCount = pageSize === 0 ? 1 : Math.max(1, Math.ceil(sortedRows.length / pageSize));
  const safePage = Math.min(page, pageCount);

  const visibleRows = useMemo(() => {
    if (pageSize === 0) return sortedRows;
    const start = (safePage - 1) * pageSize;
    return sortedRows.slice(start, start + pageSize);
  }, [sortedRows, pageSize, safePage]);

  const tableColumns = useMemo<ColumnDef<T>[]>(
    () =>
      columns.map((col) => ({
        id: col.id,
        header: col.header,
        size: col.width ?? 160,
        minSize: col.minWidth ?? 64,
        accessorFn: col.sortValue,
        enableSorting: col.sortable !== false && Boolean(col.sortValue),
        cell: (ctx) => col.renderCell(ctx.row.original),
      })),
    [columns],
  );

  const table = useReactTable({
    data: visibleRows,
    columns: tableColumns,
    state: {
      sorting,
      columnVisibility,
      columnSizing,
    },
    getRowId: (row) => row.id,
    onSortingChange: setSorting,
    onColumnVisibilityChange: setColumnVisibility,
    onColumnSizingChange: setColumnSizing,
    columnResizeMode: 'onChange',
    manualSorting: true,
    getCoreRowModel: getCoreRowModel(),
  });

  const tableRows = table.getRowModel().rows;
  const scrollContainerRef = useRef<HTMLDivElement | null>(null);

  const rowVirtualizer = useVirtualizer({
    count: tableRows.length,
    getScrollElement: () => scrollContainerRef.current,
    estimateSize: () => rowHeight,
    overscan: 8,
  });

  const virtualItems = rowVirtualizer.getVirtualItems();
  const useVirtual = pageSize === 0 && tableRows.length > 40;

  const handleSortCycle = useCallback((colId: string) => {
    setSorting((prev) => {
      const current = prev.find((s) => s.id === colId);
      if (!current) return [{ id: colId, desc: false }];
      if (!current.desc) return [{ id: colId, desc: true }];
      return [];
    });
  }, []);

  const handleToggleDensity = useCallback(() => {
    setDensityOverride((prev) => {
      const current = prev ?? (profileCompactTables ? 'compact' : 'comfortable');
      return current === 'compact' ? 'comfortable' : 'compact';
    });
  }, [profileCompactTables]);

  const handleResetLayout = useCallback(() => {
    clearGridState(userId, tableId);
    setColumnSizing({});
    setColumnVisibility({});
    setDensityOverride(undefined);
    setSorting([]);
    setSearchQuery('');
    setPage(1);
  }, [userId, tableId]);

  const clearLongPress = useCallback(() => {
    if (longPressTimerRef.current !== null) {
      window.clearTimeout(longPressTimerRef.current);
      longPressTimerRef.current = null;
    }
  }, []);

  const startLongPress = useCallback(
    (row: T) => {
      if (!onRowAction) return;
      clearLongPress();
      longPressTimerRef.current = window.setTimeout(() => {
        onRowAction(row);
      }, 550);
    },
    [onRowAction, clearLongPress],
  );

  useEffect(() => () => clearLongPress(), [clearLongPress]);

  const totalWidth = table.getTotalSize();

  return (
    <Paper variant="outlined" sx={{ overflow: 'hidden' }}>
      {/* Панель инструментов таблицы */}
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        alignItems={{ xs: 'stretch', sm: 'center' }}
        justifyContent="space-between"
        sx={{
          px: 3,
          py: 2,
          borderBottom: '1px solid',
          borderColor: 'divider',
          backgroundColor: 'background.paper',
        }}
      >
        <TextField
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder={searchPlaceholder}
          size="small"
          sx={{ minWidth: { sm: 240 }, maxWidth: { sm: 360 } }}
          slotProps={{
            input: {
              startAdornment: (
                <InputAdornment position="start">
                  <SearchIcon fontSize="small" color="action" />
                </InputAdornment>
              ),
            },
          }}
        />

        <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap">
          {toolbarExtra}

          <Tooltip
            title={
              effectiveDensity === 'compact'
                ? 'Плотность: компактная (нажмите для обычной)'
                : 'Плотность: обычная (нажмите для компактной)'
            }
          >
            <IconButton
              size="small"
              onClick={handleToggleDensity}
              aria-label="Переключить плотность таблицы"
            >
              {effectiveDensity === 'compact' ? (
                <DensitySmallOutlinedIcon fontSize="small" />
              ) : (
                <DensityMediumOutlinedIcon fontSize="small" />
              )}
            </IconButton>
          </Tooltip>

          <Tooltip title="Показ колонок">
            <IconButton
              size="small"
              onClick={(e) => setColumnsAnchorEl(e.currentTarget)}
              aria-label="Настроить колонки"
            >
              <ViewColumnOutlinedIcon fontSize="small" />
            </IconButton>
          </Tooltip>

          <Tooltip title="Сбросить настройки таблицы">
            <IconButton
              size="small"
              onClick={handleResetLayout}
              aria-label="Сбросить настройки таблицы"
            >
              <RestartAltOutlinedIcon fontSize="small" />
            </IconButton>
          </Tooltip>
        </Stack>
      </Stack>

      <Menu
        anchorEl={columnsAnchorEl}
        open={Boolean(columnsAnchorEl)}
        onClose={() => setColumnsAnchorEl(null)}
      >
        {table.getAllLeafColumns().map((column) => (
          <MenuItem
            key={column.id}
            dense
            onClick={() => column.toggleVisibility(!column.getIsVisible())}
          >
            <Checkbox size="small" checked={column.getIsVisible()} sx={{ p: 0, mr: 2 }} />
            <Typography variant="body2">
              {typeof column.columnDef.header === 'string' ? column.columnDef.header : column.id}
            </Typography>
          </MenuItem>
        ))}
      </Menu>

      {/* Состояния */}
      {loading ? (
        <StateBanner kind="loading" />
      ) : error ? (
        <Box sx={{ p: 4 }}>
          <StateBanner kind="error" description={error} traceId={errorTraceId} onRetry={onRetry} />
        </Box>
      ) : rows.length === 0 ? (
        <Box sx={{ p: 4 }}>
          <StateBanner kind="empty" title={emptyTitle} description={emptyDescription} />
        </Box>
      ) : sortedRows.length === 0 ? (
        <Box sx={{ p: 4 }}>
          <StateBanner
            kind="no-matches"
            onRetry={() => setSearchQuery('')}
            retryLabel="Сбросить поиск"
          />
        </Box>
      ) : (
        <Box
          ref={scrollContainerRef}
          sx={{
            overflowX: 'auto',
            overflowY: 'auto',
            maxHeight: pageSize === 0 ? maxHeight : undefined,
          }}
        >
          <Box
            component="table"
            role="grid"
            sx={{
              width: '100%',
              minWidth: totalWidth,
              borderCollapse: 'collapse',
              tableLayout: 'fixed',
            }}
          >
            <Box
              component="thead"
              sx={{
                position: 'sticky',
                top: 0,
                zIndex: 1,
                backgroundColor: (theme) =>
                  theme.palette.mode === 'dark' ? '#1A222D' : '#F3F6FA',
              }}
            >
              {table.getHeaderGroups().map((headerGroup) => (
                <Box component="tr" key={headerGroup.id}>
                  {headerGroup.headers.map((header) => {
                    const colDef = columns.find((c) => c.id === header.id);
                    const sortedState = header.column.getIsSorted();
                    const canSort = header.column.getCanSort();
                    return (
                      <Box
                        component="th"
                        key={header.id}
                        scope="col"
                        aria-sort={
                          sortedState === 'asc'
                            ? 'ascending'
                            : sortedState === 'desc'
                              ? 'descending'
                              : 'none'
                        }
                        sx={{
                          width: header.getSize(),
                          position: 'relative',
                          textAlign: colDef?.align ?? 'left',
                          px: effectiveDensity === 'compact' ? 2 : 3,
                          py: effectiveDensity === 'compact' ? 1.5 : 2,
                          borderBottom: '1px solid',
                          borderColor: 'divider',
                          fontSize: '0.78rem',
                          fontWeight: 600,
                          color: 'text.secondary',
                          userSelect: 'none',
                          whiteSpace: 'nowrap',
                        }}
                      >
                        {canSort ? (
                          <Button
                            size="small"
                            color="inherit"
                            onClick={() => handleSortCycle(header.id)}
                            sx={{
                              p: 0,
                              minHeight: 'auto',
                              fontWeight: 600,
                              fontSize: 'inherit',
                              justifyContent:
                                colDef?.align === 'right' ? 'flex-end' : 'flex-start',
                            }}
                            endIcon={
                              sortedState === 'asc' ? (
                                <ArrowUpwardIcon sx={{ fontSize: 14 }} />
                              ) : sortedState === 'desc' ? (
                                <ArrowDownwardIcon sx={{ fontSize: 14 }} />
                              ) : undefined
                            }
                          >
                            {flexRender(header.column.columnDef.header, header.getContext())}
                          </Button>
                        ) : (
                          flexRender(header.column.columnDef.header, header.getContext())
                        )}

                        {/* Ручка изменения ширины колонки */}
                        <Box
                          role="separator"
                          aria-orientation="vertical"
                          aria-label={`Изменить ширину колонки ${colDef?.header ?? header.id}`}
                          onMouseDown={header.getResizeHandler()}
                          onTouchStart={header.getResizeHandler()}
                          sx={{
                            position: 'absolute',
                            top: 0,
                            right: 0,
                            width: 6,
                            height: '100%',
                            cursor: 'col-resize',
                            touchAction: 'none',
                            '&:hover': {
                              backgroundColor: 'primary.main',
                              opacity: 0.35,
                            },
                          }}
                        />
                      </Box>
                    );
                  })}
                </Box>
              ))}
            </Box>

            <Box component="tbody">
              {useVirtual ? (
                <>
                  {virtualItems.length > 0 && virtualItems[0].start > 0 && (
                    <Box component="tr" sx={{ height: virtualItems[0].start }} aria-hidden="true">
                      <Box component="td" colSpan={table.getVisibleLeafColumns().length} />
                    </Box>
                  )}
                  {virtualItems.map((vRow) => {
                    const row = tableRows[vRow.index];
                    const isSelected = selectedId !== undefined && selectedId === row.original.id;
                    return (
                      <Box
                        component="tr"
                        key={row.id}
                        data-row-id={row.original.id}
                        tabIndex={0}
                        aria-selected={isSelected}
                        onClick={() => {
                          onSelectId?.(row.original.id);
                          onRowOpen?.(row.original);
                        }}
                        onKeyDown={(e) => {
                          if (e.key === 'Enter') {
                            e.preventDefault();
                            onSelectId?.(row.original.id);
                            onRowOpen?.(row.original);
                          } else if (e.key === 'ContextMenu' || (e.shiftKey && e.key === 'F10')) {
                            if (onRowAction) {
                              e.preventDefault();
                              onRowAction(row.original);
                            }
                          }
                        }}
                        onPointerDown={() => startLongPress(row.original)}
                        onPointerUp={clearLongPress}
                        onPointerLeave={clearLongPress}
                        sx={{
                          height: rowHeight,
                          cursor: onRowOpen ? 'pointer' : 'default',
                          backgroundColor: isSelected ? 'action.selected' : 'transparent',
                          '&:hover': { backgroundColor: 'action.hover' },
                        }}
                      >
                        {row.getVisibleCells().map((cell) => {
                          const colDef = columns.find((c) => c.id === cell.column.id);
                          return (
                            <Box
                              component="td"
                              key={cell.id}
                              sx={{
                                px: effectiveDensity === 'compact' ? 2 : 3,
                                py: effectiveDensity === 'compact' ? 0.5 : 1.5,
                                borderBottom: '1px solid',
                                borderColor: 'divider',
                                textAlign: colDef?.align ?? 'left',
                                fontSize: '0.84rem',
                                overflow: 'hidden',
                                textOverflow: 'ellipsis',
                                whiteSpace: 'nowrap',
                              }}
                            >
                              {flexRender(cell.column.columnDef.cell, cell.getContext())}
                            </Box>
                          );
                        })}
                      </Box>
                    );
                  })}
                  {virtualItems.length > 0 && (
                    <Box
                      component="tr"
                      sx={{
                        height: Math.max(
                          0,
                          rowVirtualizer.getTotalSize() -
                            virtualItems[virtualItems.length - 1].end,
                        ),
                      }}
                      aria-hidden="true"
                    >
                      <Box component="td" colSpan={table.getVisibleLeafColumns().length} />
                    </Box>
                  )}
                </>
              ) : (
                tableRows.map((row) => {
                  const isSelected = selectedId !== undefined && selectedId === row.original.id;
                  return (
                    <Box
                      component="tr"
                      key={row.id}
                      data-row-id={row.original.id}
                      tabIndex={0}
                      aria-selected={isSelected}
                      onClick={() => {
                        onSelectId?.(row.original.id);
                        onRowOpen?.(row.original);
                      }}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter') {
                          e.preventDefault();
                          onSelectId?.(row.original.id);
                          onRowOpen?.(row.original);
                        } else if (e.key === 'ContextMenu' || (e.shiftKey && e.key === 'F10')) {
                          if (onRowAction) {
                            e.preventDefault();
                            onRowAction(row.original);
                          }
                        }
                      }}
                      onPointerDown={() => startLongPress(row.original)}
                      onPointerUp={clearLongPress}
                      onPointerLeave={clearLongPress}
                      title={onRowAction ? rowActionLabel : undefined}
                      sx={{
                        height: rowHeight,
                        cursor: onRowOpen ? 'pointer' : 'default',
                        backgroundColor: isSelected ? 'action.selected' : 'transparent',
                        '&:hover': { backgroundColor: 'action.hover' },
                      }}
                    >
                      {row.getVisibleCells().map((cell) => {
                        const colDef = columns.find((c) => c.id === cell.column.id);
                        return (
                          <Box
                            component="td"
                            key={cell.id}
                            sx={{
                              px: effectiveDensity === 'compact' ? 2 : 3,
                              py: effectiveDensity === 'compact' ? 0.5 : 1.5,
                              borderBottom: '1px solid',
                              borderColor: 'divider',
                              textAlign: colDef?.align ?? 'left',
                              fontSize: '0.84rem',
                              overflow: 'hidden',
                              textOverflow: 'ellipsis',
                              whiteSpace: 'nowrap',
                            }}
                          >
                            {flexRender(cell.column.columnDef.cell, cell.getContext())}
                          </Box>
                        );
                      })}
                    </Box>
                  );
                })
              )}
            </Box>
          </Box>
        </Box>
      )}

      {/* Нижняя панель пагинации */}
      {!loading && !error && sortedRows.length > 0 && (
        <Stack
          direction={{ xs: 'column', sm: 'row' }}
          spacing={2}
          alignItems="center"
          justifyContent="space-between"
          sx={{
            px: 3,
            py: 2,
            borderTop: '1px solid',
            borderColor: 'divider',
          }}
        >
          <Stack direction="row" spacing={2} alignItems="center">
            <Typography variant="caption" color="text.secondary" className="tabular-nums">
              Показано {visibleRows.length} из {sortedRows.length}
            </Typography>
            <FormControl size="small">
              <Select
                value={pageSize}
                onChange={(e) => setPageSize(Number(e.target.value))}
                aria-label="Строк на странице"
                sx={{ fontSize: '0.78rem', height: 30 }}
              >
                {PAGE_SIZE_OPTIONS.map((opt) => (
                  <MenuItem key={opt} value={opt} dense>
                    {opt === 0 ? 'Все строки' : `${opt} / стр.`}
                  </MenuItem>
                ))}
              </Select>
            </FormControl>
          </Stack>

          {pageSize !== 0 && pageCount > 1 && (
            <Pagination
              count={pageCount}
              page={safePage}
              onChange={(_, nextPage) => setPage(nextPage)}
              size="small"
              color="primary"
            />
          )}
        </Stack>
      )}
    </Paper>
  );
}
