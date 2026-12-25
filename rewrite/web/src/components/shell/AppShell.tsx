import { useEffect, useMemo, useState, type ReactNode } from 'react';
import {
  AppBar,
  Badge,
  BottomNavigation,
  BottomNavigationAction,
  Box,
  Divider,
  Drawer,
  IconButton,
  List,
  ListItem,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  ListSubheader,
  Stack,
  Toolbar,
  Tooltip,
  Typography,
  useMediaQuery,
} from '@mui/material';
import { useTheme } from '@mui/material/styles';
import MenuIcon from '@mui/icons-material/Menu';
import SearchIcon from '@mui/icons-material/Search';
import NotificationsOutlinedIcon from '@mui/icons-material/NotificationsOutlined';
import LogoutOutlinedIcon from '@mui/icons-material/LogoutOutlined';
import StarIcon from '@mui/icons-material/Star';
import StarBorderIcon from '@mui/icons-material/StarBorder';
import AddTaskOutlinedIcon from '@mui/icons-material/AddTaskOutlined';
import CreateNewFolderOutlinedIcon from '@mui/icons-material/CreateNewFolderOutlined';
import ArrowBackOutlinedIcon from '@mui/icons-material/ArrowBackOutlined';
import HomeOutlinedIcon from '@mui/icons-material/HomeOutlined';
import CircleIcon from '@mui/icons-material/Circle';

import { ensureDefaultUiModulesRegistered, getUiModuleById } from '../../modules';
import {
  getAccessibleDestinations,
  NAV_GROUP_LABELS,
  type NavDestination,
  type NavGroup,
} from '../../navigation/destinations';
import type { NavDestinationId } from '../../preferences/types';
import { usePreferences } from '../../preferences/PreferencesProvider';
import { useAuth } from '../../auth/AuthProvider';
import { erpColors } from '../../theme/tokens';
import { GlobalSearchDialog } from '../search/GlobalSearchDialog';
import type { SearchResultItem } from '../search/searchTypes';
import { QuickCreateDialog } from './QuickCreateDialogs';
import { useWorkspace } from './WorkspaceContext';

const SIDEBAR_WIDTH = 248;

ensureDefaultUiModulesRegistered();

function getNavIcon(id: NavDestinationId) {
  const registered = getUiModuleById(id);
  if (registered) {
    return registered.renderIcon();
  }
  return <HomeOutlinedIcon fontSize="small" />;
}

interface AppShellProps {
  activeDestinationId: NavDestinationId;
  currentPath: string;
  onNavigate: (path: string) => void;
  searchProvider?: (query: string, signal: AbortSignal) => Promise<SearchResultItem[]>;
  children: ReactNode;
}

/**
 * Оболочка приложения (U003) по docs/rewrite/08_UI_UX_SPECIFICATION.md и DESIGN.md:
 * - <640px: одна область, нижняя навигация, раскрываемое меню остальных разделов
 * - 640–899px: краткая шапка, боковая панель в Drawer
 * - >=900px: постоянная тёмная боковая панель (#151C26) и заголовок
 * - >=1200px: дополнительно имя пользователя в шапке
 * - Избранный пункт не дублируется в основной группе
 * - Быстрое создание проекта и задачи доступно на узком экране
 * - Назад из центра событий возвращает в исходный раздел
 */
