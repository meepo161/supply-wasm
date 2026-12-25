import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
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
} from '@mui/material';
import AddOutlinedIcon from '@mui/icons-material/AddOutlined';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import RefreshOutlinedIcon from '@mui/icons-material/RefreshOutlined';
import { ApiError } from '../../api/client';
import { permissionMatches } from '../../auth/permissions';
import { StateBanner } from '../../components/common/StateBanner';
import { iamApi } from './iamApi';
import type { DepartmentDto, UserOptionDto } from './types';

interface DepartmentsTabProps {
  permissions: readonly string[];
}

export function DepartmentsTab({ permissions }: DepartmentsTabProps) {
  const canCreate = permissionMatches(permissions, 'departments:create');
  const canUpdate = permissionMatches(permissions, 'departments:update');

  const [departments, setDepartments] = useState<DepartmentDto[]>([]);
  const [userOptions, setUserOptions] = useState<UserOptionDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ApiError | null>(null);

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<DepartmentDto | null>(null);
  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [parentId, setParentId] = useState('');
  const [headId, setHeadId] = useState('');
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [deptPage, options] = await Promise.all([
        iamApi.listDepartments({ limit: 200 }),
        iamApi.listUserOptions().catch(() => [] as UserOptionDto[]),
      ]);
      setDepartments(deptPage.items);
      setUserOptions(options);
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err
          : new ApiError({ status: 0, code: 'ERROR', message: 'Не удалось загрузить подразделения' }),
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const deptById = new Map(departments.map((d) => [d.id, d]));
  const userById = new Map(userOptions.map((u) => [u.id, u.fullName]));

  const openCreate = () => {
    setEditing(null);
    setCode('');
    setName('');
    setParentId('');
    setHeadId('');
    setFormError(null);
    setDialogOpen(true);
  };

  const openEdit = (dept: DepartmentDto) => {
    setEditing(dept);
    setCode(dept.code);
    setName(dept.name);
    setParentId(dept.parentId ?? '');
    setHeadId(dept.headId ?? '');
    setFormError(null);
    setDialogOpen(true);
  };

  const handleClose = () => {
    if (!saving) {
      setDialogOpen(false);
      setFormError(null);
    }
  };

  const handleSave = async (event: React.FormEvent) => {
    event.preventDefault();
    setFormError(null);
    setSaving(true);
    try {
      if (editing) {
        await iamApi.updateDepartment(editing.id, {
          name: name.trim(),
          parentId: parentId || null,
          headId: headId || null,
          version: editing.version,
        });
      } else {
        await iamApi.createDepartment({
          code: code.trim(),
          name: name.trim(),
          parentId: parentId || null,
          headId: headId || null,
        });
      }
      setDialogOpen(false);
      await load();
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Не удалось сохранить подразделение');
    } finally {
      setSaving(false);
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
            Добавить подразделение
          </Button>
        )}
      </Box>

      {loading && <StateBanner kind="loading" title="Загрузка подразделений…" />}

      {!loading && error && (
        <StateBanner
          kind={error.isForbidden ? 'forbidden' : 'error'}
          description={error.message}
          traceId={error.traceId}
          onRetry={() => void load()}
        />
      )}

      {!loading && !error && departments.length === 0 && (
        <StateBanner kind="empty" title="Подразделений пока нет" />
      )}

      {!loading && !error && departments.length > 0 && (
        <Paper variant="outlined">
          <TableContainer>
            <Table size="small" aria-label="Подразделения">
              <TableHead>
                <TableRow>
                  <TableCell>Код</TableCell>
                  <TableCell>Название</TableCell>
                  <TableCell>Вышестоящее</TableCell>
                  <TableCell>Руководитель</TableCell>
                  <TableCell>Версия</TableCell>
                  {canUpdate && <TableCell align="right">Действия</TableCell>}
                </TableRow>
              </TableHead>
              <TableBody>
                {departments.map((dept) => (
                  <TableRow key={dept.id} hover>
                    <TableCell>{dept.code}</TableCell>
                    <TableCell>{dept.name}</TableCell>
                    <TableCell>{dept.parentId ? deptById.get(dept.parentId)?.name ?? dept.parentId : '—'}</TableCell>
                    <TableCell>{dept.headId ? userById.get(dept.headId) ?? dept.headId : '—'}</TableCell>
                    <TableCell>{dept.version}</TableCell>
                    {canUpdate && (
                      <TableCell align="right">
                        <Tooltip title="Редактировать подразделение">
                          <IconButton
                            size="small"
                            aria-label={`Редактировать подразделение ${dept.name}`}
                            onClick={() => openEdit(dept)}
                          >
                            <EditOutlinedIcon fontSize="small" />
                          </IconButton>
                        </Tooltip>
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
          <DialogTitle>{editing ? 'Редактировать подразделение' : 'Новое подразделение'}</DialogTitle>
          <DialogContent>
            <Stack spacing={2.5} sx={{ mt: 1 }}>
              {formError && <Alert severity="error">{formError}</Alert>}
              <TextField
                label="Код"
                value={code}
                onChange={(e) => setCode(e.target.value)}
                required
                disabled={Boolean(editing)}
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
                select
                label="Вышестоящее подразделение"
                value={parentId}
                onChange={(e) => setParentId(e.target.value)}
                fullWidth
                size="small"
              >
                <MenuItem value="">Нет</MenuItem>
                {departments
                  .filter((d) => !editing || d.id !== editing.id)
                  .map((d) => (
                    <MenuItem key={d.id} value={d.id}>
                      {d.name} ({d.code})
                    </MenuItem>
                  ))}
              </TextField>
              <TextField
                select
                label="Руководитель"
                value={headId}
                onChange={(e) => setHeadId(e.target.value)}
                fullWidth
                size="small"
              >
                <MenuItem value="">Не назначен</MenuItem>
                {userOptions.map((u) => (
                  <MenuItem key={u.id} value={u.id}>
                    {u.fullName}
                  </MenuItem>
                ))}
              </TextField>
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
