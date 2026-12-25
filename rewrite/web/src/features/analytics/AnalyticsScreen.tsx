import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  CircularProgress,
  Grid,
  Paper,
  Stack,
  Tab,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Tabs,
  TextField,
  Typography,
} from '@mui/material';
import DownloadIcon from '@mui/icons-material/Download';
import PrintIcon from '@mui/icons-material/Print';
import RefreshIcon from '@mui/icons-material/Refresh';
import SearchIcon from '@mui/icons-material/Search';
import UploadFileIcon from '@mui/icons-material/UploadFile';
import { analyticsApi } from './analyticsApi';
import type {
  AnalyticsSummaryDto,
  CalendarEventDto,
  CalendarEventKind,
  CsvImportResultDto,
  DepartmentQueueDto,
  ExportDomain,
  ImportBatchDto,
  SearchResponse,
  SearchResultType,
} from './analyticsTypes';

type AnalyticsTab = 'summary' | 'calendar' | 'queues' | 'exchange' | 'search';

const CALENDAR_KIND_LABELS: Record<CalendarEventKind, string> = {
  TASK_DUE: 'Срок задачи',
  PROJECT_DEADLINE: 'Дедлайн проекта',
  MILESTONE: 'Веха проекта',
};

const SEARCH_TYPE_LABELS: Record<SearchResultType, string> = {
  PROJECT: 'Проекты',
  TASK: 'Задачи',
  USER: 'Сотрудники',
  DOCUMENT: 'Документы',
  NOMENCLATURE: 'Номенклатура',
  MESSAGE: 'Сообщения',
  PURCHASE_ORDER: 'Заказы поставщикам',
  SUPPLIER: 'Поставщики',
  DEMAND: 'Потребности',
  RECEIPT: 'Приёмки',
  PRODUCTION_ORDER: 'Производственные заказы',
};

const EXPORT_LABELS: Record<ExportDomain, string> = {
  tasks: 'Задачи (tasks.csv)',
  projects: 'Проекты (projects.csv)',
  stock: 'Складские остатки (stock.csv)',
};

