import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  FormControlLabel,
  Grid2 as Grid,
  MenuItem,
  Stack,
  Switch,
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
import AddIcon from '@mui/icons-material/Add';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import RefreshIcon from '@mui/icons-material/Refresh';
import { PageHeader } from '../../components/common/PageHeader';
import { ApiError } from '../../api/client';
import {
  catalogApi,
  type CatalogDocumentDto,
  type NomenclatureCardDto,
  type NomenclatureCategoryDto,
  type NomenclatureHistoryEntryDto,
  type NomenclatureMovementsPageDto,
  type NomenclatureReservationRowDto,
  type NomenclatureUsageDto,
} from './catalogApi';

type TabKey = 'overview' | 'stock' | 'movements' | 'reservations' | 'usage' | 'documents' | 'history' | 'categories';

interface CatalogScreenProps {
  entityId?: string;
  onNavigate?: (path: string) => void;
}

const TYPE_LABELS: Record<string, string> = {
  RAW_MATERIAL: 'Сырьё',
  MATERIAL: 'Материал',
  PURCHASED_COMPONENT: 'Покупной компонент',
  STANDARD_PRODUCT: 'Стандартное изделие',
  OWN_UNIT: 'Собственный узел',
  ASSEMBLY: 'Сборка',
  FINISHED_PRODUCT: 'Готовая продукция',
  TOOL: 'Инструмент',
  EQUIPMENT: 'Оборудование',
  CONSUMABLE: 'Расходник',
  SERVICE: 'Услуга',
  KIT: 'Комплект',
};

const PURPOSE_LABELS: Record<string, string> = {
  STORAGE: 'Хранение',
  RECEIVING: 'Приёмка',
  SHIPPING: 'Отгрузка',
  QUARANTINE: 'Карантин',
  DEFECT: 'Брак',
  TEMPORARY: 'Временная',
};

const MOVEMENT_LABELS: Record<string, string> = {
  RECEIPT: 'Приход',
  ISSUE: 'Выдача',
  RETURN: 'Возврат',
  WRITE_OFF: 'Списание',
  TRANSFER: 'Перемещение',
  ADJUSTMENT_IN: 'Корректировка (+)',
  ADJUSTMENT_OUT: 'Корректировка (−)',
};

