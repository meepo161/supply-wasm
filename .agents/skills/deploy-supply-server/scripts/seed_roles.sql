-- Seed standard roles and permissions for EmployeeSeedService
-- Must run AFTER Flyway migrations and BEFORE starting API with ERP_SEED_EMPLOYEES=true.

BEGIN;

INSERT INTO roles (code, name, description) VALUES
    ('ADMIN', 'Администратор', 'Полный доступ к системе'),
    ('PM', 'Руководитель проекта', 'Управление проектами, планами, задачами и просмотр смежных разделов'),
    ('ENGINEER', 'Конструктор', 'Спецификации (BOM), заявки на потребность, подбор поставщиков, просмотр склада'),
    ('BUYER', 'Снабженец', 'Поставщики, предложения, заказы, счета, поставки и заявки'),
    ('KEEPER', 'Кладовщик', 'Складские операции (WMS), приёмка, перемещения, выдачи, резервы'),
    ('MASTER', 'Мастер цеха', 'Производственные заказы (MES), просмотр склада и BOM'),
    ('OTK', 'ОТК', 'Контроль качества, приёмка возвратов, просмотр производства и задач')
ON CONFLICT (code) DO NOTHING;

-- ADMIN: *:*
INSERT INTO permissions (role_id, resource, action, scope)
SELECT r.id, p.res, p.act, NULL
FROM roles r
CROSS JOIN (VALUES ('*', '*')) AS p(res, act)
WHERE r.code = 'ADMIN'
  AND NOT EXISTS (SELECT 1 FROM permissions x WHERE x.role_id = r.id AND x.resource = p.res AND x.action = p.act AND x.scope IS NULL);

-- PM
INSERT INTO permissions (role_id, resource, action, scope)
SELECT r.id, p.res, p.act, NULL
FROM roles r
CROSS JOIN (VALUES
    ('projects', 'create'), ('projects', 'read'), ('projects', 'read_any'),
    ('projects', 'update'), ('projects', 'manage_members'), ('projects', 'manage_plan'),
    ('tasks', 'create'), ('tasks', 'read'), ('tasks', 'read_any'), ('tasks', 'assign_any'),
    ('documents', 'create'), ('documents', 'read'),
    ('demands', 'read_any'), ('bom', 'read_any'), ('production', 'read'),
    ('users', 'read_any'), ('departments', 'read')
) AS p(res, act)
WHERE r.code = 'PM'
  AND NOT EXISTS (SELECT 1 FROM permissions x WHERE x.role_id = r.id AND x.resource = p.res AND x.action = p.act AND x.scope IS NULL);

-- ENGINEER
INSERT INTO permissions (role_id, resource, action, scope)
SELECT r.id, p.res, p.act, NULL
FROM roles r
CROSS JOIN (VALUES
    ('bom', 'read_any'), ('bom', 'create'), ('bom', 'update'), ('bom', 'approve'), ('bom', 'explode'),
    ('demands', 'create'), ('demands', 'read'), ('demands', 'read_any'), ('demands', 'update'),
    ('suppliers', 'read'), ('suppliers', 'select'),
    ('wms', 'read'), ('documents', 'create'), ('documents', 'read'),
    ('projects', 'read'), ('tasks', 'create'), ('tasks', 'read'), ('users', 'read_any')
) AS p(res, act)
WHERE r.code = 'ENGINEER'
  AND NOT EXISTS (SELECT 1 FROM permissions x WHERE x.role_id = r.id AND x.resource = p.res AND x.action = p.act AND x.scope IS NULL);

-- BUYER
INSERT INTO permissions (role_id, resource, action, scope)
SELECT r.id, p.res, p.act, NULL
FROM roles r
CROSS JOIN (VALUES
    ('suppliers', 'read'), ('suppliers', 'read_any'), ('suppliers', 'create'), ('suppliers', 'update'),
    ('suppliers', 'offer'), ('suppliers', 'order'), ('suppliers', 'approve_order'),
    ('suppliers', 'receive'), ('suppliers', 'verify'),
    ('demands', 'create'), ('demands', 'read'), ('demands', 'read_any'), ('demands', 'approve'),
    ('purchase_orders', 'create'), ('purchase_orders', 'read'),
    ('invoices', 'read'), ('invoices', 'manage'),
    ('wms', 'read'), ('users', 'read_any'),
    ('documents', 'create'), ('documents', 'read'),
    ('projects', 'read_any'), ('tasks', 'read')
) AS p(res, act)
WHERE r.code = 'BUYER'
  AND NOT EXISTS (SELECT 1 FROM permissions x WHERE x.role_id = r.id AND x.resource = p.res AND x.action = p.act AND x.scope IS NULL);

-- KEEPER
INSERT INTO permissions (role_id, resource, action, scope)
SELECT r.id, p.res, p.act, NULL
FROM roles r
CROSS JOIN (VALUES
    ('wms', 'read'), ('wms', 'post'), ('wms', 'create'), ('wms', 'reserve'),
    ('wms', 'manage'), ('wms', 'issue_without_reservation'), ('wms', 'inspect_returns'),
    ('suppliers', 'read'), ('projects', 'read_any'), ('documents', 'read'),
    ('tasks', 'read'), ('users', 'read_any')
) AS p(res, act)
WHERE r.code = 'KEEPER'
  AND NOT EXISTS (SELECT 1 FROM permissions x WHERE x.role_id = r.id AND x.resource = p.res AND x.action = p.act AND x.scope IS NULL);

-- MASTER
INSERT INTO permissions (role_id, resource, action, scope)
SELECT r.id, p.res, p.act, NULL
FROM roles r
CROSS JOIN (VALUES
    ('production', 'read'), ('production', 'manage'),
    ('wms', 'read'), ('bom', 'read_any'),
    ('projects', 'read'), ('tasks', 'read'), ('documents', 'read'), ('users', 'read_any')
) AS p(res, act)
WHERE r.code = 'MASTER'
  AND NOT EXISTS (SELECT 1 FROM permissions x WHERE x.role_id = r.id AND x.resource = p.res AND x.action = p.act AND x.scope IS NULL);

-- OTK
INSERT INTO permissions (role_id, resource, action, scope)
SELECT r.id, p.res, p.act, NULL
FROM roles r
CROSS JOIN (VALUES
    ('production', 'read'), ('wms', 'read'), ('wms', 'inspect_returns'),
    ('bom', 'read_any'), ('tasks', 'create'), ('tasks', 'read'), ('tasks', 'read_any'),
    ('documents', 'read'), ('projects', 'read'), ('users', 'read_any')
) AS p(res, act)
WHERE r.code = 'OTK'
  AND NOT EXISTS (SELECT 1 FROM permissions x WHERE x.role_id = r.id AND x.resource = p.res AND x.action = p.act AND x.scope IS NULL);

COMMIT;
