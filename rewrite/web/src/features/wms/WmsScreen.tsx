import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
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
import { CatalogScreen } from '../catalog/CatalogScreen';
import { wmsApi } from './wmsApi';
import type {
  InventoryDto,
  IssueOrderDto,
  LowStockItemDto,
  ReceiptDto,
  ReservationDto,
  ReturnOrderDto,
  StockBalanceDto,
  StockMovementDto,
  StorageLocationDto,
  TransferDto,
  WarehouseDto,
  WriteOffDto,
} from './wmsTypes';

type WmsTab =
  | 'stock'
  | 'warehouses'
  | 'movements'
  | 'receipts'
  | 'reservations'
  | 'transfers'
  | 'issues'
  | 'writeoffs'
  | 'inventories';

const TAB_LABELS: { key: WmsTab; label: string }[] = [
  { key: 'stock', label: 'Остатки' },
  { key: 'warehouses', label: 'Склады и ячейки' },
  { key: 'movements', label: 'Движения' },
  { key: 'receipts', label: 'Приёмка и ОТК' },
  { key: 'reservations', label: 'Резервы' },
  { key: 'transfers', label: 'Перемещения' },
  { key: 'issues', label: 'Выдача и возвраты' },
  { key: 'writeoffs', label: 'Списания' },
  { key: 'inventories', label: 'Инвентаризация' },
];

const STATUS_LABELS: Record<string, string> = {
  DRAFT: 'Черновик',
  IN_PROGRESS: 'В работе',
  POSTED: 'Проведён',
  CANCELLED: 'Отменён',
  ACTIVE: 'Активен',
  FULFILLED: 'Исполнен',
  RELEASED: 'Снят',
  CREATED: 'Создано',
  SHIPPED: 'Отгружено',
  IN_TRANSIT: 'В пути',
  RECEIVED: 'Принято',
  DISCREPANCY: 'Расхождение',
  ISSUED: 'Выдано',
  SHORTAGE: 'Недостача',
  REFUSED: 'Отказ',
  INSPECTED: 'Осмотрен',
  PENDING_APPROVAL: 'На согласовании',
  APPROVED: 'Утверждён',
  BOOKED: 'Снимок зафиксирован',
  COUNTING: 'Подсчёт',
  PAUSED: 'Приостановлена',
};

const MOVEMENT_LABELS: Record<string, string> = {
  RECEIPT: 'Приёмка',
  ISSUE: 'Выдача',
  RETURN: 'Возврат',
  WRITE_OFF: 'Списание',
  TRANSFER: 'Перемещение',
  ADJUSTMENT_IN: 'Излишек',
  ADJUSTMENT_OUT: 'Недостача',
};

export function WmsScreen({
  entityId,
  subResource,
  onNavigate,
}: {
  entityId?: string;
  subResource?: string;
  onNavigate?: (path: string) => void;
}) {
  if (subResource === 'nomenclature') {
    return <CatalogScreen entityId={entityId} onNavigate={onNavigate} />;
  }

  return <WmsWorkspace initialTab={subResource as WmsTab | undefined} />;
}

