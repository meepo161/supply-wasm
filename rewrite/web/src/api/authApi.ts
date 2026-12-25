import { apiClient, createIdempotencyKey } from './client';
import type {
  BootstrapRequest,
  BootstrapStatusDto,
  ChangePasswordRequest,
  LoginRequest,
  LoginResponse,
  MeResponse,
} from './types';

/**
 * Контракты F043–F048 по docs/rewrite/CONTRACTS.md и docs/rewrite/09_API_SPECIFICATION.md.
 */
export const authApi = {
  /** F043: Проверка необходимости первичной инициализации администратора */
  getBootstrapStatus(signal?: AbortSignal): Promise<BootstrapStatusDto> {
    return apiClient.get<BootstrapStatusDto>('/admin/bootstrap-status', {
      signal,
      skipAuthHandler: true,
    });
  },

  /** F044: Первичное создание администратора */
  bootstrap(request: BootstrapRequest, idempotencyKey = createIdempotencyKey()): Promise<LoginResponse> {
    return apiClient.post<LoginResponse>('/admin/bootstrap', request, {
      idempotencyKey,
      skipAuthHandler: true,
    });
  },

  /** F045: Вход по логину и паролю */
  login(request: LoginRequest): Promise<LoginResponse> {
    return apiClient.post<LoginResponse>('/auth/login', request, {
      skipAuthHandler: true,
    });
  },

  /** F046: Выход из системы с отзывом серверной сессии */
  logout(): Promise<void> {
    return apiClient.post<void>('/auth/logout', undefined, {
      skipAuthHandler: true,
    });
  },

  /** F047: Получение текущего пользователя и прав */
  me(signal?: AbortSignal): Promise<MeResponse> {
    return apiClient.get<MeResponse>('/auth/me', {
      signal,
      skipAuthHandler: true,
    });
  },

  /** F048: Смена пароля текущего пользователя */
  changePassword(request: ChangePasswordRequest): Promise<LoginResponse> {
    return apiClient.post<LoginResponse>('/auth/password', request);
  },
};
