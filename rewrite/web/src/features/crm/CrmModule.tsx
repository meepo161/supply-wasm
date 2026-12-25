import BusinessOutlinedIcon from '@mui/icons-material/BusinessOutlined';
import type { UiModuleDefinition } from '../../modules/types';
import { CrmScreen } from './CrmScreen';

/**
 * Готовое описание модуля CRM для регистрации интегратором.
 * Не изменяет defaultModules.tsx / destinations.ts автоматически.
 * Интегратор должен добавить 'crm' в NavDestinationId (preferences/types.ts)
 * и зарегистрировать CRM_UI_MODULE через registerUiModule().
 */
export const CRM_UI_MODULE: Omit<UiModuleDefinition, 'id'> & { id: string } = {
  id: 'crm',
  label: 'Контрагенты',
  shortLabel: 'CRM',
  path: '/crm',
  group: 'resources',
  anyPermissions: ['suppliers:read'],
  order: 58,
  renderIcon: () => <BusinessOutlinedIcon fontSize="small" />,
  renderScreen: ({ entityId, onNavigate }) => (
    <CrmScreen entityId={entityId} onNavigate={onNavigate} />
  ),
};
