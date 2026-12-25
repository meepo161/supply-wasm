import HomeOutlinedIcon from '@mui/icons-material/HomeOutlined';
import TaskAltOutlinedIcon from '@mui/icons-material/TaskAltOutlined';
import FolderOutlinedIcon from '@mui/icons-material/FolderOutlined';
import ChatOutlinedIcon from '@mui/icons-material/ChatOutlined';
import FactCheckOutlinedIcon from '@mui/icons-material/FactCheckOutlined';
import WarehouseOutlinedIcon from '@mui/icons-material/WarehouseOutlined';
import CategoryOutlinedIcon from '@mui/icons-material/CategoryOutlined';
import BusinessOutlinedIcon from '@mui/icons-material/BusinessOutlined';
import PrecisionManufacturingOutlinedIcon from '@mui/icons-material/PrecisionManufacturingOutlined';
import AccountTreeOutlinedIcon from '@mui/icons-material/AccountTreeOutlined';
import ShoppingCartOutlinedIcon from '@mui/icons-material/ShoppingCartOutlined';
import DescriptionOutlinedIcon from '@mui/icons-material/DescriptionOutlined';
import AssessmentOutlinedIcon from '@mui/icons-material/AssessmentOutlined';
import SmartToyOutlinedIcon from '@mui/icons-material/SmartToyOutlined';
import NotificationsOutlinedIcon from '@mui/icons-material/NotificationsOutlined';
import AccountCircleOutlinedIcon from '@mui/icons-material/AccountCircleOutlined';
import AdminPanelSettingsOutlinedIcon from '@mui/icons-material/AdminPanelSettingsOutlined';

import { HomeScreen } from '../features/home/HomeScreen';
import { ProfileScreen } from '../features/profile/ProfileScreen';
import { NotificationsScreen } from '../features/notifications/NotificationsScreen';
import { TasksScreen } from '../features/tasks/TasksScreen';
import { ProjectsScreen } from '../features/projects/ProjectsScreen';
import { ChatScreen } from '../features/chat/ChatScreen';
import { ApprovalScreen } from '../features/approval/ApprovalScreen';
import { WmsScreen } from '../features/wms/WmsScreen';
import { CatalogScreen } from '../features/catalog/CatalogScreen';
import { CrmScreen } from '../features/crm/CrmScreen';
import { ProductionScreen } from '../features/production/ProductionScreen';
import { BomScreen } from '../features/bom/BomScreen';
import { DemandsScreen } from '../features/demands/DemandsScreen';
import { DmsScreen } from '../features/dms/DmsScreen';
import { AnalyticsScreen } from '../features/analytics/AnalyticsScreen';
import { AssistantScreen } from '../features/assistant/AssistantScreen';
import { AdminScreen } from '../features/admin/AdminScreen';
import { useAuth } from '../auth/AuthProvider';
import { permissionMatches } from '../auth/permissions';

function AssistantModuleScreen() {
  const { user } = useAuth();
  const permissions = user?.permissions ?? [];
  const showSettingsTab =
    permissionMatches(permissions, '*:*') ||
    permissionMatches(permissions, 'admin:read') ||
    permissionMatches(permissions, 'users:read_any');
  return <AssistantScreen showSettingsTab={showSettingsTab} />;
}

import { registerUiModules } from './registry';
import type { UiModuleDefinition } from './types';