function WmsWorkspace({ initialTab }: { initialTab?: WmsTab }) {
  const validInitial: WmsTab = TAB_LABELS.some((t) => t.key === initialTab) ? (initialTab as WmsTab) : 'stock';
  const [tab, setTab] = useState<WmsTab>(validInitial);
  const [warehouses, setWarehouses] = useState<WarehouseDto[]>([]);
  const [selectedWhId, setSelectedWhId] = useState<string>('');
  const [locations, setLocations] = useState<StorageLocationDto[]>([]);
  const [stock, setStock] = useState<StockBalanceDto[]>([]);
  const [lowStock, setLowStock] = useState<LowStockItemDto[]>([]);
  const [movements, setMovements] = useState<StockMovementDto[]>([]);
  const [receipts, setReceipts] = useState<ReceiptDto[]>([]);
  const [reservations, setReservations] = useState<ReservationDto[]>([]);
  const [transfers, setTransfers] = useState<TransferDto[]>([]);
  const [issues, setIssues] = useState<IssueOrderDto[]>([]);
  const [returns, setReturns] = useState<ReturnOrderDto[]>([]);
  const [writeOffs, setWriteOffs] = useState<WriteOffDto[]>([]);
  const [inventories, setInventories] = useState<InventoryDto[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const [newWhOpen, setNewWhOpen] = useState(false);
  const [whCode, setWhCode] = useState('');
  const [whName, setWhName] = useState('');
  const [whAddress, setWhAddress] = useState('');

  const loadWarehouses = useCallback(async () => {
    try {
      const list = await wmsApi.listWarehouses();
      setWarehouses(list);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Не удалось загрузить список складов');
    }
  }, []);

  const loadTabData = useCallback(async () => {
    setLoading(true);
    setError(null);
    const whParam = selectedWhId || undefined;
    try {
      switch (tab) {
        case 'stock': {
          const [s, ls] = await Promise.all([
            wmsApi.listStock({ warehouseId: whParam }),
            wmsApi.listLowStock(),
          ]);
          setStock(s);
          setLowStock(ls);
          break;
        }
        case 'warehouses': {
          if (selectedWhId) {
            setLocations(await wmsApi.listLocations(selectedWhId));
          } else if (warehouses[0]) {
            setLocations(await wmsApi.listLocations(warehouses[0].id));
          } else {
            setLocations([]);
          }
          break;
        }
        case 'movements': {
          const page = await wmsApi.listMovements({ warehouseId: whParam, limit: 50 });
          setMovements(page.items);
          break;
        }
        case 'receipts': {
          const page = await wmsApi.listReceipts({ warehouseId: whParam, limit: 50 });
          setReceipts(page.items);
          break;
        }
        case 'reservations': {
          const page = await wmsApi.listReservations({ warehouseId: whParam, limit: 50 });
          setReservations(page.items);
          break;
        }
        case 'transfers': {
          const page = await wmsApi.listTransfers({ warehouseId: whParam, limit: 50 });
          setTransfers(page.items);
          break;
        }
        case 'issues': {
          const [issPage, retPage] = await Promise.all([
            wmsApi.listIssues({ warehouseId: whParam, limit: 50 }),
            wmsApi.listReturns({ warehouseId: whParam, limit: 50 }),
          ]);
          setIssues(issPage.items);
          setReturns(retPage.items);
          break;
        }
        case 'writeoffs': {
          const page = await wmsApi.listWriteOffs({ warehouseId: whParam, limit: 50 });
          setWriteOffs(page.items);
          break;
        }
        case 'inventories': {
          const page = await wmsApi.listInventories({ warehouseId: whParam, limit: 50 });
          setInventories(page.items);
          break;
        }
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Ошибка загрузки данных склада');
    } finally {
      setLoading(false);
    }
  }, [tab, selectedWhId, warehouses]);

  useEffect(() => {
    void loadWarehouses();
  }, [loadWarehouses]);

  useEffect(() => {
    void loadTabData();
  }, [loadTabData]);

  const handleCreateWarehouse = async () => {
    try {
      await wmsApi.createWarehouse({ code: whCode, name: whName, address: whAddress || undefined });
      setNewWhOpen(false);
      setWhCode('');
      setWhName('');
      setWhAddress('');
      setMessage('Склад создан');
      await loadWarehouses();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Ошибка создания склада');
    }
  };

  const renderStatus = (status: string) => (
    <Chip size="small" label={STATUS_LABELS[status] ?? status} variant="outlined" />
  );

  return (
    <Box sx={{ p: 2 }}>
      <Stack direction="row" alignItems="center" justifyContent="space-between" spacing={2} sx={{ mb: 2 }}>
        <Box>
          <Typography variant="h5">Склад (WMS)</Typography>
          <Typography variant="body2" color="text.secondary">
            Склады, остатки, приёмка, ОТК, резервы, перемещения, выдача, списание и инвентаризация
          </Typography>
        </Box>
        <Stack direction="row" spacing={1} alignItems="center">
          <TextField
            select
            size="small"
            label="Склад"
            value={selectedWhId}
            onChange={(e) => setSelectedWhId(e.target.value)}
            sx={{ minWidth: 200 }}
          >
            <MenuItem value="">Все склады</MenuItem>
            {warehouses.map((w) => (
              <MenuItem key={w.id} value={w.id}>
                {w.code} — {w.name}
              </MenuItem>
            ))}
          </TextField>
          <Button variant="outlined" size="small" onClick={() => void loadTabData()} disabled={loading}>
            Обновить
          </Button>
          {tab === 'warehouses' && (
            <Button variant="contained" size="small" onClick={() => setNewWhOpen(true)}>
              Новый склад
            </Button>
          )}
        </Stack>
      </Stack>

      {error && (
        <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>
          {error}
        </Alert>
      )}
      {message && (
        <Alert severity="success" sx={{ mb: 2 }} onClose={() => setMessage(null)}>
          {message}
        </Alert>
      )}

      <Tabs
        value={tab}
        onChange={(_, next: WmsTab) => setTab(next)}
        variant="scrollable"
        scrollButtons="auto"
        sx={{ borderBottom: 1, borderColor: 'divider', mb: 2 }}
      >
        {TAB_LABELS.map((t) => (
          <Tab key={t.key} value={t.key} label={t.label} />
        ))}
      </Tabs>

      {tab === 'stock' && (
        <Stack spacing={2}>
          {lowStock.length > 0 && (
            <Alert severity="warning">
              Ниже минимального/страхового остатка: {lowStock.length} поз.
            </Alert>
          )}
          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Склад</TableCell>
                  <TableCell>Ячейка</TableCell>
                  <TableCell>Код</TableCell>
                  <TableCell>Номенклатура</TableCell>
                  <TableCell>Партия / Серийный №</TableCell>
                  <TableCell align="right">Физический</TableCell>
                  <TableCell align="right">В резерве</TableCell>
                  <TableCell align="right">Доступно</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {stock.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={8} align="center">Остатков нет</TableCell>
                  </TableRow>
                ) : (
                  stock.map((row) => (
                    <TableRow key={row.positionId}>
                      <TableCell>{row.warehouseCode}</TableCell>
                      <TableCell>{row.locationCode}</TableCell>
                      <TableCell>{row.nomenclatureCode}</TableCell>
                      <TableCell>{row.nomenclatureName}</TableCell>
                      <TableCell>{row.serialNumber ?? row.lotNumber ?? '—'}</TableCell>
                      <TableCell align="right">{row.physicalQty} {row.unit}</TableCell>
                      <TableCell align="right">{row.reservedQty}</TableCell>
                      <TableCell align="right">{row.availableQty}</TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Stack>
      )}

      {tab === 'warehouses' && (
        <Stack spacing={2}>
          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Код</TableCell>
                  <TableCell>Название</TableCell>
                  <TableCell>Адрес</TableCell>
                  <TableCell>Статус</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {warehouses.map((w) => (
                  <TableRow key={w.id} hover selected={selectedWhId === w.id} onClick={() => setSelectedWhId(w.id)} sx={{ cursor: 'pointer' }}>
                    <TableCell>{w.code}</TableCell>
                    <TableCell>{w.name}</TableCell>
                    <TableCell>{w.address ?? '—'}</TableCell>
                    <TableCell>{w.active ? 'Активен' : 'Архив'}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
          <Typography variant="subtitle2">Ячейки хранения</Typography>
          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Код</TableCell>
                  <TableCell>Название</TableCell>
                  <TableCell>Тип</TableCell>
                  <TableCell>Назначение</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {locations.length === 0 ? (
                  <TableRow><TableCell colSpan={4} align="center">Ячейки не найдены</TableCell></TableRow>
                ) : locations.map((l) => (
                  <TableRow key={l.id}>
                    <TableCell>{l.code}</TableCell>
                    <TableCell>{l.name}</TableCell>
                    <TableCell>{l.kind}</TableCell>
                    <TableCell>{l.purpose}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        </Stack>
      )}

      {tab === 'movements' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Дата</TableCell>
                <TableCell>Операция</TableCell>
                <TableCell>Документ</TableCell>
                <TableCell>Ячейка</TableCell>
                <TableCell>Номенклатура</TableCell>
                <TableCell align="right">Количество</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {movements.length === 0 ? (
                <TableRow><TableCell colSpan={6} align="center">Движений нет</TableCell></TableRow>
              ) : movements.map((m) => (
                <TableRow key={`${m.postingId}-${m.positionId}`}>
                  <TableCell>{m.createdAt.slice(0, 19).replace('T', ' ')}</TableCell>
                  <TableCell>{MOVEMENT_LABELS[m.movementType] ?? m.movementType}</TableCell>
                  <TableCell>{m.documentType} #{m.documentId}</TableCell>
                  <TableCell>{m.locationCode}</TableCell>
                  <TableCell>{m.nomenclatureName}</TableCell>
                  <TableCell align="right">{m.delta}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {tab === 'receipts' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Номер</TableCell>
                <TableCell>Источник</TableCell>
                <TableCell>Строк</TableCell>
                <TableCell>Статус</TableCell>
                <TableCell>Действия</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {receipts.length === 0 ? (
                <TableRow><TableCell colSpan={5} align="center">Приёмок нет</TableCell></TableRow>
              ) : receipts.map((r) => (
                <TableRow key={r.id}>
                  <TableCell>{r.number}</TableCell>
                  <TableCell>{r.sourceType}</TableCell>
                  <TableCell>{r.lines.length}</TableCell>
                  <TableCell>{renderStatus(r.status)}</TableCell>
                  <TableCell>
                    {r.status !== 'POSTED' && r.status !== 'CANCELLED' && (
                      <Button
                        size="small"
                        onClick={async () => {
                          try {
                            await wmsApi.postReceipt(r.id, r.version);
                            setMessage(`Приёмка ${r.number} проведена`);
                            await loadTabData();
                          } catch (e) {
                            setError(e instanceof Error ? e.message : 'Ошибка проведения');
                          }
                        }}
                      >
                        Провести
                      </Button>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {tab === 'reservations' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Номер</TableCell>
                <TableCell>Номенклатура</TableCell>
                <TableCell>Причина</TableCell>
                <TableCell align="right">Остаток</TableCell>
                <TableCell>Статус</TableCell>
                <TableCell>Действия</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {reservations.length === 0 ? (
                <TableRow><TableCell colSpan={6} align="center">Резервов нет</TableCell></TableRow>
              ) : reservations.map((res) => (
                <TableRow key={res.id}>
                  <TableCell>{res.number}</TableCell>
                  <TableCell>{res.nomenclatureName ?? res.nomenclatureId}</TableCell>
                  <TableCell>{res.reasonType}</TableCell>
                  <TableCell align="right">{res.remainingQuantity} / {res.quantity}</TableCell>
                  <TableCell>{renderStatus(res.status)}</TableCell>
                  <TableCell>
                    {res.status === 'ACTIVE' && (
                      <Button
                        size="small"
                        onClick={async () => {
                          try {
                            await wmsApi.releaseReservation(res.id, res.version, 'Снято пользователем');
                            setMessage(`Резерв ${res.number} снят`);
                            await loadTabData();
                          } catch (e) {
                            setError(e instanceof Error ? e.message : 'Ошибка снятия резерва');
                          }
                        }}
                      >
                        Снять
                      </Button>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {tab === 'transfers' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Номер</TableCell>
                <TableCell>Вид</TableCell>
                <TableCell>Номенклатура</TableCell>
                <TableCell align="right">Количество</TableCell>
                <TableCell>Статус</TableCell>
                <TableCell>Действия</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {transfers.length === 0 ? (
                <TableRow><TableCell colSpan={6} align="center">Перемещений нет</TableCell></TableRow>
              ) : transfers.map((t) => (
                <TableRow key={t.id}>
                  <TableCell>{t.number}</TableCell>
                  <TableCell>{t.transferKind}</TableCell>
                  <TableCell>{t.nomenclatureName ?? t.nomenclatureId}</TableCell>
                  <TableCell align="right">{t.quantity}</TableCell>
                  <TableCell>{renderStatus(t.status)}</TableCell>
                  <TableCell>
                    {(t.status === 'CREATED' || t.status === 'SHIPPED' || t.status === 'IN_TRANSIT') && (
                      <Button
                        size="small"
                        onClick={async () => {
                          try {
                            await wmsApi.receiveTransfer(t.id, t.version);
                            setMessage(`Перемещение ${t.number} принято`);
                            await loadTabData();
                          } catch (e) {
                            setError(e instanceof Error ? e.message : 'Ошибка приёмки перемещения');
                          }
                        }}
                      >
                        Принять
                      </Button>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {tab === 'issues' && (
        <Stack spacing={2}>
          <Typography variant="subtitle2">Требования на выдачу</Typography>
          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Номер</TableCell>
                  <TableCell>Основание</TableCell>
                  <TableCell>Строк</TableCell>
                  <TableCell>Статус</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {issues.length === 0 ? (
                  <TableRow><TableCell colSpan={4} align="center">Выдач нет</TableCell></TableRow>
                ) : issues.map((io) => (
                  <TableRow key={io.id}>
                    <TableCell>{io.number}</TableCell>
                    <TableCell>{io.reasonType}</TableCell>
                    <TableCell>{io.lines.length}</TableCell>
                    <TableCell>{renderStatus(io.status)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
          <Typography variant="subtitle2">Возвраты</Typography>
          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Номер</TableCell>
                  <TableCell>Причина</TableCell>
                  <TableCell>Статус</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {returns.length === 0 ? (
                  <TableRow><TableCell colSpan={3} align="center">Возвратов нет</TableCell></TableRow>
                ) : returns.map((ro) => (
                  <TableRow key={ro.id}>
                    <TableCell>{ro.number}</TableCell>
                    <TableCell>{ro.reason}</TableCell>
                    <TableCell>{renderStatus(ro.status)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        </Stack>
      )}

      {tab === 'writeoffs' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Номер</TableCell>
                <TableCell>Причина</TableCell>
                <TableCell align="right">Итого</TableCell>
                <TableCell>Лимит</TableCell>
                <TableCell>Статус</TableCell>
                <TableCell>Действия</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {writeOffs.length === 0 ? (
                <TableRow><TableCell colSpan={6} align="center">Списаний нет</TableCell></TableRow>
              ) : writeOffs.map((wo) => (
                <TableRow key={wo.id}>
                  <TableCell>{wo.number}</TableCell>
                  <TableCell>{wo.reasonType}</TableCell>
                  <TableCell align="right">{wo.totalQuantity}</TableCell>
                  <TableCell>{wo.overLimit ? 'Превышен' : 'В норме'}</TableCell>
                  <TableCell>{renderStatus(wo.status)}</TableCell>
                  <TableCell>
                    {wo.status === 'DRAFT' && !wo.overLimit && (
                      <Button
                        size="small"
                        onClick={async () => {
                          try {
                            await wmsApi.postWriteOff(wo.id, wo.version);
                            setMessage(`Списание ${wo.number} проведено`);
                            await loadTabData();
                          } catch (e) {
                            setError(e instanceof Error ? e.message : 'Ошибка проведения списания');
                          }
                        }}
                      >
                        Провести
                      </Button>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {tab === 'inventories' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Номер</TableCell>
                <TableCell>Область</TableCell>
                <TableCell>Позиций</TableCell>
                <TableCell>Расхождений</TableCell>
                <TableCell>Статус</TableCell>
                <TableCell>Действия</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {inventories.length === 0 ? (
                <TableRow><TableCell colSpan={6} align="center">Инвентаризаций нет</TableCell></TableRow>
              ) : inventories.map((inv) => (
                <TableRow key={inv.id}>
                  <TableCell>{inv.number}</TableCell>
                  <TableCell>{inv.scopeType}</TableCell>
                  <TableCell>{inv.snapshot.length}</TableCell>
                  <TableCell>{inv.discrepancies.length}</TableCell>
                  <TableCell>{renderStatus(inv.status)}</TableCell>
                  <TableCell>
                    <Stack direction="row" spacing={1}>
                      {inv.status === 'DRAFT' && (
                        <Button size="small" onClick={() => void wmsApi.bookInventory(inv.id, inv.version).then(loadTabData)}>
                          Зафиксировать
                        </Button>
                      )}
                      {inv.status === 'PAUSED' && (
                        <Button size="small" onClick={() => void wmsApi.resumeInventory(inv.id, inv.version).then(loadTabData)}>
                          Возобновить
                        </Button>
                      )}
                      {(inv.status === 'COUNTING' || inv.status === 'DISCREPANCY') && (
                        <Button size="small" onClick={() => void wmsApi.approveInventory(inv.id, inv.version).then(loadTabData)}>
                          Утвердить
                        </Button>
                      )}
                      {inv.status === 'APPROVED' && (
                        <Button size="small" onClick={() => void wmsApi.postInventory(inv.id, inv.version).then(loadTabData)}>
                          Провести
                        </Button>
                      )}
                    </Stack>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      <Dialog open={newWhOpen} onClose={() => setNewWhOpen(false)} maxWidth="xs" fullWidth>
        <DialogTitle>Новый склад</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField label="Код" value={whCode} onChange={(e) => setWhCode(e.target.value)} size="small" required />
            <TextField label="Название" value={whName} onChange={(e) => setWhName(e.target.value)} size="small" required />
            <TextField label="Адрес" value={whAddress} onChange={(e) => setWhAddress(e.target.value)} size="small" />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setNewWhOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleCreateWarehouse()} disabled={!whCode.trim() || !whName.trim()}>
            Создать
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
