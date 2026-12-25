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
import { approvalApi } from './approvalApi';
import type {
  ApprovalAssigneeType,
  ApprovalDecision,
  ApprovalDecisionPolicy,
  ApprovalRouteDto,
  ApprovalRouteStatus,
  ApprovalStageStatus,
  ApprovalTemplateDto,
  DelegationDto,
} from './approvalTypes';

const ROUTE_STATUS_LABELS: Record<ApprovalRouteStatus, string> = {
  ACTIVE: 'Активен',
  COMPLETED: 'Согласовано',
  REJECTED: 'Отклонено',
  RETURNED: 'Возвращено',
  CANCELLED: 'Отменён',
};

const ROUTE_STATUS_COLORS: Record<ApprovalRouteStatus, 'info' | 'success' | 'error' | 'warning' | 'default'> = {
  ACTIVE: 'info',
  COMPLETED: 'success',
  REJECTED: 'error',
  RETURNED: 'warning',
  CANCELLED: 'default',
};

const STAGE_STATUS_LABELS: Record<ApprovalStageStatus, string> = {
  PENDING: 'Ожидает',
  ACTIVE: 'На согласовании',
  APPROVED: 'Одобрено',
  REJECTED: 'Отклонено',
  RETURNED: 'Возвращено',
  CANCELLED: 'Отменён',
};

const TARGET_TYPE_LABELS: Record<string, string> = {
  DOCUMENT: 'Документ',
  WRITE_OFF: 'Списание',
  DEMAND: 'Потребность',
  PURCHASE_ORDER: 'Заказ поставщику',
  PRODUCTION_ORDER: 'Производственный заказ',
};

const DECISION_LABELS: Record<ApprovalDecision, string> = {
  APPROVE: 'Одобрить',
  REJECT: 'Отклонить',
  RETURN: 'Вернуть на доработку',
};

function formatDateTime(value: string | null | undefined): string {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString('ru-RU');
}

function getErrorMessage(err: unknown): string {
  if (err && typeof err === 'object' && 'message' in err && typeof (err as { message: unknown }).message === 'string') {
    return (err as { message: string }).message;
  }
  return 'Не удалось выполнить операцию';
}

export interface ApprovalScreenProps {
  entityId?: string;
}