export function AppShell({
  activeDestinationId,
  currentPath,
  onNavigate,
  searchProvider,
  children,
}: AppShellProps) {
  const theme = useTheme();
  const isCompact = useMediaQuery(theme.breakpoints.down('sm')); // < 640px
  const isWide = useMediaQuery(theme.breakpoints.up('md')); // >= 900px
  const showUserName = useMediaQuery(theme.breakpoints.up('lg')); // >= 1200px

  const { user, logout } = useAuth();
  const { preferences, toggleFavorite } = usePreferences();
  const { unreadCount, onlineCount, lastNonNotificationPath, setLastNonNotificationPath } =
    useWorkspace();

  const [drawerOpen, setDrawerOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);
  const [quickCreateKind, setQuickCreateKind] = useState<'project' | 'task' | null>(null);

  const permissions = user?.permissions ?? [];

  // Запоминать исходный раздел перед переходом в центр событий
  useEffect(() => {
    if (activeDestinationId !== 'notifications') {
      setLastNonNotificationPath(currentPath || '/home');
    }
  }, [activeDestinationId, currentPath, setLastNonNotificationPath]);

  const accessibleDestinations = useMemo(
    () => getAccessibleDestinations(permissions),
    [permissions],
  );

  // Избранные пункты (не дублируются в группах)
  const favoriteDestinations = useMemo(
    () =>
      accessibleDestinations.filter((dest) => preferences.favorites.includes(dest.id)),
    [accessibleDestinations, preferences.favorites],
  );

  const favoriteIdSet = useMemo(
    () => new Set(favoriteDestinations.map((d) => d.id)),
    [favoriteDestinations],
  );

  const groupedDestinations = useMemo(() => {
    const groups: Record<NavGroup, NavDestination[]> = {
      work: [],
      resources: [],
      system: [],
    };
    for (const dest of accessibleDestinations) {
      if (favoriteIdSet.has(dest.id)) {
        continue; // Исключаем дублирование избранного пункта в основной группе
      }
      groups[dest.group].push(dest);
    }
    return groups;
  }, [accessibleDestinations, favoriteIdSet]);

  const activeDestination = useMemo(
    () => accessibleDestinations.find((d) => d.id === activeDestinationId),
    [accessibleDestinations, activeDestinationId],
  );

  const bottomNavDestinations = useMemo(
    () => accessibleDestinations.filter((d) => d.showInBottomNav).slice(0, 4),
    [accessibleDestinations],
  );

  const handleGo = (path: string) => {
    setDrawerOpen(false);
    onNavigate(path);
  };

  const renderNavItem = (dest: NavDestination) => {
    const isActive = dest.id === activeDestinationId;
    const isFav = preferences.favorites.includes(dest.id);

    return (
      <ListItem
        key={dest.id}
        disablePadding
        secondaryAction={
          <IconButton
            edge="end"
            size="small"
            onClick={(e) => {
              e.stopPropagation();
              toggleFavorite(dest.id);
            }}
            aria-label={
              isFav
                ? `Убрать «${dest.label}» из избранного`
                : `Добавить «${dest.label}» в избранное`
            }
            sx={{ color: isFav ? erpColors.signalAmber : erpColors.sidebarMuted, mr: 0.5 }}
          >
            {isFav ? <StarIcon fontSize="small" /> : <StarBorderIcon fontSize="small" />}
          </IconButton>
        }
      >
        <ListItemButton
          selected={isActive}
          onClick={() => handleGo(dest.path)}
          sx={{
            borderRadius: 1,
            mx: 2,
            my: 0.25,
            pr: 9,
            color: isActive ? '#FFFFFF' : erpColors.sidebarText,
            backgroundColor: isActive ? erpColors.sidebarActive : 'transparent',
            borderLeft: isActive
              ? `3px solid ${erpColors.signalAmber}`
              : '3px solid transparent',
            '&:hover': {
              backgroundColor: erpColors.sidebarHover,
            },
            '&.Mui-selected': {
              backgroundColor: erpColors.sidebarActive,
            },
            '&.Mui-selected:hover': {
              backgroundColor: erpColors.sidebarHover,
            },
          }}
        >
          <ListItemIcon
            sx={{
              minWidth: 32,
              color: isActive ? erpColors.signalAmber : erpColors.sidebarMuted,
            }}
          >
            {dest.id === 'notifications' && unreadCount > 0 ? (
              <Badge badgeContent={unreadCount} color="error" max={99}>
                {getNavIcon(dest.id)}
              </Badge>
            ) : (
              getNavIcon(dest.id)
            )}
          </ListItemIcon>
          <ListItemText
            primary={dest.label}
            primaryTypographyProps={{
              fontSize: '0.84rem',
              fontWeight: isActive ? 600 : 400,
              noWrap: true,
            }}
          />
        </ListItemButton>
      </ListItem>
    );
  };

  const sidebarContent = (
    <Box
      sx={{
        width: SIDEBAR_WIDTH,
        height: '100%',
        display: 'flex',
        flexDirection: 'column',
        backgroundColor: erpColors.sidebarDark,
        color: erpColors.sidebarText,
      }}
      role="navigation"
      aria-label="Основная навигация"
    >
      <Box sx={{ px: 4, py: 4, borderBottom: '1px solid #243040' }}>
        <Typography variant="subtitle1" sx={{ color: '#FFFFFF', fontWeight: 700 }}>
          Авиаагрегат-Н
        </Typography>
        <Typography variant="caption" sx={{ color: erpColors.sidebarMuted }}>
          ERP / WMS / Производство
        </Typography>
      </Box>

      <Box sx={{ flex: 1, overflowY: 'auto', py: 2 }}>
        {favoriteDestinations.length > 0 && (
          <List
            dense
            subheader={
              <ListSubheader
                sx={{
                  backgroundColor: 'transparent',
                  color: erpColors.signalAmber,
                  fontSize: '0.7rem',
                  fontWeight: 700,
                  textTransform: 'uppercase',
                  letterSpacing: '0.06em',
                  lineHeight: '28px',
                  px: 4,
                }}
              >
                Избранное
              </ListSubheader>
            }
          >
            {favoriteDestinations.map(renderNavItem)}
          </List>
        )}

        {(['work', 'resources', 'system'] as NavGroup[]).map((groupKey) => {
          const items = groupedDestinations[groupKey];
          if (items.length === 0) return null;
          return (
            <List
              key={groupKey}
              dense
              subheader={
                <ListSubheader
                  sx={{
                    backgroundColor: 'transparent',
                    color: erpColors.sidebarMuted,
                    fontSize: '0.7rem',
                    fontWeight: 600,
                    textTransform: 'uppercase',
                    letterSpacing: '0.06em',
                    lineHeight: '28px',
                    px: 4,
                  }}
                >
                  {NAV_GROUP_LABELS[groupKey]}
                </ListSubheader>
              }
            >
              {items.map(renderNavItem)}
            </List>
          );
        })}
      </Box>

      <Divider sx={{ borderColor: '#243040' }} />

      <Stack spacing={1} sx={{ p: 3 }}>
        {preferences.showPresence && (
          <Stack direction="row" spacing={1.5} alignItems="center" sx={{ px: 1, mb: 1 }}>
            <CircleIcon sx={{ fontSize: 10, color: erpColors.successMint }} />
            <Typography variant="caption" sx={{ color: erpColors.sidebarMuted }}>
              В сети: {onlineCount}
            </Typography>
          </Stack>
        )}
        <ListItemButton
          onClick={() => void logout()}
          sx={{
            borderRadius: 1,
            color: erpColors.sidebarText,
            '&:hover': { backgroundColor: erpColors.sidebarHover },
          }}
        >
          <ListItemIcon sx={{ minWidth: 32, color: erpColors.sidebarMuted }}>
            <LogoutOutlinedIcon fontSize="small" />
          </ListItemIcon>
          <ListItemText
            primary="Выйти"
            primaryTypographyProps={{ fontSize: '0.84rem' }}
          />
        </ListItemButton>
      </Stack>
    </Box>
  );

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh', backgroundColor: 'background.default' }}>
      {/* Постоянная боковая панель на >= 900px */}
      {isWide ? (
        <Box
          component="aside"
          sx={{
            width: SIDEBAR_WIDTH,
            flexShrink: 0,
            position: 'sticky',
            top: 0,
            height: '100vh',
          }}
        >
          {sidebarContent}
        </Box>
      ) : (
        <Drawer
          open={drawerOpen}
          onClose={() => setDrawerOpen(false)}
          ModalProps={{ keepMounted: true }}
        >
          {sidebarContent}
        </Drawer>
      )}

      {/* Основная колонка */}
      <Box
        sx={{
          flex: 1,
          minWidth: 0,
          display: 'flex',
          flexDirection: 'column',
          pb: isCompact ? 14 : 0,
        }}
      >
        <AppBar
          position="sticky"
          color="inherit"
          elevation={0}
          sx={{
            borderBottom: '1px solid',
            borderColor: 'divider',
            backgroundColor: 'background.paper',
          }}
        >
          <Toolbar sx={{ gap: 2, minHeight: 56 }}>
            {!isWide && (
              <IconButton
                edge="start"
                onClick={() => setDrawerOpen(true)}
                aria-label="Открыть меню разделов"
              >
                <MenuIcon />
              </IconButton>
            )}

            {activeDestinationId === 'notifications' && (
              <Tooltip title="Вернуться в исходный раздел">
                <IconButton
                  size="small"
                  onClick={() => handleGo(lastNonNotificationPath || '/home')}
                  aria-label="Назад"
                >
                  <ArrowBackOutlinedIcon fontSize="small" />
                </IconButton>
              </Tooltip>
            )}

            <Typography
              variant="subtitle1"
              noWrap
              sx={{ flex: 1, minWidth: 0, fontWeight: 600 }}
            >
              {activeDestination?.label ?? 'ERP «Авиаагрегат-Н»'}
            </Typography>

            {/* Быстрые действия создания проекта и задачи (доступны и на узком экране) */}
            <Tooltip title="Быстро создать задачу">
              <IconButton
                size="small"
                onClick={() => setQuickCreateKind('task')}
                aria-label="Создать задачу"
              >
                <AddTaskOutlinedIcon fontSize="small" />
              </IconButton>
            </Tooltip>

            <Tooltip title="Быстро создать проект">
              <IconButton
                size="small"
                onClick={() => setQuickCreateKind('project')}
                aria-label="Создать проект"
              >
                <CreateNewFolderOutlinedIcon fontSize="small" />
              </IconButton>
            </Tooltip>

            <Tooltip title="Глобальный поиск">
              <IconButton
                size="small"
                onClick={() => setSearchOpen(true)}
                aria-label="Глобальный поиск"
              >
                <SearchIcon fontSize="small" />
              </IconButton>
            </Tooltip>

            <Tooltip title="Центр событий">
              <IconButton
                size="small"
                onClick={() => handleGo('/notifications')}
                aria-label="Центр событий"
              >
                <Badge badgeContent={unreadCount} color="error" max={99}>
                  <NotificationsOutlinedIcon fontSize="small" />
                </Badge>
              </IconButton>
            </Tooltip>

            {showUserName && user && (
              <Typography
                variant="body2"
                color="text.secondary"
                noWrap
                sx={{ maxWidth: 200, ml: 1 }}
              >
                {user.fullName}
              </Typography>
            )}
          </Toolbar>
        </AppBar>

        <Box component="main" sx={{ flex: 1, p: { xs: 3, sm: 4, md: 5 }, minWidth: 0 }}>
          {children}
        </Box>
      </Box>

      {/* Нижняя навигация на узком экране (< 640px) */}
      {isCompact && bottomNavDestinations.length > 0 && (
        <BottomNavigation
          value={activeDestinationId}
          onChange={(_, nextId: NavDestinationId) => {
            const dest = bottomNavDestinations.find((d) => d.id === nextId);
            if (dest) handleGo(dest.path);
          }}
          showLabels
          sx={{
            position: 'fixed',
            bottom: 0,
            left: 0,
            right: 0,
            borderTop: '1px solid',
            borderColor: 'divider',
            zIndex: (t) => t.zIndex.appBar,
          }}
        >
          {bottomNavDestinations.map((dest) => (
            <BottomNavigationAction
              key={dest.id}
              value={dest.id}
              label={dest.shortLabel}
              icon={getNavIcon(dest.id)}
            />
          ))}
        </BottomNavigation>
      )}

      <GlobalSearchDialog
        open={searchOpen}
        onClose={() => setSearchOpen(false)}
        permissions={permissions}
        onNavigate={(path) => handleGo(path)}
        searchProvider={searchProvider}
      />

      <QuickCreateDialog
        open={quickCreateKind !== null}
        kind={quickCreateKind}
        onClose={() => setQuickCreateKind(null)}
        onNavigateToModule={handleGo}
      />
    </Box>
  );
}
