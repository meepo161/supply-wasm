import { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  Link,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import ContentCopyIcon from '@mui/icons-material/ContentCopy';
import OpenInNewIcon from '@mui/icons-material/OpenInNew';
import {
  buildTaskShareLink,
  buildTaskShareMessage,
  isValidPositiveTaskId,
  parseTaskShareLink,
} from './taskLogic';
import type { TaskDto, TaskShareParseResult } from './types';

interface TaskShareDialogProps {
  open: boolean;
  task: TaskDto | null;
  onClose: () => void;
  onOpenInternalTask: (taskId: string) => void;
}

/**
 * Диалог передачи и проверки ссылки на задачу (U011).
 * Разделяет внутреннюю команду erp://tasks/ID и внешние http(s)-ссылки.
 */
export function TaskShareDialog({
  open,
  task,
  onClose,
  onOpenInternalTask,
}: TaskShareDialogProps) {
  const [recipientId, setRecipientId] = useState('');
  const [recipientError, setRecipientError] = useState<string | null>(null);
  const [preparedNotice, setPreparedNotice] = useState<string | null>(null);
  const [copyFeedback, setCopyFeedback] = useState<string | null>(null);
  const [linkInput, setLinkInput] = useState('');
  const [parseResult, setParseResult] = useState<TaskShareParseResult | null>(null);

  useEffect(() => {
    if (open) {
      setRecipientId('');
      setRecipientError(null);
      setPreparedNotice(null);
      setCopyFeedback(null);
      setLinkInput(task ? buildTaskShareLink(task.id) : '');
      setParseResult(null);
    }
  }, [open, task]);

  const shareLink = task ? buildTaskShareLink(task.id) : '';
  const shareMessage = task ? buildTaskShareMessage(task) : '';

  const handleCopy = async (text: string, label: string) => {
    try {
      if (typeof navigator !== 'undefined' && navigator.clipboard?.writeText) {
        await navigator.clipboard.writeText(text);
        setCopyFeedback(`${label} скопировано в буфер обмена`);
      } else {
        setCopyFeedback('Буфер обмена недоступен в текущем окружении — выделите текст вручную');
      }
    } catch {
      setCopyFeedback('Не удалось скопировать — выделите текст вручную');
    }
  };

  const handlePrepareShare = async () => {
    setRecipientError(null);
    setPreparedNotice(null);
    if (!task) return;
    if (!isValidPositiveTaskId(recipientId)) {
      setRecipientError('Укажите корректный положительный ID получателя');
      return;
    }
    await handleCopy(shareMessage, 'Сообщение для передачи');
    setPreparedNotice(
      `Подготовлено сообщение для получателя #${recipientId.trim()}: «${task.title}» и ссылка ${shareLink}. Автоматическая отправка в чат недоступна в текущем контракте planning API — передайте скопированное сообщение в модуле «Чаты».`,
    );
  };

  const handleNavigateLink = () => {
    const parsed = parseTaskShareLink(linkInput);
    setParseResult(parsed);
    if (parsed.kind === 'internal' && parsed.taskId) {
      onOpenInternalTask(parsed.taskId);
      onClose();
    }
  };

  return (
    <Dialog
      open={open}
      onClose={onClose}
      maxWidth="sm"
      fullWidth
      aria-labelledby="task-share-dialog-title"
    >
      <DialogTitle id="task-share-dialog-title">
        {task ? `Передача задачи ${task.number}` : 'Открыть задачу по ссылке'}
      </DialogTitle>
      <DialogContent dividers>
        <Stack spacing={2.5}>
          {task && (
            <>
              <Box>
                <Typography variant="subtitle2" gutterBottom>
                  Карточка для передачи (U011)
                </Typography>
                <Box
                  sx={{
                    p: 1.5,
                    borderRadius: 1,
                    border: '1px solid',
                    borderColor: 'divider',
                    bgcolor: 'background.default',
                  }}
                >
                  <Typography variant="body2" fontWeight={600}>
                    {task.title} ({task.number})
                  </Typography>
                  <Typography
                    variant="body2"
                    color="primary.main"
                    sx={{ fontFamily: 'monospace', mt: 0.5 }}
                  >
                    {shareLink}
                  </Typography>
                </Box>
                <Stack direction="row" spacing={1} sx={{ mt: 1 }}>
                  <Button
                    size="small"
                    variant="outlined"
                    startIcon={<ContentCopyIcon />}
                    onClick={() => void handleCopy(shareLink, 'Ссылка')}
                  >
                    Копировать ссылку
                  </Button>
                  <Button
                    size="small"
                    variant="outlined"
                    startIcon={<ContentCopyIcon />}
                    onClick={() => void handleCopy(shareMessage, 'Текст с заголовком')}
                  >
                    Копировать заголовок и ссылку
                  </Button>
                </Stack>
              </Box>

              <Stack spacing={1.5}>
                <TextField
                  label="ID получателя"
                  value={recipientId}
                  onChange={(e) => setRecipientId(e.target.value)}
                  error={Boolean(recipientError)}
                  helperText={
                    recipientError ?? 'Укажите ID пользователя для подготовки сообщения передачи'
                  }
                  size="small"
                  fullWidth
                />
                <Button variant="contained" onClick={() => void handlePrepareShare()}>
                  Подготовить передачу
                </Button>
              </Stack>

              {copyFeedback && <Alert severity="info">{copyFeedback}</Alert>}
              {preparedNotice && <Alert severity="warning">{preparedNotice}</Alert>}

              <Divider />
            </>
          )}

          <Stack spacing={1.5}>
            <Typography variant="subtitle2">Переход по ссылке</Typography>
            <TextField
              label="Ссылка erp://tasks/ID, номер или http(s)-адрес"
              value={linkInput}
              onChange={(e) => {
                setLinkInput(e.target.value);
                if (parseResult) setParseResult(null);
              }}
              size="small"
              fullWidth
              placeholder="erp://tasks/42"
            />
            <Stack direction="row" spacing={1}>
              <Button variant="outlined" onClick={handleNavigateLink}>
                Проверить и открыть
              </Button>
            </Stack>

            {parseResult?.kind === 'invalid' && (
              <Alert severity="error" role="alert">
                {parseResult.error}
              </Alert>
            )}

            {parseResult?.kind === 'external' && parseResult.url && (
              <Alert
                severity="info"
                action={
                  <Button
                    component={Link}
                    href={parseResult.url}
                    target="_blank"
                    rel="noopener noreferrer"
                    color="inherit"
                    size="small"
                    endIcon={<OpenInNewIcon />}
                  >
                    Открыть
                  </Button>
                }
              >
                Внешняя ссылка отделена от внутренней команды задач: {parseResult.url}
              </Alert>
            )}
          </Stack>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Закрыть</Button>
      </DialogActions>
    </Dialog>
  );
}
