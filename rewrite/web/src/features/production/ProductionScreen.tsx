import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  MenuItem,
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
import { PageHeader } from '../../components/common/PageHeader';
import { productionApi } from './productionApi';
import type {
  BomExplodeReportDto,
  BomRevisionDto,
  NonconformityDto,
  ProductInstanceDetailDto,
  ProductInstanceDto,
  ProductModelDto,
  ProductionOrderDto,
  ProductionOrderMaterialDto,
  ProductionOrderStatus,
} from './productionTypes';

const ORDER_STATUS_LABELS: Record<ProductionOrderStatus, string> = {
  DRAFT: 'Черновик',
  PLANNED: 'Запланирован',
  IN_PROGRESS: 'В работе',
  ON_HOLD: 'Пауза',
  COMPLETED: 'Выпущен',
  CLOSED: 'Закрыт',
  CANCELLED: 'Отменён',
};

const INSTANCE_STATUS_LABELS: Record<string, string> = {
  BUILT: 'Собран',
  ACCEPTED: 'Принят',
  SHIPPED: 'Отгружен',
};

const REVISION_STATUS_LABELS: Record<string, string> = {
  DRAFT: 'Черновик',
  APPROVED: 'Утверждена',
  ACTIVE: 'Активна',
  REPLACED: 'Заменена',
  CANCELLED: 'Отменена',
};

const STAGE_STATUS_LABELS: Record<string, string> = {
  PENDING: 'Ожидает',
  IN_PROGRESS: 'В работе',
  COMPLETED: 'Завершён',
  SKIPPED: 'Пропущен',
};

export interface ProductionScreenProps {
  entityId?: string;
  initialTab?: 'orders' | 'bom' | 'nonconformities';
}

