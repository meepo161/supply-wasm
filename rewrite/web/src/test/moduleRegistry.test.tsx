import { beforeEach, describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import {
  clearUiModuleRegistry,
  getAccessibleUiModules,
  getRegisteredUiModules,
  getUiModuleById,
  registerUiModule,
  resetDefaultUiModules,
} from '../modules';
import { canAccessDestination, getDestinationById } from '../navigation/destinations';
import { permissionMatches } from '../auth/permissions';

describe('Реестр UI-модулей и сопоставление прав', () => {
  beforeEach(() => {
    clearUiModuleRegistry();
    resetDefaultUiModules();
  });

  it('регистрирует все 17 базовых разделов', () => {
    const modules = getRegisteredUiModules();
    expect(modules).toHaveLength(17);
    expect(getUiModuleById('assistant')?.label).toBe('Помощник');
    expect(getUiModuleById('analytics')?.label).toBe('Аналитика');
    expect(getUiModuleById('wms')?.label).toBe('Склад (WMS)');
    expect(getUiModuleById('catalog')?.label).toBe('Каталог номенклатуры');
    expect(getUiModuleById('crm')?.label).toBe('Контрагенты');
    expect(getUiModuleById('production')?.label).toBe('Производство');
    expect(getUiModuleById('bom')?.label).toBe('Составы (BOM)');
    expect(getUiModuleById('approvals')?.label).toBe('Согласования');
    expect(getUiModuleById('chat')?.label).toBe('Чаты');
    expect(getUiModuleById('documents')?.label).toBe('Документы');
    expect(getUiModuleById('admin')?.label).toBe('Администрирование');
  });

  it('поддерживает wildcard-права *:*, *, resource:* и *:action', () => {
    expect(permissionMatches(['*:*'], 'wms:read')).toBe(true);
    expect(permissionMatches(['*:*'], 'users:read_any')).toBe(true);
    expect(permissionMatches(['*'], 'bom:read_any')).toBe(true);
    expect(permissionMatches(['wms:*'], 'wms:read')).toBe(true);
    expect(permissionMatches(['wms:*'], 'production:read')).toBe(false);
    expect(permissionMatches(['*:read'], 'production:read')).toBe(true);
    expect(permissionMatches(['wms:read'], 'wms:write')).toBe(false);
  });

  it('открывает администратору с *:* все защищённые разделы', () => {
    const accessible = getAccessibleUiModules(['*:*']);
    expect(accessible).toHaveLength(17);
    const wmsDest = getDestinationById('wms')!;
    const adminDest = getDestinationById('admin')!;
    expect(canAccessDestination(wmsDest, ['*:*'])).toBe(true);
    expect(canAccessDestination(adminDest, ['*:*'])).toBe(true);
  });

  it('позволяет переопределить модуль без изменения App.tsx', () => {
    registerUiModule({
      id: 'wms',
      label: 'Склад (пилот v1)',
      shortLabel: 'Склад',
      path: '/wms',
      group: 'resources',
      anyPermissions: ['wms:read'],
      order: 50,
      renderIcon: () => null,
      renderScreen: ({ entityId }) => <div>Пилотный экран WMS #{entityId ?? 'list'}</div>,
    });

    const mod = getUiModuleById('wms');
    expect(mod?.label).toBe('Склад (пилот v1)');
    render(<>{mod?.renderScreen({ entityId: '42', onNavigate: () => {} })}</>);
    expect(screen.getByText('Пилотный экран WMS #42')).toBeInTheDocument();
  });
});
