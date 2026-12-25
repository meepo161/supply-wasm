import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { ApiError, apiClient } from '../api/client';
import { authApi } from '../api/authApi';
import type {
  BootstrapRequest,
  ChangePasswordRequest,
  LoginRequest,
  UserDto,
} from '../api/types';

export type AuthStatus = 'loading' | 'unauthenticated' | 'authenticated';

interface AuthContextValue {
  status: AuthStatus;
  user: UserDto | null;
  bootstrapRequired: boolean;
  bootstrapChecked: boolean;
  authError: string | null;
  clearAuthError: () => void;
  refreshSession: () => Promise<void>;
  login: (request: LoginRequest) => Promise<UserDto>;
  bootstrap: (request: BootstrapRequest) => Promise<UserDto>;
  logout: () => Promise<void>;
  changePassword: (request: ChangePasswordRequest) => Promise<UserDto>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

interface AuthProviderProps {
  children: ReactNode;
  onSessionCleared?: () => void;
}

export function AuthProvider({ children, onSessionCleared }: AuthProviderProps) {
  const [status, setStatus] = useState<AuthStatus>('loading');
  const [user, setUser] = useState<UserDto | null>(null);
  const [bootstrapRequired, setBootstrapRequired] = useState(false);
  const [bootstrapChecked, setBootstrapChecked] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);
  const onSessionClearedRef = useRef(onSessionCleared);
  onSessionClearedRef.current = onSessionCleared;

  const clearSessionState = useCallback((message?: string) => {
    setUser(null);
    setStatus('unauthenticated');
    if (message) {
      setAuthError(message);
    }
    onSessionClearedRef.current?.();
  }, []);

  // Подписка на 401 от любых запросов защищённых ресурсов
  useEffect(() => {
    apiClient.setUnauthorizedHandler(() => {
      clearSessionState('Сессия истекла. Пожалуйста, войдите снова.');
    });
    return () => {
      apiClient.setUnauthorizedHandler(undefined);
    };
  }, [clearSessionState]);

  const checkBootstrap = useCallback(async (signal?: AbortSignal) => {
    try {
      const res = await authApi.getBootstrapStatus(signal);
      setBootstrapRequired(Boolean(res?.required));
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setBootstrapRequired(false);
    } finally {
      setBootstrapChecked(true);
    }
  }, []);

  const refreshSession = useCallback(async (signal?: AbortSignal) => {
    setStatus('loading');
    setAuthError(null);
    try {
      const me = await authApi.me(signal);
      if (me?.user) {
        setUser(me.user);
        setBootstrapRequired(false);
        setBootstrapChecked(true);
        setStatus('authenticated');
        return;
      }
      setUser(null);
      setStatus('unauthenticated');
      await checkBootstrap(signal);
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      setUser(null);
      setStatus('unauthenticated');
      if (err instanceof ApiError && err.status === 0) {
        setAuthError(err.message);
      }
      await checkBootstrap(signal);
    }
  }, [checkBootstrap]);

  useEffect(() => {
    const controller = new AbortController();
    void refreshSession(controller.signal);
    return () => controller.abort();
  }, [refreshSession]);

  const login = useCallback(async (request: LoginRequest): Promise<UserDto> => {
    setAuthError(null);
    const res = await authApi.login(request);
    setUser(res.user);
    setBootstrapRequired(false);
    setStatus('authenticated');
    return res.user;
  }, []);

  const bootstrap = useCallback(async (request: BootstrapRequest): Promise<UserDto> => {
    setAuthError(null);
    const res = await authApi.bootstrap(request);
    setUser(res.user);
    setBootstrapRequired(false);
    setStatus('authenticated');
    return res.user;
  }, []);

  const logout = useCallback(async (): Promise<void> => {
    try {
      await authApi.logout();
    } finally {
      clearSessionState();
      // После выхода очистить чувствительный контекст и при необходимости обновить историю
      if (typeof window !== 'undefined' && window.location.hash !== '#/login') {
        window.location.replace('#/login');
      }
    }
  }, [clearSessionState]);

  const changePassword = useCallback(async (request: ChangePasswordRequest): Promise<UserDto> => {
    const res = await authApi.changePassword(request);
    if (res?.user && 'id' in res.user) {
      setUser(res.user);
      return res.user;
    }
    throw new Error('Сервер вернул некорректный ответ при смене пароля');
  }, []);

  const clearAuthError = useCallback(() => setAuthError(null), []);

  const value = useMemo<AuthContextValue>(
    () => ({
      status,
      user,
      bootstrapRequired,
      bootstrapChecked,
      authError,
      clearAuthError,
      refreshSession: () => refreshSession(),
      login,
      bootstrap,
      logout,
      changePassword,
    }),
    [
      status,
      user,
      bootstrapRequired,
      bootstrapChecked,
      authError,
      clearAuthError,
      refreshSession,
      login,
      bootstrap,
      logout,
      changePassword,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
