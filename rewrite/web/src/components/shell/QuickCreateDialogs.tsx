import { useState, type FormEvent } from 'react';
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
} from '@mui/material';

interface QuickCreateDialogProps {
  open: boolean;
  kind: 'project' | 'task' | null;
  onClose: () => void;
  onNavigateToModule: (path: string) => void;
}

/**
 * Быстрое создание проекта или задачи из оболочки (U003).
 * До подключения доменных API (P6–P7) не создаёт локальных фиктивных записей в БД.
 */
export function QuickCreateDialog({
  open,
  kind,
  onClose,
  onNavigateToModule,
}: QuickCreateDialogProps) {
  const [title, setTitle] = useState('');
  const [note, setNote] = useState('');

  const isProject = kind === 'project';

  const handleClose = () => {
    setTitle('');
    setNote('');
    onClose();
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const target = isProject ? '/projects' : '/tasks';
    handleClose();
    onNavigateToModule(target);
  };

  return (
    <Dialog open={open && kind !== null} onClose={handleClose} fullWidth maxWidth="xs">
      <form onSubmit={handleSubmit}>
        <DialogTitle>{isProject ? 'Новый проект' : 'Новая задача'}</DialogTitle>
        <DialogContent>
          <Stack spacing={3} sx={{ mt: 1 }}>
            <Alert severity="info">
              Сохранение через API v1 будет подключено на этапе интеграции модуля{' '}
              {isProject ? '«Проекты»' : '«Задачи»'}.
            </Alert>
            <TextField
              label={isProject ? 'Название проекта' : 'Название задачи'}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              fullWidth
              size="small"
              autoFocus
            />
            <TextField
              label="Описание"
              value={note}
              onChange={(e) => setNote(e.target.value)}
              fullWidth
              size="small"
              multiline
              minRows={2}
            />
          </Stack>
        </DialogContent>
        <DialogActions sx={{ px: 6, pb: 4 }}>
          <Button onClick={handleClose}>Отмена</Button>
          <Button type="submit" variant="contained" color="primary">
            {isProject ? 'Перейти в проекты' : 'Перейти в задачи'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
