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
  Grid2 as Grid,
  MenuItem,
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
import AddIcon from '@mui/icons-material/Add';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import DownloadIcon from '@mui/icons-material/Download';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import HistoryIcon from '@mui/icons-material/History';
import RefreshIcon from '@mui/icons-material/Refresh';
import UploadFileIcon from '@mui/icons-material/UploadFile';
import { ApiError } from '../../api/client';
import { PageHeader } from '../../components/common/PageHeader';
import { dmsApi } from './dmsApi';
import {
  CONFIDENTIALITY_LABELS,
  DOC_STATUS_LABELS,
  DOC_TYPE_LABELS,
  HISTORY_ACTION_LABELS,
  LINK_TYPE_LABELS,
  VERSION_STATUS_LABELS,
  type DocumentConfidentiality,
  type DocumentDownloadLogDto,
  type DocumentDto,
  type DocumentLinkType,
  type DocumentStatus,
  type DocumentTemplateDto,
  type DocumentType,
  type DocumentVersionDto,
  type DocumentVersionHistoryDto,
} from './dmsTypes';

interface DmsScreenProps {
  entityId?: string;
  onNavigate?: (path: string) => void;
}

type RegistryTab = 'documents' | 'templates';
type CardTab = 'overview' | 'versions' | 'links' | 'downloads';
type TransitionAction = 'approve' | 'activate' | 'cancel';

function extractErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError) {
    return err.traceId ? `${err.message} (код: ${err.traceId})` : err.message;
  }
  if (err instanceof Error && err.message) {
    return err.message;
  }
  return fallback;
}

function formatDateTime(value?: string | null): string {
  if (!value) return '—';
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString('ru-RU');
}

