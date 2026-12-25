import { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Divider,
  FormControl,
  FormControlLabel,
  InputLabel,
  MenuItem,
  Select,
  Stack,
  Switch,
  ToggleButton,
  ToggleButtonGroup,
  Typography,
} from '@mui/material';
import LockResetOutlinedIcon from '@mui/icons-material/LockResetOutlined';
import RestartAltOutlinedIcon from '@mui/icons-material/RestartAltOutlined';
import { PageHeader } from '../../components/common/PageHeader';
import { useAuth } from '../../auth/AuthProvider';
import { ChangePasswordDialog } from '../../auth/ChangePasswordDialog';
import { usePreferences } from '../../preferences/PreferencesProvider';
import {
  ALLOWED_UI_SCALES,
  type StartRouteId,
} from '../../preferences/types';
import { getAccessibleDestinations } from '../../navigation/destinations';

/**
 * Профиль и настройки пользователя (U005) + смена пароля (U001).
 * Настройки сохраняются раздельно для каждого пользователя устройства.
 */
export function ProfileScreen() {
  const { user } = useAuth();
  const {
    preferences,
    legacyAvailable,
    updatePreferences,
    resetPreferences,
    importLegacyPreferences,
    dismissLegacyPreferences,
  } = usePreferences();

  const [passwordDialogOpen, setPasswordDialogOpen] = useState(false);
  const [passwordMessage, setPasswordMessage] = useState<string | null>(null);

  const permissions = user?.permissions ?? [];
  const startOptions = getAccessibleDestinations(permissions).filter(
    (d) =>
      d.id !== 'notifications' &&
      d.id !== 'profile' &&
      d.id !== 'admin',
  );

  return (
    <Box sx={{ maxWidth: 820 }}>
      <PageHeader
        title="Профиль и настройки"
        subtitle="Персональные параметры интерфейса, уведомлений и таблиц"
        actions={
          <Button
            variant="outlined"
            startIcon={<RestartAltOutlinedIcon fontSize="small" />}
            onClick={resetPreferences}
          >
            Сбросить настройки
          </Button>
        }
      />

      <Stack spacing={4}>
        {legacyAvailable && (
          <Alert
            severity="info"
            action={
              <Stack direction="row" spacing={1}>
                <Button color="inherit" size="small" onClick={importLegacyPreferences}>
                  Импортировать
                </Button>
                <Button color="inherit" size="small" onClick={dismissLegacyPreferences}>
                  Скрыть
                </Button>
              </Stack>
            }
          >
            Обнаружены сохранённые настройки прежней версии без привязки к пользователю. Импортировать
            их для текущей учётной записи?
          </Alert>
        )}

        {passwordMessage && (
          <Alert severity="success" onClose={() => setPasswordMessage(null)}>
            {passwordMessage}
          </Alert>
        )}

        {/* Учётная запись */}
        <Card variant="outlined">
          <CardContent sx={{ p: 4 }}>
            <Stack
              direction={{ xs: 'column', sm: 'row' }}
              spacing={3}
              alignItems={{ xs: 'flex-start', sm: 'center' }}
              justifyContent="space-between"
            >
              <Box>
                <Typography variant="subtitle1">{user?.fullName ?? '—'}</Typography>
                <Typography variant="body2" color="text.secondary">
                  Логин: {user?.login ?? '—'}
                  {user?.email ? ` • ${user.email}` : ''}
                </Typography>
              </Box>
              <Button
                variant="outlined"
                startIcon={<LockResetOutlinedIcon fontSize="small" />}
                onClick={() => setPasswordDialogOpen(true)}
              >
                Сменить пароль
              </Button>
            </Stack>
          </CardContent>
        </Card>

        {/* Оформление и масштаб */}
        <Card variant="outlined">
          <CardContent sx={{ p: 4 }}>
            <Typography variant="subtitle1" sx={{ mb: 3 }}>
              Оформление и навигация
            </Typography>
            <Stack spacing={4}>
              <Stack
                direction={{ xs: 'column', sm: 'row' }}
                spacing={3}
                alignItems={{ xs: 'flex-start', sm: 'center' }}
                justifyContent="space-between"
              >
                <Typography variant="body2">Тема оформления</Typography>
                <ToggleButtonGroup
                  size="small"
                  exclusive
                  value={preferences.themeMode}
                  onChange={(_, val) => {
                    if (val === 'light' || val === 'dark') {
                      updatePreferences({ themeMode: val });
                    }
                  }}
                  aria-label="Тема оформления"
                >
                  <ToggleButton value="light">Светлая</ToggleButton>
                  <ToggleButton value="dark">Тёмная</ToggleButton>
                </ToggleButtonGroup>
              </Stack>

              <Stack
                direction={{ xs: 'column', sm: 'row' }}
                spacing={3}
                alignItems={{ xs: 'flex-start', sm: 'center' }}
                justifyContent="space-between"
              >
                <Typography variant="body2">Масштаб интерфейса</Typography>
                <ToggleButtonGroup
                  size="small"
                  exclusive
                  value={preferences.uiScale}
                  onChange={(_, val) => {
                    if (val !== null) {
                      updatePreferences({ uiScale: Number(val) as typeof preferences.uiScale });
                    }
                  }}
                  aria-label="Масштаб интерфейса"
                >
                  {ALLOWED_UI_SCALES.map((scale) => (
                    <ToggleButton key={scale} value={scale}>
                      {scale}%
                    </ToggleButton>
                  ))}
                </ToggleButtonGroup>
              </Stack>

              <FormControl size="small" sx={{ maxWidth: 320 }}>
                <InputLabel id="start-route-label">Стартовый раздел</InputLabel>
                <Select
                  labelId="start-route-label"
                  label="Стартовый раздел"
                  value={preferences.startRoute}
                  onChange={(e) =>
                    updatePreferences({ startRoute: e.target.value as StartRouteId })
                  }
                >
                  {startOptions.map((dest) => (
                    <MenuItem key={dest.id} value={dest.id}>
                      {dest.label}
                    </MenuItem>
                  ))}
                </Select>
              </FormControl>
            </Stack>
          </CardContent>
        </Card>

        {/* Поведение списков, задач и чатов */}
        <Card variant="outlined">
          <CardContent sx={{ p: 4 }}>
            <Typography variant="subtitle1" sx={{ mb: 2 }}>
              Поведение интерфейса
            </Typography>
            <Stack divider={<Divider flexItem />} spacing={1}>
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.compactTables}
                    onChange={(e) => updatePreferences({ compactTables: e.target.checked })}
                  />
                }
                label="Компактные таблицы по умолчанию"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.myTasksOnly}
                    onChange={(e) => updatePreferences({ myTasksOnly: e.target.checked })}
                  />
                }
                label="Показывать только мои задачи"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.overdueFirst}
                    onChange={(e) => updatePreferences({ overdueFirst: e.target.checked })}
                  />
                }
                label="Поднимать просроченные задачи вверх"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.soundEnabled}
                    onChange={(e) => updatePreferences({ soundEnabled: e.target.checked })}
                  />
                }
                label="Звуковые уведомления"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.mentionsOnly}
                    onChange={(e) => updatePreferences({ mentionsOnly: e.target.checked })}
                  />
                }
                label="Уведомлять только об упоминаниях"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.enterToSend}
                    onChange={(e) => updatePreferences({ enterToSend: e.target.checked })}
                  />
                }
                label="Отправка сообщений по Enter (иначе Ctrl+Enter)"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.groupChats}
                    onChange={(e) => updatePreferences({ groupChats: e.target.checked })}
                  />
                }
                label="Группировать чаты по типу"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.showPresence}
                    onChange={(e) => updatePreferences({ showPresence: e.target.checked })}
                  />
                }
                label="Показывать статус присутствия"
              />
              <FormControlLabel
                control={
                  <Switch
                    checked={preferences.autoOpenConversation}
                    onChange={(e) =>
                      updatePreferences({ autoOpenConversation: e.target.checked })
                    }
                  />
                }
                label="Автоматически открывать первый диалог"
              />
            </Stack>
          </CardContent>
        </Card>
      </Stack>

      <ChangePasswordDialog
        open={passwordDialogOpen}
        onClose={() => setPasswordDialogOpen(false)}
        onSuccess={() => setPasswordMessage('Пароль успешно изменён.')}
      />
    </Box>
  );
}
