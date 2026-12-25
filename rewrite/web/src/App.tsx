import { useCallback, useEffect } from 'react';
import { HashRouter, useLocation, useNavigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Box, CircularProgress, Typography } from '@mui/material';

import { AuthProvider, useAuth } from './auth/AuthProvider';
import { LoginScreen } from './auth/LoginScreen';
import { PreferencesProvider, usePreferences } from './preferences/PreferencesProvider';
import { AppShell } from './components/shell/AppShell';
import { WorkspaceProvider, useWorkspace } from './components/shell/WorkspaceContext';
import { parseAppRoute, resolveStartRoute } from './navigation/routing';
import { getDestinationById } from './navigation/destinations';
import { analyticsApi } from './features/analytics/analyticsApi';
import type { SearchResultItem } from './components/search/searchTypes';
import {
  ensureDefaultUiModulesRegistered,
  getUiModuleById,
} from './modules';

ensureDefaultUiModulesRegistered();

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 15_000,
      refetchOnWindowFocus: false,
      retry: 1,
    },
    mutations: {
      // Команды изменения не повторять автоматически без явного ключа идемпотентности (09)
      retry: false,
    },
  },
});

function AuthenticatedWorkspace() {
  const { user } = useAuth();
  const { preferences } = usePreferences();
  const location = useLocation();
  const navigate = useNavigate();

  const permissions = user?.permissions ?? [];
  const parsed = parseAppRoute(location.pathname, permissions, preferences.startRoute);

  useEffect(() => {
    if (location.pathname === '/' || location.pathname === '/login') {
      const startId = resolveStartRoute(preferences.startRoute, permissions);
      const dest = getDestinationById(startId);
      navigate(dest?.path ?? '/home', { replace: true });
      return;
    }

    if (parsed.redirectedFrom !== undefined) {
      const dest = getDestinationById(parsed.destinationId);
      const targetPath = dest?.path ?? '/home';
      if (location.pathname !== targetPath) {
        navigate(targetPath, { replace: true });
      }
    }
  }, [
    location.pathname,
    parsed.destinationId,
    parsed.redirectedFrom,
    permissions,
    preferences.startRoute,
    navigate,
  ]);

  const renderScreen = () => {
    const context = {
      entityId: parsed.entityId,
      subResource: parsed.subResource,
      onNavigate: (path: string) => navigate(path),
    };
    const activeModule = getUiModuleById(parsed.destinationId) ?? getUiModuleById('home');
    return activeModule ? activeModule.renderScreen(context) : null;
  };

  const searchProvider = useCallback(
    async (query: string, signal: AbortSignal): Promise<SearchResultItem[]> => {
      const response = await analyticsApi.search(query, 10, signal);
      return response.groups.flatMap((group) =>
        group.items.map((item) => ({
          id: String(item.id),
          kind: item.type,
          title: item.number ? `${item.number} — ${item.title}` : item.title,
          subtitle: item.subtitle ?? item.status ?? undefined,
          parentId: item.parentId != null ? String(item.parentId) : undefined,
        })),
      );
    },
    [],
  );

  return (
    <AppShell
      activeDestinationId={parsed.destinationId}
      currentPath={location.pathname}
      onNavigate={(path) => navigate(path)}
      searchProvider={searchProvider}
    >
      {renderScreen()}
    </AppShell>
  );
}

function AppGate() {
  const { status, user } = useAuth();
  const { resetWorkspaceData } = useWorkspace();

  useEffect(() => {
    if (status === 'unauthenticated') {
      resetWorkspaceData();
    }
  }, [status, resetWorkspaceData]);

  return (
    <PreferencesProvider userId={user?.id ?? null}>
      {status === 'loading' ? (
        <Box
          sx={{
            minHeight: '100vh',
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            justifyContent: 'center',
            gap: 3,
            backgroundColor: 'background.default',
          }}
          role="status"
          aria-live="polite"
        >
          <CircularProgress size={28} />
          <Typography variant="body2" color="text.secondary">
            Проверка сессии…
          </Typography>
        </Box>
      ) : status === 'authenticated' && user ? (
        <AuthenticatedWorkspace />
      ) : (
        <LoginScreen />
      )}
    </PreferencesProvider>
  );
}

export function App() {
  const handleSessionCleared = () => {
    queryClient.clear();
  };

  return (
    <QueryClientProvider client={queryClient}>
      <HashRouter>
        <AuthProvider onSessionCleared={handleSessionCleared}>
          <WorkspaceProvider>
            <AppGate />
          </WorkspaceProvider>
        </AuthProvider>
      </HashRouter>
    </QueryClientProvider>
  );
}

export default App;
