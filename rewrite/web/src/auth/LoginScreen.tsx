import { useState, type FormEvent } from 'react';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  CircularProgress,
  FormControlLabel,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import LockOutlinedIcon from '@mui/icons-material/LockOutlined';
import AdminPanelSettingsOutlinedIcon from '@mui/icons-material/AdminPanelSettingsOutlined';
import { ApiError } from '../api/client';
import { useAuth } from './AuthProvider';
import { erpColors } from '../theme/tokens';

/**
 * Экран входа и первичной инициализации администратора (U001).
 * Соответствует docs/rewrite/08_UI_UX_SPECIFICATION.md и docs/rewrite/10_SECURITY.md.
 */
export function LoginScreen() {
  const { bootstrapRequired, authError, clearAuthError, login, bootstrap } = useAuth();

  const [fullName, setFullName] = useState('');
  const [loginValue, setLoginValue] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(false);

  const [submitting, setSubmitting] = useState(false);
  const [localError, setLocalError] = useState<string | null>(null);
  const [traceId, setTraceId] = useState<string | null>(null);

  const displayError = localError ?? authError;

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (submitting) return;

    setLocalError(null);
    setTraceId(null);
    clearAuthError();

    const trimmedLogin = loginValue.trim();

    if (bootstrapRequired) {
      const trimmedFullName = fullName.trim();
      if (!trimmedFullName) {
        setLocalError('Укажите ФИО администратора');
        return;
      }
      if (!trimmedLogin) {
        setLocalError('Укажите логин администратора');
        return;
      }
      if (password.length < 8) {
        setLocalError('Пароль должен содержать не менее 8 символов');
        return;
      }
      if (password !== confirmPassword) {
        setLocalError('Пароли не совпадают');
        return;
      }

      setSubmitting(true);
      try {
        await bootstrap({
          fullName: trimmedFullName,
          login: trimmedLogin,
          password,
        });
      } catch (err) {
        if (err instanceof ApiError) {
          setLocalError(err.message);
          setTraceId(err.traceId ?? null);
        } else {
          setLocalError('Не удалось выполнить первичную настройку');
        }
      } finally {
        setSubmitting(false);
      }
      return;
    }

    if (!trimmedLogin || !password) {
      setLocalError('Введите логин и пароль');
      return;
    }

    setSubmitting(true);
    try {
      await login({
        login: trimmedLogin,
        password,
        rememberMe,
      });
    } catch (err) {
      if (err instanceof ApiError) {
        setLocalError(err.message);
        setTraceId(err.traceId ?? null);
      } else {
        setLocalError('Ошибка входа в систему');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Box
      sx={{
        minHeight: '100vh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        px: 4,
        py: 6,
        backgroundColor: 'background.default',
      }}
    >
      <Paper
        variant="outlined"
        sx={{
          width: '100%',
          maxWidth: 420,
          p: 6,
          backgroundColor: 'background.paper',
        }}
      >
        <Stack spacing={4}>
          <Stack direction="row" spacing={3} alignItems="center">
            <Box
              sx={{
                width: 40,
                height: 40,
                borderRadius: 1.5,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                backgroundColor: erpColors.sidebarDark,
                color: erpColors.signalAmber,
              }}
            >
              {bootstrapRequired ? (
                <AdminPanelSettingsOutlinedIcon fontSize="small" />
              ) : (
                <LockOutlinedIcon fontSize="small" />
              )}
            </Box>
            <Box>
              <Typography variant="h3" component="h1">
                {bootstrapRequired ? 'Первичный запуск' : 'Вход в систему'}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                ERP «Авиаагрегат-Н»
              </Typography>
            </Box>
          </Stack>

          {bootstrapRequired && (
            <Alert severity="info" role="status">
              Система ещё не инициализирована. Создайте учётную запись первого администратора.
            </Alert>
          )}

          {displayError && (
            <Alert severity="error" role="alert">
              <Typography variant="body2">{displayError}</Typography>
              {traceId && (
                <Typography variant="caption" sx={{ display: 'block', mt: 1 }}>
                  Код обращения: {traceId}
                </Typography>
              )}
            </Alert>
          )}

          <Box component="form" onSubmit={handleSubmit} noValidate>
            <Stack spacing={3}>
              {bootstrapRequired && (
                <TextField
                  label="ФИО администратора"
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  autoComplete="name"
                  required
                  fullWidth
                  size="small"
                  disabled={submitting}
                />
              )}

              <TextField
                label="Логин"
                value={loginValue}
                onChange={(e) => setLoginValue(e.target.value)}
                autoComplete="username"
                autoFocus
                required
                fullWidth
                size="small"
                disabled={submitting}
              />

              <TextField
                label="Пароль"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                autoComplete={bootstrapRequired ? 'new-password' : 'current-password'}
                required
                fullWidth
                size="small"
                disabled={submitting}
              />

              {bootstrapRequired ? (
                <TextField
                  label="Подтверждение пароля"
                  type="password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  autoComplete="new-password"
                  required
                  fullWidth
                  size="small"
                  disabled={submitting}
                />
              ) : (
                <FormControlLabel
                  control={
                    <Checkbox
                      checked={rememberMe}
                      onChange={(e) => setRememberMe(e.target.checked)}
                      size="small"
                      disabled={submitting}
                    />
                  }
                  label={<Typography variant="body2">Запомнить меня на этом устройстве</Typography>}
                />
              )}

              <Button
                type="submit"
                variant="contained"
                color="primary"
                fullWidth
                disabled={submitting}
                startIcon={submitting ? <CircularProgress size={16} color="inherit" /> : undefined}
              >
                {bootstrapRequired ? 'Создать администратора' : 'Войти'}
              </Button>
            </Stack>
          </Box>
        </Stack>
      </Paper>
    </Box>
  );
}
