import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  FormControlLabel,
  Grid,
  MenuItem,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import PersonAddAlt1OutlinedIcon from '@mui/icons-material/PersonAddAlt1Outlined';
import RefreshIcon from '@mui/icons-material/Refresh';
import {
  crmApi,
  type CounterpartyDto,
  type CounterpartyKind,
  type CreateCounterpartyContactRequest,
  type CreateCounterpartyRequest,
} from './crmApi';

const KIND_LABELS: Record<CounterpartyKind, string> = {
  CUSTOMER: 'Заказчик',
  PARTNER: 'Партнёр',
  SUPPLIER: 'Поставщик',
  OTHER: 'Прочий',
};

const KIND_OPTIONS: CounterpartyKind[] = ['CUSTOMER', 'PARTNER', 'SUPPLIER', 'OTHER'];

type ArchivedFilter = 'all' | 'active' | 'archived';

interface CounterpartyFormState {
  name: string;
  kind: CounterpartyKind;
  inn: string;
  kpp: string;
  ogrn: string;
  email: string;
  phone: string;
  address: string;
  notes: string;
  archived: boolean;
}

const EMPTY_FORM: CounterpartyFormState = {
  name: '',
  kind: 'CUSTOMER',
  inn: '',
  kpp: '',
  ogrn: '',
  email: '',
  phone: '',
  address: '',
  notes: '',
  archived: false,
};

interface ContactFormState {
  fullName: string;
  position: string;
  email: string;
  phone: string;
  isPrimary: boolean;
  notes: string;
}

const EMPTY_CONTACT: ContactFormState = {
  fullName: '',
  position: '',
  email: '',
  phone: '',
  isPrimary: false,
  notes: '',
};

function getErrorInfo(err: unknown): { message: string; code?: string } {
  if (err && typeof err === 'object') {
    const record = err as { message?: string; code?: string };
    return {
      message: record.message || 'Не удалось выполнить операцию',
      code: record.code,
    };
  }
  return { message: 'Не удалось выполнить операцию' };
}

function toNullable(value: string): string | null {
  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : null;
}

export interface CrmScreenProps {
  entityId?: string;
  onNavigate?: (path: string) => void;
}

