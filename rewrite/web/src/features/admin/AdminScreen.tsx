import { useMemo, useState } from 'react';
import { Box, Paper, Stack, Tab, Tabs } from '@mui/material';
import { useAuth } from '../../auth/AuthProvider';
import { permissionMatches } from '../../auth/permissions';
import { PageHeader } from '../../components/common/PageHeader';
import { StateBanner } from '../../components/common/StateBanner';
import { AuditTab } from './AuditTab';
import { DepartmentsTab } from './DepartmentsTab';
import { RolesTab } from './RolesTab';
import { UsersTab } from './UsersTab';

type AdminTabId = 'users' | 'departments' | 'roles' | 'audit';

interface TabDescriptor {
  id: AdminTabId;
  label: string;
  visible: boolean;
}

export function AdminScreen() {
  const { user } = useAuth();
  const permissions = useMemo(() => user?.permissions ?? [], [user?.permissions]);

  const tabs = useMemo<TabDescriptor[]>(
    () =>
      [
        {
          id: 'users' as const,
          label: 'Пользователи',
          visible: permissionMatches(permissions, 'users:read_any'),
        },
        {
          id: 'departments' as const,
          label: 'Подразделения',
          visible: permissionMatches(permissions, 'departments:read'),
        },
        {
          id: 'roles' as const,
          label: 'Роли и разрешения',
          visible:
            permissionMatches(permissions, 'roles:read') ||
            permissionMatches(permissions, 'permissions:read'),
        },
        {
          id: 'audit' as const,
          label: 'Журнал аудита',
          visible: permissionMatches(permissions, 'audit:read'),
        },
      ].filter((t) => t.visible),
    [permissions],
  );

  const [selectedTab, setSelectedTab] = useState<AdminTabId | null>(null);
  const activeTab = useMemo<AdminTabId | null>(() => {
    if (tabs.length === 0) return null;
    if (selectedTab && tabs.some((t) => t.id === selectedTab)) return selectedTab;
    return tabs[0].id;
  }, [tabs, selectedTab]);

  return (
    <Stack spacing={3}>
      <PageHeader
        title="Администрирование"
        subtitle="Пользователи, подразделения, роли, разрешения и журнал аудита"
      />

      {activeTab === null ? (
        <StateBanner
          kind="forbidden"
          title="Недостаточно прав"
          description="У вашей учётной записи нет прав на просмотр разделов администрирования."
        />
      ) : (
        <Box>
          <Paper variant="outlined" sx={{ mb: 3 }}>
            <Tabs
              value={activeTab}
              onChange={(_, value: AdminTabId) => setSelectedTab(value)}
              variant="scrollable"
              scrollButtons="auto"
              aria-label="Разделы администрирования"
            >
              {tabs.map((tab) => (
                <Tab key={tab.id} value={tab.id} label={tab.label} />
              ))}
            </Tabs>
          </Paper>

          {activeTab === 'users' && (
            <UsersTab permissions={permissions} currentUserId={String(user?.id ?? '')} />
          )}
          {activeTab === 'departments' && <DepartmentsTab permissions={permissions} />}
          {activeTab === 'roles' && <RolesTab permissions={permissions} />}
          {activeTab === 'audit' && <AuditTab />}
        </Box>
      )}
    </Stack>
  );
}
