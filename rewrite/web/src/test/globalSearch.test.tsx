import { describe, expect, it, vi } from 'vitest';
import { act, fireEvent, render, screen } from '@testing-library/react';
import { ThemeProvider } from '@mui/material';
import { createErpTheme } from '../theme/createErpTheme';
import { GlobalSearchDialog } from '../components/search/GlobalSearchDialog';
import type { SearchResultItem } from '../components/search/searchTypes';

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((res) => {
    resolve = res;
  });
  return { promise, resolve };
}

describe('U004: Глобальный поиск', () => {
  it('для 1 символа список пуст и поиск не вызывается', async () => {
    vi.useFakeTimers();
    try {
      const searchProvider = vi.fn().mockResolvedValue([]);

      render(
        <ThemeProvider theme={createErpTheme('light')}>
          <GlobalSearchDialog
            open
            onClose={() => {}}
            permissions={[]}
            onNavigate={() => {}}
            searchProvider={searchProvider}
          />
        </ThemeProvider>,
      );

      const input = screen.getByPlaceholderText(/Поиск задач/i);
      fireEvent.change(input, { target: { value: '  а  ' } });
      act(() => {
        vi.advanceTimersByTime(300);
      });

      expect(searchProvider).not.toHaveBeenCalled();
      expect(screen.getByText(/не менее 2 символов/i)).toBeInTheDocument();
    } finally {
      vi.useRealTimers();
    }
  });

  it('отбрасывает устаревший ответ и открывает MESSAGE по parentId', async () => {
    vi.useFakeTimers();
    try {
      const first = deferred<SearchResultItem[]>();
      const second = deferred<SearchResultItem[]>();
      const onNavigate = vi.fn();

      const searchProvider = vi
        .fn()
        .mockReturnValueOnce(first.promise)
        .mockReturnValueOnce(second.promise);

      render(
        <ThemeProvider theme={createErpTheme('light')}>
          <GlobalSearchDialog
            open
            onClose={() => {}}
            permissions={[]}
            onNavigate={onNavigate}
            searchProvider={searchProvider}
          />
        </ThemeProvider>,
      );

      const input = screen.getByPlaceholderText(/Поиск задач/i);
      fireEvent.change(input, { target: { value: 'аб' } });
      act(() => {
        vi.advanceTimersByTime(250);
      });

      fireEvent.change(input, { target: { value: 'абв' } });
      act(() => {
        vi.advanceTimersByTime(250);
      });

      // Сначала приходит новый ответ
      await act(async () => {
        second.resolve([
          { id: '99', kind: 'MESSAGE', title: 'Актуальное сообщение', parentId: '42' },
          { id: '5', kind: 'USER', title: 'Скрытый пользователь' },
          { id: '7', kind: 'NOMENCLATURE', title: 'Скрытая деталь' },
        ]);
        await second.promise;
      });

      // Потом приходит устаревший ответ — не должен перезаписать новый список
      await act(async () => {
        first.resolve([{ id: '1', kind: 'TASK', title: 'Устаревший результат' }]);
        await first.promise;
      });

      expect(screen.getByText('Актуальное сообщение')).toBeInTheDocument();
      expect(screen.queryByText('Устаревший результат')).not.toBeInTheDocument();
      // Недоступные по правам результаты отфильтрованы
      expect(screen.queryByText('Скрытый пользователь')).not.toBeInTheDocument();
      expect(screen.queryByText('Скрытая деталь')).not.toBeInTheDocument();

      fireEvent.keyDown(input, { key: 'Enter' });
      expect(onNavigate).toHaveBeenCalledWith(
        '/tasks/42',
        expect.objectContaining({ id: '99', kind: 'MESSAGE', parentId: '42' }),
      );
    } finally {
      vi.useRealTimers();
    }
  });
});
