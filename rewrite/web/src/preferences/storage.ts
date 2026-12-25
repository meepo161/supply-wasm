import {
  DEFAULT_USER_PREFERENCES,
  normalizeUiScale,
  type NavDestinationId,
  type StartRouteId,
  type UserPreferences,
} from './types';

const PREFERENCES_KEY_PREFIX = 'erp.v1.user-preferences';
const LEGACY_PREFERENCES_KEY = 'erp.user-preferences';
const PREFERENCES_SCHEMA_VERSION = 1;

interface StoredEnvelope {
  schemaVersion: number;
  data: Partial<UserPreferences>;
}

const VALID_START_ROUTES: readonly StartRouteId[] = [
  'home',
  'tasks',
  'projects',
  'chat',
  'approvals',
  'wms',
  'catalog',
  'crm',
  'production',
  'bom',
  'demands',
  'documents',
  'analytics',
  'assistant',
];

const VALID_FAVORITES: readonly NavDestinationId[] = [
  ...VALID_START_ROUTES,
  'notifications',
  'profile',
  'admin',
];

export function getPreferencesStorageKey(userId: string | number | null | undefined): string {
  const scope = userId !== null && userId !== undefined && String(userId).trim() !== ''
    ? String(userId).trim()
    : 'anonymous';
  return `${PREFERENCES_KEY_PREFIX}.${scope}`;
}

export function sanitizePreferences(raw: unknown): UserPreferences {
  if (!raw || typeof raw !== 'object') {
    return { ...DEFAULT_USER_PREFERENCES };
  }
  const obj = raw as Record<string, unknown>;
  const themeMode = obj.themeMode === 'dark' ? 'dark' : 'light';
  const uiScale = normalizeUiScale(obj.uiScale);
  const startRoute = VALID_START_ROUTES.includes(obj.startRoute as StartRouteId)
    ? (obj.startRoute as StartRouteId)
    : DEFAULT_USER_PREFERENCES.startRoute;

  const favorites = Array.isArray(obj.favorites)
    ? Array.from(
        new Set(
          obj.favorites.filter((item): item is NavDestinationId =>
            typeof item === 'string' && VALID_FAVORITES.includes(item as NavDestinationId),
          ),
        ),
      )
    : [];

  return {
    themeMode,
    uiScale,
    startRoute,
    soundEnabled: typeof obj.soundEnabled === 'boolean' ? obj.soundEnabled : DEFAULT_USER_PREFERENCES.soundEnabled,
    mentionsOnly: typeof obj.mentionsOnly === 'boolean' ? obj.mentionsOnly : DEFAULT_USER_PREFERENCES.mentionsOnly,
    enterToSend: typeof obj.enterToSend === 'boolean' ? obj.enterToSend : DEFAULT_USER_PREFERENCES.enterToSend,
    groupChats: typeof obj.groupChats === 'boolean' ? obj.groupChats : DEFAULT_USER_PREFERENCES.groupChats,
    showPresence: typeof obj.showPresence === 'boolean' ? obj.showPresence : DEFAULT_USER_PREFERENCES.showPresence,
    autoOpenConversation:
      typeof obj.autoOpenConversation === 'boolean'
        ? obj.autoOpenConversation
        : DEFAULT_USER_PREFERENCES.autoOpenConversation,
    myTasksOnly: typeof obj.myTasksOnly === 'boolean' ? obj.myTasksOnly : DEFAULT_USER_PREFERENCES.myTasksOnly,
    overdueFirst: typeof obj.overdueFirst === 'boolean' ? obj.overdueFirst : DEFAULT_USER_PREFERENCES.overdueFirst,
    compactTables: typeof obj.compactTables === 'boolean' ? obj.compactTables : DEFAULT_USER_PREFERENCES.compactTables,
    favorites,
  };
}

export function loadUserPreferences(userId: string | number | null | undefined): UserPreferences {
  if (typeof window === 'undefined' || !window.localStorage) {
    return { ...DEFAULT_USER_PREFERENCES };
  }
  const key = getPreferencesStorageKey(userId);
  try {
    const rawText = window.localStorage.getItem(key);
    if (!rawText) {
      return { ...DEFAULT_USER_PREFERENCES };
    }
    const parsed = JSON.parse(rawText) as StoredEnvelope | Record<string, unknown>;
    if (
      parsed &&
      typeof parsed === 'object' &&
      'schemaVersion' in parsed &&
      'data' in parsed
    ) {
      return sanitizePreferences((parsed as StoredEnvelope).data);
    }
    return sanitizePreferences(parsed);
  } catch {
    return { ...DEFAULT_USER_PREFERENCES };
  }
}

export function saveUserPreferences(
  userId: string | number | null | undefined,
  prefs: UserPreferences,
): void {
  if (typeof window === 'undefined' || !window.localStorage) {
    return;
  }
  const key = getPreferencesStorageKey(userId);
  const envelope: StoredEnvelope = {
    schemaVersion: PREFERENCES_SCHEMA_VERSION,
    data: prefs,
  };
  try {
    window.localStorage.setItem(key, JSON.stringify(envelope));
  } catch {
    // Ignore storage quota errors gracefully
  }
}

export function hasLegacyPreferences(): boolean {
  if (typeof window === 'undefined' || !window.localStorage) {
    return false;
  }
  return Boolean(window.localStorage.getItem(LEGACY_PREFERENCES_KEY));
}

export function readLegacyPreferences(): UserPreferences | null {
  if (typeof window === 'undefined' || !window.localStorage) {
    return null;
  }
  try {
    const rawText = window.localStorage.getItem(LEGACY_PREFERENCES_KEY);
    if (!rawText) return null;
    return sanitizePreferences(JSON.parse(rawText));
  } catch {
    return null;
  }
}

export function clearLegacyPreferences(): void {
  if (typeof window === 'undefined' || !window.localStorage) {
    return;
  }
  try {
    window.localStorage.removeItem(LEGACY_PREFERENCES_KEY);
  } catch {
    // Ignore
  }
}
