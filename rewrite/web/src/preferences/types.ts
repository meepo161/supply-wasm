import type { ColorMode, UiScale } from '../theme/createErpTheme';

export type StartRouteId =
  | 'home'
  | 'tasks'
  | 'projects'
  | 'chat'
  | 'approvals'
  | 'wms'
  | 'catalog'
  | 'crm'
  | 'production'
  | 'bom'
  | 'demands'
  | 'documents'
  | 'analytics'
  | 'assistant';

export type NavDestinationId =
  | StartRouteId
  | 'notifications'
  | 'profile'
  | 'admin';

export interface UserPreferences {
  themeMode: ColorMode;
  uiScale: UiScale;
  startRoute: StartRouteId;
  soundEnabled: boolean;
  mentionsOnly: boolean;
  enterToSend: boolean;
  groupChats: boolean;
  showPresence: boolean;
  autoOpenConversation: boolean;
  myTasksOnly: boolean;
  overdueFirst: boolean;
  compactTables: boolean;
  favorites: NavDestinationId[];
}

export const ALLOWED_UI_SCALES: readonly UiScale[] = [90, 100, 115, 130];

export const DEFAULT_USER_PREFERENCES: UserPreferences = {
  themeMode: 'light',
  uiScale: 100,
  startRoute: 'home',
  soundEnabled: true,
  mentionsOnly: false,
  enterToSend: true,
  groupChats: true,
  showPresence: true,
  autoOpenConversation: false,
  myTasksOnly: false,
  overdueFirst: true,
  compactTables: false,
  favorites: [],
};

export function normalizeUiScale(value: unknown): UiScale {
  const num = Number(value);
  if (ALLOWED_UI_SCALES.includes(num as UiScale)) {
    return num as UiScale;
  }
  return 100;
}
