import type { ReactNode } from 'react';
import type { NavGroup } from '../navigation/destinations';
import type { NavDestinationId } from '../preferences/types';

export interface UiModuleRenderContext {
  entityId?: string;
  subResource?: string;
  onNavigate: (path: string) => void;
}

/**
 * Единый контракт регистрации UI-модуля.
 * Каждый доменный модуль (wms, production, bom, demands и т.д.) описывает
 * маршрут, права, группу навигации, иконку и функцию рендера экрана.
 */
export interface UiModuleDefinition {
  id: NavDestinationId;
  label: string;
  shortLabel: string;
  path: string;
  group: NavGroup;
  /** Логическое ИЛИ прав. Поддерживаются маски '*', '*:*', '<resource>:*'. */
  anyPermissions: readonly string[];
  showInBottomNav?: boolean;
  /** Порядок внутри группы (меньше — выше). */
  order?: number;
  /** Иконка для боковой и нижней навигации. */
  renderIcon: () => ReactNode;
  /** Функция отображения экрана модуля. */
  renderScreen: (context: UiModuleRenderContext) => ReactNode;
}
