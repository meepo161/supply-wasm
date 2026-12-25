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
  IconButton,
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
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import RefreshOutlinedIcon from '@mui/icons-material/RefreshOutlined';
import { ApiError } from '../../api/client';
import { permissionMatches } from '../../auth/permissions';
import { StateBanner } from '../../components/common/StateBanner';
import { iamApi } from './iamApi';
import type { CreatePermissionRequest, RoleDto } from './types';

interface RolesTabProps {
  permissions: readonly string[];
}

export function RolesTab({ permissions }: RolesTabProps) {
  const canCreate = permissionMatches(permissions, 'roles:create');
  const canUpdate = permissionMatches(permissions, 'roles:update');
  const canDelete = permissionMatches(permissions, 'roles:delete');

  const [roles, setRoles] = useState<RoleDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ApiError | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<RoleDto | null>(null);
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [rolePerms, setRolePerms] = useState<CreatePermissionRequest[]>([]);
  const [newResource, setNewResource] = useState('');
  const [newAction, setNewAction] = useState('');
  const [newScope, setNewScope] = useState('');
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    setActionError(null);
    try {
      const page = await iamApi.listRoles({ limit: 200 });
      setRoles(page.items);
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err
          : new ApiError({ status: 0, code: 'ERROR', message: 'Не удалось загрузить роли' }),
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const openCreate = () => {
    setEditing(null);
    setCode('');
    setName('');
    setDescription('');
    setRolePerms([]);
    setNewResource('');
    setNewAction('');
    setNewScope('');
    setFormError(null);
    setDialogOpen(true);
  };

  const openEdit = (role: RoleDto) => {
    setEditing(role);
    setCode(role.code);
    setName(role.name);
    setDescription(role.description ?? '');
    setRolePerms(
      role.permissions.map((p) => ({
        resource: p.resource,
        action: p.action,
        scope: p.scope ?? null,
      })),
    );
    setNewResource('');
    setNewAction('');
    setNewScope('');
    setFormError(null);
    setDialogOpen(true);
  };

  const handleClose = () => {
    if (!saving) {
      setDialogOpen(false);
      setFormError(null);
    }
  };

  const handleAddPerm = () => {
    const resource = newResource.trim();
    const action = newAction.trim();
    const scope = newScope.trim() || null;
    if (!resource || !action) return;
    const key = `${resource}:${action}:${scope ?? ''}`;
    if (rolePerms.some((p) => `${p.resource}:${p.action}:${p.scope ?? ''}` === key)) {
      return;
    }
    setRolePerms((prev) => [...prev, { resource, action, scope }]);
    setNewResource('');
    setNewAction('');
    setNewScope('');
  };

  const handleRemovePerm = (index: number) => {
    setRolePerms((prev) => prev.filter((_, idx) => idx !== index));
  };

  const handleSave = async (event: React.FormEvent) => {
    event.preventDefault();
    setFormError(null);
    setSaving(true);
    try {
      if (editing) {
        await iamApi.updateRole(editing.id, {
          code: code.trim(),
          name: name.trim(),
          description: description.trim() || null,
          permissions: rolePerms,
          version: editing.version,
        });
      } else {
        await iamApi.createRole({
          code: code.trim(),
          name: name.trim(),
          description: description.trim() || null,
          permissions: rolePerms,
        });
      }
      setDialogOpen(false);
      await load();
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Не удалось сохранить роль');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (role: RoleDto) => {
    setActionError(null);
    try {
      await iamApi.deleteRole(role.id);
      await load();
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : 'Не удалось удалить роль');
    }
  };

  return (
    <Stack spacing={3}>
      <Box sx={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: 2 }}>
        <Button
          variant="text"
          size="small"
          startIcon={<RefreshOutlinedIcon />}
          onClick={() => void load()}
        >
          Обновить
        </Button>
        {canCreate && (
          <Button variant="contained" size="small" startIcon={<AddOutlinedIcon />} onClick={openCreate}>
            Добавить роль
          </Button>
        )}
      </Box>

      {actionError && <Alert severity="error">{actionError}</Alert>}

      {loading && <StateBanner kind="loading" title="Загрузка ролей…" />}

      {!loading && error && (
        <StateBanner
          kind={error.isForbidden ? 'forbidden' : 'error'}
          description={error.message}
          traceId={error.traceId}
          onRetry={() => void load()}
        />
      )}

      {!loading && !error && roles.length === 0 && (
        <StateBanner kind="empty" title="Ролей пока нет" />
      )}

      {!loading && !error && roles.length > 0 && (
        <Paper variant="outlined">
          <TableContainer>
            <Table size="small" aria-label="Роли и разрешения">
              <TableHead>
                <TableRow>
                  <TableCell>Код</TableCell>
                  <TableCell>Название</TableCell>
                  <TableCell>Описание</TableCell>
                  <TableCell>Разрешения</TableCell>
                  {(canUpdate || canDelete) && <TableCell align="right">Действия</TableCell>}
                </TableRow>
              </TableHead>
              <TableBody>
                {roles.map((role) => (
                  <TableRow key={role.id} hover>
                    <TableCell sx={{ fontFamily: 'monospace' }}>{role.code}</TableCell>
                    <TableCell>{role.name}</TableCell>
                    <TableCell>{role.description ?? '—'}</TableCell>
                    <TableCell>
                      <Stack direction="row" spacing={0.5} flexWrap="wrap" useFlexGap>
                        {role.permissions.length === 0 ? (
                          <Typography variant="caption" color="text.secondary">
                            Нет разрешений
                          </Typography>
                        ) : (
                          role.permissions.map((perm) => (
                            <Chip
                              key={perm.id}
                              size="small"
                              variant="outlined"
                              label={`${perm.resource}:${perm.action}${perm.scope ? ` (${perm.scope})` : ''}`}
                            />
                          ))
                        )}
                      </Stack>
                    </TableCell>
                    {(canUpdate || canDelete) && (
                      <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                        {canUpdate && (
                          <Tooltip title="Редактировать роль">
                            <IconButton
                              size="small"
                              aria-label={`Редактировать роль ${role.code}`}
                              onClick={() => openEdit(role)}
                            >
                              <EditOutlinedIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        )}
                        {canDelete && (
                          <Tooltip title="Удалить роль">
                            <IconButton
                              size="small"
                              color="error"
                              aria-label={`Удалить роль ${role.code}`}
                              onClick={() => void handleDelete(role)}
                            >
                              <DeleteOutlineIcon fontSize="small" />
                            </IconButton>
                          </Tooltip>
                        )}
                      </TableCell>
                    )}
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
        </Paper>
      )}

      <Dialog open={dialogOpen} onClose={handleClose} maxWidth="sm" fullWidth>
        <Box component="form" onSubmit={handleSave}>
          <DialogTitle>{editing ? `Редактировать роль ${editing.code}` : 'Новая роль'}</DialogTitle>
          <DialogContent>
            <Stack spacing={2.5} sx={{ mt: 1 }}>
              {formError && <Alert severity="error">{formError}</Alert>}
              <TextField
                label="Код"
                value={code}
                onChange={(e) => setCode(e.target.value)}
                required
                fullWidth
                size="small"
              />
              <TextField
                label="Название"
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
                fullWidth
                size="small"
              />
              <TextField
                label="Описание"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                fullWidth
                size="small"
                multiline
                minRows={2}
              />

              <Divider />
              <Typography variant="subtitle2">Разрешения</Typography>
              <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
                {rolePerms.length === 0 ? (
                  <Typography variant="caption" color="text.secondary">
                    Разрешения не добавлены
                  </Typography>
                ) : (
                  rolePerms.map((p, idx) => (
                    <Chip
                      key={`${p.resource}:${p.action}:${p.scope ?? ''}`}
                      size="small"
                      label={`${p.resource}:${p.action}${p.scope ? ` (${p.scope})` : ''}`}
                      onDelete={() => handleRemovePerm(idx)}
                    />
                  ))
                )}
              </Stack>

              <Stack direction={{ xs: 'column', sm: 'row' }} spacing={1} alignItems="center">
                <TextField
                  size="small"
                  label="Ресурс"
                  placeholder="users"
                  value={newResource}
                  onChange={(e) => setNewResource(e.target.value)}
                  fullWidth
                />
                <TextField
                  size="small"
                  label="Действие"
                  placeholder="read_any"
                  value={newAction}
                  onChange={(e) => setNewAction(e.target.value)}
                  fullWidth
                />
                <TextField
                  size="small"
                  label="Область"
                  placeholder="опционально"
                  value={newScope}
                  onChange={(e) => setNewScope(e.target.value)}
                  fullWidth
                />
                <Button type="button" variant="outlined" size="small" onClick={handleAddPerm}>
                  Добавить
                </Button>
              </Stack>
            </Stack>
          </DialogContent>
          <DialogActions>
            <Button onClick={handleClose} disabled={saving}>
              Отмена
            </Button>
            <Button type="submit" variant="contained" disabled={saving}>
              {saving ? 'Сохранение…' : 'Сохранить'}
            </Button>
          </DialogActions>
        </Box>
      </Dialog>
    </Stack>
  );
}
