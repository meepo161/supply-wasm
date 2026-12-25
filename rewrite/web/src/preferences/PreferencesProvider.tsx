import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import { CssBaseline, ThemeProvider as MuiThemeProvider } from '@mui/material';
import { createErpTheme } from '../theme/createErpTheme';
import {
  DEFAULT_USER_PREFERENCES,
  normalizeUiScale,
  type NavDestinationId,
  type UserPreferences,
} from './types';
import {
  clearLegacyPreferences,
  hasLegacyPreferences,
  loadUserPreferences,
  readLegacyPreferences,
  saveUserPreferences,
} from './storage';

interface PreferencesContextValue {
  preferences: UserPreferences;
  userId: string | number | null;
  legacyAvailable: boolean;
  updatePreferences: (patch: Partial<UserPreferences>) => void;
  toggleFavorite: (id: NavDestinationId) => void;
  resetPreferences: () => void;
  importLegacyPreferences: () => boolean;
  dismissLegacyPreferences: () => void;
}

const PreferencesContext = createContext<PreferencesContextValue | undefined>(undefined);

interface PreferencesProviderProps {
  userId: string | number | null;
  children: ReactNode;
}

export function PreferencesProvider({ userId, children }: PreferencesProviderProps) {
  const [preferences, setPreferences] = useState<UserPreferences>(() =>
    loadUserPreferences(userId),
  );
  const [legacyAvailable, setLegacyAvailable] = useState<boolean>(() =>
    hasLegacyPreferences(),
  );

  // При смене учётной записи загрузить её изолированные настройки (исправление U005/U006)
  useEffect(() => {
    setPreferences(loadUserPreferences(userId));
    setLegacyAvailable(hasLegacyPreferences());
  }, [userId]);

  const updatePreferences = useCallback(
    (patch: Partial<UserPreferences>) => {
      setPreferences((prev) => {
        const next: UserPreferences = {
          ...prev,
          ...patch,
          uiScale: patch.uiScale !== undefined ? normalizeUiScale(patch.uiScale) : prev.uiScale,
        };
        saveUserPreferences(userId, next);
        return next;
      });
    },
    [userId],
  );

  const toggleFavorite = useCallback(
    (id: NavDestinationId) => {
      setPreferences((prev) => {
        const exists = prev.favorites.includes(id);
        const favorites = exists
          ? prev.favorites.filter((item) => item !== id)
          : [...prev.favorites, id];
        const next: UserPreferences = { ...prev, favorites };
        saveUserPreferences(userId, next);
        return next;
      });
    },
    [userId],
  );

  const resetPreferences = useCallback(() => {
    const reset: UserPreferences = {
      ...DEFAULT_USER_PREFERENCES,
      favorites: [],
    };
    setPreferences(reset);
    saveUserPreferences(userId, reset);
  }, [userId]);

  const importLegacyPreferences = useCallback((): boolean => {
    const legacy = readLegacyPreferences();
    if (!legacy) {
      setLegacyAvailable(false);
      return false;
    }
    setPreferences(legacy);
    saveUserPreferences(userId, legacy);
    clearLegacyPreferences();
    setLegacyAvailable(false);
    return true;
  }, [userId]);

  const dismissLegacyPreferences = useCallback(() => {
    clearLegacyPreferences();
    setLegacyAvailable(false);
  }, []);

  const theme = useMemo(
    () => createErpTheme(preferences.themeMode, preferences.uiScale),
    [preferences.themeMode, preferences.uiScale],
  );

  const value = useMemo<PreferencesContextValue>(
    () => ({
      preferences,
      userId,
      legacyAvailable,
      updatePreferences,
      toggleFavorite,
      resetPreferences,
      importLegacyPreferences,
      dismissLegacyPreferences,
    }),
    [
      preferences,
      userId,
      legacyAvailable,
      updatePreferences,
      toggleFavorite,
      resetPreferences,
      importLegacyPreferences,
      dismissLegacyPreferences,
    ],
  );

  return (
    <PreferencesContext.Provider value={value}>
      <MuiThemeProvider theme={theme}>
        <CssBaseline />
        {children}
      </MuiThemeProvider>
    </PreferencesContext.Provider>
  );
}

export function usePreferences(): PreferencesContextValue {
  const ctx = useContext(PreferencesContext);
  if (!ctx) {
    throw new Error('usePreferences must be used inside PreferencesProvider');
  }
  return ctx;
}