export function ProductionScreen({ entityId, initialTab = 'orders' }: ProductionScreenProps) {
  const [tab, setTab] = useState<'orders' | 'bom' | 'nonconformities'>(initialTab);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  // Orders state
  const [orders, setOrders] = useState<ProductionOrderDto[]>([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [selectedOrder, setSelectedOrder] = useState<ProductionOrderDto | null>(null);
  const [materials, setMaterials] = useState<ProductionOrderMaterialDto[]>([]);
  const [instances, setInstances] = useState<ProductInstanceDto[]>([]);
  const [selectedInstance, setSelectedInstance] = useState<ProductInstanceDetailDto | null>(null);

  // BOM state
  const [models, setModels] = useState<ProductModelDto[]>([]);
  const [selectedModel, setSelectedModel] = useState<ProductModelDto | null>(null);
  const [revisions, setRevisions] = useState<BomRevisionDto[]>([]);
  const [explodeQty, setExplodeQty] = useState('1');
  const [explodeReport, setExplodeReport] = useState<BomExplodeReportDto | null>(null);

  // Nonconformities state
  const [nonconformities, setNonconformities] = useState<NonconformityDto[]>([]);

  // Complete order dialog
  const [completeOpen, setCompleteOpen] = useState(false);
  const [serialsText, setSerialsText] = useState('');

  const loadOrders = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const page = await productionApi.listOrders({ status: statusFilter || undefined });
      setOrders(page.items);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить производственные заказы');
    } finally {
      setLoading(false);
    }
  }, [statusFilter]);

  const loadOrderDetails = useCallback(async (orderId: string) => {
    setError(null);
    try {
      const [ord, mats, insts] = await Promise.all([
        productionApi.getOrder(orderId),
        productionApi.listMaterials(orderId),
        productionApi.listInstances(orderId),
      ]);
      setSelectedOrder(ord);
      setMaterials(mats);
      setInstances(insts);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить детали заказа');
    }
  }, []);

  const loadModels = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const page = await productionApi.listModels();
      setModels(page.items);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить модели изделий');
    } finally {
      setLoading(false);
    }
  }, []);

  const loadRevisions = useCallback(async (model: ProductModelDto) => {
    setSelectedModel(model);
    setExplodeReport(null);
    try {
      const list = await productionApi.listRevisions(model.id);
      setRevisions(list);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить ревизии BOM');
    }
  }, []);

  const loadNonconformities = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setNonconformities(await productionApi.listNonconformities());
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить реестр несоответствий');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (tab === 'orders') {
      void loadOrders();
      if (entityId) void loadOrderDetails(entityId);
    } else if (tab === 'bom') {
      void loadModels();
    } else {
      void loadNonconformities();
    }
  }, [tab, entityId, loadOrders, loadOrderDetails, loadModels, loadNonconformities]);

  const handleOrderAction = async (action: 'plan' | 'start' | 'hold' | 'resume' | 'close') => {
    if (!selectedOrder) return;
    setError(null);
    try {
      const updated = await productionApi.orderAction(selectedOrder.id, action, selectedOrder.version);
      setSelectedOrder(updated);
      await loadOrders();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Операция над заказом не выполнена');
    }
  };

  const handleCompleteOrder = async () => {
    if (!selectedOrder) return;
    const serials = serialsText
      .split(/[\n,;]+/)
      .map((s) => s.trim())
      .filter(Boolean);
    setError(null);
    try {
      const updated = await productionApi.completeOrder(selectedOrder.id, selectedOrder.version, serials.length, serials);
      setSelectedOrder(updated);
      setCompleteOpen(false);
      setSerialsText('');
      await loadOrderDetails(selectedOrder.id);
      await loadOrders();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось завершить выпуск');
    }
  };

  const handleStageAction = async (stageId: string, action: 'start' | 'complete' | 'skip') => {
    if (!selectedOrder) return;
    setError(null);
    try {
      const updated = await productionApi.stageAction(selectedOrder.id, stageId, action);
      setSelectedOrder(updated);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось обновить этап');
    }
  };

  const handleOpenInstance = async (instanceId: string) => {
    setError(null);
    try {
      setSelectedInstance(await productionApi.getInstanceDetail(instanceId));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить экземпляр');
    }
  };

  const handleAcceptInstance = async () => {
    if (!selectedInstance) return;
    setError(null);
    try {
      const updated = await productionApi.acceptInstance(selectedInstance.instance.id);
      setSelectedInstance(updated);
      if (selectedOrder) await loadOrderDetails(selectedOrder.id);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Приёмка заблокирована');
    }
  };

  const handleShipInstance = async () => {
    if (!selectedInstance) return;
    setError(null);
    try {
      const updated = await productionApi.shipInstance(selectedInstance.instance.id);
      setSelectedInstance(updated);
      if (selectedOrder) await loadOrderDetails(selectedOrder.id);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Отгрузка заблокирована');
    }
  };

  const handleExplode = async (revisionId: string) => {
    setError(null);
    try {
      setExplodeReport(await productionApi.explodeRevision(revisionId, explodeQty));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Ошибка расчёта разузлования');
    }
  };

  return (
    <Box sx={{ p: 2 }}>
      <PageHeader
        title="Производство и BOM"
        subtitle="Спецификации, производственные заказы, этапы, материалы, экземпляры и отгрузка (U025, U026)"
      />

      <Tabs value={tab} onChange={(_, v) => setTab(v)} sx={{ mb: 2 }}>
        <Tab value="orders" label="Производственные заказы" />
        <Tab value="bom" label="Спецификации (BOM)" />
        <Tab value="nonconformities" label="Несоответствия" />
      </Tabs>

      {error && (
        <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>
          {error}
        </Alert>
      )}

      {loading && (
        <Box sx={{ display: 'flex', justifyContent: 'center', p: 3 }}>
          <CircularProgress size={28} />
        </Box>
      )}

      {tab === 'orders' && (
        <Stack spacing={2}>
          <Stack direction="row" spacing={2} alignItems="center">
            <TextField
              select
              size="small"
              label="Статус"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              sx={{ minWidth: 200 }}
            >
              <MenuItem value="">Все</MenuItem>
              {Object.entries(ORDER_STATUS_LABELS).map(([k, label]) => (
                <MenuItem key={k} value={k}>
                  {label}
                </MenuItem>
              ))}
            </TextField>
            <Button variant="outlined" onClick={() => void loadOrders()}>
              Обновить
            </Button>
          </Stack>

          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Номер</TableCell>
                  <TableCell>Статус</TableCell>
                  <TableCell align="right">План</TableCell>
                  <TableCell align="right">Факт</TableCell>
                  <TableCell>Проект</TableCell>
                  <TableCell>Действие</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {orders.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={6} align="center">
                      <Typography variant="body2" color="text.secondary" sx={{ py: 2 }}>
                        Заказы не найдены
                      </Typography>
                    </TableCell>
                  </TableRow>
                ) : (
                  orders.map((ord) => (
                    <TableRow key={ord.id} hover selected={selectedOrder?.id === ord.id}>
                      <TableCell>{ord.number}</TableCell>
                      <TableCell>
                        <Chip size="small" label={ORDER_STATUS_LABELS[ord.status] ?? ord.status} />
                      </TableCell>
                      <TableCell align="right">{ord.plannedQuantity}</TableCell>
                      <TableCell align="right">{ord.actualQuantity ?? '—'}</TableCell>
                      <TableCell>#{ord.projectId}</TableCell>
                      <TableCell>
                        <Button size="small" onClick={() => void loadOrderDetails(ord.id)}>
                          Открыть
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>

          {selectedOrder && (
            <Paper variant="outlined" sx={{ p: 2 }}>
              <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 1 }}>
                <Typography variant="h6">
                  Заказ {selectedOrder.number} — {ORDER_STATUS_LABELS[selectedOrder.status]}
                </Typography>
                <Stack direction="row" spacing={1}>
                  {selectedOrder.status === 'DRAFT' && (
                    <Button size="small" variant="contained" onClick={() => void handleOrderAction('plan')}>
                      Запланировать
                    </Button>
                  )}
                  {selectedOrder.status === 'PLANNED' && (
                    <Button size="small" variant="contained" onClick={() => void handleOrderAction('start')}>
                      Запустить
                    </Button>
                  )}
                  {selectedOrder.status === 'IN_PROGRESS' && (
                    <>
                      <Button size="small" variant="outlined" onClick={() => void handleOrderAction('hold')}>
                        Пауза
                      </Button>
                      <Button size="small" variant="contained" onClick={() => setCompleteOpen(true)}>
                        Выпустить
                      </Button>
                    </>
                  )}
                  {selectedOrder.status === 'ON_HOLD' && (
                    <Button size="small" variant="contained" onClick={() => void handleOrderAction('resume')}>
                      Возобновить
                    </Button>
                  )}
                  {selectedOrder.status === 'COMPLETED' && (
                    <Button size="small" variant="contained" onClick={() => void handleOrderAction('close')}>
                      Закрыть
                    </Button>
                  )}
                </Stack>
              </Stack>

              <Divider sx={{ my: 1.5 }} />
              <Typography variant="subtitle2" gutterBottom>
                Технологические этапы
              </Typography>
              <Stack direction="row" spacing={1} flexWrap="wrap" sx={{ mb: 2 }}>
                {selectedOrder.stages.length === 0 ? (
                  <Typography variant="body2" color="text.secondary">
                    Этапы не заданы
                  </Typography>
                ) : (
                  selectedOrder.stages.map((st) => (
                    <Paper key={st.id} variant="outlined" sx={{ p: 1, minWidth: 180 }}>
                      <Typography variant="body2" fontWeight={600}>
                        {st.sequence}. {st.name}
                      </Typography>
                      <Chip size="small" label={STAGE_STATUS_LABELS[st.status] ?? st.status} sx={{ my: 0.5 }} />
                      <Stack direction="row" spacing={0.5}>
                        {st.status === 'PENDING' && (
                          <>
                            <Button size="small" onClick={() => void handleStageAction(st.id, 'start')}>
                              Старт
                            </Button>
                            <Button size="small" onClick={() => void handleStageAction(st.id, 'skip')}>
                              Пропустить
                            </Button>
                          </>
                        )}
                        {st.status === 'IN_PROGRESS' && (
                          <Button size="small" onClick={() => void handleStageAction(st.id, 'complete')}>
                            Завершить
                          </Button>
                        )}
                      </Stack>
                    </Paper>
                  ))
                )}
              </Stack>

              <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 1 }}>
                <Typography variant="subtitle2">Материалы заказа</Typography>
                <Button
                  size="small"
                  variant="outlined"
                  onClick={async () => {
                    try {
                      setMaterials(await productionApi.initMaterialsFromBom(selectedOrder.id));
                    } catch (e) {
                      setError(e instanceof Error ? e.message : 'Ошибка инициализации материалов');
                    }
                  }}
                >
                  Инициализировать из BOM
                </Button>
              </Stack>
              <Table size="small" sx={{ mb: 2 }}>
                <TableHead>
                  <TableRow>
                    <TableCell>Номенклатура</TableCell>
                    <TableCell align="right">Требуется</TableCell>
                    <TableCell align="right">Выделено</TableCell>
                    <TableCell align="right">Израсходовано</TableCell>
                    <TableCell>Статус</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {materials.map((m) => (
                    <TableRow key={m.id}>
                      <TableCell>{m.nomenclatureName ?? `#${m.nomenclatureId}`}</TableCell>
                      <TableCell align="right">
                        {m.requiredQuantity} {m.unit}
                      </TableCell>
                      <TableCell align="right">{m.allocatedQuantity}</TableCell>
                      <TableCell align="right">{m.consumedQuantity}</TableCell>
                      <TableCell>{m.status}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              <Typography variant="subtitle2" gutterBottom>
                Экземпляры изделия
              </Typography>
              <Stack direction="row" spacing={1} flexWrap="wrap">
                {instances.map((inst) => (
                  <Chip
                    key={inst.id}
                    label={`${inst.serialNumber} (${INSTANCE_STATUS_LABELS[inst.status] ?? inst.status})`}
                    onClick={() => void handleOpenInstance(inst.id)}
                    clickable
                    color={inst.status === 'SHIPPED' ? 'success' : inst.status === 'ACCEPTED' ? 'primary' : 'default'}
                  />
                ))}
              </Stack>
            </Paper>
          )}
        </Stack>
      )}

      {tab === 'bom' && (
        <Stack spacing={2}>
          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Код</TableCell>
                  <TableCell>Наименование</TableCell>
                  <TableCell>Статус</TableCell>
                  <TableCell>Действие</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {models.map((m) => (
                  <TableRow key={m.id} hover selected={selectedModel?.id === m.id}>
                    <TableCell>{m.code}</TableCell>
                    <TableCell>{m.name}</TableCell>
                    <TableCell>{m.active ? 'Активна' : 'Архив'}</TableCell>
                    <TableCell>
                      <Button size="small" onClick={() => void loadRevisions(m)}>
                        Ревизии
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>

          {selectedModel && (
            <Paper variant="outlined" sx={{ p: 2 }}>
              <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 1 }}>
                <Typography variant="subtitle1">
                  Ревизии модели {selectedModel.code} — {selectedModel.name}
                </Typography>
                <TextField
                  size="small"
                  label="Выпуск для расчёта"
                  value={explodeQty}
                  onChange={(e) => setExplodeQty(e.target.value)}
                  sx={{ width: 170 }}
                />
              </Stack>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Номер</TableCell>
                    <TableCell>Название</TableCell>
                    <TableCell>Статус</TableCell>
                    <TableCell>Действия</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {revisions.map((r) => (
                    <TableRow key={r.id}>
                      <TableCell>{r.revisionNumber}</TableCell>
                      <TableCell>{r.name}</TableCell>
                      <TableCell>{REVISION_STATUS_LABELS[r.status] ?? r.status}</TableCell>
                      <TableCell>
                        <Button size="small" onClick={() => void handleExplode(r.id)}>
                          Разузловать
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>

              {explodeReport && (
                <Box sx={{ mt: 2 }}>
                  <Typography variant="subtitle2" gutterBottom>
                    Потребность на выпуск {explodeReport.releaseQuantity}
                  </Typography>
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Позиция</TableCell>
                        <TableCell align="right">Требуется</TableCell>
                        <TableCell align="right">Доступно</TableCell>
                        <TableCell align="right">Дефицит</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {explodeReport.totals.map((t) => (
                        <TableRow key={t.nomenclatureId}>
                          <TableCell>{t.nomenclatureName ?? `#${t.nomenclatureId}`}</TableCell>
                          <TableCell align="right">
                            {t.requiredQuantity} {t.unit}
                          </TableCell>
                          <TableCell align="right">{t.availableStock}</TableCell>
                          <TableCell align="right">{t.deficitQuantity}</TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </Box>
              )}
            </Paper>
          )}
        </Stack>
      )}

      {tab === 'nonconformities' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Номер</TableCell>
                <TableCell>Заголовок</TableCell>
                <TableCell>Критичность</TableCell>
                <TableCell>Статус</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {nonconformities.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={4} align="center">
                    <Typography variant="body2" color="text.secondary" sx={{ py: 2 }}>
                      Несоответствия отсутствуют
                    </Typography>
                  </TableCell>
                </TableRow>
              ) : (
                nonconformities.map((nc) => (
                  <TableRow key={nc.id}>
                    <TableCell>{nc.number}</TableCell>
                    <TableCell>{nc.title}</TableCell>
                    <TableCell>{nc.severity}</TableCell>
                    <TableCell>{nc.status}</TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {/* Instance detail dialog */}
      <Dialog open={Boolean(selectedInstance)} onClose={() => setSelectedInstance(null)} maxWidth="md" fullWidth>
        {selectedInstance && (
          <>
            <DialogTitle>
              Экземпляр {selectedInstance.instance.serialNumber} —{' '}
              {INSTANCE_STATUS_LABELS[selectedInstance.instance.status]}
            </DialogTitle>
            <DialogContent dividers>
              <Typography variant="subtitle2" gutterBottom>
                Испытания ({selectedInstance.tests.length})
              </Typography>
              {selectedInstance.tests.map((t) => (
                <Typography key={t.id} variant="body2">
                  • {t.testName}: {t.result} {t.resolved ? '(закрыто)' : ''}
                </Typography>
              ))}
              <Divider sx={{ my: 1.5 }} />
              <Typography variant="subtitle2" gutterBottom>
                Замечания ({selectedInstance.remarks.length})
              </Typography>
              {selectedInstance.remarks.map((r) => (
                <Stack key={r.id} direction="row" spacing={1} alignItems="center">
                  <Typography variant="body2">
                    • {r.title} [{r.severity}] {r.blocking ? '(блокирующее)' : ''} — {r.status}
                  </Typography>
                  {r.status === 'OPEN' && (
                    <Button
                      size="small"
                      onClick={async () => {
                        const updated = await productionApi.resolveRemark(selectedInstance.instance.id, r.id);
                        setSelectedInstance(updated);
                      }}
                    >
                      Закрыть замечание
                    </Button>
                  )}
                </Stack>
              ))}
            </DialogContent>
            <DialogActions>
              {selectedInstance.instance.status === 'BUILT' && (
                <Button variant="contained" onClick={() => void handleAcceptInstance()}>
                  Принять
                </Button>
              )}
              {selectedInstance.instance.status === 'ACCEPTED' && (
                <Button variant="contained" color="success" onClick={() => void handleShipInstance()}>
                  Отгрузить
                </Button>
              )}
              <Button onClick={() => setSelectedInstance(null)}>Закрыть</Button>
            </DialogActions>
          </>
        )}
      </Dialog>

      {/* Complete order dialog */}
      <Dialog open={completeOpen} onClose={() => setCompleteOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>Завершение выпуска</DialogTitle>
        <DialogContent>
          <TextField
            autoFocus
            fullWidth
            multiline
            rows={4}
            label="Серийные номера (по одному на строку)"
            value={serialsText}
            onChange={(e) => setSerialsText(e.target.value)}
            sx={{ mt: 1 }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCompleteOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleCompleteOrder()}>
            Завершить выпуск
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