export function CatalogScreen({ entityId, onNavigate }: CatalogScreenProps) {
  const [selectedId, setSelectedId] = useState(entityId ?? '');
  const [idInput, setIdInput] = useState(entityId ?? '');
  const [tab, setTab] = useState<TabKey>(entityId ? 'overview' : 'categories');

  const [card, setCard] = useState<NomenclatureCardDto | null>(null);
  const [categories, setCategories] = useState<NomenclatureCategoryDto[]>([]);
  const [movements, setMovements] = useState<NomenclatureMovementsPageDto | null>(null);
  const [reservations, setReservations] = useState<NomenclatureReservationRowDto[]>([]);
  const [usage, setUsage] = useState<NomenclatureUsageDto | null>(null);
  const [history, setHistory] = useState<NomenclatureHistoryEntryDto[]>([]);
  const [documents, setDocuments] = useState<CatalogDocumentDto[]>([]);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [editOpen, setEditOpen] = useState(false);
  const [editName, setEditName] = useState('');
  const [editArticle, setEditArticle] = useState('');
  const [editManufacturer, setEditManufacturer] = useState('');
  const [editCategoryId, setEditCategoryId] = useState('');
  const [editMinStock, setEditMinStock] = useState('0');
  const [editSafetyStock, setEditSafetyStock] = useState('0');
  const [editLeadTimeDays, setEditLeadTimeDays] = useState('0');
  const [editMinOrderQty, setEditMinOrderQty] = useState('1');
  const [editOrderMultiple, setEditOrderMultiple] = useState('1');
  const [saving, setSaving] = useState(false);

  const [catDialogOpen, setCatDialogOpen] = useState(false);
  const [editingCategory, setEditingCategory] = useState<NomenclatureCategoryDto | null>(null);
  const [catCode, setCatCode] = useState('');
  const [catName, setCatName] = useState('');
  const [catParentId, setCatParentId] = useState('');
  const [catArchived, setCatArchived] = useState(false);

  const formatErr = (err: unknown) =>
    err instanceof ApiError ? err.message : 'Не удалось выполнить запрос к каталогу';

  const loadCategories = useCallback(async () => {
    try {
      const list = await catalogApi.listCategories();
      setCategories(list);
    } catch (err) {
      setError(formatErr(err));
    }
  }, []);

  const loadCard = useCallback(async (id: string) => {
    if (!id.trim()) return;
    setLoading(true);
    setError(null);
    try {
      const data = await catalogApi.getCard(id.trim());
      setCard(data);
    } catch (err) {
      setCard(null);
      setError(formatErr(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadCategories();
  }, [loadCategories]);

  useEffect(() => {
    if (entityId) {
      setSelectedId(entityId);
      setIdInput(entityId);
      setTab('overview');
      void loadCard(entityId);
    }
  }, [entityId, loadCard]);

  useEffect(() => {
    if (!selectedId || !card) return;
    const run = async () => {
      try {
        if (tab === 'movements') {
          setMovements(await catalogApi.getMovements(selectedId));
        } else if (tab === 'reservations') {
          setReservations(await catalogApi.getReservations(selectedId));
        } else if (tab === 'usage') {
          setUsage(await catalogApi.getUsage(selectedId));
        } else if (tab === 'history') {
          setHistory(await catalogApi.getHistory(selectedId));
        } else if (tab === 'documents') {
          setDocuments(await catalogApi.getDocuments(selectedId));
        }
      } catch (err) {
        setError(formatErr(err));
      }
    };
    void run();
  }, [tab, selectedId, card]);

  const openEditCard = () => {
    if (!card) return;
    setEditName(card.item.name);
    setEditArticle(card.item.article ?? '');
    setEditManufacturer(card.item.manufacturer ?? '');
    setEditCategoryId(card.item.categoryId ?? '');
    setEditMinStock(card.item.minStock);
    setEditSafetyStock(card.item.safetyStock);
    setEditLeadTimeDays(String(card.item.leadTimeDays));
    setEditMinOrderQty(card.item.minOrderQty);
    setEditOrderMultiple(card.item.orderMultiple);
    setEditOpen(true);
  };

  const handleSaveCard = async () => {
    if (!card) return;
    setSaving(true);
    setError(null);
    try {
      const updated = await catalogApi.updateCard(card.item.id, {
        version: card.item.version,
        name: editName,
        description: card.item.description ?? null,
        categoryId: editCategoryId || null,
        article: editArticle || null,
        manufacturer: editManufacturer || null,
        manufacturerModel: card.item.manufacturerModel ?? null,
        weightKg: card.item.weightKg ?? null,
        lengthMm: card.item.lengthMm ?? null,
        widthMm: card.item.widthMm ?? null,
        heightMm: card.item.heightMm ?? null,
        storageConditions: card.item.storageConditions ?? null,
        productModelId: card.item.productModelId ?? null,
        minStock: editMinStock,
        safetyStock: editSafetyStock,
        leadTimeDays: Number(editLeadTimeDays) || 0,
        minOrderQty: editMinOrderQty,
        orderMultiple: editOrderMultiple,
        attributes: card.attributes.map((a) => ({ name: a.name, value: a.value, unit: a.unit ?? null })),
        allowedWarehouseIds: card.allowedWarehouses.map((w) => w.id),
      });
      setCard(updated);
      setEditOpen(false);
    } catch (err) {
      setError(formatErr(err));
    } finally {
      setSaving(false);
    }
  };

  const openCreateCategory = () => {
    setEditingCategory(null);
    setCatCode('');
    setCatName('');
    setCatParentId('');
    setCatArchived(false);
    setCatDialogOpen(true);
  };

  const openEditCategory = (cat: NomenclatureCategoryDto) => {
    setEditingCategory(cat);
    setCatCode(cat.code);
    setCatName(cat.name);
    setCatParentId(cat.parentId ?? '');
    setCatArchived(cat.archived);
    setCatDialogOpen(true);
  };

  const handleSaveCategory = async () => {
    setSaving(true);
    setError(null);
    try {
      if (editingCategory) {
        await catalogApi.updateCategory(editingCategory.id, {
          name: catName,
          parentId: catParentId || null,
          archived: catArchived,
          version: editingCategory.version,
        });
      } else {
        await catalogApi.createCategory({
          code: catCode,
          name: catName,
          parentId: catParentId || null,
        });
      }
      setCatDialogOpen(false);
      await loadCategories();
      if (selectedId) await loadCard(selectedId);
    } catch (err) {
      setError(formatErr(err));
    } finally {
      setSaving(false);
    }
  };

  const handleOpenById = () => {
    const trimmed = idInput.trim();
    if (!trimmed) return;
    setSelectedId(trimmed);
    setTab('overview');
    void loadCard(trimmed);
    onNavigate?.(`/catalog/${encodeURIComponent(trimmed)}`);
  };

  return (
    <Box>
      <PageHeader
        title={card ? card.item.name : 'Каталог номенклатуры'}
        subtitle={
          card
            ? `${card.item.code} · ${TYPE_LABELS[card.item.type] ?? card.item.type} · ${card.item.unit}`
            : 'Карточка номенклатуры (U021) и справочник категорий'
        }
        actions={
          <>
            <TextField
              size="small"
              label="ID позиции"
              value={idInput}
              onChange={(e) => setIdInput(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') handleOpenById();
              }}
              sx={{ width: 140 }}
            />
            <Button variant="outlined" onClick={handleOpenById}>
              Открыть
            </Button>
            {card && !card.item.archived && (
              <Button variant="contained" startIcon={<EditOutlinedIcon />} onClick={openEditCard}>
                Редактировать
              </Button>
            )}
            <Button
              variant="outlined"
              startIcon={<RefreshIcon />}
              onClick={() => {
                void loadCategories();
                if (selectedId) void loadCard(selectedId);
              }}
            >
              Обновить
            </Button>
          </>
        }
      />

      {error && (
        <Alert severity="error" sx={{ mb: 3 }} onClose={() => setError(null)}>
          {error}
        </Alert>
      )}

      <Card sx={{ mb: 3 }}>
        <Tabs
          value={tab}
          onChange={(_, next: TabKey) => setTab(next)}
          variant="scrollable"
          scrollButtons="auto"
          aria-label="Разделы карточки номенклатуры"
        >
          <Tab value="overview" label="Основное" disabled={!card} />
          <Tab value="stock" label="Остатки" disabled={!card} />
          <Tab
            value="movements"
            label={card ? `Движения (${card.counts.movements})` : 'Движения'}
            disabled={!card}
          />
          <Tab
            value="reservations"
            label={card ? `Резервы (${card.counts.activeReservations})` : 'Резервы'}
            disabled={!card}
          />
          <Tab value="usage" label="Применяемость" disabled={!card} />
          <Tab
            value="documents"
            label={card ? `Документы (${card.counts.documents})` : 'Документы'}
            disabled={!card}
          />
          <Tab
            value="history"
            label={card ? `История (${card.counts.history})` : 'История'}
            disabled={!card}
          />
          <Tab value="categories" label={`Категории (${categories.length})`} />
        </Tabs>
      </Card>

      {loading && (
        <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}>
          <CircularProgress />
        </Box>
      )}

      {!loading && tab === 'overview' && card && (
        <Grid container spacing={3}>
          <Grid size={{ xs: 12, md: 7 }}>
            <Card>
              <CardContent>
                <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 2 }}>
                  <Typography variant="h6">Реквизиты</Typography>
                  {card.item.archived && <Chip label="Архив" size="small" color="default" />}
                  {card.item.lotTracked && <Chip label="Партии" size="small" variant="outlined" />}
                  {card.item.serialTracked && <Chip label="Серийные" size="small" variant="outlined" />}
                </Stack>
                <Stack spacing={1.2}>
                  <Typography variant="body2"><strong>Код:</strong> {card.item.code}</Typography>
                  <Typography variant="body2"><strong>Категория:</strong> {card.category?.path ?? '—'}</Typography>
                  <Typography variant="body2"><strong>Артикул:</strong> {card.item.article ?? '—'}</Typography>
                  <Typography variant="body2"><strong>Производитель:</strong> {card.item.manufacturer ?? '—'}</Typography>
                  <Typography variant="body2"><strong>Модель:</strong> {card.item.manufacturerModel ?? '—'}</Typography>
                  <Typography variant="body2"><strong>Условия хранения:</strong> {card.item.storageConditions ?? '—'}</Typography>
                  <Typography variant="body2"><strong>Версия:</strong> {card.item.version}</Typography>
                </Stack>

                <Divider sx={{ my: 2 }} />
                <Typography variant="subtitle2" sx={{ mb: 1 }}>Характеристики</Typography>
                {card.attributes.length === 0 ? (
                  <Typography variant="body2" color="text.secondary">Характеристики не заполнены</Typography>
                ) : (
                  <Stack spacing={0.5}>
                    {card.attributes.map((attr) => (
                      <Typography key={attr.id} variant="body2">
                        <strong>{attr.name}:</strong> {attr.value} {attr.unit ?? ''}
                      </Typography>
                    ))}
                  </Stack>
                )}
              </CardContent>
            </Card>
          </Grid>

          <Grid size={{ xs: 12, md: 5 }}>
            <Card sx={{ mb: 3 }}>
              <CardContent>
                <Typography variant="h6" sx={{ mb: 2 }}>Сводка остатков</Typography>
                <Stack spacing={1}>
                  <Typography variant="body2"><strong>Физический:</strong> {card.stock.physicalQty} {card.item.unit}</Typography>
                  <Typography variant="body2"><strong>Доступный:</strong> {card.stock.availableQty} {card.item.unit}</Typography>
                  <Typography variant="body2"><strong>В резерве:</strong> {card.stock.reservedQty} {card.item.unit}</Typography>
                  <Typography variant="body2"><strong>В карантине:</strong> {card.stock.quarantineQty} {card.item.unit}</Typography>
                  <Typography variant="body2"><strong>Брак:</strong> {card.stock.defectQty} {card.item.unit}</Typography>
                  <Typography variant="body2"><strong>В пути:</strong> {card.stock.inTransitQty} {card.item.unit}</Typography>
                </Stack>
                {card.stock.belowMinStock && (
                  <Alert severity="error" sx={{ mt: 2 }}>Доступный остаток ниже минимального запаса</Alert>
                )}
                {!card.stock.belowMinStock && card.stock.belowSafetyStock && (
                  <Alert severity="warning" sx={{ mt: 2 }}>Доступный остаток ниже страхового запаса</Alert>
                )}
                {card.demandSuggestion && (
                  <Alert severity="info" sx={{ mt: 2 }}>
                    Рекомендуется к заказу: <strong>{card.demandSuggestion.suggestedQty} {card.item.unit}</strong>{' '}
                    (дефицит {card.demandSuggestion.deficitQty})
                  </Alert>
                )}
              </CardContent>
            </Card>

            <Card>
              <CardContent>
                <Typography variant="h6" sx={{ mb: 1.5 }}>Допустимые склады</Typography>
                {card.allowedWarehouses.length === 0 ? (
                  <Typography variant="body2" color="text.secondary">Ограничений по складам нет</Typography>
                ) : (
                  <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                    {card.allowedWarehouses.map((wh) => (
                      <Chip key={wh.id} label={`${wh.code} · ${wh.name}`} size="small" />
                    ))}
                  </Stack>
                )}
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      )}

      {!loading && tab === 'stock' && card && (
        <Card>
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Ячейка</TableCell>
                  <TableCell>Назначение</TableCell>
                  <TableCell>Партия / серийный</TableCell>
                  <TableCell align="right">Физический</TableCell>
                  <TableCell align="right">Резерв</TableCell>
                  <TableCell align="right">Доступный</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {card.stockRows.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={6} align="center">Остатков нет</TableCell>
                  </TableRow>
                ) : (
                  card.stockRows.map((row) => (
                    <TableRow key={row.id}>
                      <TableCell>{row.locationCode}</TableCell>
                      <TableCell>{PURPOSE_LABELS[row.locationPurpose] ?? row.locationPurpose}</TableCell>
                      <TableCell>{row.serialNumber ?? row.lotNumber ?? '—'}</TableCell>
                      <TableCell align="right">{row.physicalQty}</TableCell>
                      <TableCell align="right">{row.reservedQty}</TableCell>
                      <TableCell align="right">{row.availableQty}</TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Card>
      )}

      {!loading && tab === 'movements' && card && (
        <Card>
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Тип</TableCell>
                  <TableCell>Откуда → Куда</TableCell>
                  <TableCell align="right">Количество</TableCell>
                  <TableCell>Документ</TableCell>
                  <TableCell>Автор</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {!movements || movements.items.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5} align="center">Движений нет</TableCell>
                  </TableRow>
                ) : (
                  movements.items.map((m) => (
                    <TableRow key={m.id}>
                      <TableCell>{MOVEMENT_LABELS[m.type] ?? m.type}</TableCell>
                      <TableCell>{m.fromLocationCode ?? '—'} → {m.toLocationCode ?? '—'}</TableCell>
                      <TableCell align="right">{m.quantity}</TableCell>
                      <TableCell>{m.documentType} #{m.documentId}</TableCell>
                      <TableCell>{m.createdByName}</TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Card>
      )}

      {!loading && tab === 'reservations' && card && (
        <Card>
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Номер</TableCell>
                  <TableCell>Основание</TableCell>
                  <TableCell>Склад / ячейка</TableCell>
                  <TableCell align="right">Количество</TableCell>
                  <TableCell>Статус</TableCell>
                  <TableCell>Владелец</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {reservations.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={6} align="center">Резервов нет</TableCell>
                  </TableRow>
                ) : (
                  reservations.map((r) => (
                    <TableRow key={r.id}>
                      <TableCell>{r.number}</TableCell>
                      <TableCell>{r.reasonLabel}</TableCell>
                      <TableCell>{r.warehouseName}{r.locationCode ? ` / ${r.locationCode}` : ''}</TableCell>
                      <TableCell align="right">{r.quantity}</TableCell>
                      <TableCell>{r.status}</TableCell>
                      <TableCell>{r.ownerName}</TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Card>
      )}

      {!loading && tab === 'usage' && card && (
        <Card>
          <CardContent>
            <Typography variant="h6" sx={{ mb: 1.5 }}>Ограничения архивирования</Typography>
            {usage && usage.archiveBlockers.length > 0 ? (
              <Stack spacing={1}>
                {usage.archiveBlockers.map((b) => (
                  <Alert key={b} severity="warning">{b}</Alert>
                ))}
              </Stack>
            ) : (
              <Typography variant="body2" color="text.secondary">
                Активных ограничений со стороны склада нет. Связи с BOM, потребностями, закупками и производством будут подключены после миграций смежных модулей.
              </Typography>
            )}
          </CardContent>
        </Card>
      )}

      {!loading && tab === 'documents' && card && (
        <Card>
          <CardContent>
            {documents.length === 0 ? (
              <Typography variant="body2" color="text.secondary">
                Связанные документы отсутствуют (интеграция DMS ожидает миграции схемы dms).
              </Typography>
            ) : (
              <Stack spacing={1}>
                {documents.map((doc) => (
                  <Typography key={doc.id} variant="body2">
                    {doc.number ? `${doc.number} · ` : ''}{doc.title} ({doc.status})
                  </Typography>
                ))}
              </Stack>
            )}
          </CardContent>
        </Card>
      )}

      {!loading && tab === 'history' && card && (
        <Card>
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Событие</TableCell>
                  <TableCell>Подробности</TableCell>
                  <TableCell>Пользователь</TableCell>
                  <TableCell>Время</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {history.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={4} align="center">История изменений пуста</TableCell>
                  </TableRow>
                ) : (
                  history.map((h) => (
                    <TableRow key={h.id}>
                      <TableCell>{h.title}</TableCell>
                      <TableCell>{h.details ?? '—'}</TableCell>
                      <TableCell>{h.userName ?? '—'}</TableCell>
                      <TableCell>{h.createdAt}</TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Card>
      )}

      {!loading && tab === 'categories' && (
        <Card>
          <CardContent sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <Typography variant="h6">Категории номенклатуры</Typography>
            <Button variant="contained" size="small" startIcon={<AddIcon />} onClick={openCreateCategory}>
              Добавить категорию
            </Button>
          </CardContent>
          <TableContainer>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Код</TableCell>
                  <TableCell>Путь</TableCell>
                  <TableCell>Статус</TableCell>
                  <TableCell align="right">Действия</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {categories.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={4} align="center">Категории ещё не созданы</TableCell>
                  </TableRow>
                ) : (
                  categories.map((cat) => (
                    <TableRow key={cat.id}>
                      <TableCell>{cat.code}</TableCell>
                      <TableCell>{cat.path}</TableCell>
                      <TableCell>
                        <Chip
                          label={cat.archived ? 'Архив' : 'Активна'}
                          size="small"
                          color={cat.archived ? 'default' : 'success'}
                          variant="outlined"
                        />
                      </TableCell>
                      <TableCell align="right">
                        <Button size="small" onClick={() => openEditCategory(cat)}>
                          Изменить
                        </Button>
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Card>
      )}

      <Dialog open={editOpen} onClose={() => setEditOpen(false)} fullWidth maxWidth="sm">
        <DialogTitle>Редактирование карточки</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField label="Наименование" value={editName} onChange={(e) => setEditName(e.target.value)} required fullWidth />
            <TextField select label="Категория" value={editCategoryId} onChange={(e) => setEditCategoryId(e.target.value)} fullWidth>
              <MenuItem value="">Без категории</MenuItem>
              {categories.filter((c) => !c.archived || c.id === editCategoryId).map((c) => (
                <MenuItem key={c.id} value={c.id}>{c.path}</MenuItem>
              ))}
            </TextField>
            <TextField label="Артикул" value={editArticle} onChange={(e) => setEditArticle(e.target.value)} fullWidth />
            <TextField label="Производитель" value={editManufacturer} onChange={(e) => setEditManufacturer(e.target.value)} fullWidth />
            <Stack direction="row" spacing={2}>
              <TextField label="Мин. запас" value={editMinStock} onChange={(e) => setEditMinStock(e.target.value)} fullWidth />
              <TextField label="Страховой запас" value={editSafetyStock} onChange={(e) => setEditSafetyStock(e.target.value)} fullWidth />
            </Stack>
            <Stack direction="row" spacing={2}>
              <TextField label="Срок поставки (дн.)" value={editLeadTimeDays} onChange={(e) => setEditLeadTimeDays(e.target.value)} fullWidth />
              <TextField label="Мин. партия" value={editMinOrderQty} onChange={(e) => setEditMinOrderQty(e.target.value)} fullWidth />
              <TextField label="Кратность" value={editOrderMultiple} onChange={(e) => setEditOrderMultiple(e.target.value)} fullWidth />
            </Stack>
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setEditOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={handleSaveCard} disabled={saving}>Сохранить</Button>
        </DialogActions>
      </Dialog>

      <Dialog open={catDialogOpen} onClose={() => setCatDialogOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>{editingCategory ? 'Изменить категорию' : 'Новая категория'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField
              label="Код"
              value={catCode}
              onChange={(e) => setCatCode(e.target.value)}
              disabled={Boolean(editingCategory)}
              required
              fullWidth
            />
            <TextField
              label="Название"
              value={catName}
              onChange={(e) => setCatName(e.target.value)}
              required
              fullWidth
            />
            <TextField
              select
              label="Родительская категория"
              value={catParentId}
              onChange={(e) => setCatParentId(e.target.value)}
              fullWidth
            >
              <MenuItem value="">Корневой уровень</MenuItem>
              {categories
                .filter((c) => c.id !== editingCategory?.id && (!c.archived || c.id === catParentId))
                .map((c) => (
                  <MenuItem key={c.id} value={c.id}>{c.path}</MenuItem>
                ))}
            </TextField>
            {editingCategory && (
              <FormControlLabel
                control={<Switch checked={catArchived} onChange={(e) => setCatArchived(e.target.checked)} />}
                label="В архиве"
              />
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCatDialogOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={handleSaveCategory} disabled={saving}>Сохранить</Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
