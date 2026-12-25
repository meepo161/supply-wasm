import { describe, expect, it } from 'vitest';
import { parseAppRoute, parsePositiveId } from '../navigation/routing';

describe('U002: Маршрутизация и проверка прав', () => {
  it('принимает только положительный числовой ID', () => {
    expect(parsePositiveId('5')).toBe('5');
    expect(parsePositiveId('120')).toBe('120');
    expect(parsePositiveId('0')).toBeUndefined();
    expect(parsePositiveId('-3')).toBeUndefined();
    expect(parsePositiveId('abc')).toBeUndefined();
    expect(parsePositiveId('5abc')).toBeUndefined();
  });

  it('восстанавливает карточку номенклатуры #/wms/nomenclature/5 при наличии wms:read', () => {
    expect(parseAppRoute('/wms/nomenclature/5', ['wms:read'])).toEqual({
      destinationId: 'wms',
      subResource: 'nomenclature',
      entityId: '5',
    });
  });

  it('для 0 и нечислового ID остаётся на складе без карточки', () => {
    expect(parseAppRoute('/wms/nomenclature/0', ['wms:read'])).toEqual({
      destinationId: 'wms',
      redirectedFrom: '/wms/nomenclature/0',
    });
    expect(parseAppRoute('/wms/nomenclature/bad', ['wms:read'])).toEqual({
      destinationId: 'wms',
      redirectedFrom: '/wms/nomenclature/bad',
    });
  });

  it('перенаправляет старые suppliers и purchase-orders в demands при наличии права', () => {
    expect(parseAppRoute('/suppliers', ['suppliers:read'])).toEqual({
      destinationId: 'demands',
      redirectedFrom: '/suppliers',
    });
    expect(parseAppRoute('/purchase-orders', ['invoices:read'])).toEqual({
      destinationId: 'demands',
      redirectedFrom: '/purchase-orders',
    });
  });

  it('при отозванном праве или неизвестном адресе возвращает разрешённый старт без карточки', () => {
    expect(parseAppRoute('/wms/nomenclature/5', [])).toEqual({
      destinationId: 'home',
      redirectedFrom: '/wms/nomenclature/5',
    });
    expect(parseAppRoute('/unknown-section/99', ['wms:read'], 'wms')).toEqual({
      destinationId: 'wms',
      redirectedFrom: '/unknown-section/99',
    });
  });
});