function triggerCsvDownload(filename: string, csv: string) {
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

export function AnalyticsScreen() {
  const [tab, setTab] = useState<AnalyticsTab>('summary');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  // F001
  const [summary, setSummary] = useState<AnalyticsSummaryDto | null>(null);
  // F002
  const [events, setEvents] = useState<CalendarEventDto[]>([]);
  // F167
  const [queues, setQueues] = useState<DepartmentQueueDto[]>([]);
  // F166
  const [csvContent, setCsvContent] = useState('code;name;type;unit\n');
  const [importResult, setImportResult] = useState<CsvImportResultDto | null>(null);
  const [importBatches, setImportBatches] = useState<ImportBatchDto[]>([]);
  // F165
  const [printOrderId, setPrintOrderId] = useState('');
  // F292
  const [searchQuery, setSearchQuery] = useState('');
  const [searchResult, setSearchResult] = useState<SearchResponse | null>(null);

  const loadSummary = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await analyticsApi.summary();
      setSummary(data);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить сводку');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadCalendar = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await analyticsApi.calendar();
      setEvents(data);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить календарь сроков');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadQueues = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await analyticsApi.executiveQueues();
      setQueues(data);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить очереди подразделений');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadImportBatches = useCallback(async () => {
    try {
      const data = await analyticsApi.listImportBatches('NOMENCLATURE');
      setImportBatches(data);
    } catch {
      // Пользователь без wms:read не видит историю импортов.
      setImportBatches([]);
    }
  }, []);

  useEffect(() => {
    if (tab === 'summary') void loadSummary();
    if (tab === 'calendar') void loadCalendar();
    if (tab === 'queues') void loadQueues();
    if (tab === 'exchange') void loadImportBatches();
  }, [tab, loadSummary, loadCalendar, loadQueues, loadImportBatches]);

  const handleExport = async (domain: ExportDomain) => {
    setError(null);
    setNotice(null);
    try {
      const csv = await analyticsApi.exportCsv(domain);
      triggerCsvDownload(`${domain}.csv`, csv);
      setNotice(`Файл ${domain}.csv успешно сформирован.`);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось выполнить экспорт CSV');
    }
  };

  const handleImport = async () => {
    if (!csvContent.trim()) {
      setError('Вставьте содержимое CSV перед импортом.');
      return;
    }
    setLoading(true);
    setError(null);
    setNotice(null);
    try {
      const result = await analyticsApi.importNomenclature(csvContent);
      setImportResult(result);
      setNotice(`Импорт завершён: добавлено ${result.importedCount}, пропущено ${result.skippedCount}.`);
      await loadImportBatches();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось импортировать CSV');
    } finally {
      setLoading(false);
    }
  };

  const handleSearch = async () => {
    const trimmed = searchQuery.trim();
    if (!trimmed) {
      setError('Введите поисковый запрос.');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const result = await analyticsApi.search(trimmed, 10);
      setSearchResult(result);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Ошибка глобального поиска');
    } finally {
      setLoading(false);
    }
  };

  const handleOpenPrintForm = () => {
    const parsed = Number(printOrderId);
    if (!Number.isInteger(parsed) || parsed <= 0) {
      setError('Укажите корректный числовой ID производственного заказа.');
      return;
    }
    setError(null);
    window.open(analyticsApi.productionOrderPrintUrl(parsed), '_blank', 'noopener,noreferrer');
  };

  return (
    <Box sx={{ p: 2 }}>
      <Stack direction="row" alignItems="center" justifyContent="space-between" sx={{ mb: 2 }}>
        <Box>
          <Typography variant="h5" component="h1">
            Аналитика и поиск
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Сводка, календарь сроков, очереди подразделений, экспорт/импорт CSV, печатные формы и глобальный поиск
          </Typography>
        </Box>
        {tab !== 'exchange' && tab !== 'search' && (
          <Button
            variant="outlined"
            startIcon={<RefreshIcon />}
            onClick={() => {
              if (tab === 'summary') void loadSummary();
              if (tab === 'calendar') void loadCalendar();
              if (tab === 'queues') void loadQueues();
            }}
          >
            Обновить
          </Button>
        )}
      </Stack>

      <Tabs
        value={tab}
        onChange={(_, next: AnalyticsTab) => {
          setError(null);
          setNotice(null);
          setTab(next);
        }}
        sx={{ mb: 2, borderBottom: 1, borderColor: 'divider' }}
      >
        <Tab label="Сводка" value="summary" />
        <Tab label="Календарь сроков" value="calendar" />
        <Tab label="Очереди подразделений" value="queues" />
        <Tab label="Экспорт / Импорт" value="exchange" />
        <Tab label="Глобальный поиск" value="search" />
      </Tabs>

      {error && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {error}
        </Alert>
      )}
      {notice && (
        <Alert severity="success" sx={{ mb: 2 }}>
          {notice}
        </Alert>
      )}
      {loading && (
        <Box sx={{ display: 'flex', justifyContent: 'center', py: 4 }}>
          <CircularProgress />
        </Box>
      )}

      {!loading && tab === 'summary' && summary && (
        <Grid container spacing={2}>
          {[
            { label: 'Всего задач', value: summary.totalTasks },
            { label: 'Открытые задачи', value: summary.openTasks },
            { label: 'Просроченные задачи', value: summary.overdueTasks },
            { label: 'Всего проектов', value: summary.totalProjects },
            { label: 'Активные проекты', value: summary.activeProjects },
            { label: 'Всего потребностей', value: summary.totalDemands },
            { label: 'Потребности в работе', value: summary.pendingDemands },
            { label: 'Заказы поставщикам', value: summary.totalPurchaseOrders },
            { label: 'Активные произв. заказы', value: summary.activeProductionOrders },
            { label: 'Позиции с дефицитом', value: summary.lowStockCount },
          ].map((item) => (
            <Grid item key={item.label} xs={12} sm={6} md={4} lg={3}>
              <Card variant="outlined">
                <CardContent>
                  <Typography variant="body2" color="text.secondary">
                    {item.label}
                  </Typography>
                  <Typography variant="h4" sx={{ mt: 1 }}>
                    {item.value}
                  </Typography>
                </CardContent>
              </Card>
            </Grid>
          ))}
        </Grid>
      )}

      {!loading && tab === 'calendar' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Дата</TableCell>
                <TableCell>Тип</TableCell>
                <TableCell>Номер</TableCell>
                <TableCell>Наименование</TableCell>
                <TableCell>Статус</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {events.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={5} align="center">
                    События календаря отсутствуют
                  </TableCell>
                </TableRow>
              ) : (
                events.map((ev) => (
                  <TableRow key={`${ev.kind}-${ev.entityId}`}>
                    <TableCell>{ev.date}</TableCell>
                    <TableCell>
                      <Chip size="small" label={CALENDAR_KIND_LABELS[ev.kind] ?? ev.kind} />
                    </TableCell>
                    <TableCell>{ev.number}</TableCell>
                    <TableCell>{ev.title}</TableCell>
                    <TableCell>{ev.status}</TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {!loading && tab === 'queues' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Подразделение</TableCell>
                <TableCell align="right">Открытые задачи</TableCell>
                <TableCell align="right">Просроченные задачи</TableCell>
                <TableCell align="right">Заказы в работе</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {queues.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={4} align="center">
                    Данные по подразделениям отсутствуют
                  </TableCell>
                </TableRow>
              ) : (
                queues.map((q) => (
                  <TableRow key={q.departmentId}>
                    <TableCell>{q.departmentName}</TableCell>
                    <TableCell align="right">{q.openTasks}</TableCell>
                    <TableCell align="right">{q.overdueTasks}</TableCell>
                    <TableCell align="right">{q.inProgressOrders}</TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {!loading && tab === 'exchange' && (
        <Stack spacing={3}>
          <Paper variant="outlined" sx={{ p: 2 }}>
            <Typography variant="h6" gutterBottom>
              Экспорт CSV
            </Typography>
            <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
              {(['tasks', 'projects', 'stock'] as ExportDomain[]).map((domain) => (
                <Button
                  key={domain}
                  variant="outlined"
                  startIcon={<DownloadIcon />}
                  onClick={() => void handleExport(domain)}
                >
                  {EXPORT_LABELS[domain]}
                </Button>
              ))}
            </Stack>
          </Paper>

          <Paper variant="outlined" sx={{ p: 2 }}>
            <Typography variant="h6" gutterBottom>
              Печатная форма производственного заказа
            </Typography>
            <Stack direction="row" spacing={1} alignItems="center">
              <TextField
                size="small"
                label="ID заказа"
                value={printOrderId}
                onChange={(e) => setPrintOrderId(e.target.value)}
                sx={{ maxWidth: 200 }}
              />
              <Button variant="outlined" startIcon={<PrintIcon />} onClick={handleOpenPrintForm}>
                Открыть печать
              </Button>
            </Stack>
          </Paper>

          <Paper variant="outlined" sx={{ p: 2 }}>
            <Typography variant="h6" gutterBottom>
              Импорт номенклатуры из CSV
            </Typography>
            <TextField
              label="Содержимое CSV (code;name;type;unit)"
              multiline
              minRows={5}
              fullWidth
              value={csvContent}
              onChange={(e) => setCsvContent(e.target.value)}
              sx={{ mb: 2 }}
            />
            <Button variant="contained" startIcon={<UploadFileIcon />} onClick={() => void handleImport()}>
              Импортировать
            </Button>

            {importResult && (
              <Box sx={{ mt: 2 }}>
                <Typography variant="body2">
                  Добавлено: {importResult.importedCount} · Пропущено: {importResult.skippedCount}
                </Typography>
                {importResult.errors.length > 0 && (
                  <Alert severity="warning" sx={{ mt: 1 }}>
                    {importResult.errors.join(' | ')}
                  </Alert>
                )}
              </Box>
            )}
          </Paper>

          {importBatches.length > 0 && (
            <TableContainer component={Paper} variant="outlined">
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>ID</TableCell>
                    <TableCell>Домен</TableCell>
                    <TableCell align="right">Добавлено</TableCell>
                    <TableCell align="right">Пропущено</TableCell>
                    <TableCell align="right">Ошибок</TableCell>
                    <TableCell>Дата (UTC)</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {importBatches.map((b) => (
                    <TableRow key={b.id}>
                      <TableCell>{b.id}</TableCell>
                      <TableCell>{b.domain}</TableCell>
                      <TableCell align="right">{b.importedCount}</TableCell>
                      <TableCell align="right">{b.skippedCount}</TableCell>
                      <TableCell align="right">{b.errorCount}</TableCell>
                      <TableCell>{b.createdAt}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Stack>
      )}

      {!loading && tab === 'search' && (
        <Stack spacing={2}>
          <Stack direction="row" spacing={1}>
            <TextField
              fullWidth
              size="small"
              label="Поиск по проектам, задачам, документам, номенклатуре и заказам"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') void handleSearch();
              }}
            />
            <Button variant="contained" startIcon={<SearchIcon />} onClick={() => void handleSearch()}>
              Найти
            </Button>
          </Stack>

          {searchResult &&
            searchResult.groups
              .filter((g) => g.items.length > 0)
              .map((group) => (
                <Paper key={group.type} variant="outlined" sx={{ p: 2 }}>
                  <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 1 }}>
                    <Typography variant="subtitle1">
                      {SEARCH_TYPE_LABELS[group.type] ?? group.type}
                    </Typography>
                    <Chip size="small" label={String(group.items.length)} />
                    {group.hasMore && <Chip size="small" variant="outlined" label="есть ещё" />}
                  </Stack>
                  <Stack spacing={1}>
                    {group.items.map((item) => (
                      <Box
                        key={`${group.type}-${item.id}`}
                        sx={{ display: 'flex', justifyContent: 'space-between', gap: 2, borderTop: 1, borderColor: 'divider', pt: 1 }}
                      >
                        <Box>
                          <Typography variant="body2" fontWeight={600}>
                            {item.number ? `${item.number} — ` : ''}
                            {item.title}
                          </Typography>
                          {item.subtitle && (
                            <Typography variant="caption" color="text.secondary">
                              {item.subtitle}
                            </Typography>
                          )}
                        </Box>
                        {item.status && <Chip size="small" variant="outlined" label={item.status} />}
                      </Box>
                    ))}
                  </Stack>
                </Paper>
              ))}

          {searchResult && searchResult.groups.every((g) => g.items.length === 0) && (
            <Alert severity="info">По запросу «{searchResult.query}» ничего не найдено.</Alert>
          )}
        </Stack>
      )}
    </Box>
  );
}
