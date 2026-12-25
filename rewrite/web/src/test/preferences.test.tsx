import { beforeEach, describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {
  getPreferencesStorageKey,
  loadUserPreferences,
  saveUserPreferences,
} from '../preferences/storage';
import {
  DEFAULT_USER_PREFERENCES,
  normalizeUiScale,
} from '../preferences/types';
import { PreferencesProvider, usePreferences } from '../preferences/PreferencesProvider';

function PrefsProbe() {
  const { preferences, updatePreferences, resetPreferences } = usePreferences();
  return (
    <div>
      <span data-testid="start">{preferences.startRoute}</span>
      <span data-testid="scale">{preferences.uiScale}</span>
      <span data-testid="my-tasks">{String(preferences.myTasksOnly)}</span>
      <span data-testid="overdue">{String(preferences.overdueFirst)}</span>
      <span data-testid="compact">{String(preferences.compactTables)}</span>
      <button
        onClick={() =>
          updatePreferences({
            startRoute: 'wms',
            myTasksOnly: true,
            overdueFirst: false,
            compactTables: true,
          })
        }
      >
        Изменить
      </button>
      <button onClick={resetPreferences}>Сбросить</button>
    </div>
  );
}

describe('U005: Настройки профиля и изоляция по пользователям', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  it('неверный масштаб возвращает 100%', () => {
    expect(normalizeUiScale(90)).toBe(90);
    expect(normalizeUiScale(130)).toBe(130);
    expect(normalizeUiScale(250)).toBe(100);
    expect(normalizeUiScale('invalid')).toBe(100);
    expect(normalizeUiScale(null)).toBe(100);
  });

  it('изолирует настройки разных пользователей устройства', () => {
    saveUserPreferences('10', { ...DEFAULT_USER_PREFERENCES, themeMode: 'dark', compactTables: true });
    saveUserPreferences('20', { ...DEFAULT_USER_PREFERENCES, themeMode: 'light', compactTables: false });

    expect(getPreferencesStorageKey('10')).not.toBe(getPreferencesStorageKey('20'));
    expect(loadUserPreferences('10').themeMode).toBe('dark');
    expect(loadUserPreferences('10').compactTables).toBe(true);
    expect(loadUserPreferences('20').themeMode).toBe('light');
    expect(loadUserPreferences('20').compactTables).toBe(false);
  });

  it('сброс возвращает HOME, выключает «только мои» и включает приоритет просроченных', async () => {
    const user = userEvent.setup();
    render(
      <PreferencesProvider userId="10">
        <PrefsProbe />
      </PreferencesProvider>,
    );

    await user.click(screen.getByRole('button', { name: 'Изменить' }));
    expect(screen.getByTestId('start')).toHaveTextContent('wms');
    expect(screen.getByTestId('my-tasks')).toHaveTextContent('true');
    expect(screen.getByTestId('overdue')).toHaveTextContent('false');

    await user.click(screen.getByRole('button', { name: 'Сбросить' }));
    expect(screen.getByTestId('start')).toHaveTextContent('home');
    expect(screen.getByTestId('my-tasks')).toHaveTextContent('false');
    expect(screen.getByTestId('overdue')).toHaveTextContent('true');
  });
});
