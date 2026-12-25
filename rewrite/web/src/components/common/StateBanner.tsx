import { Alert, Box, Button, CircularProgress, Stack, Typography } from '@mui/material';

export type StateBannerKind =
  | 'loading'
  | 'empty'
  | 'no-matches'
  | 'forbidden'
  | 'error'
  | 'session-lost';

interface StateBannerProps {
  kind: StateBannerKind;
  title?: string;
  description?: string;
  traceId?: string;
  onRetry?: () => void;
  retryLabel?: string;
}

const DEFAULTS: Record<StateBannerKind, { title: string; description: string }> = {
  loading: {
    title: 'Загрузка данных…',
    description: 'Пожалуйста, подождите.',
  },
  empty: {
    title: 'Записей пока нет',
    description: 'В этом разделе ещё не создано ни одной записи.',
  },
  'no-matches': {
    title: 'Совпадения не найдены',
    description: 'Измените условия поиска или сбросьте фильтры.',
  },
  forbidden: {
    title: 'Доступ ограничен',
    description: 'У вашей учётной записи недостаточно прав для просмотра этих данных.',
  },
  error: {
    title: 'Не удалось загрузить данные',
    description: 'Проверьте подключение и повторите попытку.',
  },
  'session-lost': {
    title: 'Сессия завершена',
    description: 'Войдите в систему повторно, чтобы продолжить работу.',
  },
};

export function StateBanner({
  kind,
  title,
  description,
  traceId,
  onRetry,
  retryLabel = 'Повторить',
}: StateBannerProps) {
  const defaults = DEFAULTS[kind];
  const resolvedTitle = title ?? defaults.title;
  const resolvedDescription = description ?? defaults.description;

  if (kind === 'loading') {
    return (
      <Stack
        direction="row"
        spacing={3}
        alignItems="center"
        justifyContent="center"
        sx={{ py: 8, px: 4 }}
        role="status"
        aria-live="polite"
      >
        <CircularProgress size={20} />
        <Box>
          <Typography variant="subtitle2">{resolvedTitle}</Typography>
          {resolvedDescription && (
            <Typography variant="caption" color="text.secondary">
              {resolvedDescription}
            </Typography>
          )}
        </Box>
      </Stack>
    );
  }

  const severity =
    kind === 'error' || kind === 'session-lost'
      ? 'error'
      : kind === 'forbidden'
        ? 'warning'
        : 'info';

  return (
    <Alert
      severity={severity}
      role={severity === 'error' ? 'alert' : 'status'}
      action={
        onRetry ? (
          <Button color="inherit" size="small" onClick={onRetry}>
            {retryLabel}
          </Button>
        ) : undefined
      }
    >
      <Typography variant="subtitle2">{resolvedTitle}</Typography>
      <Typography variant="body2">{resolvedDescription}</Typography>
      {traceId && (
        <Typography variant="caption" sx={{ display: 'block', mt: 1 }}>
          Код обращения: {traceId}
        </Typography>
      )}
    </Alert>
  );
}
