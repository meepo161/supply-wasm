import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  FormGroup,
  IconButton,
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
  Tooltip,
  Typography,
} from '@mui/material';
import AddOutlinedIcon from '@mui/icons-material/AddOutlined';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import KeyOutlinedIcon from '@mui/icons-material/KeyOutlined';
import PersonOffOutlinedIcon from '@mui/icons-material/PersonOffOutlined';
import PersonOutlinedIcon from '@mui/icons-material/PersonOutlined';
import RefreshOutlinedIcon from '@mui/icons-material/RefreshOutlined';
import { ApiError } from '../../api/client';
import { permissionMatches } from '../../auth/permissions';
import { StateBanner } from '../../components/common/StateBanner';
import { iamApi } from './iamApi';
import type { DepartmentDto, RoleDto, UserDto } from './types';

interface UsersTabProps {
  permissions: readonly string[];
  currentUserId: string;
}

export function UsersTab({ permissions, currentUserId }: UsersTabProps) {
  const canCreate = permissionMatches(permissions, 'users:create');
  const canUpdate = permissionMatches(permissions, 'users:update_any');
  const canActivate = permissionMatches(permissions, 'users:activate');
  const canResetPassword = permissionMatches(permissions, 'users:reset_password');

  const [users, setUsers] = useState<UserDto[]>([]);
  const [roles, setRoles] = useState<RoleDto[]>([]);
  const [departments, setDepartments] = useState<DepartmentDto[]>([]);
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ApiError | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  // User create/edit dialog
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<UserDto | null>(null);
  const [login, setLogin] = useState('');
  const [password, setPassword] = useState('');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [selectedRoleIds, setSelectedRoleIds] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  // Reset password dialog
  const [resetTarget, setResetTarget] = useState<UserDto | null>(null);
  const [newPassword, setNewPassword] = useState('');
  const [resetting, setResetting] = useState(false);
  const [resetError, setResetError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    setActionError(null);
    try {
      const [userPage, rolePage, deptPage] = await Promise.all([
        iamApi.listUsers({ limit: 200, search: search.trim() || undefined }),
        iamApi.listRoles({ limit: 200 }).catch(() => ({ items: [] as RoleDto[], nextCursor: null })),
        iamApi.listDepartments({ limit: 200 }).catch(() => ({ items: [] as DepartmentDto[], nextCursor: null })),
      ]);
      setUsers(userPage.items);
      setRoles(rolePage.items);
      setDepartments(deptPage.items);
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err
          : new ApiError({ status: 0, code: 'ERROR', message: 'Не удалось загрузить пользователей' }),
      );
    } finally {
      setLoading(false);
    }
  }, [search]);

  useEffect(() => {
    void load();
  }, [load]);

  const roleById = new Map(roles.map((r) => [r.id, r]));
  const deptById = new Map(departments.map((d) => [d.id, d]));

  const openCreate = () => {
    setEditing(null);
    setLogin('');
    setPassword('');
    setFullName('');
    setEmail('');
    setDepartmentId('');
    setSelectedRoleIds([]);
    setFormError(null);
    setDialogOpen(true);
  };

  const openEdit = (user: UserDto) => {
    setEditing(user);
    setLogin(user.login);
    setPassword('');
    setFullName(user.fullName);
    setEmail(user.email ?? '');
    setDepartmentId(user.departmentId ? String(user.departmentId) : '');
    setSelectedRoleIds(user.roleIds.map(String));
    setFormError(null);
    setDialogOpen(true);
  };

  const toggleRole = (roleId: string) => {
    setSelectedRoleIds((prev) =>
      prev.includes(roleId) ? prev.filter((id) => id !== roleId) : [...prev, roleId],
    );
  };

  const handleSave = async (event: React.FormEvent) => {
    event.preventDefault();
    setFormError(null);
    setSaving(true);
    try {
      if (editing) {
        await iamApi.updateUser(String(editing.id), {
          fullName: fullName.trim(),
          email: email.trim() || null,
          departmentId: departmentId || null,
          roleIds: selectedRoleIds,
          version: String(editing.version),
        });
      } else {
        await iamApi.createUser({
          login: login.trim(),
          password,
          fullName: fullName.trim(),
          email: email.trim() || null,
          departmentId: departmentId || null,
          roleIds: selectedRoleIds,
        });
      }
      setDialogOpen(false);
      await load();
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Не удалось сохранить пользователя');
    } finally {
      setSaving(false);
    }
  };

  const handleToggleActive = async (user: UserDto) => {
    setActionError(null);
    try {
      await iamApi.setUserActive(String(user.id), {
        active: !user.active,
        version: String(user.version),
      });
      await load();
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : 'Не удалось изменить статус пользователя');
    }
  };

  const handleResetPassword = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!resetTarget) return;
    setResetError(null);
    setResetting(true);
    try {
      await iamApi.resetUserPassword(String(resetTarget.id), {
        newPassword,
        version: String(resetTarget.version),
      });
      setResetTarget(null);
      setNewPassword('');
      await load();
    } catch (err) {
      setResetError(err instanceof ApiError ? err.message : 'Не удалось сбросить пароль');
    } finally {
      setResetting(false);
    }
  };

  return (
    <Stack spacing={3}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 2, alignItems: 'center' }}>
        <Stack direction="row" spacing={1.5} alignItems="center">
          <TextField
            size="small"
            label="Поиск"
            placeholder="Логин, ФИО или email"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <Button
            variant="text"
            size="small"
            startIcon={<RefreshOutlinedIcon />}
            onClick={() => void load()}
          >
            Обновить
          </Button>
        </Stack>
        {canCreate && (
          <Button variant="contained" size="small" startIcon={<AddOutlinedIcon />} onClick={openCreate}>
            Добавить пользователя
          </Button>
        )}
      </Box>

      {actionError && <Alert severity="error">{actionError}</Alert>}

      {loading && <StateBanner kind="loading" title="Загрузка пользователей…" />}

      {!loading && error && (
        <StateBanner
          kind={error.isForbidden ? 'forbidden' : 'error'}
          description={error.message}
          traceId={error.traceId}
          onRetry={() => void load()}
        />
      )}

      {!loading && !error && users.length === 0 && (
        <StateBanner kind={search ? 'no-matches' : 'empty'} title="Пользователи не найдены" />
      )}

      {!loading && !error && users.length > 0 && (
        <Paper variant="outlined">
          <TableContainer>
            <Table size="small" aria-label="Пользователи">
              <TableHead>
                <TableRow>
                  <TableCell>Логин</TableCell>
                  <TableCell>ФИО</TableCell>
                  <TableCell>Подразделение</TableCell>
                  <TableCell>Роли</TableCell>
                  <TableCell>Статус</TableCell>
                  {(canUpdate || canActivate || canResetPassword) && (
                    <TableCell align="right">Действия</TableCell>
                  )}
                </TableRow>
              </TableHead>
              <TableBody>
                {users.map((u) => {
                  const isSelf = String(u.id) === currentUserId;
                  return (
                    <TableRow key={String(u.id)} hover>
                      <TableCell sx={{ fontFamily: 'monospace' }}>{u.login}</TableCell>
                      <TableCell>{u.fullName}</TableCell>
                      <TableCell>
                        {u.departmentId
                          ? deptById.get(String(u.departmentId))?.name ?? String(u.departmentId)
                          : '—'}
                      </TableCell>
                      <TableCell>
                        <Stack direction="row" spacing={0.5} flexWrap="wrap" useFlexGap>
                          {u.roleIds.length === 0 ? (
                            <Typography variant="caption" color="text.secondary">
                              —
                            </Typography>
                          ) : (
                            u.roleIds.map((rid) => (
                              <Chip
                                key={String(rid)}
                                size="small"
                                variant="outlined"
                                label={roleById.get(String(rid))?.name ?? String(rid)}
                              />
                            ))
                          )}
                        </Stack>
                      </TableCell>
                      <TableCell>
                        <Chip
                          size="small"
                          color={u.active ? 'success' : 'default'}
                          label={u.active ? 'Активен' : 'Отключён'}
                        />
                      </TableCell>
                      {(canUpdate || canActivate || canResetPassword) && (
                        <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                          {canUpdate && (
                            <Tooltip title="Редактировать пользователя">
                              <IconButton
                                size="small"
                                aria-label={`Редактировать пользователя ${u.login}`}
                                onClick={() => openEdit(u)}
                              >
                                <EditOutlinedIcon fontSize="small" />
                              </IconButton>
                            </Tooltip>
                          )}
                          {canResetPassword && (
                            <Tooltip title="Сбросить пароль">
                              <IconButton
                                size="small"
                                aria-label={`Сбросить пароль ${u.login}`}
                                onClick={() => {
                                  setResetTarget(u);
                                  setNewPassword('');
                                  setResetError(null);
                                }}
                              >
                                <KeyOutlinedIcon fontSize="small" />
                              </IconButton>
                            </Tooltip>
                          )}
                          {canActivate && !isSelf && (
                            <Tooltip title={u.active ? 'Деактивировать' : 'Активировать'}>
                              <IconButton
                                size="small"
                                aria-label={`${u.active ? 'Деактивировать' : 'Активировать'} ${u.login}`}
                                onClick={() => void handleToggleActive(u)}
                              >
                                {u.active ? (
                                  <PersonOffOutlinedIcon fontSize="small" />
                                ) : (
                                  <PersonOutlinedIcon fontSize="small" />
                                )}
                              </IconButton>
                            </Tooltip>
                          )}
                        </TableCell>
                      )}
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </TableContainer>
        </Paper>
      )}

      {/* Create / Edit user dialog */}
      <Dialog open={dialogOpen} onClose={() => !saving && setDialogOpen(false)} maxWidth="sm" fullWidth>
        <Box component="form" onSubmit={handleSave}>
          <DialogTitle>
            {editing ? `Редактировать пользователя ${editing.login}` : 'Новый пользователь'}
          </DialogTitle>
          <DialogContent>
            <Stack spacing={2.5} sx={{ mt: 1 }}>
              {formError && <Alert severity="error">{formError}</Alert>}
              <TextField
                label="Логин"
                value={login}
                onChange={(e) => setLogin(e.target.value)}
                required
                disabled={Boolean(editing)}
                fullWidth
                size="small"
              />
              {!editing && (
                <TextField
                  label="Пароль"
                  type="password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  required
                  fullWidth
                  size="small"
                  helperText="Минимум 8 символов"
                />
              )}
              <TextField
                label="ФИО"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                required
                fullWidth
                size="small"
              />
              <TextField
                label="Email"
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                fullWidth
                size="small"
              />
              <TextField
                select
                label="Подразделение"
                value={departmentId}
                onChange={(e) => setDepartmentId(e.target.value)}
                fullWidth
                size="small"
              >
                <MenuItem value="">Не выбрано</MenuItem>
                {departments.map((d) => (
                  <MenuItem key={d.id} value={d.id}>
                    {d.name} ({d.code})
                  </MenuItem>
                ))}
              </TextField>
              {roles.length > 0 && (
                <Box>
                  <Typography variant="subtitle2" sx={{ mb: 1 }}>
                    Роли
                  </Typography>
                  <FormGroup row>
                    {roles.map((r) => (
                      <FormControlLabel
                        key={r.id}
                        control={
                          <Checkbox
                            size="small"
                            checked={selectedRoleIds.includes(r.id)}
                            onChange={() => toggleRole(r.id)}
                          />
                        }
                        label={r.name}
                      />
                    ))}
                  </FormGroup>
                </Box>
              )}
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setDialogOpen(false)} disabled={saving}>
              Отмена
            </Button>
            <Button type="submit" variant="contained" disabled={saving}>
              {saving ? 'Сохранение…' : 'Сохранить'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>

      {/* Reset password dialog */}
      <Dialog
        open={Boolean(resetTarget)}
        onClose={() => !resetting && setResetTarget(null)}
        maxWidth="xs"
        fullWidth
      >
        <Box component="form" onSubmit={handleResetPassword}>
          <DialogTitle>Сброс пароля: {resetTarget?.login}</DialogTitle>
          <DialogContent>
            <Stack spacing={2} sx={{ mt: 1 }}>
              {resetError && <Alert severity="error">{resetError}</Alert>}
              <TextField
                label="Новый пароль"
                type="password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                required
                fullWidth
                size="small"
                helperText="Минимум 8 символов. Все текущие сессии пользователя будут завершены."
              />
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={() => setResetTarget(null)} disabled={resetting}>
              Отмена
            </Button>
            <Button type="submit" variant="contained" disabled={resetting}>
              {resetting ? 'Сброс…' : 'Сбросить пароль'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>
    </Stack>
  );
}
