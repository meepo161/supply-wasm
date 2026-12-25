import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import {
  Box,
  Chip,
  CircularProgress,
  Dialog,
  DialogContent,
  InputAdornment,
  List,
  ListItemButton,
  ListItemText,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import SearchIcon from '@mui/icons-material/Search';
import {
  isSearchResultAccessible,
  resolveSearchTargetPath,
  SEARCH_KIND_LABELS,
  type SearchResultItem,
} from './searchTypes';

interface GlobalSearchDialogProps {
  open: boolean;
  onClose: () => void;
  permissions: readonly string[];
  onNavigate: (path: string, item: SearchResultItem) => void;
  /** Провайдер результатов поиска. По умолчанию пустой список до подключения API. */
  searchProvider?: (query: string, signal: AbortSignal) => Promise<SearchResultItem[]>;
}

const DEBOUNCE_MS = 250;

/**
 * Диалог глобального поиска (U004):
 * - Обрезка крайних пробелов
 * - Ожидание 250 мс после ввода от 2 символов (для 1 символа список пуст)
 * - Защита от устаревшего ответа (seqId + AbortController)
 * - Навигация стрелками, подтверждение Enter, закрытие Esc
 * - Сообщение открывает родительскую задачу по parentId (при отсутствии — по id)
 * - Недоступные по правам результаты отфильтровываются
 */
export function GlobalSearchDialog({
  open,
  onClose,
  permissions,
  onNavigate,
  searchProvider,
}: GlobalSearchDialogProps) {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<SearchResultItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [activeIndex, setActiveIndex] = useState(0);

  const requestSeqRef = useRef(0);
  const abortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    if (!open) {
      setQuery('');
      setResults([]);
      setError(null);
      setActiveIndex(0);
      abortRef.current?.abort();
    }
  }, [open]);

  useEffect(() => {
    if (!open) return;
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      abortRef.current?.abort();
      setResults([]);
      setError(null);
      setLoading(false);
      setActiveIndex(0);
      return;
    }

    if (!searchProvider) {
      setResults([]);
      setLoading(false);
      return;
    }

    const seq = ++requestSeqRef.current;
    const timer = window.setTimeout(() => {
      abortRef.current?.abort();
      const controller = new AbortController();
      abortRef.current = controller;
      setLoading(true);
      setError(null);

      searchProvider(trimmed, controller.signal)
        .then((items) => {
          if (seq !== requestSeqRef.current) return;
          const filtered = items.filter((item) =>
            isSearchResultAccessible(item.kind, permissions),
          );
          setResults(filtered);
          setActiveIndex(0);
        })
        .catch((err) => {
          if (err instanceof DOMException && err.name === 'AbortError') return;
          if (seq !== requestSeqRef.current) return;
          setError('Не удалось выполнить поиск. Повторите попытку.');
          setResults([]);
        })
        .finally(() => {
          if (seq === requestSeqRef.current) {
            setLoading(false);
          }
        });
    }, DEBOUNCE_MS);

    return () => {
      window.clearTimeout(timer);
    };
  }, [open, query, searchProvider, permissions]);

  const handleSelect = (item: SearchResultItem) => {
    if (!isSearchResultAccessible(item.kind, permissions)) {
      return;
    }
    const targetPath = resolveSearchTargetPath(item);
    onNavigate(targetPath, item);
    onClose();
  };

  const handleKeyDown = (e: KeyboardEvent<HTMLDivElement>) => {
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      if (results.length > 0) {
        setActiveIndex((prev) => (prev + 1) % results.length);
      }
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      if (results.length > 0) {
        setActiveIndex((prev) => (prev - 1 + results.length) % results.length);
      }
    } else if (e.key === 'Enter') {
      if (results.length > 0 && activeIndex >= 0 && activeIndex < results.length) {
        e.preventDefault();
        handleSelect(results[activeIndex]);
      }
    } else if (e.key === 'Escape') {
      e.preventDefault();
      onClose();
    }
  };

  const trimmedLength = query.trim().length;

  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="sm" aria-label="Глобальный поиск">
      <DialogContent sx={{ p: 3 }} onKeyDown={handleKeyDown}>
        <TextField
          autoFocus
          fullWidth
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          placeholder="Поиск задач, проектов, номенклатуры, документов…"
          size="small"
          slotProps={{
            input: {
              startAdornment: (
                <InputAdornment position="start">
                  <SearchIcon fontSize="small" color="action" />
                </InputAdornment>
              ),
              endAdornment: loading ? (
                <InputAdornment position="end">
                  <CircularProgress size={16} />
                </InputAdornment>
              ) : undefined,
            },
          }}
        />

        <Box sx={{ mt: 2, minHeight: 80, maxHeight: 340, overflowY: 'auto' }}>
          {trimmedLength < 2 ? (
            <Typography variant="body2" color="text.secondary" sx={{ p: 2 }}>
              Введите не менее 2 символов для поиска.
            </Typography>
          ) : error ? (
            <Typography variant="body2" color="error" role="alert" sx={{ p: 2 }}>
              {error}
            </Typography>
          ) : !loading && results.length === 0 ? (
            <Typography variant="body2" color="text.secondary" sx={{ p: 2 }}>
              По запросу «{query.trim()}» ничего не найдено.
            </Typography>
          ) : (
            <List dense role="listbox" aria-label="Результаты поиска">
              {results.map((item, idx) => (
                <ListItemButton
                  key={`${item.kind}-${item.id}`}
                  role="option"
                  selected={idx === activeIndex}
                  onMouseEnter={() => setActiveIndex(idx)}
                  onClick={() => handleSelect(item)}
                  sx={{ borderRadius: 1 }}
                >
                  <ListItemText
                    primary={
                      <Stack direction="row" spacing={2} alignItems="center">
                        <Typography variant="body2" fontWeight={500} noWrap>
                          {item.title}
                        </Typography>
                        <Chip
                          label={SEARCH_KIND_LABELS[item.kind]}
                          size="small"
                          variant="outlined"
                        />
                      </Stack>
                    }
                    secondary={item.subtitle}
                  />
                </ListItemButton>
              ))}
            </List>
          )}
        </Box>
      </DialogContent>
    </Dialog>
  );
}