export function ApprovalScreen({ entityId }: ApprovalScreenProps) {
  const [tab, setTab] = useState<'queue' | 'templates' | 'delegations'>('queue');
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const [queue, setQueue] = useState<ApprovalRouteDto[]>([]);
  const [templates, setTemplates] = useState<ApprovalTemplateDto[]>([]);
  const [delegations, setDelegations] = useState<DelegationDto[]>([]);
  const [selectedRoute, setSelectedRoute] = useState<ApprovalRouteDto | null>(null);

  // Target lookup
  const [filterTargetType, setFilterTargetType] = useState('DOCUMENT');
  const [filterTargetId, setFilterTargetId] = useState('');
  const [targetRoutes, setTargetRoutes] = useState<ApprovalRouteDto[] | null>(null);

  // Decision dialog
  const [decisionOpen, setDecisionOpen] = useState(false);
  const [decisionType, setDecisionType] = useState<ApprovalDecision>('APPROVE');
  const [decisionComment, setDecisionComment] = useState('');

  // Cancel dialog
  const [cancelOpen, setCancelOpen] = useState(false);
  const [cancelReason, setCancelReason] = useState('');

  // Add assignee dialog
  const [assigneeStageId, setAssigneeStageId] = useState<string | null>(null);
  const [assigneeType, setAssigneeType] = useState<ApprovalAssigneeType>('USER');
  const [assigneeTargetId, setAssigneeTargetId] = useState('');

  // Create template dialog
  const [templateDialogOpen, setTemplateDialogOpen] = useState(false);
  const [tplCode, setTplCode] = useState('');
  const [tplName, setTplName] = useState('');
  const [tplTargetType, setTplTargetType] = useState('DOCUMENT');
  const [tplStageName, setTplStageName] = useState('Согласование');
  const [tplStagePolicy, setTplStagePolicy] = useState<ApprovalDecisionPolicy>('ANY');
  const [tplAssigneeUserId, setTplAssigneeUserId] = useState('');

  // Start route dialog
  const [startDialogOpen, setStartDialogOpen] = useState(false);
  const [startTemplateId, setStartTemplateId] = useState('');
  const [startTargetType, setStartTargetType] = useState('DOCUMENT');
  const [startTargetId, setStartTargetId] = useState('');

  // Create delegation dialog
  const [delegationDialogOpen, setDelegationDialogOpen] = useState(false);
  const [delegateId, setDelegateId] = useState('');
  const [delegateEndsAt, setDelegateEndsAt] = useState('');
  const [delegateReason, setDelegateReason] = useState('');

  const loadQueue = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await approvalApi.myQueue();
      setQueue(items);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  const loadTemplates = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await approvalApi.listTemplates();
      setTemplates(items);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  const loadDelegations = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await approvalApi.listDelegations();
      setDelegations(items);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (tab === 'queue') void loadQueue();
    if (tab === 'templates') void loadTemplates();
    if (tab === 'delegations') void loadDelegations();
  }, [tab, loadQueue, loadTemplates, loadDelegations]);

  useEffect(() => {
    if (entityId) {
      approvalApi
        .getRoute(entityId)
        .then((route) => setSelectedRoute(route))
        .catch((err) => setError(getErrorMessage(err)));
    }
  }, [entityId]);

  const handleOpenRoute = async (id: string) => {
    setError(null);
    try {
      const route = await approvalApi.getRoute(id);
      setSelectedRoute(route);
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleSearchTargetRoutes = async () => {
    if (!filterTargetId.trim()) return;
    setError(null);
    try {
      const items = await approvalApi.listRoutesForTarget(filterTargetType, filterTargetId.trim());
      setTargetRoutes(items);
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleSubmitDecision = async () => {
    if (!selectedRoute) return;
    if (decisionType !== 'APPROVE' && !decisionComment.trim()) {
      setError('Для отклонения или возврата обязателен комментарий');
      return;
    }
    setError(null);
    try {
      const updated = await approvalApi.submitDecision(selectedRoute.id, {
        decision: decisionType,
        comment: decisionComment.trim() || undefined,
      });
      setSelectedRoute(updated);
      setDecisionOpen(false);
      setDecisionComment('');
      setNotice('Решение сохранено');
      void loadQueue();
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleCancelRoute = async () => {
    if (!selectedRoute || !cancelReason.trim()) return;
    setError(null);
    try {
      const updated = await approvalApi.cancelRoute(selectedRoute.id, { reason: cancelReason.trim() });
      setSelectedRoute(updated);
      setCancelOpen(false);
      setCancelReason('');
      setNotice('Маршрут отменён');
      void loadQueue();
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleAddAssignee = async () => {
    if (!selectedRoute || !assigneeStageId || !assigneeTargetId.trim()) return;
    setError(null);
    try {
      const updated = await approvalApi.addAssignee(selectedRoute.id, assigneeStageId, {
        type: assigneeType,
        userId: assigneeType === 'USER' ? assigneeTargetId.trim() : undefined,
        roleId: assigneeType === 'ROLE' ? assigneeTargetId.trim() : undefined,
      });
      setSelectedRoute(updated);
      setAssigneeStageId(null);
      setAssigneeTargetId('');
      setNotice('Согласующий добавлен');
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleRemoveAssignee = async (stageId: string, assigneeId: string) => {
    if (!selectedRoute) return;
    setError(null);
    try {
      const updated = await approvalApi.removeAssignee(selectedRoute.id, stageId, assigneeId);
      setSelectedRoute(updated);
      setNotice('Согласующий снят');
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleCreateTemplate = async () => {
    if (!tplCode.trim() || !tplName.trim() || !tplAssigneeUserId.trim()) {
      setError('Заполните код, название и ID согласующего');
      return;
    }
    setError(null);
    try {
      await approvalApi.createTemplate({
        code: tplCode.trim(),
        name: tplName.trim(),
        targetType: tplTargetType,
        stages: [
          {
            stageNo: 1,
            name: tplStageName.trim() || 'Согласование',
            decisionPolicy: tplStagePolicy,
            assignees: [{ type: 'USER', userId: tplAssigneeUserId.trim() }],
          },
        ],
      });
      setTemplateDialogOpen(false);
      setTplCode('');
      setTplName('');
      setTplAssigneeUserId('');
      setNotice('Шаблон согласования создан');
      void loadTemplates();
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleStartRoute = async () => {
    if (!startTemplateId.trim() || !startTargetId.trim()) {
      setError('Выберите шаблон и укажите ID объекта');
      return;
    }
    setError(null);
    try {
      const route = await approvalApi.startRoute({
        templateId: startTemplateId.trim(),
        targetType: startTargetType,
        targetId: startTargetId.trim(),
      });
      setStartDialogOpen(false);
      setSelectedRoute(route);
      setNotice(`Маршрут #${route.id} запущен`);
      void loadQueue();
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleCreateDelegation = async () => {
    if (!delegateId.trim() || !delegateEndsAt.trim()) {
      setError('Укажите ID замещающего и дату окончания');
      return;
    }
    setError(null);
    try {
      const endsIso = new Date(delegateEndsAt).toISOString();
      await approvalApi.createDelegation({
        delegateId: delegateId.trim(),
        endsAt: endsIso,
        reason: delegateReason.trim() || undefined,
      });
      setDelegationDialogOpen(false);
      setDelegateId('');
      setDelegateEndsAt('');
      setDelegateReason('');
      setNotice('Делегирование создано');
      void loadDelegations();
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const handleRevokeDelegation = async (id: string) => {
    setError(null);
    try {
      await approvalApi.revokeDelegation(id);
      setNotice('Делегирование отозвано');
      void loadDelegations();
    } catch (err) {
      setError(getErrorMessage(err));
    }
  };

  const renderRoutesTable = (routes: ApprovalRouteDto[]) => (
    <TableContainer component={Paper} variant="outlined">
      <Table size="small">
        <TableHead>
          <TableRow>
            <TableCell>ID</TableCell>
            <TableCell>Объект</TableCell>
            <TableCell>Статус</TableCell>
            <TableCell>Текущий этап</TableCell>
            <TableCell>Версия объекта</TableCell>
            <TableCell>Запущен</TableCell>
            <TableCell align="right">Действия</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {routes.length === 0 ? (
            <TableRow>
              <TableCell colSpan={7} align="center">
                Нет маршрутов
              </TableCell>
            </TableRow>
          ) : (
            routes.map((route) => (
              <TableRow key={route.id} hover>
                <TableCell>#{route.id}</TableCell>
                <TableCell>
                  {TARGET_TYPE_LABELS[route.targetType] ?? route.targetType} #{route.targetId}
                </TableCell>
                <TableCell>
                  <Chip
                    size="small"
                    label={ROUTE_STATUS_LABELS[route.status]}
                    color={ROUTE_STATUS_COLORS[route.status]}
                  />
                </TableCell>
                <TableCell>Этап {route.currentStageNo}</TableCell>
                <TableCell>{route.targetVersion}</TableCell>
                <TableCell>{formatDateTime(route.startedAt)}</TableCell>
                <TableCell align="right">
                  <Button size="small" onClick={() => void handleOpenRoute(route.id)}>
                    Открыть
                  </Button>
                </TableCell>
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
    </TableContainer>
  );

  return (
    <Stack spacing={2}>
      <Stack direction="row" justifyContent="space-between" alignItems="center" flexWrap="wrap" gap={1}>
        <Box>
          <Typography variant="h5">Согласования и делегирование</Typography>
          <Typography variant="body2" color="text.secondary">
            Личная очередь решений, маршруты, шаблоны и замещение полномочий
          </Typography>
        </Box>
        <Stack direction="row" spacing={1}>
          <Button variant="outlined" onClick={() => setStartDialogOpen(true)}>
            Запустить маршрут
          </Button>
          {tab === 'templates' && (
            <Button variant="contained" onClick={() => setTemplateDialogOpen(true)}>
              Создать шаблон
            </Button>
          )}
          {tab === 'delegations' && (
            <Button variant="contained" onClick={() => setDelegationDialogOpen(true)}>
              Новое делегирование
            </Button>
          )}
        </Stack>
      </Stack>

      {error && (
        <Alert severity="error" onClose={() => setError(null)}>
          {error}
        </Alert>
      )}
      {notice && (
        <Alert severity="success" onClose={() => setNotice(null)}>
          {notice}
        </Alert>
      )}

      <Tabs value={tab} onChange={(_, next) => setTab(next)}>
        <Tab value="queue" label="Моя очередь" />
        <Tab value="templates" label="Шаблоны и маршруты" />
        <Tab value="delegations" label="Делегирование" />
      </Tabs>

      {loading && <Typography variant="body2">Загрузка...</Typography>}

      {tab === 'queue' && renderRoutesTable(queue)}

      {tab === 'templates' && (
        <Stack spacing={2}>
          <Paper variant="outlined" sx={{ p: 2 }}>
            <Stack direction="row" spacing={2} alignItems="center" flexWrap="wrap">
              <TextField
                select
                size="small"
                label="Тип объекта"
                value={filterTargetType}
                onChange={(e) => setFilterTargetType(e.target.value)}
                sx={{ minWidth: 200 }}
              >
                {Object.entries(TARGET_TYPE_LABELS).map(([code, label]) => (
                  <MenuItem key={code} value={code}>
                    {label}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                size="small"
                label="ID объекта"
                value={filterTargetId}
                onChange={(e) => setFilterTargetId(e.target.value)}
              />
              <Button variant="outlined" onClick={() => void handleSearchTargetRoutes()}>
                Найти маршруты
              </Button>
            </Stack>
            {targetRoutes !== null && (
              <Box mt={2}>{renderRoutesTable(targetRoutes)}</Box>
            )}
          </Paper>

          <TableContainer component={Paper} variant="outlined">
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Код</TableCell>
                  <TableCell>Название</TableCell>
                  <TableCell>Тип объекта</TableCell>
                  <TableCell>Этапы</TableCell>
                  <TableCell>Статус</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {templates.length === 0 ? (
                  <TableRow>
                    <TableCell colSpan={5} align="center">
                      Шаблоны не найдены
                    </TableCell>
                  </TableRow>
                ) : (
                  templates.map((tpl) => (
                    <TableRow key={tpl.id}>
                      <TableCell>{tpl.code}</TableCell>
                      <TableCell>{tpl.name}</TableCell>
                      <TableCell>{TARGET_TYPE_LABELS[tpl.targetType] ?? tpl.targetType}</TableCell>
                      <TableCell>{tpl.stages.length}</TableCell>
                      <TableCell>
                        <Chip size="small" label={tpl.active ? 'Активен' : 'Отключён'} color={tpl.active ? 'success' : 'default'} />
                      </TableCell>
                    </TableRow>
                  ))
                )}
              </TableBody>
            </Table>
          </TableContainer>
        </Stack>
      )}

      {tab === 'delegations' && (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>ID</TableCell>
                <TableCell>Кто делегирует</TableCell>
                <TableCell>Замещающий</TableCell>
                <TableCell>Период</TableCell>
                <TableCell>Причина</TableCell>
                <TableCell>Статус</TableCell>
                <TableCell align="right">Действия</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {delegations.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={7} align="center">
                    Нет делегирований
                  </TableCell>
                </TableRow>
              ) : (
                delegations.map((del) => (
                  <TableRow key={del.id}>
                    <TableCell>#{del.id}</TableCell>
                    <TableCell>{del.delegatorName} (#{del.delegatorId})</TableCell>
                    <TableCell>{del.delegateName} (#{del.delegateId})</TableCell>
                    <TableCell>
                      {formatDateTime(del.startsAt)} — {formatDateTime(del.endsAt)}
                    </TableCell>
                    <TableCell>{del.reason ?? '—'}</TableCell>
                    <TableCell>
                      <Chip size="small" label={del.active ? 'Активно' : 'Отозвано'} color={del.active ? 'success' : 'default'} />
                    </TableCell>
                    <TableCell align="right">
                      {del.active && (
                        <Button size="small" color="error" onClick={() => void handleRevokeDelegation(del.id)}>
                          Отозвать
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

      {selectedRoute && (
        <Paper variant="outlined" sx={{ p: 2 }}>
          <Stack spacing={2}>
            <Stack direction="row" justifyContent="space-between" alignItems="center" flexWrap="wrap" gap={1}>
              <Stack direction="row" spacing={1} alignItems="center">
                <Typography variant="h6">
                  Маршрут #{selectedRoute.id} — {TARGET_TYPE_LABELS[selectedRoute.targetType] ?? selectedRoute.targetType} #{selectedRoute.targetId}
                </Typography>
                <Chip
                  size="small"
                  label={ROUTE_STATUS_LABELS[selectedRoute.status]}
                  color={ROUTE_STATUS_COLORS[selectedRoute.status]}
                />
              </Stack>
              <Stack direction="row" spacing={1}>
                {selectedRoute.status === 'ACTIVE' && (
                  <>
                    <Button
                      size="small"
                      variant="contained"
                      onClick={() => {
                        setDecisionType('APPROVE');
                        setDecisionOpen(true);
                      }}
                    >
                      Принять решение
                    </Button>
                    <Button size="small" color="error" variant="outlined" onClick={() => setCancelOpen(true)}>
                      Отменить маршрут
                    </Button>
                  </>
                )}
                <Button size="small" onClick={() => setSelectedRoute(null)}>
                  Закрыть
                </Button>
              </Stack>
            </Stack>

            <Typography variant="body2" color="text.secondary">
              Зафиксированная версия объекта: {selectedRoute.targetVersion} · Текущий этап: {selectedRoute.currentStageNo}
            </Typography>

            <Divider />
            <Typography variant="subtitle2">Этапы маршрута</Typography>
            <Stack spacing={1}>
              {selectedRoute.stages.map((stage) => (
                <Paper key={stage.id} variant="outlined" sx={{ p: 1.5 }}>
                  <Stack direction="row" justifyContent="space-between" alignItems="center">
                    <Typography variant="body2" fontWeight={600}>
                      Этап {stage.stageNo}: {stage.name} ({stage.decisionPolicy})
                    </Typography>
                    <Stack direction="row" spacing={1} alignItems="center">
                      <Chip size="small" label={STAGE_STATUS_LABELS[stage.status]} />
                      {selectedRoute.status === 'ACTIVE' && (stage.status === 'PENDING' || stage.status === 'ACTIVE') && (
                        <Button size="small" onClick={() => setAssigneeStageId(stage.id)}>
                          Добавить согласующего
                        </Button>
                      )}
                    </Stack>
                  </Stack>
                  <Stack direction="row" spacing={1} mt={1} flexWrap="wrap">
                    {stage.assignees.map((assignee) => (
                      <Chip
                        key={assignee.id}
                        size="small"
                        variant="outlined"
                        label={
                          assignee.type === 'USER'
                            ? assignee.userFullName ?? `Пользователь #${assignee.userId}`
                            : `Роль: ${assignee.roleName ?? assignee.roleId}`
                        }
                        onDelete={
                          selectedRoute.status === 'ACTIVE' && (stage.status === 'PENDING' || stage.status === 'ACTIVE')
                            ? () => void handleRemoveAssignee(stage.id, assignee.id)
                            : undefined
                        }
                      />
                    ))}
                  </Stack>
                </Paper>
              ))}
            </Stack>

            <Divider />
            <Typography variant="subtitle2">Журнал решений</Typography>
            {selectedRoute.decisions.length === 0 ? (
              <Typography variant="body2" color="text.secondary">
                Решения ещё не приняты
              </Typography>
            ) : (
              <Stack spacing={0.5}>
                {selectedRoute.decisions.map((d) => (
                  <Typography key={d.id} variant="body2">
                    Этап {d.stageNo}: <strong>{DECISION_LABELS[d.decision]}</strong> — {d.decidedByFullName ?? `#${d.decidedBy}`} ({formatDateTime(d.createdAt)})
                    {d.comment ? ` · ${d.comment}` : ''}
                  </Typography>
                ))}
              </Stack>
            )}
          </Stack>
        </Paper>
      )}

      {/* Decision Dialog */}
      <Dialog open={decisionOpen} onClose={() => setDecisionOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Решение по маршруту #{selectedRoute?.id}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <TextField
              select
              label="Решение"
              value={decisionType}
              onChange={(e) => setDecisionType(e.target.value as ApprovalDecision)}
            >
              <MenuItem value="APPROVE">Одобрить</MenuItem>
              <MenuItem value="REJECT">Отклонить</MenuItem>
              <MenuItem value="RETURN">Вернуть на доработку</MenuItem>
            </TextField>
            <TextField
              label={decisionType === 'APPROVE' ? 'Комментарий (необязательно)' : 'Комментарий (обязательно)'}
              multiline
              minRows={3}
              value={decisionComment}
              onChange={(e) => setDecisionComment(e.target.value)}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDecisionOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleSubmitDecision()}>
            Подтвердить
          </Button>
        </DialogActions>
      </Dialog>

      {/* Cancel Dialog */}
      <Dialog open={cancelOpen} onClose={() => setCancelOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Отмена маршрута #{selectedRoute?.id}</DialogTitle>
        <DialogContent>
          <TextField
            fullWidth
            margin="dense"
            label="Причина отмены"
            multiline
            minRows={2}
            value={cancelReason}
            onChange={(e) => setCancelReason(e.target.value)}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCancelOpen(false)}>Закрыть</Button>
          <Button color="error" variant="contained" onClick={() => void handleCancelRoute()}>
            Отменить маршрут
          </Button>
        </DialogActions>
      </Dialog>

      {/* Add Assignee Dialog */}
      <Dialog open={assigneeStageId !== null} onClose={() => setAssigneeStageId(null)} fullWidth maxWidth="xs">
        <DialogTitle>Добавить согласующего</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <TextField
              select
              label="Тип"
              value={assigneeType}
              onChange={(e) => setAssigneeType(e.target.value as ApprovalAssigneeType)}
            >
              <MenuItem value="USER">Пользователь</MenuItem>
              <MenuItem value="ROLE">Роль</MenuItem>
            </TextField>
            <TextField
              label={assigneeType === 'USER' ? 'ID пользователя' : 'ID роли'}
              value={assigneeTargetId}
              onChange={(e) => setAssigneeTargetId(e.target.value)}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setAssigneeStageId(null)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleAddAssignee()}>
            Добавить
          </Button>
        </DialogActions>
      </Dialog>

      {/* Create Template Dialog */}
      <Dialog open={templateDialogOpen} onClose={() => setTemplateDialogOpen(false)} fullWidth maxWidth="sm">
        <DialogTitle>Создать шаблон согласования</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <TextField label="Код" value={tplCode} onChange={(e) => setTplCode(e.target.value)} />
            <TextField label="Название" value={tplName} onChange={(e) => setTplName(e.target.value)} />
            <TextField
              select
              label="Тип объекта"
              value={tplTargetType}
              onChange={(e) => setTplTargetType(e.target.value)}
            >
              {Object.entries(TARGET_TYPE_LABELS).map(([code, label]) => (
                <MenuItem key={code} value={code}>
                  {label}
                </MenuItem>
              ))}
            </TextField>
            <TextField label="Название этапа 1" value={tplStageName} onChange={(e) => setTplStageName(e.target.value)} />
            <TextField
              select
              label="Политика решения"
              value={tplStagePolicy}
              onChange={(e) => setTplStagePolicy(e.target.value as ApprovalDecisionPolicy)}
            >
              <MenuItem value="ANY">Любой согласующий (ANY)</MenuItem>
              <MenuItem value="ALL">Все согласующие (ALL)</MenuItem>
            </TextField>
            <TextField
              label="ID согласующего пользователя"
              value={tplAssigneeUserId}
              onChange={(e) => setTplAssigneeUserId(e.target.value)}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setTemplateDialogOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleCreateTemplate()}>
            Создать
          </Button>
        </DialogActions>
      </Dialog>

      {/* Start Route Dialog */}
      <Dialog open={startDialogOpen} onClose={() => setStartDialogOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Запустить маршрут согласования</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <TextField
              label="ID шаблона"
              value={startTemplateId}
              onChange={(e) => setStartTemplateId(e.target.value)}
            />
            <TextField
              select
              label="Тип объекта"
              value={startTargetType}
              onChange={(e) => setStartTargetType(e.target.value)}
            >
              {Object.entries(TARGET_TYPE_LABELS).map(([code, label]) => (
                <MenuItem key={code} value={code}>
                  {label}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              label="ID объекта"
              value={startTargetId}
              onChange={(e) => setStartTargetId(e.target.value)}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setStartDialogOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleStartRoute()}>
            Запустить
          </Button>
        </DialogActions>
      </Dialog>

      {/* Create Delegation Dialog */}
      <Dialog open={delegationDialogOpen} onClose={() => setDelegationDialogOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Новое делегирование полномочий</DialogTitle>
        <DialogContent>
          <Stack spacing={2} mt={1}>
            <TextField
              label="ID замещающего пользователя"
              value={delegateId}
              onChange={(e) => setDelegateId(e.target.value)}
            />
            <TextField
              label="Действует до"
              type="datetime-local"
              InputLabelProps={{ shrink: true }}
              value={delegateEndsAt}
              onChange={(e) => setDelegateEndsAt(e.target.value)}
            />
            <TextField
              label="Причина (необязательно)"
              value={delegateReason}
              onChange={(e) => setDelegateReason(e.target.value)}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDelegationDialogOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleCreateDelegation()}>
            Создать
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  );
}
