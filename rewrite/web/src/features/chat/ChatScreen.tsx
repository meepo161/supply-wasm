import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Alert,
  Badge,
  Box,
  Button,
  Card,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  FormControlLabel,
  IconButton,
  InputAdornment,
  List,
  ListItem,
  ListItemButton,
  ListItemText,
  MenuItem,
  Paper,
  Select,
  Stack,
  Switch,
  Tab,
  Tabs,
  TextField,
  Tooltip,
  Typography,
} from '@mui/material';
import SearchOutlinedIcon from '@mui/icons-material/SearchOutlined';
import SendOutlinedIcon from '@mui/icons-material/SendOutlined';
import PushPinOutlinedIcon from '@mui/icons-material/PushPinOutlined';
import ArchiveOutlinedIcon from '@mui/icons-material/ArchiveOutlined';
import NotificationsOffOutlinedIcon from '@mui/icons-material/NotificationsOffOutlined';
import NotificationsOutlinedIcon from '@mui/icons-material/NotificationsOutlined';
import AddOutlinedIcon from '@mui/icons-material/AddOutlined';
import BookmarkBorderOutlinedIcon from '@mui/icons-material/BookmarkBorderOutlined';
import AttachFileOutlinedIcon from '@mui/icons-material/AttachFileOutlined';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import DeleteOutlineOutlinedIcon from '@mui/icons-material/DeleteOutlineOutlined';
import ReplyOutlinedIcon from '@mui/icons-material/ReplyOutlined';
import PollOutlinedIcon from '@mui/icons-material/PollOutlined';
import AutoAwesomeOutlinedIcon from '@mui/icons-material/AutoAwesomeOutlined';
import DoneAllOutlinedIcon from '@mui/icons-material/DoneAllOutlined';
import CloseOutlinedIcon from '@mui/icons-material/CloseOutlined';
import ForumOutlinedIcon from '@mui/icons-material/ForumOutlined';
import ScheduleOutlinedIcon from '@mui/icons-material/ScheduleOutlined';
import { PageHeader } from '../../components/common/PageHeader';
import { StateBanner } from '../../components/common/StateBanner';
import { chatApi } from './chatApi';
import type {
  ChatMessageDto,
  ChatWorkspaceFilter,
  ChatWorkspaceKind,
  ConversationAiSummaryDto,
  ConversationKind,
  ConversationListItemDto,
  ConversationMessageDto,
  NotificationDto,
  PushPublicKeyResponse,
} from './chatTypes';

const QUICK_EMOJIS = ['👍', '✅', '👀', '❤️'];

