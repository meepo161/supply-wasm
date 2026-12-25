import CategoryOutlinedIcon from '@mui/icons-material/CategoryOutlined';
import type { UiModuleDefinition } from '../../modules/types';
import { CatalogScreen } from './CatalogScreen';

/**
 * Готовое описание модуля для регистрации интегратором.
 * Не изменяет defaultModules.tsx / destinations.ts автоматически.
 * Примечание: интегратор должен добавить 'catalog' в NavDestinationId (preferences/types.ts)
 * или встроить экран CatalogScreen в маршрут склада (/wms/nomenclature/{id}).
 */
export const CATALOG_UI_MODULE: Omit<UiModuleDefinition, 'id'> & { id: 'wms' | string } = {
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
};
