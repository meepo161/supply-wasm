import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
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
  Typography,
} from '@mui/material';
import RefreshIcon from '@mui/icons-material/Refresh';
import { PageHeader } from '../../components/common/PageHeader';
import { procurementApi } from './procurementApi';
import type {
  DeliveryDto,
  DemandDto,
  ProcurementPlanItemDto,
  PurchaseOrderDto,
  SupplierClaimDto,
  SupplierInvoiceDto,
} from './procurementTypes';

type ProcurementTab = 'demands' | 'orders' | 'deliveries' | 'invoices' | 'claims' | 'plan';

const STATUS_LABELS: Record<string, string> = {
  DRAFT: 'Черновик',
  PENDING_APPROVAL: 'На согласовании',
  APPROVED: 'Утверждено',
  ORDERED: 'Заказано',
  PARTIALLY_COVERED: 'Частично покрыто',
  COVERED: 'Покрыто',
  SENT: 'Отправлено',
  PARTIALLY_DELIVERED: 'Частично поставлено',
  DELIVERED: 'Поставлено',
  REGISTERED: 'Зарегистрирована',
  CHECKED: 'Проверен',
  OPEN: 'Открыта',
  IN_REVIEW: 'На рассмотрении',
  RESOLVED: 'Решена',
  REJECTED: 'Отклонена',
  CLOSED: 'Закрыто',
  CANCELLED: 'Отменено',
};

const CLAIM_TYPE_LABELS: Record<string, string> = {
  SHORTAGE: 'Недостача',
  DEFECT: 'Брак',
  DELAY: 'Задержка',
  PRICE_DISCREPANCY: 'Расхождение цены',
  WRONG_ITEM: 'Пересорт',
  OTHER: 'Другое',
};

function labelStatus(status: string): string {
  return STATUS_LABELS[status] ?? status;
}

