import React, { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Divider,
  FormControlLabel,
  IconButton,
  List,
  ListItemButton,
  ListItemText,
  MenuItem,
  Stack,
  Switch,
  Tab,
  Tabs,
  TextField,
  Typography,
} from '@mui/material';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import SendIcon from '@mui/icons-material/Send';
import AddCommentOutlinedIcon from '@mui/icons-material/AddCommentOutlined';
import CheckCircleOutlineIcon from '@mui/icons-material/CheckCircleOutline';
import CancelOutlinedIcon from '@mui/icons-material/CancelOutlined';
import { assistantApi } from './assistantApi';
import type {
  AssistantConfirmDraftResponseDto,
  AssistantConversationSummaryDto,
  AssistantDraftDto,
  AssistantMessageDto,
  AssistantProviderType,
  AssistantSettingsDto,
  AssistantStatusDto,
} from './assistantTypes';

const QUICK_PROMPTS = [
  'Создай задачу Проверить остатки на складе',
  'Создай проект Подготовка производства',
  'Создай склад Вспомогательный склад',
  'Создай документ Инструкция приёмки',
  'Найди болт',
];

export interface AssistantScreenProps {
  showSettingsTab?: boolean;
}

export const AssistantScreen: React.FC<AssistantScreenProps> = ({ showSettingsTab = false }) => {
  const [tab, setTab] = useState<'chat' | 'settings'>('chat');
  const [status, setStatus] = useState<AssistantStatusDto | null>(null);
  const [conversations, setConversations] = useState<AssistantConversationSummaryDto[]>([]);
  const [activeConversationId, setActiveConversationId] = useState<number | null>(null);
  const [messages, setMessages] = useState<AssistantMessageDto[]>([]);
  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [declinedDraftIds, setDeclinedDraftIds] = useState<Record<string, boolean>>({});
  const [confirmingDraftId, setConfirmingDraftId] = useState<string | null>(null);
  const [draftResults, setDraftResults] = useState<Record<string, AssistantConfirmDraftResponseDto>>({});

  // Settings tab state (U030)
  const [settings, setSettings] = useState<AssistantSettingsDto | null>(null);
  const [settingsSaving, setSettingsSaving] = useState(false);
  const [settingsMessage, setSettingsMessage] = useState<string | null>(null);
  const [settingsError, setSettingsError] = useState<string | null>(null);

  const loadInitial = useCallback(async () => {
    try {
      const [st, list] = await Promise.all([
        assistantApi.getStatus(),
        assistantApi.listConversations(),
      ]);
      setStatus(st);
      setConversations(list);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось загрузить состояние помощника');
    }
  }, []);

  useEffect(() => {
    void loadInitial();
  }, [loadInitial]);

  useEffect(() => {
    if (tab !== 'settings' || !showSettingsTab) return;
    setSettingsError(null);
    void assistantApi
      .getSettings()
      .then((data) => setSettings(data))
      .catch((err) => setSettingsError(err instanceof Error ? err.message : 'Не удалось загрузить настройки'));
  }, [tab, showSettingsTab]);

  const handleOpenConversation = async (id: number) => {
    setError(null);
    try {
      const detail = await assistantApi.getConversation(id);
      setActiveConversationId(detail.id);
      setMessages(detail.messages);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось открыть диалог');
    }
  };

  const handleDeleteConversation = async (id: number) => {
    setError(null);
    try {
      await assistantApi.deleteConversation(id);
      setConversations((prev) => prev.filter((c) => c.id !== id));
      if (activeConversationId === id) {
        setActiveConversationId(null);
        setMessages([]);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось удалить диалог');
    }
  };

  const handleNewConversation = () => {
    setActiveConversationId(null);
    setMessages([]);
    setError(null);
  };

  const handleSend = async (promptText?: string) => {
    const text = (promptText ?? input).trim();
    if (!text || sending) return;
    setError(null);
    setSending(true);
    const nextUserMsg: AssistantMessageDto = { role: 'USER', content: text };
    const outgoing = [...messages, nextUserMsg];
    setMessages(outgoing);
    if (!promptText) setInput('');

    try {
      const resp = await assistantApi.chat({
        messages: outgoing,
        conversationId: activeConversationId,
      });
      const assistantMsg: AssistantMessageDto = {
        role: 'ASSISTANT',
        content: resp.reply,
        toolUsed: resp.toolUsed,
        draft: resp.draft ?? null,
      };
      setMessages([...outgoing, assistantMsg]);
      if (resp.conversationId) {
        setActiveConversationId(resp.conversationId);
        const list = await assistantApi.listConversations();
        setConversations(list);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Ошибка запроса к помощнику');
    } finally {
      setSending(false);
    }
  };

  const handleConfirmDraft = async (draft: AssistantDraftDto) => {
    setError(null);
    setConfirmingDraftId(draft.draftId);
    try {
      const result = await assistantApi.confirmDraft({
        draft,
        conversationId: activeConversationId,
      });
      setDraftResults((prev) => ({ ...prev, [draft.draftId]: result }));
      setMessages((prev) =>
        prev.map((m) =>
          m.draft?.draftId === draft.draftId
            ? { ...m, draft: { ...m.draft, executed: true, executionSummary: result.summary } }
            : m,
        ),
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось подтвердить черновик');
    } finally {
      setConfirmingDraftId(null);
    }
  };

  const handleDeclineDraft = (draftId: string) => {
    setDeclinedDraftIds((prev) => ({ ...prev, [draftId]: true }));
  };

  const handleSaveSettings = async () => {
    if (!settings) return;
    setSettingsSaving(true);
    setSettingsMessage(null);
    setSettingsError(null);
    try {
      const saved = await assistantApi.updateSettings({
        enabled: settings.enabled,
        provider: settings.provider,
        baseUrl: settings.baseUrl,
        model: settings.model,
        timeoutSeconds: settings.timeoutSeconds,
        version: settings.version,
      });
      setSettings(saved);
      setSettingsMessage('Настройки сохранены');
      const st = await assistantApi.getStatus();
      setStatus(st);
    } catch (err) {
      setSettingsError(err instanceof Error ? err.message : 'Не удалось сохранить настройки');
    } finally {
      setSettingsSaving(false);
    }
  };

  const handleDisconnectOAuth = async () => {
    setSettingsError(null);
    try {
      const saved = await assistantApi.disconnectOAuth();
      setSettings(saved);
      setSettingsMessage('Подключение отключено');
    } catch (err) {
      setSettingsError(err instanceof Error ? err.message : 'Не удалось отключить OAuth');
    }
  };

  return (
    <Box sx={{ p: 2 }}>
      <Stack direction="row" spacing={2} alignItems="center" justifyContent="space-between" sx={{ mb: 2 }}>
        <Box>
          <Typography variant="h5">Помощник</Typography>
          <Typography variant="body2" color="text.secondary">
            {status
              ? `${status.available ? 'Доступен' : 'Отключён'} · ${status.model}`
              : 'Загрузка статуса...'}
          </Typography>
        </Box>
        {status && (
          <Chip
            label={status.available ? 'Локальный режим (без внешних вызовов)' : 'Отключён'}
            color={status.available ? 'success' : 'default'}
            size="small"
          />
        )}
      </Stack>

      {showSettingsTab && (
        <Tabs value={tab} onChange={(_, v) => setTab(v)} sx={{ mb: 2 }}>
          <Tab value="chat" label="Диалог" />
          <Tab value="settings" label="Настройки помощника" />
        </Tabs>
      )}

      {tab === 'chat' && (
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} alignItems="stretch">
          {/* Sidebar: conversations */}
          <Card sx={{ width: { xs: '100%', md: 280 }, flexShrink: 0 }}>
            <CardContent>
              <Button
                fullWidth
                variant="outlined"
                startIcon={<AddCommentOutlinedIcon />}
                onClick={handleNewConversation}
                sx={{ mb: 1.5 }}
              >
                Новый диалог
              </Button>
              <Divider sx={{ mb: 1 }} />
              {conversations.length === 0 ? (
                <Typography variant="body2" color="text.secondary">
                  История диалогов пуста
                </Typography>
              ) : (
                <List dense disablePadding>
                  {conversations.map((conv) => (
                    <Stack key={conv.id} direction="row" alignItems="center">
                      <ListItemButton
                        selected={conv.id === activeConversationId}
                        onClick={() => void handleOpenConversation(conv.id)}
                        sx={{ flexGrow: 1, minWidth: 0 }}
                      >
                        <ListItemText
                          primary={conv.title}
                          primaryTypographyProps={{ noWrap: true, variant: 'body2' }}
                        />
                      </ListItemButton>
                      <IconButton
                        size="small"
                        aria-label={`Удалить диалог ${conv.title}`}
                        onClick={() => void handleDeleteConversation(conv.id)}
                      >
                        <DeleteOutlineIcon fontSize="small" />
                      </IconButton>
                    </Stack>
                  ))}
                </List>
              )}
            </CardContent>
          </Card>

          {/* Main chat area */}
          <Card sx={{ flexGrow: 1, display: 'flex', flexDirection: 'column' }}>
            <CardContent sx={{ flexGrow: 1, display: 'flex', flexDirection: 'column', gap: 2 }}>
              {error && <Alert severity="error">{error}</Alert>}

              {/* Quick prompts */}
              <Stack direction="row" flexWrap="wrap" gap={1}>
                {QUICK_PROMPTS.map((prompt) => (
                  <Chip
                    key={prompt}
                    label={prompt}
                    size="small"
                    variant="outlined"
                    onClick={() => void handleSend(prompt)}
                  />
                ))}
              </Stack>

              <Divider />

              {/* Messages */}
              <Stack spacing={1.5} sx={{ minHeight: 240, maxHeight: 520, overflowY: 'auto' }}>
                {messages.length === 0 && (
                  <Typography variant="body2" color="text.secondary">
                    Выберите подсказку или введите запрос. Ответ с черновиком не вносит изменения до нажатия «Подтвердить».
                  </Typography>
                )}

                {messages.map((msg, idx) => {
                  const isUser = msg.role === 'USER';
                  const draft = msg.draft ?? null;
                  const isDeclined = draft ? Boolean(declinedDraftIds[draft.draftId]) : false;
                  const confirmResult = draft ? draftResults[draft.draftId] : undefined;

                  return (
                    <Box
                      key={idx}
                      sx={{
                        alignSelf: isUser ? 'flex-end' : 'flex-start',
                        maxWidth: '88%',
                        bgcolor: isUser ? 'primary.main' : 'action.hover',
                        color: isUser ? 'primary.contrastText' : 'text.primary',
                        p: 1.5,
                        borderRadius: 2,
                      }}
                    >
                      <Stack direction="row" spacing={1} alignItems="center" sx={{ mb: 0.5 }}>
                        <Typography variant="caption" sx={{ fontWeight: 600 }}>
                          {isUser ? 'Вы' : 'Помощник'}
                        </Typography>
                        {msg.toolUsed && (
                          <Chip label={msg.toolUsed} size="small" variant="outlined" />
                        )}
                      </Stack>
                      <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>
                        {msg.content}
                      </Typography>

                      {/* Draft confirmation card (U008) */}
                      {draft && (
                        <Card variant="outlined" sx={{ mt: 1.5, bgcolor: 'background.paper', color: 'text.primary' }}>
                          <CardContent>
                            <Stack direction="row" justifyContent="space-between" alignItems="center" sx={{ mb: 1 }}>
                              <Typography variant="subtitle2">{draft.title}</Typography>
                              {draft.executed ? (
                                <Chip label="Выполнено" color="success" size="small" icon={<CheckCircleOutlineIcon />} />
                              ) : isDeclined ? (
                                <Chip label="Отклонено" color="default" size="small" icon={<CancelOutlinedIcon />} />
                              ) : (
                                <Chip label="Черновик (не выполнено)" color="warning" size="small" />
                              )}
                            </Stack>

                            <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
                              {draft.summary}
                            </Typography>

                            {draft.actions && draft.actions.length > 0 && (
                              <Stack spacing={0.5} sx={{ mb: 1 }}>
                                {draft.actions.map((a, aIdx) => (
                                  <Typography key={aIdx} variant="caption">
                                    • {a.label} ({a.kind})
                                  </Typography>
                                ))}
                              </Stack>
                            )}

                            {(draft.executionSummary || confirmResult?.summary) && (
                              <Alert severity="success" sx={{ mt: 1, mb: 1 }}>
                                {confirmResult?.summary ?? draft.executionSummary}
                              </Alert>
                            )}

                            {confirmResult?.steps && confirmResult.steps.length > 0 && (
                              <Stack spacing={0.5} sx={{ mt: 1 }}>
                                {confirmResult.steps.map((s) => (
                                  <Typography key={s.stepNo} variant="caption" color="text.secondary">
                                    {s.stepNo + 1}. [{s.status}] {s.label} — {s.message}
                                  </Typography>
                                ))}
                              </Stack>
                            )}

                            {!draft.executed && !isDeclined && (
                              <Stack direction="row" spacing={1} sx={{ mt: 1.5 }}>
                                <Button
                                  size="small"
                                  variant="contained"
                                  disabled={confirmingDraftId === draft.draftId}
                                  onClick={() => void handleConfirmDraft(draft)}
                                >
                                  {confirmingDraftId === draft.draftId ? 'Выполнение...' : 'Подтвердить'}
                                </Button>
                                <Button
                                  size="small"
                                  variant="outlined"
                                  color="inherit"
                                  disabled={confirmingDraftId === draft.draftId}
                                  onClick={() => handleDeclineDraft(draft.draftId)}
                                >
                                  Отклонить
                                </Button>
                              </Stack>
                            )}
                          </CardContent>
                        </Card>
                      )}
                    </Box>
                  );
                })}
              </Stack>

              <Divider />

              {/* Composer */}
              <Stack direction="row" spacing={1}>
                <TextField
                  fullWidth
                  size="small"
                  label="Запрос к помощнику"
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' && !e.shiftKey) {
                      e.preventDefault();
                      void handleSend();
                    }
                  }}
                  disabled={sending}
                />
                <Button
                  variant="contained"
                  endIcon={<SendIcon />}
                  disabled={sending || !input.trim()}
                  onClick={() => void handleSend()}
                >
                  Отправить
                </Button>
              </Stack>
            </CardContent>
          </Card>
        </Stack>
      )}

      {tab === 'settings' && showSettingsTab && (
        <Card sx={{ maxWidth: 640 }}>
          <CardContent>
            <Stack spacing={2}>
              {settingsError && <Alert severity="error">{settingsError}</Alert>}
              {settingsMessage && <Alert severity="success">{settingsMessage}</Alert>}
              {!settings ? (
                <Typography variant="body2" color="text.secondary">
                  Загрузка настроек...
                </Typography>
              ) : (
                <>
                  <FormControlLabel
                    control={
                      <Switch
                        checked={settings.enabled}
                        onChange={(e) => setSettings({ ...settings, enabled: e.target.checked })}
                      />
                    }
                    label="Помощник включён"
                  />
                  <TextField
                    select
                    label="Провайдер"
                    size="small"
                    value={settings.provider}
                    onChange={(e) =>
                      setSettings({ ...settings, provider: e.target.value as AssistantProviderType })
                    }
                  >
                    <MenuItem value="LOCAL_OLLAMA">Локальный (LOCAL_OLLAMA)</MenuItem>
                    <MenuItem value="CHATGPT_OAUTH">OAuth (CHATGPT_OAUTH, локальная заглушка)</MenuItem>
                  </TextField>
                  <TextField
                    label="Адрес сервера модели"
                    size="small"
                    value={settings.baseUrl}
                    onChange={(e) => setSettings({ ...settings, baseUrl: e.target.value })}
                  />
                  <TextField
                    label="Модель"
                    size="small"
                    value={settings.model}
                    onChange={(e) => setSettings({ ...settings, model: e.target.value })}
                  />
                  <TextField
                    label="Таймаут (сек.)"
                    size="small"
                    type="number"
                    value={settings.timeoutSeconds}
                    onChange={(e) =>
                      setSettings({ ...settings, timeoutSeconds: Number(e.target.value) || 120 })
                    }
                  />
                  <Stack direction="row" spacing={1} alignItems="center">
                    <Chip
                      label={settings.oauthConnected ? 'OAuth подключён' : 'OAuth не подключён'}
                      color={settings.oauthConnected ? 'success' : 'default'}
                      size="small"
                    />
                    {settings.oauthConnected && (
                      <Button size="small" color="warning" onClick={() => void handleDisconnectOAuth()}>
                        Отключить OAuth
                      </Button>
                    )}
                  </Stack>
                  <Stack direction="row" spacing={1}>
                    <Button
                      variant="contained"
                      disabled={settingsSaving}
                      onClick={() => void handleSaveSettings()}
                    >
                      Сохранить
                    </Button>
                  </Stack>
                </>
              )}
            </Stack>
          </CardContent>
        </Card>
      )}
    </Box>
  );
};