function formatFileSize(bytesStr?: string | null): string {
  if (!bytesStr) return '—';
  const n = Number(bytesStr);
  if (!Number.isFinite(n)) return bytesStr;
  if (n < 1024) return `${n} Б`;
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} КБ`;
  return `${(n / (1024 * 1024)).toFixed(2)} МБ`;
}

function statusChipColor(status: string): 'default' | 'success' | 'info' | 'warning' | 'error' {
  switch (status) {
    case 'ACTIVE':
      return 'success';
    case 'APPROVED':
      return 'info';
    case 'ON_APPROVAL':
    case 'REPLACED':
      return 'warning';
    case 'REJECTED':
    case 'CANCELLED':
      return 'error';
    default:
      return 'default';
  }
}

export function DmsScreen({ entityId, onNavigate }: DmsScreenProps) {
  const [selectedId, setSelectedId] = useState<string>(entityId ?? '');
  const [registryTab, setRegistryTab] = useState<RegistryTab>('documents');
  const [cardTab, setCardTab] = useState<CardTab>('overview');

  // Registry state
  const [documents, setDocuments] = useState<DocumentDto[]>([]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loadingList, setLoadingList] = useState(false);
  const [filterSearch, setFilterSearch] = useState('');
  const [filterStatus, setFilterStatus] = useState('');
  const [filterType, setFilterType] = useState('');
  const [filterConf, setFilterConf] = useState('');

  // Templates state
  const [templates, setTemplates] = useState<DocumentTemplateDto[]>([]);
  const [loadingTemplates, setLoadingTemplates] = useState(false);

  // Selected document state
  const [documentCard, setDocumentCard] = useState<DocumentDto | null>(null);
  const [loadingCard, setLoadingCard] = useState(false);
  const [downloadLog, setDownloadLog] = useState<DocumentDownloadLogDto[]>([]);
  const [loadingDownloads, setLoadingDownloads] = useState(false);

  // Alerts
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  // Create document dialog
  const [createOpen, setCreateOpen] = useState(false);
  const [createName, setCreateName] = useState('');
  const [createType, setCreateType] = useState<DocumentType>('TECHNICAL_SPECIFICATION');
  const [createConf, setCreateConf] = useState<DocumentConfidentiality>('INTERNAL');
  const [createDesc, setCreateDesc] = useState('');
  const [createRetention, setCreateRetention] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Edit document dialog
  const [editOpen, setEditOpen] = useState(false);
  const [editName, setEditName] = useState('');
  const [editConf, setEditConf] = useState<DocumentConfidentiality>('INTERNAL');
  const [editDesc, setEditDesc] = useState('');
  const [editRetention, setEditRetention] = useState('');

  // Upload version dialog
  const [uploadOpen, setUploadOpen] = useState(false);
  const [uploadFile, setUploadFile] = useState<File | null>(null);
  const [uploadReason, setUploadReason] = useState('');

  // Version transition dialog
  const [transitionTarget, setTransitionTarget] = useState<{
    action: TransitionAction;
    version: DocumentVersionDto;
  } | null>(null);
  const [transitionReason, setTransitionReason] = useState('');

  // Version history dialog
  const [historyOpen, setHistoryOpen] = useState(false);
  const [historyItems, setHistoryItems] = useState<DocumentVersionHistoryDto[]>([]);
  const [historyVersionLabel, setHistoryVersionLabel] = useState('');
  const [loadingHistory, setLoadingHistory] = useState(false);

  // Add link dialog
  const [linkOpen, setLinkOpen] = useState(false);
  const [linkType, setLinkType] = useState<DocumentLinkType>('PROJECT');
  const [linkTargetId, setLinkTargetId] = useState('');

  // Create template dialog
  const [tplOpen, setTplOpen] = useState(false);
  const [tplCode, setTplCode] = useState('');
  const [tplName, setTplName] = useState('');
  const [tplType, setTplType] = useState<DocumentType>('TECHNICAL_SPECIFICATION');
  const [tplConf, setTplConf] = useState<DocumentConfidentiality>('INTERNAL');
  const [tplDesc, setTplDesc] = useState('');

  useEffect(() => {
    setSelectedId(entityId ?? '');
  }, [entityId]);

  const loadDocuments = useCallback(
    async (cursor?: string | null, append = false) => {
      setLoadingList(true);
      setError(null);
      try {
        const page = await dmsApi.listDocuments({
          search: filterSearch.trim() || undefined,
          status: filterStatus || undefined,
          docType: filterType || undefined,
          confidentiality: filterConf || undefined,
          cursor: cursor ?? undefined,
          limit: 50,
          sort: '-createdAt',
        });
        setDocuments((prev) => (append ? [...prev, ...page.items] : page.items));
        setNextCursor(page.nextCursor);
      } catch (err) {
        setError(extractErrorMessage(err, 'Не удалось загрузить список документов'));
      } finally {
        setLoadingList(false);
      }
    },
    [filterSearch, filterStatus, filterType, filterConf],
  );

  const loadTemplates = useCallback(async () => {
    setLoadingTemplates(true);
    setError(null);
    try {
      const items = await dmsApi.listTemplates();
      setTemplates(items);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось загрузить шаблоны документов'));
    } finally {
      setLoadingTemplates(false);
    }
  }, []);

  const loadDocumentCard = useCallback(async (id: string) => {
    if (!id) {
      setDocumentCard(null);
      return;
    }
    setLoadingCard(true);
    setError(null);
    try {
      const doc = await dmsApi.getDocument(id);
      setDocumentCard(doc);
    } catch (err) {
      setDocumentCard(null);
      setError(extractErrorMessage(err, 'Не удалось загрузить карточку документа'));
    } finally {
      setLoadingCard(false);
    }
  }, []);

  const loadDownloadLog = useCallback(async (id: string) => {
    if (!id) return;
    setLoadingDownloads(true);
    setError(null);
    try {
      const items = await dmsApi.getDownloadLog(id);
      setDownloadLog(items);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось загрузить журнал скачиваний'));
    } finally {
      setLoadingDownloads(false);
    }
  }, []);

  useEffect(() => {
    if (!selectedId) {
      if (registryTab === 'documents') {
        void loadDocuments(null, false);
      } else {
        void loadTemplates();
      }
    }
  }, [selectedId, registryTab, loadDocuments, loadTemplates]);

  useEffect(() => {
    if (selectedId) {
      void loadDocumentCard(selectedId);
    }
  }, [selectedId, loadDocumentCard]);

  useEffect(() => {
    if (selectedId && cardTab === 'downloads') {
      void loadDownloadLog(selectedId);
    }
  }, [selectedId, cardTab, loadDownloadLog]);

  const openDocument = (id: string) => {
    setSelectedId(id);
    setCardTab('overview');
    setNotice(null);
    setError(null);
    onNavigate?.(`/documents/${id}`);
  };

  const backToRegistry = () => {
    setSelectedId('');
    setDocumentCard(null);
    setNotice(null);
    setError(null);
    onNavigate?.('/documents');
  };

  const handleCreateDocument = async () => {
    if (!createName.trim()) {
      setError('Укажите название документа');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const created = await dmsApi.createDocument({
        name: createName.trim(),
        docType: createType,
        confidentiality: createConf,
        description: createDesc.trim() || null,
        retentionUntil: createRetention.trim() || null,
      });
      setCreateOpen(false);
      setCreateName('');
      setCreateDesc('');
      setCreateRetention('');
      setNotice(`Документ ${created.number} создан (статус: ${DOC_STATUS_LABELS[created.status]})`);
      openDocument(created.id);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось создать документ'));
    } finally {
      setSubmitting(false);
    }
  };

  const openEditDialog = () => {
    if (!documentCard) return;
    setEditName(documentCard.name);
    setEditConf(documentCard.confidentiality);
    setEditDesc(documentCard.description ?? '');
    setEditRetention(documentCard.retentionUntil ?? '');
    setEditOpen(true);
  };

  const handleUpdateDocument = async () => {
    if (!documentCard) return;
    if (!editName.trim()) {
      setError('Название документа не может быть пустым');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const updated = await dmsApi.updateDocument(documentCard.id, {
        version: documentCard.version,
        name: editName.trim(),
        confidentiality: editConf,
        description: editDesc.trim(),
        retentionUntil: editRetention.trim(),
      });
      setDocumentCard(updated);
      setEditOpen(false);
      setNotice(`Реквизиты документа ${updated.number} обновлены (версия ${updated.version})`);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось обновить документ'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleUploadVersion = async () => {
    if (!documentCard) return;
    if (!uploadFile) {
      setError('Выберите файл для загрузки');
      return;
    }
    const isReplacement = documentCard.versions.length > 0;
    if (isReplacement && !uploadReason.trim()) {
      setError('Укажите причину изменения для новой версии документа');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const ver = await dmsApi.uploadVersion(documentCard.id, uploadFile, uploadReason.trim() || undefined);
      setUploadOpen(false);
      setUploadFile(null);
      setUploadReason('');
      setNotice(`Загружена версия v${ver.versionNumber} (${ver.fileName})`);
      await loadDocumentCard(documentCard.id);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось загрузить версию файла'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleVersionTransition = async () => {
    if (!documentCard || !transitionTarget) return;
    const { action, version } = transitionTarget;
    setSubmitting(true);
    setError(null);
    try {
      const payload = { version: version.version, reason: transitionReason.trim() || null };
      if (action === 'approve') {
        await dmsApi.approveVersion(documentCard.id, version.id, payload);
        setNotice(`Версия v${version.versionNumber} утверждена`);
      } else if (action === 'activate') {
        await dmsApi.activateVersion(documentCard.id, version.id, payload);
        setNotice(`Версия v${version.versionNumber} активирована`);
      } else {
        await dmsApi.cancelVersion(documentCard.id, version.id, payload);
        setNotice(`Версия v${version.versionNumber} отменена`);
      }
      setTransitionTarget(null);
      setTransitionReason('');
      await loadDocumentCard(documentCard.id);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось выполнить переход статуса версии'));
    } finally {
      setSubmitting(false);
    }
  };

  const openVersionHistory = async (version: DocumentVersionDto) => {
    if (!documentCard) return;
    setHistoryVersionLabel(`v${version.versionNumber} — ${version.fileName}`);
    setHistoryItems([]);
    setHistoryOpen(true);
    setLoadingHistory(true);
    try {
      const items = await dmsApi.getVersionHistory(documentCard.id, version.id);
      setHistoryItems(items);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось загрузить историю версии'));
    } finally {
      setLoadingHistory(false);
    }
  };

  const handleAddLink = async () => {
    if (!documentCard) return;
    const target = linkTargetId.trim();
    if (!target) {
      setError('Укажите идентификатор связанного объекта');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await dmsApi.addLink(documentCard.id, { linkType, targetId: target });
      setLinkOpen(false);
      setLinkTargetId('');
      setNotice(`Добавлена связь: ${LINK_TYPE_LABELS[linkType]} #${target}`);
      await loadDocumentCard(documentCard.id);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось добавить связь'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleRemoveLink = async (linkId: string) => {
    if (!documentCard) return;
    setError(null);
    try {
      await dmsApi.removeLink(documentCard.id, linkId);
      setNotice('Связь документа удалена');
      await loadDocumentCard(documentCard.id);
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось удалить связь'));
    }
  };

  const handleCreateTemplate = async () => {
    if (!tplCode.trim() || !tplName.trim()) {
      setError('Укажите код и название шаблона');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const created = await dmsApi.createTemplate({
        code: tplCode.trim(),
        name: tplName.trim(),
        docType: tplType,
        confidentiality: tplConf,
        description: tplDesc.trim() || null,
      });
      setTplOpen(false);
      setTplCode('');
      setTplName('');
      setTplDesc('');
      setNotice(`Шаблон ${created.code} создан`);
      await loadTemplates();
    } catch (err) {
      setError(extractErrorMessage(err, 'Не удалось создать шаблон'));
    } finally {
      setSubmitting(false);
    }
  };

  // --- Card View ---
  if (selectedId) {
    return (
      <Box>
        <PageHeader
          title={documentCard ? `${documentCard.number} — ${documentCard.name}` : 'Карточка документа'}
          subtitle={
            documentCard
              ? `${DOC_TYPE_LABELS[documentCard.docType]} · ${CONFIDENTIALITY_LABELS[documentCard.confidentiality]} · Версия карточки ${documentCard.version}`
              : 'Загрузка сведений о документе...'
          }
          actions={
            <Stack direction="row" spacing={1}>
              <Button startIcon={<ArrowBackIcon />} variant="outlined" onClick={backToRegistry}>
                К реестру
              </Button>
              <Button
                startIcon={<RefreshIcon />}
                variant="outlined"
                onClick={() => void loadDocumentCard(selectedId)}
              >
                Обновить
              </Button>
              {documentCard && (
                <Button startIcon={<EditOutlinedIcon />} variant="contained" onClick={openEditDialog}>
                  Изменить
                </Button>
              )}
            </Stack>
          }
        />

        {error && (
          <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>
            {error}
          </Alert>
        )}
        {notice && (
          <Alert severity="success" sx={{ mb: 2 }} onClose={() => setNotice(null)}>
            {notice}
          </Alert>
        )}

        {loadingCard && !documentCard ? (
          <Box sx={{ display: 'flex', justifyContent: 'center', py: 6 }}>
            <CircularProgress />
          </Box>
        ) : !documentCard ? (
          <Alert severity="warning">Документ не найден или недоступен.</Alert>
        ) : (
          <Card>
            <CardContent>
              <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 2 }}>
                <Chip
                  label={DOC_STATUS_LABELS[documentCard.status]}
                  color={statusChipColor(documentCard.status)}
                  size="small"
                />
                <Chip label={CONFIDENTIALITY_LABELS[documentCard.confidentiality]} size="small" variant="outlined" />
                <Chip label={`Версий: ${documentCard.versions.length}`} size="small" variant="outlined" />
                <Chip label={`Связей: ${documentCard.links.length}`} size="small" variant="outlined" />
              </Stack>

              <Tabs value={cardTab} onChange={(_, v: CardTab) => setCardTab(v)} sx={{ mb: 2 }}>
                <Tab value="overview" label="Обзор" />
                <Tab value="versions" label={`Версии (${documentCard.versions.length})`} />
                <Tab value="links" label={`Связи (${documentCard.links.length})`} />
                <Tab value="downloads" label="Журнал скачиваний" />
              </Tabs>
              <Divider sx={{ mb: 2 }} />

              {cardTab === 'overview' && (
                <Grid container spacing={2}>
                  <Grid size={{ xs: 12, md: 6 }}>
                    <Typography variant="caption" color="text.secondary">
                      Номер документа
                    </Typography>
                    <Typography variant="body1" sx={{ mb: 1.5 }}>
                      {documentCard.number}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      Тип документа
                    </Typography>
                    <Typography variant="body1" sx={{ mb: 1.5 }}>
                      {DOC_TYPE_LABELS[documentCard.docType]}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      Срок хранения до
                    </Typography>
                    <Typography variant="body1" sx={{ mb: 1.5 }}>
                      {documentCard.retentionUntil ?? 'Не ограничен'}
                    </Typography>
                  </Grid>
                  <Grid size={{ xs: 12, md: 6 }}>
                    <Typography variant="caption" color="text.secondary">
                      Владелец (ID)
                    </Typography>
                    <Typography variant="body1" sx={{ mb: 1.5 }}>
                      {documentCard.ownerId}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      Создан / обновлён
                    </Typography>
                    <Typography variant="body2" sx={{ mb: 1.5 }}>
                      {formatDateTime(documentCard.createdAt)} / {formatDateTime(documentCard.updatedAt)}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      Текущая действующая версия (ID)
                    </Typography>
                    <Typography variant="body1">{documentCard.currentVersionId ?? 'Не назначена'}</Typography>
                  </Grid>
                  <Grid size={{ xs: 12 }}>
                    <Typography variant="caption" color="text.secondary">
                      Описание
                    </Typography>
                    <Typography variant="body1">{documentCard.description || 'Описание не заполнено'}</Typography>
                  </Grid>
                </Grid>
              )}

              {cardTab === 'versions' && (
                <Box>
                  <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
                    <Typography variant="subtitle1">Версии и файлы</Typography>
                    <Button
                      variant="contained"
                      startIcon={<UploadFileIcon />}
                      onClick={() => setUploadOpen(true)}
                    >
                      Загрузить версию
                    </Button>
                  </Stack>

                  {documentCard.versions.length === 0 ? (
                    <Alert severity="info">Файлы ещё не загружены. Загрузите первую версию документа.</Alert>
                  ) : (
                    <TableContainer>
                      <Table size="small">
                        <TableHead>
                          <TableRow>
                            <TableCell>№</TableCell>
                            <TableCell>Файл</TableCell>
                            <TableCell>Статус</TableCell>
                            <TableCell>Размер</TableCell>
                            <TableCell>Причина изменения</TableCell>
                            <TableCell>Загружена</TableCell>
                            <TableCell align="right">Действия</TableCell>
                          </TableRow>
                        </TableHead>
                        <TableBody>
                          {documentCard.versions.map((ver) => (
                            <TableRow key={ver.id} selected={ver.id === documentCard.currentVersionId}>
                              <TableCell>v{ver.versionNumber}</TableCell>
                              <TableCell>
                                <Typography variant="body2">{ver.fileName}</Typography>
                                {ver.sha256 && (
                                  <Typography variant="caption" color="text.secondary">
                                    SHA-256: {ver.sha256.slice(0, 12)}…
                                  </Typography>
                                )}
                              </TableCell>
                              <TableCell>
                                <Chip
                                  label={VERSION_STATUS_LABELS[ver.status]}
                                  color={statusChipColor(ver.status)}
                                  size="small"
                                />
                              </TableCell>
                              <TableCell>{formatFileSize(ver.sizeBytes)}</TableCell>
                              <TableCell>{ver.changeReason || '—'}</TableCell>
                              <TableCell>{formatDateTime(ver.createdAt)}</TableCell>
                              <TableCell align="right">
                                <Stack direction="row" spacing={0.5} justifyContent="flex-end" flexWrap="wrap">
                                  {ver.status === 'DRAFT' && (
                                    <>
                                      <Button
                                        size="small"
                                        onClick={() => {
                                          setTransitionTarget({ action: 'approve', version: ver });
                                          setTransitionReason('');
                                        }}
                                      >
                                        Утвердить
                                      </Button>
                                      <Button
                                        size="small"
                                        color="error"
                                        onClick={() => {
                                          setTransitionTarget({ action: 'cancel', version: ver });
                                          setTransitionReason('');
                                        }}
                                      >
                                        Отменить
                                      </Button>
                                    </>
                                  )}
                                  {ver.status === 'APPROVED' && (
                                    <Button
                                      size="small"
                                      color="success"
                                      onClick={() => {
                                        setTransitionTarget({ action: 'activate', version: ver });
                                        setTransitionReason('');
                                      }}
                                    >
                                      Активировать
                                    </Button>
                                  )}
                                  <Button
                                    size="small"
                                    startIcon={<DownloadIcon />}
                                    component="a"
                                    href={dmsApi.getDownloadUrl(ver.id)}
                                  >
                                    Скачать
                                  </Button>
                                  <Button
                                    size="small"
                                    startIcon={<HistoryIcon />}
                                    onClick={() => void openVersionHistory(ver)}
                                  >
                                    История
                                  </Button>
                                </Stack>
                              </TableCell>
                            </TableRow>
                          ))}
                        </TableBody>
                      </Table>
                    </TableContainer>
                  )}
                </Box>
              )}

              {cardTab === 'links' && (
                <Box>
                  <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 2 }}>
                    <Typography variant="subtitle1">Связи с объектами ERP</Typography>
                    <Button variant="contained" startIcon={<AddIcon />} onClick={() => setLinkOpen(true)}>
                      Добавить связь
                    </Button>
                  </Stack>

                  {documentCard.links.length === 0 ? (
                    <Alert severity="info">Документ пока не связан ни с одним объектом.</Alert>
                  ) : (
                    <TableContainer>
                      <Table size="small">
                        <TableHead>
                          <TableRow>
                            <TableCell>Тип объекта</TableCell>
                            <TableCell>ID объекта</TableCell>
                            <TableCell>Добавлена</TableCell>
                            <TableCell align="right">Действия</TableCell>
                          </TableRow>
                        </TableHead>
                        <TableBody>
                          {documentCard.links.map((link) => (
                            <TableRow key={link.id}>
                              <TableCell>{LINK_TYPE_LABELS[link.linkType]}</TableCell>
                              <TableCell>{link.targetId}</TableCell>
                              <TableCell>{formatDateTime(link.createdAt)}</TableCell>
                              <TableCell align="right">
                                <Button
                                  size="small"
                                  color="error"
                                  startIcon={<DeleteOutlineIcon />}
                                  onClick={() => void handleRemoveLink(link.id)}
                                >
                                  Удалить
                                </Button>
                              </TableCell>
                            </TableRow>
                          ))}
                        </TableBody>
                      </Table>
                    </TableContainer>
                  )}
                </Box>
              )}

              {cardTab === 'downloads' && (
                <Box>
                  {loadingDownloads ? (
                    <Box sx={{ display: 'flex', justifyContent: 'center', py: 3 }}>
                      <CircularProgress size={24} />
                    </Box>
                  ) : downloadLog.length === 0 ? (
                    <Alert severity="info">Записей о скачивании пока нет.</Alert>
                  ) : (
                    <TableContainer>
                      <Table size="small">
                        <TableHead>
                          <TableRow>
                            <TableCell>Версия (ID)</TableCell>
                            <TableCell>Пользователь (ID)</TableCell>
                            <TableCell>IP-адрес</TableCell>
                            <TableCell>Время</TableCell>
                          </TableRow>
                        </TableHead>
                        <TableBody>
                          {downloadLog.map((entry) => (
                            <TableRow key={entry.id}>
                              <TableCell>{entry.versionId}</TableCell>
                              <TableCell>{entry.userId}</TableCell>
                              <TableCell>{entry.ipAddress ?? '—'}</TableCell>
                              <TableCell>{formatDateTime(entry.downloadedAt)}</TableCell>
                            </TableRow>
                          ))}
                        </TableBody>
                      </Table>
                    </TableContainer>
                  )}
                </Box>
              )}
            </CardContent>
          </Card>
        )}

        {/* Edit document dialog */}
        <Dialog open={editOpen} onClose={() => setEditOpen(false)} maxWidth="sm" fullWidth>
          <DialogTitle>Изменить документ</DialogTitle>
          <DialogContent>
            <Stack spacing={2} sx={{ mt: 1 }}>
              <TextField
                label="Название"
                value={editName}
                onChange={(e) => setEditName(e.target.value)}
                required
                fullWidth
              />
              <TextField
                select
                label="Конфиденциальность"
                value={editConf}
                onChange={(e) => setEditConf(e.target.value as DocumentConfidentiality)}
                fullWidth
              >
                {(Object.keys(CONFIDENTIALITY_LABELS) as DocumentConfidentiality[]).map((key) => (
                  <MenuItem key={key} value={key}>
                    {CONFIDENTIALITY_LABELS[key]}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Срок хранения до (YYYY-MM-DD)"
                value={editRetention}
                onChange={(e) => setEditRetention(e.target.value)}
                fullWidth
              />
              <TextField
                label="Описание"
                value={editDesc}
                onChange={(e) => setEditDesc(e.target.value)}
                multiline
                rows={3}
                fullWidth
              />
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setEditOpen(false)}>Отмена</Button>
            <Button variant="contained" disabled={submitting} onClick={() => void handleUpdateDocument()}>
              Сохранить
            </Button>
          </DialogActions>
        </Dialog>

        {/* Upload version dialog */}
        <Dialog open={uploadOpen} onClose={() => setUploadOpen(false)} maxWidth="sm" fullWidth>
          <DialogTitle>Загрузить новую версию</DialogTitle>
          <DialogContent>
            <Stack spacing={2} sx={{ mt: 1 }}>
              <Button variant="outlined" component="label" startIcon={<UploadFileIcon />}>
                {uploadFile ? uploadFile.name : 'Выбрать файл'}
                <input
                  type="file"
                  hidden
                  onChange={(e) => setUploadFile(e.target.files?.[0] ?? null)}
                />
              </Button>
              <TextField
                label={
                  documentCard && documentCard.versions.length > 0
                    ? 'Причина изменения (обязательно)'
                    : 'Причина изменения (необязательно)'
                }
                value={uploadReason}
                onChange={(e) => setUploadReason(e.target.value)}
                multiline
                rows={2}
                fullWidth
              />
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setUploadOpen(false)}>Отмена</Button>
            <Button variant="contained" disabled={submitting} onClick={() => void handleUploadVersion()}>
              Загрузить
            </Button>
          </DialogActions>
        </Dialog>

        {/* Version transition dialog */}
        <Dialog
          open={Boolean(transitionTarget)}
          onClose={() => setTransitionTarget(null)}
          maxWidth="sm"
          fullWidth
        >
          <DialogTitle>
            {transitionTarget?.action === 'approve'
              ? `Утвердить версию v${transitionTarget.version.versionNumber}`
              : transitionTarget?.action === 'activate'
                ? `Активировать версию v${transitionTarget.version.versionNumber}`
                : `Отменить версию v${transitionTarget?.version.versionNumber ?? ''}`}
          </DialogTitle>
          <DialogContent>
            <TextField
              label="Комментарий / причина"
              value={transitionReason}
              onChange={(e) => setTransitionReason(e.target.value)}
              multiline
              rows={2}
              fullWidth
              sx={{ mt: 1 }}
            />
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setTransitionTarget(null)}>Отмена</Button>
            <Button
              variant="contained"
              color={transitionTarget?.action === 'cancel' ? 'error' : 'primary'}
              disabled={submitting}
              onClick={() => void handleVersionTransition()}
            >
              Подтвердить
            </Button>
          </DialogActions>
        </Dialog>

        {/* Version history dialog */}
        <Dialog open={historyOpen} onClose={() => setHistoryOpen(false)} maxWidth="md" fullWidth>
          <DialogTitle>История версии: {historyVersionLabel}</DialogTitle>
          <DialogContent>
            {loadingHistory ? (
              <Box sx={{ display: 'flex', justifyContent: 'center', py: 3 }}>
                <CircularProgress size={24} />
              </Box>
            ) : historyItems.length === 0 ? (
              <Alert severity="info">История переходов пуста.</Alert>
            ) : (
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Действие</TableCell>
                    <TableCell>Статус</TableCell>
                    <TableCell>Комментарий</TableCell>
                    <TableCell>Пользователь</TableCell>
                    <TableCell>Дата</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {historyItems.map((h) => (
                    <TableRow key={h.id}>
                      <TableCell>{HISTORY_ACTION_LABELS[h.action] ?? h.action}</TableCell>
                      <TableCell>
                        {h.fromStatus ? `${h.fromStatus} → ` : ''}
                        {h.toStatus ?? '—'}
                      </TableCell>
                      <TableCell>{h.reason ?? '—'}</TableCell>
                      <TableCell>{h.changedBy}</TableCell>
                      <TableCell>{formatDateTime(h.createdAt)}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            )}
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setHistoryOpen(false)}>Закрыть</Button>
          </DialogActions>
        </Dialog>

        {/* Add link dialog */}
        <Dialog open={linkOpen} onClose={() => setLinkOpen(false)} maxWidth="sm" fullWidth>
          <DialogTitle>Добавить связь с объектом</DialogTitle>
          <DialogContent>
            <Stack spacing={2} sx={{ mt: 1 }}>
              <TextField
                select
                label="Тип объекта"
                value={linkType}
                onChange={(e) => setLinkType(e.target.value as DocumentLinkType)}
                fullWidth
              >
                {(Object.keys(LINK_TYPE_LABELS) as DocumentLinkType[]).map((key) => (
                  <MenuItem key={key} value={key}>
                    {LINK_TYPE_LABELS[key]}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Идентификатор объекта (ID)"
                value={linkTargetId}
                onChange={(e) => setLinkTargetId(e.target.value)}
                required
                fullWidth
              />
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setLinkOpen(false)}>Отмена</Button>
            <Button variant="contained" disabled={submitting} onClick={() => void handleAddLink()}>
              Добавить
            </Button>
          </DialogActions>
        </Dialog>
      </Box>
    );
  }

  // --- Registry View ---
  return (
    <Box>
      <PageHeader
        title="Документы"
        subtitle="Карточки документов, версии, файлы, связи и шаблоны (U027)"
        actions={
          <Stack direction="row" spacing={1}>
            <Button
              startIcon={<RefreshIcon />}
              variant="outlined"
              onClick={() => (registryTab === 'documents' ? void loadDocuments(null, false) : void loadTemplates())}
            >
              Обновить
            </Button>
            {registryTab === 'documents' ? (
              <Button startIcon={<AddIcon />} variant="contained" onClick={() => setCreateOpen(true)}>
                Создать документ
              </Button>
            ) : (
              <Button startIcon={<AddIcon />} variant="contained" onClick={() => setTplOpen(true)}>
                Новый шаблон
              </Button>
            )}
          </Stack>
        }
      />

      {error && (
        <Alert severity="error" sx={{ mb: 2 }} onClose={() => setError(null)}>
          {error}
        </Alert>
      )}
      {notice && (
        <Alert severity="success" sx={{ mb: 2 }} onClose={() => setNotice(null)}>
          {notice}
        </Alert>
      )}

      <Card>
        <CardContent>
          <Tabs value={registryTab} onChange={(_, v: RegistryTab) => setRegistryTab(v)} sx={{ mb: 2 }}>
            <Tab value="documents" label="Реестр документов" />
            <Tab value="templates" label="Шаблоны" />
          </Tabs>

          {registryTab === 'documents' ? (
            <>
              <Stack direction={{ xs: 'column', md: 'row' }} spacing={1.5} sx={{ mb: 2 }}>
                <TextField
                  size="small"
                  label="Поиск по номеру или названию"
                  value={filterSearch}
                  onChange={(e) => setFilterSearch(e.target.value)}
                  sx={{ minWidth: 240 }}
                />
                <TextField
                  select
                  size="small"
                  label="Тип"
                  value={filterType}
                  onChange={(e) => setFilterType(e.target.value)}
                  sx={{ minWidth: 180 }}
                >
                  <MenuItem value="">Все типы</MenuItem>
                  {(Object.keys(DOC_TYPE_LABELS) as DocumentType[]).map((key) => (
                    <MenuItem key={key} value={key}>
                      {DOC_TYPE_LABELS[key]}
                    </MenuItem>
                  ))}
                </TextField>
                <TextField
                  select
                  size="small"
                  label="Статус"
                  value={filterStatus}
                  onChange={(e) => setFilterStatus(e.target.value)}
                  sx={{ minWidth: 160 }}
                >
                  <MenuItem value="">Все статусы</MenuItem>
                  {(Object.keys(DOC_STATUS_LABELS) as DocumentStatus[]).map((key) => (
                    <MenuItem key={key} value={key}>
                      {DOC_STATUS_LABELS[key]}
                    </MenuItem>
                  ))}
                </TextField>
                <TextField
                  select
                  size="small"
                  label="Доступ"
                  value={filterConf}
                  onChange={(e) => setFilterConf(e.target.value)}
                  sx={{ minWidth: 170 }}
                >
                  <MenuItem value="">Любой уровень</MenuItem>
                  {(Object.keys(CONFIDENTIALITY_LABELS) as DocumentConfidentiality[]).map((key) => (
                    <MenuItem key={key} value={key}>
                      {CONFIDENTIALITY_LABELS[key]}
                    </MenuItem>
                  ))}
                </TextField>
              </Stack>

              {loadingList && documents.length === 0 ? (
                <Box sx={{ display: 'flex', justifyContent: 'center', py: 5 }}>
                  <CircularProgress />
                </Box>
              ) : documents.length === 0 ? (
                <Alert severity="info">Документы не найдены. Измените фильтры или создайте новый документ.</Alert>
              ) : (
                <>
                  <TableContainer>
                    <Table size="small">
                      <TableHead>
                        <TableRow>
                          <TableCell>Номер</TableCell>
                          <TableCell>Название</TableCell>
                          <TableCell>Тип</TableCell>
                          <TableCell>Статус</TableCell>
                          <TableCell>Доступ</TableCell>
                          <TableCell>Обновлён</TableCell>
                          <TableCell align="right">Действия</TableCell>
                        </TableRow>
                      </TableHead>
                      <TableBody>
                        {documents.map((doc) => (
                          <TableRow key={doc.id} hover>
                            <TableCell>{doc.number}</TableCell>
                            <TableCell>{doc.name}</TableCell>
                            <TableCell>{DOC_TYPE_LABELS[doc.docType]}</TableCell>
                            <TableCell>
                              <Chip
                                label={DOC_STATUS_LABELS[doc.status]}
                                color={statusChipColor(doc.status)}
                                size="small"
                              />
                            </TableCell>
                            <TableCell>{CONFIDENTIALITY_LABELS[doc.confidentiality]}</TableCell>
                            <TableCell>{formatDateTime(doc.updatedAt)}</TableCell>
                            <TableCell align="right">
                              <Button size="small" onClick={() => openDocument(doc.id)}>
                                Открыть
                              </Button>
                            </TableCell>
                          </TableRow>
                        ))}
                      </TableBody>
                    </Table>
                  </TableContainer>
                  {nextCursor && (
                    <Box sx={{ display: 'flex', justifyContent: 'center', mt: 2 }}>
                      <Button
                        variant="outlined"
                        disabled={loadingList}
                        onClick={() => void loadDocuments(nextCursor, true)}
                      >
                        Загрузить ещё
                      </Button>
                    </Box>
                  )}
                </>
              )}
            </>
          ) : loadingTemplates && templates.length === 0 ? (
            <Box sx={{ display: 'flex', justifyContent: 'center', py: 5 }}>
              <CircularProgress />
            </Box>
          ) : templates.length === 0 ? (
            <Alert severity="info">Шаблоны документов ещё не созданы.</Alert>
          ) : (
            <TableContainer>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Код</TableCell>
                    <TableCell>Название</TableCell>
                    <TableCell>Тип документа</TableCell>
                    <TableCell>Доступ</TableCell>
                    <TableCell>Описание</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {templates.map((tpl) => (
                    <TableRow key={tpl.id}>
                      <TableCell>{tpl.code}</TableCell>
                      <TableCell>{tpl.name}</TableCell>
                      <TableCell>{DOC_TYPE_LABELS[tpl.docType]}</TableCell>
                      <TableCell>{CONFIDENTIALITY_LABELS[tpl.confidentiality]}</TableCell>
                      <TableCell>{tpl.description ?? '—'}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </CardContent>
      </Card>

      {/* Create document dialog */}
      <Dialog open={createOpen} onClose={() => setCreateOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>Создать документ</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField
              label="Название"
              value={createName}
              onChange={(e) => setCreateName(e.target.value)}
              required
              fullWidth
            />
            <TextField
              select
              label="Тип документа"
              value={createType}
              onChange={(e) => setCreateType(e.target.value as DocumentType)}
              fullWidth
            >
              {(Object.keys(DOC_TYPE_LABELS) as DocumentType[]).map((key) => (
                <MenuItem key={key} value={key}>
                  {DOC_TYPE_LABELS[key]}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              select
              label="Конфиденциальность"
              value={createConf}
              onChange={(e) => setCreateConf(e.target.value as DocumentConfidentiality)}
              fullWidth
            >
              {(Object.keys(CONFIDENTIALITY_LABELS) as DocumentConfidentiality[]).map((key) => (
                <MenuItem key={key} value={key}>
                  {CONFIDENTIALITY_LABELS[key]}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label="Срок хранения до (YYYY-MM-DD)"
              value={createRetention}
              onChange={(e) => setCreateRetention(e.target.value)}
              fullWidth
            />
            <TextField
              label="Описание"
              value={createDesc}
              onChange={(e) => setCreateDesc(e.target.value)}
              multiline
              rows={3}
              fullWidth
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCreateOpen(false)}>Отмена</Button>
          <Button variant="contained" disabled={submitting} onClick={() => void handleCreateDocument()}>
            Создать
          </Button>
        </DialogActions>
      </Dialog>

      {/* Create template dialog */}
      <Dialog open={tplOpen} onClose={() => setTplOpen(false)} maxWidth="sm" fullWidth>
        <DialogTitle>Новый шаблон документа</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField
              label="Код шаблона"
              value={tplCode}
              onChange={(e) => setTplCode(e.target.value)}
              required
              fullWidth
            />
            <TextField
              label="Название"
              value={tplName}
              onChange={(e) => setTplName(e.target.value)}
              required
              fullWidth
            />
            <TextField
              select
              label="Тип документа"
              value={tplType}
              onChange={(e) => setTplType(e.target.value as DocumentType)}
              fullWidth
            >
              {(Object.keys(DOC_TYPE_LABELS) as DocumentType[]).map((key) => (
                <MenuItem key={key} value={key}>
                  {DOC_TYPE_LABELS[key]}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              select
              label="Конфиденциальность"
              value={tplConf}
              onChange={(e) => setTplConf(e.target.value as DocumentConfidentiality)}
              fullWidth
            >
              {(Object.keys(CONFIDENTIALITY_LABELS) as DocumentConfidentiality[]).map((key) => (
                <MenuItem key={key} value={key}>
                  {CONFIDENTIALITY_LABELS[key]}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label="Описание"
              value={tplDesc}
              onChange={(e) => setTplDesc(e.target.value)}
              multiline
              rows={2}
              fullWidth
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setTplOpen(false)}>Отмена</Button>
          <Button variant="contained" disabled={submitting} onClick={() => void handleCreateTemplate()}>
            Создать
          </Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