function formatTime(iso?: string | null): string {
  if (!iso) return '';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return date.toLocaleString('ru-RU', {
    day: '2-digit',
    month: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

type UnifiedMessage = {
  id: string;
  authorName: string | null;
  content: string;
  createdAt: string;
  editedAt?: string | null;
  revokedAt?: string | null;
  type?: 'USER' | 'SYSTEM';
  reactions: Array<{ emoji: string; count: number; reactedByMe: boolean }>;
  attachments: Array<{ id: string; fileName: string; sizeBytes: string }>;
  version: string;
  poll?: ConversationMessageDto['poll'];
  threadReplyCount?: number;
  isSilent?: boolean;
};

function toUnifiedTask(m: ChatMessageDto): UnifiedMessage {
  return {
    id: m.id,
    authorName: m.authorName,
    content: m.content,
    createdAt: m.createdAt,
    editedAt: m.editedAt,
    revokedAt: m.revokedAt,
    type: m.type,
    reactions: m.reactions,
    attachments: m.attachments,
    version: m.version,
  };
}

function toUnifiedConversation(m: ConversationMessageDto): UnifiedMessage {
  return {
    id: m.id,
    authorName: m.authorName,
    content: m.content,
    createdAt: m.createdAt,
    editedAt: m.editedAt,
    revokedAt: m.revokedAt,
    type: 'USER',
    reactions: m.reactions,
    attachments: m.attachments,
    version: m.version,
    poll: m.poll,
    threadReplyCount: m.threadReplyCount,
    isSilent: m.isSilent,
  };
}

export function ChatScreen({ entityId }: { entityId?: string }) {
  const [sectionTab, setSectionTab] = useState<'dialogs' | 'notifications'>('dialogs');

  // U012: Workspace list state
  const [items, setItems] = useState<ConversationListItemDto[]>([]);
  const [listLoading, setListLoading] = useState(false);
  const [listError, setListError] = useState<string | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [filter, setFilter] = useState<ChatWorkspaceFilter>('ALL');
  const [kindFilter, setKindFilter] = useState<ChatWorkspaceKind | 'ALL'>('ALL');
  const [selected, setSelected] = useState<ConversationListItemDto | null>(null);

  // U014: History state
  const [messages, setMessages] = useState<UnifiedMessage[]>([]);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [historyError, setHistoryError] = useState<string | null>(null);
  const [hasMore, setHasMore] = useState(false);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [inChatSearch, setInChatSearch] = useState('');

  // U013: Editor state
  const [draft, setDraft] = useState('');
  const [files, setFiles] = useState<File[]>([]);
  const [sending, setSending] = useState(false);
  const [replyTarget, setReplyTarget] = useState<UnifiedMessage | null>(null);
  const [editTarget, setEditTarget] = useState<UnifiedMessage | null>(null);
  const [silentMode, setSilentMode] = useState(false);
  const [scheduledFor, setScheduledFor] = useState('');
  const [actionError, setActionError] = useState<string | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  // Dialogs
  const [createOpen, setCreateOpen] = useState(false);
  const [createKind, setCreateKind] = useState<ConversationKind>('GROUP');
  const [createTitle, setCreateTitle] = useState('');
  const [createParticipants, setCreateParticipants] = useState('');

  const [pollOpen, setPollOpen] = useState(false);
  const [pollQuestion, setPollQuestion] = useState('');
  const [pollOptions, setPollOptions] = useState('Да\nНет');
  const [pollMultiple, setPollMultiple] = useState(false);

  const [summaryDialog, setSummaryDialog] = useState<ConversationAiSummaryDto | null>(null);

  // Thread drawer dialog
  const [threadRoot, setThreadRoot] = useState<UnifiedMessage | null>(null);
  const [threadMessages, setThreadMessages] = useState<ConversationMessageDto[]>([]);
  const [threadDraft, setThreadDraft] = useState('');

  // Notifications & Push tab
  const [notifications, setNotifications] = useState<NotificationDto[]>([]);
  const [unreadNotifCount, setUnreadNotifCount] = useState(0);
  const [pushStatus, setPushStatus] = useState<PushPublicKeyResponse | null>(null);
  const [notifLoading, setNotifLoading] = useState(false);

  const loadWorkspace = useCallback(async () => {
    setListLoading(true);
    setListError(null);
    try {
      const page = await chatApi.listWorkspace({
        kind: kindFilter === 'ALL' ? undefined : kindFilter,
        filter,
        query: searchQuery.trim() || undefined,
      });
      setItems(page.items);
      if (entityId && !selected) {
        const match = page.items.find((i) => i.id === entityId);
        if (match) setSelected(match);
      }
    } catch (err) {
      setListError(err instanceof Error ? err.message : 'Не удалось загрузить список чатов');
    } finally {
      setListLoading(false);
    }
  }, [kindFilter, filter, searchQuery, entityId, selected]);

  useEffect(() => {
    void loadWorkspace();
  }, [kindFilter, filter]); // eslint-disable-line react-hooks/exhaustive-deps

  const loadMessages = useCallback(
    async (dialog: ConversationListItemDto, before?: string) => {
      if (!before) {
        setHistoryLoading(true);
        setHistoryError(null);
      }
      try {
        if (dialog.kind === 'TASK') {
          const page = await chatApi.listTaskMessages(dialog.id, { before, limit: 50 });
          const next = page.items.map(toUnifiedTask);
          setMessages((prev) => (before ? [...next, ...prev] : next));
          setHasMore(page.hasMore);
          setNextCursor(page.nextCursor);
          const last = next[next.length - 1];
          if (!before && last) {
            void chatApi.markTaskRead(dialog.id, last.id).catch(() => {});
          }
        } else {
          const page = await chatApi.listConversationMessages(dialog.id, { before, limit: 50 });
          const next = page.items.map(toUnifiedConversation);
          setMessages((prev) => (before ? [...next, ...prev] : next));
          setHasMore(page.hasMore);
          setNextCursor(page.nextCursor);
          const last = next[next.length - 1];
          if (!before && last) {
            void chatApi.markConversationRead(dialog.id, last.id).catch(() => {});
          }
        }
      } catch (err) {
        setHistoryError(err instanceof Error ? err.message : 'Не удалось загрузить историю');
      } finally {
        setHistoryLoading(false);
      }
    },
    [],
  );

  useEffect(() => {
    if (selected) {
      setMessages([]);
      setReplyTarget(null);
      setEditTarget(null);
      setActionError(null);
      void loadMessages(selected);
    }
  }, [selected?.kind, selected?.id, loadMessages]); // eslint-disable-line react-hooks/exhaustive-deps

  const loadNotifications = useCallback(async () => {
    setNotifLoading(true);
    try {
      const [page, pk] = await Promise.all([
        chatApi.listNotifications(50),
        chatApi.getPushPublicKey().catch(() => ({ enabled: false, publicKey: null })),
      ]);
      setNotifications(page.items);
      setUnreadNotifCount(page.unreadCount);
      setPushStatus(pk);
    } catch {
      // Keep UI usable even if push endpoint is unavailable
    } finally {
      setNotifLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadNotifications();
  }, [loadNotifications]);

  const handleSend = async () => {
    if (!selected) return;
    if (!draft.trim() && files.length === 0) return;
    setSending(true);
    setActionError(null);
    try {
      if (editTarget) {
        const updated =
          selected.kind === 'TASK'
            ? toUnifiedTask(
                await chatApi.editTaskMessage(selected.id, editTarget.id, draft.trim(), editTarget.version),
              )
            : toUnifiedConversation(
                await chatApi.editConversationMessage(
                  selected.id,
                  editTarget.id,
                  draft.trim(),
                  editTarget.version,
                ),
              );
        setMessages((prev) => prev.map((m) => (m.id === updated.id ? updated : m)));
        setEditTarget(null);
      } else if (selected.kind === 'CONVERSATION' && (silentMode || scheduledFor)) {
        await chatApi.scheduleMessage(selected.id, {
          content: draft.trim(),
          isSilent: silentMode,
          scheduledFor: scheduledFor ? new Date(scheduledFor).toISOString() : undefined,
        });
        await loadMessages(selected);
        setScheduledFor('');
        setSilentMode(false);
      } else {
        const created =
          selected.kind === 'TASK'
            ? toUnifiedTask(
                await chatApi.sendTaskMessage(selected.id, draft.trim(), {
                  replyToMessageId: replyTarget?.id,
                  files,
                }),
              )
            : toUnifiedConversation(
                await chatApi.sendConversationMessage(selected.id, draft.trim(), {
                  replyToMessageId: replyTarget?.id,
                  files,
                }),
              );
        setMessages((prev) => [...prev, created]);
      }
      setDraft('');
      setFiles([]);
      setReplyTarget(null);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Не удалось отправить сообщение');
    } finally {
      setSending(false);
    }
  };

  const handleReaction = async (msg: UnifiedMessage, emoji: string) => {
    if (!selected) return;
    try {
      let updatedReactions;
      if (selected.kind === 'TASK') {
        const already = msg.reactions.some((r) => r.emoji === emoji && r.reactedByMe);
        updatedReactions = already
          ? await chatApi.removeTaskReaction(selected.id, msg.id, emoji)
          : await chatApi.addTaskReaction(selected.id, msg.id, emoji);
      } else {
        updatedReactions = await chatApi.toggleConversationReaction(selected.id, msg.id, emoji);
      }
      setMessages((prev) =>
        prev.map((m) => (m.id === msg.id ? { ...m, reactions: updatedReactions } : m)),
      );
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Ошибка реакции');
    }
  };

  const handleRevoke = async (msg: UnifiedMessage) => {
    if (!selected) return;
    try {
      const updated =
        selected.kind === 'TASK'
          ? toUnifiedTask(await chatApi.revokeTaskMessage(selected.id, msg.id, msg.version))
          : toUnifiedConversation(await chatApi.revokeConversationMessage(selected.id, msg.id));
      setMessages((prev) => prev.map((m) => (m.id === updated.id ? updated : m)));
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Не удалось удалить сообщение');
    }
  };

  const handleToggleState = async (
    dialog: ConversationListItemDto,
    patch: { pinned?: boolean; muted?: boolean; archived?: boolean },
  ) => {
    try {
      await chatApi.updateWorkspaceState(dialog.kind, dialog.id, patch);
      await loadWorkspace();
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Не удалось обновить состояние диалога');
    }
  };

  const handleOpenSaved = async () => {
    try {
      const conv = await chatApi.getOrCreateSaved();
      await loadWorkspace();
      setSelected({
        kind: 'CONVERSATION',
        id: conv.id,
        title: 'Избранное',
        subtitle: 'Личные заметки',
        unreadCount: conv.unreadCount,
        mentionCount: 0,
        pinned: conv.pinned,
        muted: conv.muted,
        archived: conv.archived,
        lastMessageId: null,
        lastMessagePreview: conv.lastMessagePreview,
        lastMessageAt: conv.lastMessageAt,
      });
    } catch (err) {
      setListError(err instanceof Error ? err.message : 'Не удалось открыть «Избранное»');
    }
  };

  const handleCreateConversation = async () => {
    try {
      const participantIds = createParticipants
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean);
      const conv = await chatApi.createConversation({
        kind: createKind,
        title: createTitle.trim() || undefined,
        participantIds,
      });
      setCreateOpen(false);
      setCreateTitle('');
      setCreateParticipants('');
      await loadWorkspace();
      setSelected({
        kind: 'CONVERSATION',
        id: conv.id,
        title: conv.title || `Беседа #${conv.id}`,
        subtitle: conv.kind,
        unreadCount: 0,
        mentionCount: 0,
        pinned: conv.pinned,
        muted: conv.muted,
        archived: conv.archived,
        lastMessageId: null,
        lastMessagePreview: null,
        lastMessageAt: conv.createdAt,
      });
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Не удалось создать беседу');
    }
  };

  const handleCreatePoll = async () => {
    if (!selected || selected.kind !== 'CONVERSATION') return;
    const options = pollOptions
      .split('\n')
      .map((s) => s.trim())
      .filter(Boolean);
    try {
      const msg = await chatApi.createPoll(selected.id, {
        question: pollQuestion.trim(),
        options,
        isMultiple: pollMultiple,
      });
      setMessages((prev) => [...prev, toUnifiedConversation(msg)]);
      setPollOpen(false);
      setPollQuestion('');
      setPollOptions('Да\nНет');
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Не удалось создать опрос');
    }
  };

  const handleVote = async (pollId: string, optionId: string) => {
    if (!selected || selected.kind !== 'CONVERSATION') return;
    try {
      const updated = await chatApi.votePoll(selected.id, pollId, [optionId]);
      setMessages((prev) =>
        prev.map((m) => (m.id === updated.id ? toUnifiedConversation(updated) : m)),
      );
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Ошибка голосования');
    }
  };

  const handleOpenThread = async (msg: UnifiedMessage) => {
    if (!selected || selected.kind !== 'CONVERSATION') return;
    setThreadRoot(msg);
    try {
      const replies = await chatApi.listThread(selected.id, msg.id);
      setThreadMessages(replies);
    } catch {
      setThreadMessages([]);
    }
  };

  const handleSendThreadReply = async () => {
    if (!selected || !threadRoot || !threadDraft.trim()) return;
    try {
      const created = await chatApi.sendThreadReply(selected.id, threadRoot.id, threadDraft.trim());
      setThreadMessages((prev) => [...prev, created]);
      setThreadDraft('');
      setMessages((prev) =>
        prev.map((m) =>
          m.id === threadRoot.id
            ? { ...m, threadReplyCount: (m.threadReplyCount ?? 0) + 1 }
            : m,
        ),
      );
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Ошибка отправки в тред');
    }
  };

  const handleAiSummary = async () => {
    if (!selected || selected.kind !== 'CONVERSATION') return;
    try {
      const summary = await chatApi.aiSummary(selected.id);
      setSummaryDialog(summary);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : 'Не удалось получить сводку');
    }
  };

  const handleInChatSearch = async () => {
    if (!selected) return;
    const q = inChatSearch.trim();
    if (!q) {
      await loadMessages(selected);
      return;
    }
    try {
      if (selected.kind === 'TASK') {
        const res = await chatApi.searchTaskMessages(selected.id, q);
        setMessages(res.map((r) => toUnifiedTask(r.message)));
      } else {
        const res = await chatApi.searchConversationMessages(selected.id, q);
        setMessages(res.items.map(toUnifiedConversation));
      }
      setHasMore(false);
    } catch (err) {
      setHistoryError(err instanceof Error ? err.message : 'Ошибка поиска по сообщениям');
    }
  };

  const visibleTitle = useMemo(() => selected?.title ?? 'Выберите диалог', [selected]);

  return (
    <Box>
      <PageHeader
        title="Чаты и уведомления"
        subtitle="Единый список бесед, задачи, реакции, опросы, треды и Web Push (U012–U014)"
        actions={
          <Stack direction="row" spacing={1}>
            <Button
              size="small"
              variant="outlined"
              startIcon={<BookmarkBorderOutlinedIcon fontSize="small" />}
              onClick={handleOpenSaved}
            >
              Избранное
            </Button>
            <Button
              size="small"
              variant="contained"
              startIcon={<AddOutlinedIcon fontSize="small" />}
              onClick={() => setCreateOpen(true)}
            >
              Новая беседа
            </Button>
          </Stack>
        }
      />

      <Tabs
        value={sectionTab}
        onChange={(_, val) => setSectionTab(val)}
        sx={{ mb: 2, borderBottom: 1, borderColor: 'divider' }}
      >
        <Tab value="dialogs" label="Диалоги и задачи" />
        <Tab
          value="notifications"
          label={
            <Badge color="error" badgeContent={unreadNotifCount} max={99}>
              <Box sx={{ pr: unreadNotifCount > 0 ? 1.5 : 0 }}>Уведомления и Push</Box>
            </Badge>
          }
        />
      </Tabs>

      {sectionTab === 'notifications' ? (
        <Card variant="outlined" sx={{ p: 2 }}>
          <Stack direction="row" justifyContent="space-between" alignItems="center" mb={2}>
            <Stack direction="row" spacing={1} alignItems="center">
              <NotificationsOutlinedIcon fontSize="small" />
              <Typography variant="subtitle1" fontWeight={600}>
                Центр уведомлений
              </Typography>
              <Chip
                size="small"
                color={pushStatus?.enabled ? 'success' : 'default'}
                label={pushStatus?.enabled ? 'Web Push включён' : 'Web Push отключён (нет VAPID)'}
              />
            </Stack>
            <Button
              size="small"
              startIcon={<DoneAllOutlinedIcon fontSize="small" />}
              disabled={unreadNotifCount === 0}
              onClick={async () => {
                await chatApi.markAllNotificationsRead();
                await loadNotifications();
              }}
            >
              Прочитать все
            </Button>
          </Stack>
          {notifLoading ? (
            <Typography variant="body2" color="text.secondary">
              Загрузка уведомлений…
            </Typography>
          ) : notifications.length === 0 ? (
            <StateBanner
              kind="empty"
              title="Нет уведомлений"
              description="Новые упоминания и сообщения появятся здесь."
            />
          ) : (
            <List disablePadding>
              {notifications.map((n) => (
                <ListItem
                  key={n.id}
                  disablePadding
                  divider
                  sx={{ bgcolor: n.isRead ? 'transparent' : 'action.hover' }}
                  secondaryAction={
                    !n.isRead ? (
                      <Button
                        size="small"
                        onClick={async () => {
                          await chatApi.markNotificationRead(n.id);
                          await loadNotifications();
                        }}
                      >
                        Прочитано
                      </Button>
                    ) : null
                  }
                >
                  <ListItemText
                    sx={{ px: 2, py: 1, pr: 14 }}
                    primary={
                      <Typography variant="body2" fontWeight={n.isRead ? 400 : 600}>
                        {n.title}
                      </Typography>
                    }
                    secondary={`${n.entityType} #${n.entityId} · ${formatTime(n.createdAt)}`}
                  />
                </ListItem>
              ))}
            </List>
          )}
        </Card>
      ) : (
        <Box
          sx={{
            display: 'grid',
            gridTemplateColumns: { xs: '1fr', md: '340px 1fr' },
            gap: 2,
            minHeight: 540,
          }}
        >
          {/* U012: Unified Chat List */}
          <Card variant="outlined" sx={{ display: 'flex', flexDirection: 'column', overflow: 'hidden' }}>
            <Box sx={{ p: 1.5, borderBottom: 1, borderColor: 'divider' }}>
              <TextField
                fullWidth
                size="small"
                placeholder="Поиск по чатам…"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') void loadWorkspace();
                }}
                InputProps={{
                  startAdornment: (
                    <InputAdornment position="start">
                      <SearchOutlinedIcon fontSize="small" />
                    </InputAdornment>
                  ),
                }}
              />
              <Stack direction="row" spacing={0.5} mt={1} flexWrap="wrap">
                {(
                  [
                    ['ALL', 'Все'],
                    ['UNREAD', 'Непрочитанные'],
                    ['PINNED', 'Закреплённые'],
                    ['ARCHIVED', 'Архив'],
                  ] as const
                ).map(([key, label]) => (
                  <Chip
                    key={key}
                    size="small"
                    label={label}
                    color={filter === key ? 'primary' : 'default'}
                    variant={filter === key ? 'filled' : 'outlined'}
                    onClick={() => setFilter(key)}
                  />
                ))}
              </Stack>
              <Stack direction="row" spacing={0.5} mt={1}>
                {(
                  [
                    ['ALL', 'Все типы'],
                    ['TASK', 'Задачи'],
                    ['CONVERSATION', 'Беседы'],
                  ] as const
                ).map(([key, label]) => (
                  <Chip
                    key={key}
                    size="small"
                    label={label}
                    variant={kindFilter === key ? 'filled' : 'outlined'}
                    onClick={() => setKindFilter(key)}
                  />
                ))}
              </Stack>
            </Box>

            <Box sx={{ flex: 1, overflowY: 'auto' }}>
              {listError && (
                <Alert severity="error" sx={{ m: 1 }}>
                  {listError}
                </Alert>
              )}
              {listLoading ? (
                <Typography variant="body2" color="text.secondary" sx={{ p: 2 }}>
                  Загрузка списка…
                </Typography>
              ) : items.length === 0 ? (
                <Typography variant="body2" color="text.secondary" sx={{ p: 2 }}>
                  Диалоги не найдены
                </Typography>
              ) : (
                <List disablePadding>
                  {items.map((item) => {
                    const isSelected = selected?.kind === item.kind && selected?.id === item.id;
                    return (
                      <ListItem
                        key={`${item.kind}:${item.id}`}
                        disablePadding
                        divider
                        secondaryAction={
                          <Stack direction="row" spacing={0}>
                            <Tooltip title={item.pinned ? 'Открепить' : 'Закрепить'}>
                              <IconButton
                                size="small"
                                onClick={(e) => {
                                  e.stopPropagation();
                                  void handleToggleState(item, { pinned: !item.pinned });
                                }}
                              >
                                <PushPinOutlinedIcon
                                  fontSize="inherit"
                                  color={item.pinned ? 'primary' : 'inherit'}
                                />
                              </IconButton>
                            </Tooltip>
                            <Tooltip title={item.archived ? 'Вернуть из архива' : 'В архив'}>
                              <IconButton
                                size="small"
                                onClick={(e) => {
                                  e.stopPropagation();
                                  void handleToggleState(item, { archived: !item.archived });
                                }}
                              >
                                <ArchiveOutlinedIcon fontSize="inherit" />
                              </IconButton>
                            </Tooltip>
                          </Stack>
                        }
                      >
                        <ListItemButton selected={isSelected} onClick={() => setSelected(item)}>
                          <ListItemText
                            primary={
                              <Stack direction="row" spacing={1} alignItems="center">
                                <Typography variant="body2" fontWeight={item.unreadCount > 0 ? 700 : 500} noWrap>
                                  {item.title}
                                </Typography>
                                {item.unreadCount > 0 && (
                                  <Chip size="small" color="primary" label={item.unreadCount} />
                                )}
                                {item.muted && <NotificationsOffOutlinedIcon fontSize="inherit" color="disabled" />}
                              </Stack>
                            }
                            secondary={
                              <Typography variant="caption" color="text.secondary" noWrap display="block">
                                {item.lastMessagePreview || item.subtitle || 'Нет сообщений'}
                              </Typography>
                            }
                            sx={{ pr: 6 }}
                          />
                        </ListItemButton>
                      </ListItem>
                    );
                  })}
                </List>
              )}
            </Box>
          </Card>

          {/* U013 + U014: History & Editor */}
          <Card variant="outlined" sx={{ display: 'flex', flexDirection: 'column', overflow: 'hidden' }}>
            {!selected ? (
              <Box sx={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center', p: 4 }}>
                <StateBanner
                  kind="empty"
                  title="Выберите чат или задачу"
                  description="Откройте любой диалог слева или создайте новую беседу."
                />
              </Box>
            ) : (
              <>
                <Box
                  sx={{
                    px: 2,
                    py: 1.25,
                    borderBottom: 1,
                    borderColor: 'divider',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: 1,
                    flexWrap: 'wrap',
                  }}
                >
                  <Box>
                    <Typography variant="subtitle1" fontWeight={600}>
                      {visibleTitle}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      {selected.kind === 'TASK' ? 'Чат задачи' : 'Беседа'} · #{selected.id}
                    </Typography>
                  </Box>
                  <Stack direction="row" spacing={1} alignItems="center">
                    <TextField
                      size="small"
                      placeholder="Поиск в чате…"
                      value={inChatSearch}
                      onChange={(e) => setInChatSearch(e.target.value)}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter') void handleInChatSearch();
                      }}
                      sx={{ width: 180 }}
                    />
                    {selected.kind === 'CONVERSATION' && (
                      <>
                        <Tooltip title="Создать опрос">
                          <IconButton size="small" onClick={() => setPollOpen(true)}>
                            <PollOutlinedIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                        <Tooltip title="Сводка беседы">
                          <IconButton size="small" onClick={handleAiSummary}>
                            <AutoAwesomeOutlinedIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
                      </>
                    )}
                  </Stack>
                </Box>

                {/* U014: Message History */}
                <Box sx={{ flex: 1, overflowY: 'auto', p: 2, bgcolor: 'background.default' }}>
                  {historyError && (
                    <Alert severity="error" sx={{ mb: 1.5 }}>
                      {historyError}
                    </Alert>
                  )}
                  {hasMore && nextCursor && (
                    <Box sx={{ textAlign: 'center', mb: 1.5 }}>
                      <Button size="small" onClick={() => void loadMessages(selected, nextCursor)}>
                        Загрузить ранние сообщения
                      </Button>
                    </Box>
                  )}
                  {historyLoading ? (
                    <Typography variant="body2" color="text.secondary">
                      Загрузка сообщений…
                    </Typography>
                  ) : messages.length === 0 ? (
                    <Typography variant="body2" color="text.secondary">
                      Сообщений пока нет. Напишите первым!
                    </Typography>
                  ) : (
                    <Stack spacing={1.25}>
                      {messages.map((msg) => (
                        <Paper
                          key={msg.id}
                          variant="outlined"
                          sx={{
                            p: 1.25,
                            bgcolor: msg.type === 'SYSTEM' ? 'action.hover' : 'background.paper',
                          }}
                        >
                          <Stack direction="row" justifyContent="space-between" alignItems="center" mb={0.5}>
                            <Stack direction="row" spacing={1} alignItems="center">
                              <Typography variant="caption" fontWeight={700}>
                                {msg.type === 'SYSTEM' ? 'Система' : msg.authorName || 'Пользователь'}
                              </Typography>
                              <Typography variant="caption" color="text.secondary">
                                {formatTime(msg.createdAt)}
                              </Typography>
                              {msg.editedAt && (
                                <Typography variant="caption" color="text.secondary">
                                  (изм.)
                                </Typography>
                              )}
                              {msg.isSilent && <Chip size="small" label="Без звука" variant="outlined" />}
                            </Stack>
                            {!msg.revokedAt && msg.type !== 'SYSTEM' && (
                              <Stack direction="row" spacing={0}>
                                <Tooltip title="Ответить">
                                  <IconButton size="small" onClick={() => setReplyTarget(msg)}>
                                    <ReplyOutlinedIcon fontSize="inherit" />
                                  </IconButton>
                                </Tooltip>
                                {selected.kind === 'CONVERSATION' && (
                                  <Tooltip title="Тред">
                                    <IconButton size="small" onClick={() => void handleOpenThread(msg)}>
                                      <ForumOutlinedIcon fontSize="inherit" />
                                    </IconButton>
                                  </Tooltip>
                                )}
                                <Tooltip title="Редактировать">
                                  <IconButton
                                    size="small"
                                    onClick={() => {
                                      setEditTarget(msg);
                                      setDraft(msg.content);
                                    }}
                                  >
                                    <EditOutlinedIcon fontSize="inherit" />
                                  </IconButton>
                                </Tooltip>
                                <Tooltip title="Удалить">
                                  <IconButton size="small" onClick={() => void handleRevoke(msg)}>
                                    <DeleteOutlineOutlinedIcon fontSize="inherit" />
                                  </IconButton>
                                </Tooltip>
                              </Stack>
                            )}
                          </Stack>

                          <Typography
                            variant="body2"
                            sx={{
                              whiteSpace: 'pre-wrap',
                              fontStyle: msg.revokedAt ? 'italic' : 'normal',
                              color: msg.revokedAt ? 'text.secondary' : 'text.primary',
                            }}
                          >
                            {msg.content}
                          </Typography>

                          {msg.poll && (
                            <Box sx={{ mt: 1, p: 1, borderRadius: 1, bgcolor: 'action.hover' }}>
                              <Typography variant="caption" fontWeight={700} display="block" mb={0.5}>
                                Опрос: {msg.poll.question} ({msg.poll.totalVotes})
                              </Typography>
                              <Stack spacing={0.5}>
                                {msg.poll.options.map((opt) => (
                                  <Button
                                    key={opt.id}
                                    size="small"
                                    variant={opt.votedByMe ? 'contained' : 'outlined'}
                                    onClick={() => void handleVote(msg.poll!.id, opt.id)}
                                    sx={{ justifyContent: 'space-between' }}
                                  >
                                    <span>{opt.label}</span>
                                    <span>{opt.voteCount}</span>
                                  </Button>
                                ))}
                              </Stack>
                            </Box>
                          )}

                          {msg.attachments.length > 0 && (
                            <Stack direction="row" spacing={0.5} mt={0.75} flexWrap="wrap">
                              {msg.attachments.map((att) => (
                                <Chip key={att.id} size="small" variant="outlined" label={att.fileName} />
                              ))}
                            </Stack>
                          )}

                          {!msg.revokedAt && (
                            <Stack direction="row" spacing={0.5} mt={0.75} alignItems="center" flexWrap="wrap">
                              {msg.reactions.map((r) => (
                                <Chip
                                  key={r.emoji}
                                  size="small"
                                  label={`${r.emoji} ${r.count}`}
                                  color={r.reactedByMe ? 'primary' : 'default'}
                                  variant={r.reactedByMe ? 'filled' : 'outlined'}
                                  onClick={() => void handleReaction(msg, r.emoji)}
                                />
                              ))}
                              {QUICK_EMOJIS.filter((e) => !msg.reactions.some((r) => r.emoji === e)).map(
                                (emoji) => (
                                  <Chip
                                    key={emoji}
                                    size="small"
                                    label={emoji}
                                    variant="outlined"
                                    onClick={() => void handleReaction(msg, emoji)}
                                    sx={{ opacity: 0.7 }}
                                  />
                                ),
                              )}
                              {selected.kind === 'CONVERSATION' && (msg.threadReplyCount ?? 0) > 0 && (
                                <Button size="small" onClick={() => void handleOpenThread(msg)}>
                                  Ответов в треде: {msg.threadReplyCount}
                                </Button>
                              )}
                            </Stack>
                          )}
                        </Paper>
                      ))}
                    </Stack>
                  )}
                </Box>

                <Divider />

                {/* U013: Message Editor */}
                <Box sx={{ p: 1.5 }}>
                  {actionError && (
                    <Alert severity="error" sx={{ mb: 1 }} onClose={() => setActionError(null)}>
                      {actionError}
                    </Alert>
                  )}
                  {(replyTarget || editTarget) && (
                    <Stack
                      direction="row"
                      justifyContent="space-between"
                      alignItems="center"
                      sx={{ mb: 1, px: 1, py: 0.5, bgcolor: 'action.hover', borderRadius: 1 }}
                    >
                      <Typography variant="caption" noWrap>
                        {editTarget
                          ? `Редактирование: ${editTarget.content.slice(0, 60)}`
                          : `Ответ на: ${replyTarget?.content.slice(0, 60)}`}
                      </Typography>
                      <IconButton
                        size="small"
                        onClick={() => {
                          setReplyTarget(null);
                          setEditTarget(null);
                          if (editTarget) setDraft('');
                        }}
                      >
                        <CloseOutlinedIcon fontSize="inherit" />
                      </IconButton>
                    </Stack>
                  )}
                  {files.length > 0 && (
                    <Stack direction="row" spacing={0.5} mb={1} flexWrap="wrap">
                      {files.map((f, idx) => (
                        <Chip
                          key={`${f.name}-${idx}`}
                          size="small"
                          label={f.name}
                          onDelete={() => setFiles((prev) => prev.filter((_, i) => i !== idx))}
                        />
                      ))}
                    </Stack>
                  )}
                  <Stack direction="row" spacing={1} alignItems="flex-end">
                    <input
                      ref={fileInputRef}
                      type="file"
                      multiple
                      hidden
                      onChange={(e) => {
                        const chosen = Array.from(e.target.files ?? []);
                        setFiles((prev) => [...prev, ...chosen].slice(0, 5));
                        e.target.value = '';
                      }}
                    />
                    <Tooltip title="Прикрепить файл">
                      <IconButton onClick={() => fileInputRef.current?.click()}>
                        <AttachFileOutlinedIcon fontSize="small" />
                      </IconButton>
                    </Tooltip>
                    <TextField
                      fullWidth
                      multiline
                      maxRows={4}
                      size="small"
                      placeholder="Напишите сообщение… (Enter — отправить, Shift+Enter — перенос)"
                      value={draft}
                      onChange={(e) => setDraft(e.target.value)}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter' && !e.shiftKey) {
                          e.preventDefault();
                          void handleSend();
                        }
                      }}
                    />
                    <Button
                      variant="contained"
                      endIcon={<SendOutlinedIcon fontSize="small" />}
                      disabled={sending || (!draft.trim() && files.length === 0)}
                      onClick={() => void handleSend()}
                    >
                      {editTarget ? 'Сохранить' : 'Отправить'}
                    </Button>
                  </Stack>
                  {selected.kind === 'CONVERSATION' && !editTarget && (
                    <Stack direction="row" spacing={2} alignItems="center" mt={1}>
                      <FormControlLabel
                        control={
                          <Switch
                            size="small"
                            checked={silentMode}
                            onChange={(e) => setSilentMode(e.target.checked)}
                          />
                        }
                        label={<Typography variant="caption">Без уведомления</Typography>}
                      />
                      <Stack direction="row" spacing={0.5} alignItems="center">
                        <ScheduleOutlinedIcon fontSize="small" color="action" />
                        <TextField
                          size="small"
                          type="datetime-local"
                          value={scheduledFor}
                          onChange={(e) => setScheduledFor(e.target.value)}
                          inputProps={{ 'aria-label': 'Отложенная отправка' }}
                        />
                      </Stack>
                    </Stack>
                  )}
                </Box>
              </>
            )}
          </Card>
        </Box>
      )}

      {/* Create conversation dialog */}
      <Dialog open={createOpen} onClose={() => setCreateOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Новая беседа</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Select
              size="small"
              value={createKind}
              onChange={(e) => setCreateKind(e.target.value as ConversationKind)}
            >
              <MenuItem value="GROUP">Групповая беседа</MenuItem>
              <MenuItem value="DIRECT">Личный диалог</MenuItem>
            </Select>
            {createKind === 'GROUP' && (
              <TextField
                size="small"
                label="Название беседы"
                value={createTitle}
                onChange={(e) => setCreateTitle(e.target.value)}
              />
            )}
            <TextField
              size="small"
              label="ID участников (через запятую)"
              value={createParticipants}
              onChange={(e) => setCreateParticipants(e.target.value)}
              placeholder="2, 3"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCreateOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleCreateConversation()}>
            Создать
          </Button>
        </DialogActions>
      </Dialog>

      {/* Create poll dialog */}
      <Dialog open={pollOpen} onClose={() => setPollOpen(false)} fullWidth maxWidth="xs">
        <DialogTitle>Новый опрос</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField
              size="small"
              label="Вопрос"
              value={pollQuestion}
              onChange={(e) => setPollQuestion(e.target.value)}
            />
            <TextField
              size="small"
              multiline
              minRows={3}
              label="Варианты (по одному в строке)"
              value={pollOptions}
              onChange={(e) => setPollOptions(e.target.value)}
            />
            <FormControlLabel
              control={
                <Switch checked={pollMultiple} onChange={(e) => setPollMultiple(e.target.checked)} />
              }
              label="Несколько вариантов"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setPollOpen(false)}>Отмена</Button>
          <Button variant="contained" onClick={() => void handleCreatePoll()}>
            Опубликовать
          </Button>
        </DialogActions>
      </Dialog>

      {/* AI summary dialog */}
      <Dialog open={Boolean(summaryDialog)} onClose={() => setSummaryDialog(null)} fullWidth maxWidth="sm">
        <DialogTitle>Сводка беседы</DialogTitle>
        <DialogContent>
          {summaryDialog && (
            <Stack spacing={1.5}>
              <Typography variant="body2">{summaryDialog.summary}</Typography>
              <List dense>
                {summaryDialog.keyPoints.map((pt, idx) => (
                  <ListItem key={idx} disableGutters>
                    <ListItemText primary={`• ${pt}`} />
                  </ListItem>
                ))}
              </List>
            </Stack>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setSummaryDialog(null)}>Закрыть</Button>
        </DialogActions>
      </Dialog>

      {/* Thread dialog */}
      <Dialog open={Boolean(threadRoot)} onClose={() => setThreadRoot(null)} fullWidth maxWidth="sm">
        <DialogTitle>Тред обсуждения</DialogTitle>
        <DialogContent>
          {threadRoot && (
            <Stack spacing={1.5}>
              <Paper variant="outlined" sx={{ p: 1.25, bgcolor: 'action.hover' }}>
                <Typography variant="caption" fontWeight={700}>
                  {threadRoot.authorName || 'Пользователь'}
                </Typography>
                <Typography variant="body2">{threadRoot.content}</Typography>
              </Paper>
              <Stack spacing={1}>
                {threadMessages.map((tm) => (
                  <Paper key={tm.id} variant="outlined" sx={{ p: 1 }}>
                    <Typography variant="caption" fontWeight={700}>
                      {tm.authorName || 'Пользователь'} · {formatTime(tm.createdAt)}
                    </Typography>
                    <Typography variant="body2">{tm.content}</Typography>
                  </Paper>
                ))}
              </Stack>
              <Stack direction="row" spacing={1}>
                <TextField
                  fullWidth
                  size="small"
                  placeholder="Ответить в тред…"
                  value={threadDraft}
                  onChange={(e) => setThreadDraft(e.target.value)}
                />
                <Button variant="contained" onClick={() => void handleSendThreadReply()}>
                  Отправить
                </Button>
              </Stack>
            </Stack>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setThreadRoot(null)}>Закрыть</Button>
        </DialogActions>
      </Dialog>
    </Box>
  );
}