export function DemandsScreen({ entityId }: { entityId?: string }) {
  const [tab, setTab] = useState<ProcurementTab>('demands');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [demands, setDemands] = useState<DemandDto[]>([]);
  const [orders, setOrders] = useState<PurchaseOrderDto[]>([]);
  const [deliveries, setDeliveries] = useState<DeliveryDto[]>([]);
  const [invoices, setInvoices] = useState<SupplierInvoiceDto[]>([]);
  const [claims, setClaims] = useState<SupplierClaimDto[]>([]);
  const [plan, setPlan] = useState<ProcurementPlanItemDto[]>([]);

  const loadActiveTab = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      if (tab === 'demands') {
        const page = await procurementApi.listDemands();
        setDemands(page.items);
      } else if (tab === 'orders') {
        const page = await procurementApi.listPurchaseOrders();
        setOrders(page.items);
      } else if (tab === 'deliveries') {
        setDeliveries(await procurementApi.listDeliveries());
      } else if (tab === 'invoices') {
        setInvoices(await procurementApi.listInvoices());
      } else if (tab === 'claims') {
        setClaims(await procurementApi.listClaims());
      } else if (tab === 'plan') {
        setPlan(await procurementApi.getProcurementPlan());
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось загрузить данные снабжения');
    } finally {
      setLoading(false);
    }
  }, [tab]);

  useEffect(() => {
    void loadActiveTab();
  }, [loadActiveTab]);

  const handleSubmitDemand = async (d: DemandDto) => {
    setError(null);
    setNotice(null);
    try {
      await procurementApi.submitDemand(d.id, d.version);
      setNotice(`Потребность ${d.number} отправлена на согласование`);
      await loadActiveTab();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Ошибка отправки потребности');
    }
  };

  const handleApproveOrder = async (po: PurchaseOrderDto) => {
    setError(null);
    setNotice(null);
    try {
      await procurementApi.approvePurchaseOrder(po.id, po.version);
      setNotice(`Заказ ${po.number} утверждён`);
      await loadActiveTab();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Ошибка утверждения заказа');
    }
  };

  const handleSendOrder = async (po: PurchaseOrderDto) => {
    setError(null);
    setNotice(null);
    try {
      await procurementApi.sendPurchaseOrder(po.id, po.version);
      setNotice(`Заказ ${po.number} отмечен как отправленный`);
      await loadActiveTab();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Ошибка отправки заказа');
    }
  };

  const handleClaimTransition = async (claim: SupplierClaimDto, toStatus: string) => {
    setError(null);
    setNotice(null);
    try {
      await procurementApi.transitionClaim(claim.id, claim.version, toStatus);
      setNotice(`Претензия ${claim.number} переведена в статус «${labelStatus(toStatus)}»`);
      await loadActiveTab();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Ошибка смены статуса претензии');
    }
  };

  return (
    <Stack spacing={2.5}>
      <PageHeader
        title="Снабжение"
        subtitle={
          entityId
            ? `Потребности, заказы, поставки, счета и претензии (выбрано #${entityId})`
            : 'Потребности, заказы поставщикам, поставки, счета, претензии и план закупок'
        }
        actions={
          <Button
            variant="outlined"
            size="small"
            startIcon={<RefreshIcon />}
            onClick={() => void loadActiveTab()}
            disabled={loading}
          >
            Обновить
          </Button>
        }
      />

      {error && <Alert severity="error">{error}</Alert>}
      {notice && <Alert severity="success">{notice}</Alert>}

      <Paper variant="outlined">
        <Tabs
          value={tab}
          onChange={(_, v: ProcurementTab) => setTab(v)}
          variant="scrollable"
          scrollButtons="auto"
          aria-label="Разделы снабжения"
        >
          <Tab value="demands" label="Потребности" />
          <Tab value="orders" label="Заказы" />
          <Tab value="deliveries" label="Поставки" />
          <Tab value="invoices" label="Счета" />
          <Tab value="claims" label="Претензии" />
          <Tab value="plan" label="План закупок" />
        </Tabs>
      </Paper>

      {loading ? (
        <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}>
          <CircularProgress size={28} />
        </Box>
      ) : (
        <Paper variant="outlined">
          {tab === 'demands' && (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Номер</TableCell>
                    <TableCell>Наименование</TableCell>
                    <TableCell>Источник</TableCell>
                    <TableCell>Статус</TableCell>
                    <TableCell>Срок</TableCell>
                    <TableCell align="right">Действия</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {demands.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={6} align="center">
                        <Typography variant="body2" color="text.secondary" sx={{ py: 3 }}>
                          Потребности отсутствуют
                        </Typography>
                      </TableCell>
                    </TableRow>
                  ) : (
                    demands.map((d) => (
                      <TableRow key={d.id} hover selected={entityId === d.id}>
                        <TableCell>{d.number}</TableCell>
                        <TableCell>{d.title}</TableCell>
                        <TableCell>{d.sourceType}</TableCell>
                        <TableCell>
                          <Chip size="small" label={labelStatus(d.status)} />
                        </TableCell>
                        <TableCell>{d.requiredDate ?? '—'}</TableCell>
                        <TableCell align="right">
                          {d.status === 'DRAFT' && (
                            <Button size="small" onClick={() => void handleSubmitDemand(d)}>
                              На согласование
                            </Button>
                          )}
                        </TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
          )}

          {tab === 'orders' && (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Номер</TableCell>
                    <TableCell>Поставщик</TableCell>
                    <TableCell align="right">Сумма</TableCell>
                    <TableCell>Оплата</TableCell>
                    <TableCell>Статус</TableCell>
                    <TableCell align="right">Действия</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {orders.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={6} align="center">
                        <Typography variant="body2" color="text.secondary" sx={{ py: 3 }}>
                          Заказы поставщикам отсутствуют
                        </Typography>
                      </TableCell>
                    </TableRow>
                  ) : (
                    orders.map((po) => (
                      <TableRow key={po.id} hover>
                        <TableCell>{po.number}</TableCell>
                        <TableCell>{po.supplierName ?? `#${po.supplierId}`}</TableCell>
                        <TableCell align="right">
                          {po.totalAmount} {po.currency}
                        </TableCell>
                        <TableCell>{po.isPaid ? 'Оплачен' : 'Не оплачен'}</TableCell>
                        <TableCell>
                          <Chip size="small" label={labelStatus(po.status)} />
                        </TableCell>
                        <TableCell align="right">
                          {(po.status === 'DRAFT' || po.status === 'PENDING_APPROVAL') && (
                            <Button size="small" onClick={() => void handleApproveOrder(po)}>
                              Утвердить
                            </Button>
                          )}
                          {po.status === 'APPROVED' && (
                            <Button size="small" onClick={() => void handleSendOrder(po)}>
                              Отправить
                            </Button>
                          )}
                        </TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
          )}

          {tab === 'deliveries' && (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Номер поставки</TableCell>
                    <TableCell>Заказ</TableCell>
                    <TableCell>Дата</TableCell>
                    <TableCell>Статус</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {deliveries.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={4} align="center">
                        <Typography variant="body2" color="text.secondary" sx={{ py: 3 }}>
                          Поставки отсутствуют
                        </Typography>
                      </TableCell>
                    </TableRow>
                  ) : (
                    deliveries.map((dlv) => (
                      <TableRow key={dlv.id} hover>
                        <TableCell>{dlv.deliveryNumber}</TableCell>
                        <TableCell>{dlv.purchaseOrderNumber ?? `#${dlv.purchaseOrderId}`}</TableCell>
                        <TableCell>{dlv.deliveredDate}</TableCell>
                        <TableCell>
                          <Chip size="small" label={labelStatus(dlv.status)} />
                        </TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
          )}

          {tab === 'invoices' && (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Номер счёта</TableCell>
                    <TableCell>Дата</TableCell>
                    <TableCell>Поставщик</TableCell>
                    <TableCell align="right">Итого</TableCell>
                    <TableCell>Сверка</TableCell>
                    <TableCell>Статус</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {invoices.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={6} align="center">
                        <Typography variant="body2" color="text.secondary" sx={{ py: 3 }}>
                          Счета поставщиков отсутствуют
                        </Typography>
                      </TableCell>
                    </TableRow>
                  ) : (
                    invoices.map((inv) => (
                      <TableRow key={inv.id} hover>
                        <TableCell>{inv.invoiceNumber}</TableCell>
                        <TableCell>{inv.invoiceDate}</TableCell>
                        <TableCell>{inv.supplierName ?? `#${inv.supplierId}`}</TableCell>
                        <TableCell align="right">
                          {inv.calculatedTotal} {inv.currency}
                        </TableCell>
                        <TableCell>{inv.checkStatus ?? '—'}</TableCell>
                        <TableCell>
                          <Chip size="small" label={labelStatus(inv.status)} />
                        </TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
          )}

          {tab === 'claims' && (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Номер</TableCell>
                    <TableCell>Тип</TableCell>
                    <TableCell>Поставщик</TableCell>
                    <TableCell>Заголовок</TableCell>
                    <TableCell align="right">Сумма</TableCell>
                    <TableCell>Статус</TableCell>
                    <TableCell align="right">Действия</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {claims.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={7} align="center">
                        <Typography variant="body2" color="text.secondary" sx={{ py: 3 }}>
                          Претензии отсутствуют
                        </Typography>
                      </TableCell>
                    </TableRow>
                  ) : (
                    claims.map((c) => (
                      <TableRow key={c.id} hover>
                        <TableCell>{c.number}</TableCell>
                        <TableCell>{CLAIM_TYPE_LABELS[c.claimType] ?? c.claimType}</TableCell>
                        <TableCell>{c.supplierName ?? `#${c.supplierId}`}</TableCell>
                        <TableCell>{c.title}</TableCell>
                        <TableCell align="right">
                          {c.claimedAmount ? `${c.claimedAmount} ${c.currency}` : '—'}
                        </TableCell>
                        <TableCell>
                          <Chip size="small" label={labelStatus(c.status)} />
                        </TableCell>
                        <TableCell align="right">
                          {c.status === 'OPEN' && (
                            <Button size="small" onClick={() => void handleClaimTransition(c, 'SENT')}>
                              Отправить
                            </Button>
                          )}
                          {c.status === 'SENT' && (
                            <Button size="small" onClick={() => void handleClaimTransition(c, 'IN_REVIEW')}>
                              На рассмотрение
                            </Button>
                          )}
                        </TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
          )}

          {tab === 'plan' && (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Код</TableCell>
                    <TableCell>Номенклатура</TableCell>
                    <TableCell align="right">Потребность</TableCell>
                    <TableCell align="right">Доступно</TableCell>
                    <TableCell align="right">Заказано</TableCell>
                    <TableCell align="right">К закупке</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {plan.length === 0 ? (
                    <TableRow>
                      <TableCell colSpan={6} align="center">
                        <Typography variant="body2" color="text.secondary" sx={{ py: 3 }}>
                          План закупок пуст
                        </Typography>
                      </TableCell>
                    </TableRow>
                  ) : (
                    plan.map((item) => (
                      <TableRow key={item.nomenclatureId} hover>
                        <TableCell>{item.nomenclatureCode}</TableCell>
                        <TableCell>{item.nomenclatureName}</TableCell>
                        <TableCell align="right">{item.requiredQty} {item.unit}</TableCell>
                        <TableCell align="right">{item.availableForIssue}</TableCell>
                        <TableCell align="right">{item.orderedQty}</TableCell>
                        <TableCell align="right">{item.toPurchaseQty}</TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Paper>
      )}
    </Stack>
  );
}