export const DEFAULT_UI_MODULES: readonly UiModuleDefinition[] = [
  // Группа «Работа»
  {
    id: 'home',
    label: 'Рабочий день',
    shortLabel: 'Главная',
    path: '/home',
    group: 'work',
    anyPermissions: [],
    showInBottomNav: true,
    order: 10,
    renderIcon: () => <HomeOutlinedIcon fontSize="small" />,
    renderScreen: ({ onNavigate }) => <HomeScreen onNavigate={onNavigate} />,
  },
  {
    id: 'tasks',
    label: 'Задачи',
    shortLabel: 'Задачи',
    path: '/tasks',
    group: 'work',
    anyPermissions: [],
    showInBottomNav: true,
    order: 20,
    renderIcon: () => <TaskAltOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId }) => <TasksScreen entityId={entityId} />,
  },
  {
    id: 'projects',
    label: 'Проекты',
    shortLabel: 'Проекты',
    path: '/projects',
    group: 'work',
    anyPermissions: [],
    showInBottomNav: true,
    order: 30,
    renderIcon: () => <FolderOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId }) => <ProjectsScreen entityId={entityId} />,
  },
  {
    id: 'chat',
    label: 'Чаты',
    shortLabel: 'Чаты',
    path: '/chat',
    group: 'work',
    anyPermissions: [],
    showInBottomNav: true,
    order: 40,
    renderIcon: () => <ChatOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId }) => <ChatScreen entityId={entityId} />,
  },
  {
    id: 'approvals',
    label: 'Согласования',
    shortLabel: 'Согласования',
    path: '/approvals',
    group: 'work',
    anyPermissions: [],
    order: 45,
    renderIcon: () => <FactCheckOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId }) => <ApprovalScreen entityId={entityId} />,
  },

  // Группа «Ресурсы»
  {
    id: 'wms',
    label: 'Склад (WMS)',
    shortLabel: 'Склад',
    path: '/wms',
    group: 'resources',
    anyPermissions: ['wms:read'],
    order: 50,
    renderIcon: () => <WarehouseOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId, subResource, onNavigate }) => (
      <WmsScreen entityId={entityId} subResource={subResource} onNavigate={onNavigate} />
    ),
  },
  {
    id: 'catalog',
    label: 'Каталог номенклатуры',
    shortLabel: 'Каталог',
    path: '/catalog',
    group: 'resources',
    anyPermissions: ['wms:read'],
    order: 55,
    renderIcon: () => <CategoryOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId, onNavigate }) => (
      <CatalogScreen entityId={entityId} onNavigate={onNavigate} />
    ),
  },
  {
    id: 'crm',
    label: 'Контрагенты',
    shortLabel: 'CRM',
    path: '/crm',
    group: 'resources',
    anyPermissions: ['suppliers:read'],
    order: 58,
    renderIcon: () => <BusinessOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId, onNavigate }) => (
      <CrmScreen entityId={entityId} onNavigate={onNavigate} />
    ),
  },
  {
    id: 'production',
    label: 'Производство',
    shortLabel: 'Цех',
    path: '/production',
    group: 'resources',
    anyPermissions: ['production:read'],
    order: 60,
    renderIcon: () => <PrecisionManufacturingOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId }) => <ProductionScreen entityId={entityId} />,
  },
  {
    id: 'bom',
    label: 'Составы (BOM)',
    shortLabel: 'BOM',
    path: '/bom',
    group: 'resources',
    anyPermissions: ['bom:read_any'],
    order: 70,
    renderIcon: () => <AccountTreeOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId }) => <BomScreen entityId={entityId} />,
  },
  {
    id: 'demands',
    label: 'Снабжение',
    shortLabel: 'Снабжение',
    path: '/demands',
    group: 'resources',
    anyPermissions: [
      'demands:create',
      'demands:read_any',
      'suppliers:read',
      'suppliers:offer',
      'suppliers:order',
      'invoices:read',
      'invoices:manage',
    ],
    order: 80,
    renderIcon: () => <ShoppingCartOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId }) => <DemandsScreen entityId={entityId} />,
  },
  {
    id: 'documents',
    label: 'Документы',
    shortLabel: 'Документы',
    path: '/documents',
    group: 'resources',
    anyPermissions: [],
    order: 90,
    renderIcon: () => <DescriptionOutlinedIcon fontSize="small" />,
    renderScreen: ({ entityId, onNavigate }) => (
      <DmsScreen entityId={entityId} onNavigate={onNavigate} />
    ),
  },
  {
    id: 'analytics',
    label: 'Аналитика',
    shortLabel: 'Аналитика',
    path: '/analytics',
    group: 'resources',
    anyPermissions: [],
    order: 100,
    renderIcon: () => <AssessmentOutlinedIcon fontSize="small" />,
    renderScreen: () => <AnalyticsScreen />,
  },
  {
    id: 'assistant',
    label: 'Помощник',
    shortLabel: 'Помощник',
    path: '/assistant',
    group: 'work',
    anyPermissions: [],
    order: 48,
    renderIcon: () => <SmartToyOutlinedIcon fontSize="small" />,
    renderScreen: () => <AssistantModuleScreen />,
  },

  // Группа «Служебное»
  {
    id: 'notifications',
    label: 'Центр событий',
    shortLabel: 'События',
    path: '/notifications',
    group: 'system',
    anyPermissions: [],
    order: 110,
    renderIcon: () => <NotificationsOutlinedIcon fontSize="small" />,
    renderScreen: ({ onNavigate }) => <NotificationsScreen onNavigate={onNavigate} />,
  },
  {
    id: 'profile',
    label: 'Профиль и настройки',
    shortLabel: 'Профиль',
    path: '/profile',
    group: 'system',
    anyPermissions: [],
    order: 120,
    renderIcon: () => <AccountCircleOutlinedIcon fontSize="small" />,
    renderScreen: () => <ProfileScreen />,
  },
  {
    id: 'admin',
    label: 'Администрирование',
    shortLabel: 'Админ',
    path: '/admin',
    group: 'system',
    anyPermissions: ['users:read_any', 'departments:read', 'roles:read', 'permissions:read'],
    order: 130,
    renderIcon: () => <AdminPanelSettingsOutlinedIcon fontSize="small" />,
    renderScreen: () => <AdminScreen />,
  },
];

let initialized = false;

export function ensureDefaultUiModulesRegistered(): void {
  if (initialized) return;
  registerUiModules(DEFAULT_UI_MODULES);
  initialized = true;
}

export function resetDefaultUiModules(): void {
  registerUiModules(DEFAULT_UI_MODULES);
  initialized = true;
}