export function CrmScreen({ entityId }: CrmScreenProps) {
  const [items, setItems] = useState<CounterpartyDto[]>([]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [search, setSearch] = useState('');
  const [kindFilter, setKindFilter] = useState<CounterpartyKind | ''>('');
  const [archivedFilter, setArchivedFilter] = useState<ArchivedFilter>('active');
  const [selected, setSelected] = useState<CounterpartyDto | null>(null);

  // Create / Edit counterparty dialog
  const [cpDialogOpen, setCpDialogOpen] = useState(false);
  const [editingCp, setEditingCp] = useState<CounterpartyDto | null>(null);
  const [cpForm, setCpForm] = useState<CounterpartyFormState>(EMPTY_FORM);
  const [cpSaving, setCpSaving] = useState(false);
  const [cpError, setCpError] = useState<string | null>(null);
  const [cpConflict, setCpConflict] = useState(false);

  // Add contact dialog
  const [contactDialogOpen, setContactDialogOpen] = useState(false);
  const [contactForm, setContactForm] = useState<ContactFormState>(EMPTY_CONTACT);
  const [contactSaving, setContactSaving] = useState(false);
  const [contactError, setContactError] = useState<string | null>(null);

  const archivedParam =
    archivedFilter === 'all' ? undefined : archivedFilter === 'archived';

  const loadList = useCallback(
    async (cursor?: string | null, append = false) => {
      if (append) {
        setLoadingMore(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        const page = await crmApi.listCounterparties({
          kind: kindFilter,
          search,
          archived: archivedParam,
          limit: 50,
          cursor,
        });
        setItems((prev) => (append ? [...prev, ...page.items] : page.items));
        setNextCursor(page.nextCursor ?? null);
        setSelected((prev) => {
          if (entityId) {
            return page.items.find((x) => x.id === entityId) ?? prev;
          }
          if (!prev) return null;
          return page.items.find((x) => x.id === prev.id) ?? prev;
        });
      } catch (err) {
        setError(getErrorInfo(err).message);
      } finally {
        setLoading(false);
        setLoadingMore(false);
      }
    },
    [kindFilter, search, archivedParam, entityId],
  );

  useEffect(() => {
    void loadList();
  }, [loadList]);

  useEffect(() => {
    if (!entityId) return;
    let active = true;
    crmApi
      .getCounterparty(entityId)
      .then((cp) => {
        if (active) setSelected(cp);
      })
      .catch(() => {
        // Ошибка отобразится при ручном обновлении или списке.
      });
    return () => {
      active = false;
    };
  }, [entityId]);

  const openCreateDialog = () => {
    setEditingCp(null);
    setCpForm(EMPTY_FORM);
    setCpError(null);
    setCpConflict(false);
    setCpDialogOpen(true);
  };

  const openEditDialog = (cp: CounterpartyDto) => {
    setEditingCp(cp);
    setCpForm({
      name: cp.name,
      kind: cp.kind,
      inn: cp.inn ?? '',
      kpp: cp.kpp ?? '',
      ogrn: cp.ogrn ?? '',
      email: cp.email ?? '',
      phone: cp.phone ?? '',
      address: cp.address ?? '',
      notes: cp.notes ?? '',
      archived: cp.archived,
    });
    setCpError(null);
    setCpConflict(false);
    setCpDialogOpen(true);
  };

  const handleSaveCounterparty = async () => {
    if (!cpForm.name.trim()) {
      setCpError('Наименование контрагента обязательно');
      return;
    }
    setCpSaving(true);
    setCpError(null);
    setCpConflict(false);

    const payload: CreateCounterpartyRequest = {
      name: cpForm.name.trim(),
      kind: cpForm.kind,
      inn: toNullable(cpForm.inn),
      kpp: toNullable(cpForm.kpp),
      ogrn: toNullable(cpForm.ogrn),
      email: toNullable(cpForm.email),
      phone: toNullable(cpForm.phone),
      address: toNullable(cpForm.address),
      notes: toNullable(cpForm.notes),
    };

    try {
      const saved = editingCp
        ? await crmApi.updateCounterparty(editingCp.id, {
            ...payload,
            archived: cpForm.archived,
            version: editingCp.version,
          })
        : await crmApi.createCounterparty(payload);
      setCpDialogOpen(false);
      setSelected(saved);
      await loadList();
    } catch (err) {
      const info = getErrorInfo(err);
      setCpError(info.message);
      setCpConflict(info.code === 'VERSION_CONFLICT');
    } finally {
      setCpSaving(false);
    }
  };

  const handleRefreshEditing = async () => {
    if (!editingCp) return;
    try {
      const fresh = await crmApi.getCounterparty(editingCp.id);
      setEditingCp(fresh);
      setSelected(fresh);
      setCpForm({
        name: fresh.name,
        kind: fresh.kind,
        inn: fresh.inn ?? '',
        kpp: fresh.kpp ?? '',
        ogrn: fresh.ogrn ?? '',
        email: fresh.email ?? '',
        phone: fresh.phone ?? '',
        address: fresh.address ?? '',
        notes: fresh.notes ?? '',
        archived: fresh.archived,
      });
      setCpConflict(false);
      setCpError('Загружена актуальная версия. Проверьте данные и сохраните повторно.');
    } catch (err) {
      setCpError(getErrorInfo(err).message);
    }
  };

  const openAddContact = () => {
    setContactForm(EMPTY_CONTACT);
    setContactError(null);
    setContactDialogOpen(true);
  };

  const handleSaveContact = async () => {
    if (!selected) return;
    if (!contactForm.fullName.trim()) {
      setContactError('ФИО контакта обязательно');
      return;
    }
    setContactSaving(true);
    setContactError(null);

    const payload: CreateCounterpartyContactRequest = {
      fullName: contactForm.fullName.trim(),
      position: toNullable(contactForm.position),
      email: toNullable(contactForm.email),
      phone: toNullable(contactForm.phone),
      isPrimary: contactForm.isPrimary,
      notes: toNullable(contactForm.notes),
    };

    try {
      const created = await crmApi.addContact(selected.id, payload);
      setSelected((prev) =>
        prev
          ? {
              ...prev,
              contacts: [...prev.contacts, created].sort(
                (a, b) => Number(b.isPrimary) - Number(a.isPrimary) || Number(a.id) - Number(b.id),
              ),
            }
          : prev,
      );
      setItems((prev) =>
        prev.map((cp) =>
          cp.id === selected.id
            ? {
                ...cp,
                contacts: [...cp.contacts, created].sort(
                  (a, b) => Number(b.isPrimary) - Number(a.isPrimary) || Number(a.id) - Number(b.id),
                ),
              }
            : cp,
        ),
      );
      setContactDialogOpen(false);
    } catch (err) {
      setContactError(getErrorInfo(err).message);
    } finally {
      setContactSaving(false);
    }
  };

  return (
    <Box sx={{ p: 2 }}>
      <Stack direction="row" alignItems="center" justifyContent="space-between" spacing={2} sx={{ mb: 2 }}>
        <Box>
          <Typography variant="h5" component="h1">
            Контрагенты и контакты
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Справочник заказчиков, партнёров и контактных лиц (CRM)
          </Typography>
        </Box>
        <Stack direction="row" spacing={1}>
          <Button
            variant="outlined"
            startIcon={<RefreshIcon />}
            onClick={() => void loadList()}
            disabled={loading}
          >
            Обновить
          </Button>
          <Button variant="contained" startIcon={<AddIcon />} onClick={openCreateDialog}>
            Новый контрагент
          </Button>
        </Stack>
      </Stack>

      <Paper variant="outlined" sx={{ p: 2, mb: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
          <TextField
            size="small"
            label="Поиск по наименованию или ИНН"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            sx={{ minWidth: 260, flex: 1 }}
          />
          <TextField
            select
            size="small"
            label="Вид"
            value={kindFilter}
            onChange={(e) => setKindFilter(e.target.value as CounterpartyKind | '')}
            sx={{ minWidth: 170 }}
          >
            <MenuItem value="">Все виды</MenuItem>
            {KIND_OPTIONS.map((k) => (
              <MenuItem key={k} value={k}>
                {KIND_LABELS[k]}
              </MenuItem>
            ))}
          </TextField>
          <TextField
            select
            size="small"
            label="Статус"
            value={archivedFilter}
            onChange={(e) => setArchivedFilter(e.target.value as ArchivedFilter)}
            sx={{ minWidth: 160 }}
          >
            <MenuItem value="active">Активные</MenuItem>
            <MenuItem value="archived">Архивные</MenuItem>
            <MenuItem value="all">Все</MenuItem>
          </TextField>
        </Stack>
      </Paper>

      {error && (
        <Alert severity="error" sx={{ mb: 2 }}>
          {error}
        </Alert>
      )}

      <Grid container spacing={2}>
        <Grid item xs={12} md={selected ? 7 : 12}>
          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Наименование</TableCell>
                  <TableCell>Вид</TableCell>
                  <TableCell>ИНН</TableCell>
                  <TableCell>Контакты</TableCell>
                  <TableCell>Статус</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {loading && items.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5} align="center" sx={{ py: 4 }}>
                      <CircularProgress size={24} />
                    </TableCell>
                  </TableRow>
                ) : items.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5} align="center" sx={{ py: 4 }}>
                      <Typography color="text.secondary">Контрагенты не найдены</Typography>
                    </TableCell>
                  </TableRow>
                ) : (
                  items.map((cp) => (
                    <TableRow
                      key={cp.id}
                      hover
                      selected={selected?.id === cp.id}
                      onClick={() => setSelected(cp)}
                      sx={{ cursor: 'pointer' }}
                    >
                      <TableCell>{cp.name}</TableCell>
                      <TableCell>{KIND_LABELS[cp.kind]}</TableCell>
                      <TableCell>{cp.inn || '—'}</TableCell>
                      <TableCell>{cp.contacts.length}</TableCell>
                      <TableCell>
                        <Chip
                          size="small"
                          label={cp.archived ? 'Архив' : 'Активен'}
                          color={cp.archived ? 'default' : 'success'}
                          variant="outlined"
                        />
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
            {nextCursor && (
              <Box sx={{ p: 1.5, textAlign: 'center' }}>
                <Button
                  size="small"
                  onClick={() => void loadList(nextCursor, true)}
                  disabled={loadingMore}
                >
                  {loadingMore ? 'Загрузка…' : 'Загрузить ещё'}
                </Button>
              </Box>
            )}
          </TableContainer>
        </Grid>

        {selected && (
          <Grid item xs={12} md={5}>
            <Paper variant="outlined" sx={{ p: 2 }}>
              <Stack direction="row" justifyContent="space-between" alignItems="flex-start" spacing={1}>
                <Box>
                  <Typography variant="h6">{selected.name}</Typography>
                  <Stack direction="row" spacing={1} sx={{ mt: 0.5 }}>
                    <Chip size="small" label={KIND_LABELS[selected.kind]} />
                    <Chip
                      size="small"
                      label={selected.archived ? 'Архив' : 'Активен'}
                      color={selected.archived ? 'default' : 'success'}
                      variant="outlined"
                    />
                    <Chip size="small" variant="outlined" label={`v${selected.version}`} />
                  </Stack>
                </Box>
                <Button
                  size="small"
                  variant="outlined"
                  startIcon={<EditOutlinedIcon />}
                  onClick={() => openEditDialog(selected)}
                >
                  Изменить
                </Button>
              </Stack>

              <Divider sx={{ my: 2 }} />

              <Stack spacing={0.75} sx={{ mb: 2 }}>
                <Typography variant="body2">
                  <strong>ИНН / КПП / ОГРН:</strong> {selected.inn || '—'} / {selected.kpp || '—'} /{' '}
                  {selected.ogrn || '—'}
                </Typography>
                <Typography variant="body2">
                  <strong>Email:</strong> {selected.email || '—'}
                </Typography>
                <Typography variant="body2">
                  <strong>Телефон:</strong> {selected.phone || '—'}
                </Typography>
                <Typography variant="body2">
                  <strong>Адрес:</strong> {selected.address || '—'}
                </Typography>
                {selected.notes && (
                  <Typography variant="body2">
                    <strong>Заметки:</strong> {selected.notes}
                  </Typography>
                )}
              </Stack>

              <Divider sx={{ my: 2 }} />

              <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 1.5 }}>
                <Typography variant="subtitle1">Контактные лица ({selected.contacts.length})</Typography>
                <Button
                  size="small"
                  startIcon={<PersonAddAlt1OutlinedIcon />}
                  onClick={openAddContact}
                >
                  Добавить контакт
                </Button>
              </Stack>

              {selected.contacts.length === 0 ? (
                <Typography variant="body2" color="text.secondary">
                  Контактные лица не добавлены
                </Typography>
              ) : (
                <Stack spacing={1}>
                  {selected.contacts.map((c) => (
                    <Paper key={c.id} variant="outlined" sx={{ p: 1.25 }}>
                      <Stack direction="row" justifyContent="space-between" alignItems="center">
                        <Typography variant="body2" fontWeight={600}>
                          {c.fullName}
                        </Typography>
                        {c.isPrimary && <Chip size="small" color="primary" label="Основной" />}
                      </Stack>
                      {c.position && (
                        <Typography variant="caption" color="text.secondary" display="block">
                          {c.position}
                        </Typography>
                      )}
                      {(c.email || c.phone) && (
                        <Typography variant="caption" display="block">
                          {[c.email, c.phone].filter(Boolean).join(' · ')}
                        </Typography>
                      )}
                      {c.notes && (
                        <Typography variant="caption" color="text.secondary" display="block">
                          {c.notes}
                        </Typography>
                      )}
                    </Paper>
                  ))}
                </Stack>
              )}
            </Paper>
          </Grid>
        )}
      </Grid>

      <Dialog open={cpDialogOpen} onClose={() => setCpDialogOpen(false)} fullWidth maxWidth="sm">
        <DialogTitle>{editingCp ? 'Изменение контрагента' : 'Новый контрагент'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            {cpError && (
              <Alert
                severity={cpConflict ? 'warning' : 'error'}
                action={
                  cpConflict ? (
                    <Button color="inherit" size="small" onClick={() => void handleRefreshEditing()}>
                      Обновить
                    </Button>
                  ) : undefined
                }
              >
                {cpError}
              </Alert>
            )}
            <TextField
              required
              label="Наименование"
              value={cpForm.name}
              onChange={(e) => setCpForm((s) => ({ ...s, name: e.target.value }))}
              fullWidth
            />
            <TextField
              select
              label="Вид контрагента"
              value={cpForm.kind}
              onChange={(e) => setCpForm((s) => ({ ...s, kind: e.target.value as CounterpartyKind }))}
              fullWidth
            >
              {KIND_OPTIONS.map((k) => (
                <MenuItem key={k} value={k}>
                  {KIND_LABELS[k]}
                </MenuItem>
              ))}
            </TextField>
            <Stack direction="row" spacing={1.5}>
              <TextField
                label="ИНН"
                value={cpForm.inn}
                onChange={(e) => setCpForm((s) => ({ ...s, inn: e.target.value }))}
                fullWidth
              />
              <TextField
                label="КПП"
                value={cpForm.kpp}
                onChange={(e) => setCpForm((s) => ({ ...s, kpp: e.target.value }))}
                fullWidth
              />
              <TextField
                label="ОГРН"
                value={cpForm.ogrn}
                onChange={(e) => setCpForm((s) => ({ ...s, ogrn: e.target.value }))}
                fullWidth
              />
            </Stack>
            <Stack direction="row" spacing={1.5}>
              <TextField
                label="Email"
                value={cpForm.email}
                onChange={(e) => setCpForm((s) => ({ ...s, email: e.target.value }))}
                fullWidth
              />
              <TextField
                label="Телефон"
                value={cpForm.phone}
                onChange={(e) => setCpForm((s) => ({ ...s, phone: e.target.value }))}
                fullWidth
              />
            </Stack>
            <TextField
              label="Адрес"
              value={cpForm.address}
              onChange={(e) => setCpForm((s) => ({ ...s, address: e.target.value }))}
              fullWidth
            />
            <TextField
              label="Заметки"
              value={cpForm.notes}
              onChange={(e) => setCpForm((s) => ({ ...s, notes: e.target.value }))}
              multiline
              minRows={2}
              fullWidth
            />
            {editingCp && (
              <FormControlLabel
                control={
                  <Checkbox
                    checked={cpForm.archived}
                    onChange={(e) => setCpForm((s) => ({ ...s, archived: e.target.checked }))}
                  />
                }
                label="В архиве"
              />
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCpDialogOpen(false)} disabled={cpSaving}>
            Отмена
          </Button>
          <Button variant="contained" onClick={() => void handleSaveCounterparty()} disabled={cpSaving}>
            Сохранить
          </Button>
        </DialogActions>
      </Dialog>

      <Dialog
        open={contactDialogOpen}
        onClose={() => setContactDialogOpen(false)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>Новое контактное лицо</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            {contactError && <Alert severity="error">{contactError}</Alert>}
            <TextField
              required
              label="ФИО"
              value={contactForm.fullName}
              onChange={(e) => setContactForm((s) => ({ ...s, fullName: e.target.value }))}
              fullWidth
            />
            <TextField
              label="Должность"
              value={contactForm.position}
              onChange={(e) => setContactForm((s) => ({ ...s, position: e.target.value }))}
              fullWidth
            />
            <Stack direction="row" spacing={1.5}>
              <TextField
                label="Email"
                value={contactForm.email}
                onChange={(e) => setContactForm((s) => ({ ...s, email: e.target.value }))}
                fullWidth
              />
              <TextField
                label="Телефон"
                value={contactForm.phone}
                onChange={(e) => setContactForm((s) => ({ ...s, phone: e.target.value }))}
                fullWidth
              />
            </Stack>
            <TextField
              label="Заметки"
              value={contactForm.notes}
              onChange={(e) => setContactForm((s) => ({ ...s, notes: e.target.value }))}
              multiline
              minRows={2}
              fullWidth
            />
            <FormControlLabel
              control={
                <Checkbox
                  checked={contactForm.isPrimary}
                  onChange={(e) => setContactForm((s) => ({ ...s, isPrimary: e.target.checked }))}
                />
              }
              label="Основной контакт"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setContactDialogOpen(false)} disabled={contactSaving}>
            Отмена
          </Button>
          <Button variant="contained" onClick={() => void handleSaveContact()} disabled={contactSaving}>
            Добавить
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
