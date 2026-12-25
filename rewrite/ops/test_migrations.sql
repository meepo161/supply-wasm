-- Synthetic migration verification suite for supply_rewrite_test (schemas: iam, platform, catalog, wms).
-- Expects V1..V5 migrations to be already applied on a clean isolated database.
-- Each check asserts expected behavior using DO blocks and explicit COMMIT/ROLLBACK for deferred triggers.

\set ON_ERROR_STOP on

-- 1. Verify all expected schemas exist.
DO $$
DECLARE
    missing TEXT;
BEGIN
    SELECT string_agg(s, ', ') INTO missing
    FROM unnest(ARRAY['iam', 'platform', 'catalog', 'wms']) AS s
    WHERE NOT EXISTS (SELECT 1 FROM information_schema.schemata WHERE schema_name = s);
    IF missing IS NOT NULL THEN
        RAISE EXCEPTION 'Missing schemas: %', missing;
    END IF;
    RAISE NOTICE '[PASS] All 4 schemas exist: iam, platform, catalog, wms';
END $$;

-- 2. Verify IAM deferred head <-> department FK cycle works when both exist at COMMIT.
BEGIN;
INSERT INTO iam.departments (id, code, name, head_id) VALUES (9001, 'DEP-A', 'Отдел А', 9001);
INSERT INTO iam.users (id, login, password_hash, full_name, department_id)
VALUES (9001, 'synth_admin', '$2a$12$syntheticHashValueNotReal0000000000000000000000000000', 'Синтетический Админ', 9001);
COMMIT;

-- 3. Verify IAM department tree cycle rejection (3-node cycle A -> B -> C -> A).
DO $$
BEGIN
    INSERT INTO iam.departments (id, code, name, parent_id) VALUES (9002, 'DEP-B', 'Отдел Б', 9001);
    INSERT INTO iam.departments (id, code, name, parent_id) VALUES (9003, 'DEP-C', 'Отдел В', 9002);
    BEGIN
        UPDATE iam.departments SET parent_id = 9003 WHERE id = 9001;
        RAISE EXCEPTION 'Expected cycle error on iam.departments';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE '[PASS] IAM department cycle rejected';
    END;
END $$;

-- 4. Verify IAM permissions UNIQUE NULLS NOT DISTINCT.
DO $$
BEGIN
    INSERT INTO iam.roles (id, code, name) VALUES (9001, 'ROLE-SYNTH', 'Синтетическая роль');
    INSERT INTO iam.permissions (role_id, resource, action, scope) VALUES (9001, 'wms', 'read', NULL);
    BEGIN
        INSERT INTO iam.permissions (role_id, resource, action, scope) VALUES (9001, 'wms', 'read', NULL);
        RAISE EXCEPTION 'Expected unique_violation on NULL scope permission';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE '[PASS] IAM permissions UNIQUE NULLS NOT DISTINCT enforced';
    END;
END $$;

-- 5. Verify platform.audit_log secret rejection and immutability.
DO $$
DECLARE
    v_audit_id BIGINT;
BEGIN
    BEGIN
        INSERT INTO platform.audit_log (user_id, action, entity_type, entity_id, after_data)
        VALUES (9001, 'LOGIN', 'USER', 9001, '{"password_hash":"leak"}'::jsonb);
        RAISE EXCEPTION 'Expected check_violation on secret key in audit_log';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE '[PASS] platform.audit_log rejects secret keys';
    END;

    INSERT INTO platform.audit_log (user_id, action, entity_type, entity_id, after_data)
    VALUES (9001, 'TEST', 'USER', 9001, '{"ok":true}'::jsonb)
    RETURNING id INTO v_audit_id;

    BEGIN
        UPDATE platform.audit_log SET action = 'TAMPERED' WHERE id = v_audit_id;
        RAISE EXCEPTION 'Expected append-only error on audit_log UPDATE';
    EXCEPTION WHEN restrict_violation THEN
        NULL;
    END;

    BEGIN
        DELETE FROM platform.audit_log WHERE id = v_audit_id;
        RAISE EXCEPTION 'Expected append-only error on audit_log DELETE';
    EXCEPTION WHEN restrict_violation THEN
        RAISE NOTICE '[PASS] platform.audit_log is append-only';
    END;
END $$;

-- 6. Verify platform.blob, command, outbox, outbox_consumed, attachments.
BEGIN;
INSERT INTO platform.blob (id, object_key, sha256, size_bytes, state)
VALUES (9001, 'synth/doc-1.bin', repeat('a', 64), 128, 'READY');
INSERT INTO platform.attachments (entity_type, entity_id, file_name, blob_id, mime_type, uploaded_by)
VALUES ('RECEIPT', 9001, 'doc-1.bin', 9001, 'application/octet-stream', 9001);
INSERT INTO platform.command (id, actor_id, operation, client_key, digest, status, result)
VALUES ('00000000-0000-0000-0000-000000009001', 9001, 'WMS_RECEIPT_POST', 'key-1', repeat('b', 64), 200, '{}'::jsonb);
INSERT INTO platform.outbox (id, command_id, ordinal, topic, aggregate_id, payload)
VALUES ('00000000-0000-0000-0000-000000009101', '00000000-0000-0000-0000-000000009001', 0, 'wms.posted', '9001', '{}'::jsonb);
INSERT INTO platform.outbox_consumed (consumer, event_id)
VALUES ('test-consumer', '00000000-0000-0000-0000-000000009101');
COMMIT;

-- 7. Verify catalog constraints: cycle prevention, barcode uniqueness, unit conversion factor > 0, analog distinct.
DO $$
BEGIN
    INSERT INTO catalog.nomenclature_categories (id, code, name, created_by) VALUES (9001, 'CAT-A', 'Категория А', 9001);
    INSERT INTO catalog.nomenclature_categories (id, code, name, parent_id, created_by) VALUES (9002, 'CAT-B', 'Категория Б', 9001, 9001);
    BEGIN
        UPDATE catalog.nomenclature_categories SET parent_id = 9002 WHERE id = 9001;
        RAISE EXCEPTION 'Expected cycle error on catalog.nomenclature_categories';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE '[PASS] catalog.nomenclature_categories cycle rejected';
    END;

    INSERT INTO catalog.nomenclature (id, code, name, type, unit, lot_tracked, serial_tracked, created_by)
    VALUES
        (9001, 'NOM-STD', 'Болт М8', 'STANDARD_PRODUCT', 'шт', FALSE, FALSE, 9001),
        (9002, 'NOM-SER', 'Датчик давления', 'EQUIPMENT', 'шт', TRUE, TRUE, 9001);

    INSERT INTO catalog.nomenclature_barcodes (nomenclature_id, barcode, package_type, quantity_in_package, created_by)
    VALUES (9001, '4600000009001', 'UNIT', 1, 9001);
    BEGIN
        INSERT INTO catalog.nomenclature_barcodes (nomenclature_id, barcode, package_type, quantity_in_package, created_by)
        VALUES (9002, '4600000009001', 'UNIT', 1, 9001);
        RAISE EXCEPTION 'Expected unique_violation on duplicate barcode';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE '[PASS] catalog.nomenclature_barcodes globally unique';
    END;

    BEGIN
        INSERT INTO catalog.nomenclature_unit_conversions (nomenclature_id, from_unit, to_unit, factor, created_by)
        VALUES (9001, 'уп', 'шт', 0, 9001);
        RAISE EXCEPTION 'Expected check_violation on factor <= 0';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE '[PASS] catalog.nomenclature_unit_conversions rejects non-positive factor';
    END;

    BEGIN
        INSERT INTO catalog.nomenclature_analogs (nomenclature_id, analog_nomenclature_id, created_by)
        VALUES (9001, 9001, 9001);
        RAISE EXCEPTION 'Expected check_violation on self-analog';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE '[PASS] catalog.nomenclature_analogs rejects self reference';
    END;
END $$;

-- 8. Setup warehouses, locations, lots, serials.
BEGIN;
INSERT INTO wms.warehouses (id, code, name, created_by) VALUES
    (9001, 'WH-1', 'Основной склад', 9001),
    (9002, 'WH-2', 'Второй склад', 9001);
INSERT INTO catalog.nomenclature_allowed_warehouses (nomenclature_id, warehouse_id) VALUES (9001, 9001);
INSERT INTO wms.storage_locations (id, warehouse_id, code, name, kind, purpose, created_by) VALUES
    (9001, 9001, 'A-01', 'Ячейка A-01', 'CELL', 'STORAGE', 9001),
    (9002, 9001, 'A-02', 'Ячейка A-02', 'CELL', 'STORAGE', 9001),
    (9003, 9001, 'Q-01', 'Карантин Q-01', 'CELL', 'QUARANTINE', 9001);
INSERT INTO wms.lots (id, nomenclature_id, lot_number, created_by) VALUES
    (9001, 9002, 'LOT-001', 9001),
    (9002, 9002, 'LOT-002', 9001);
INSERT INTO wms.serial_items (id, nomenclature_id, lot_id, serial_number, created_by) VALUES
    (9001, 9002, 9001, 'SN-0001', 9001);
COMMIT;

-- 9. Verify wms.position UNIQUE NULLS NOT DISTINCT, tracking flags, and serial lot identity.
DO $$
BEGIN
    INSERT INTO wms.position (id, location_id, nomenclature_id, lot_id, serial_id)
    VALUES (9001, 9001, 9001, NULL, NULL);

    BEGIN
        INSERT INTO wms.position (location_id, nomenclature_id, lot_id, serial_id)
        VALUES (9001, 9001, NULL, NULL);
        RAISE EXCEPTION 'Expected unique_violation on duplicate NULL position';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE '[PASS] wms.position UNIQUE NULLS NOT DISTINCT enforced';
    END;

    -- Tracking flag check: NOM-SER requires lot and serial.
    BEGIN
        INSERT INTO wms.position (location_id, nomenclature_id, lot_id, serial_id)
        VALUES (9001, 9002, NULL, NULL);
        RAISE EXCEPTION 'Expected check_violation for missing lot/serial on tracked item';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE '[PASS] wms.position enforces lot_tracked/serial_tracked';
    END;

    -- Serial lot mismatch check.
    BEGIN
        INSERT INTO wms.position (location_id, nomenclature_id, lot_id, serial_id)
        VALUES (9001, 9002, 9002, 9001);
        RAISE EXCEPTION 'Expected check_violation for serial lot mismatch';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE '[PASS] wms.position enforces serial lot identity';
    END;

    -- Valid second position for transfer and valid serial position.
    INSERT INTO wms.position (id, location_id, nomenclature_id, lot_id, serial_id)
    VALUES
        (9002, 9002, 9001, NULL, NULL),
        (9003, 9001, 9002, 9001, 9001),
        (9004, 9002, 9002, 9001, 9001);
END $$;

-- 10. Verify RECEIPT posting + leg + balance + allocation commit invariants (10 units, 3 reserved).
BEGIN;
INSERT INTO wms.receipts (id, number, source_type, warehouse_id, status, posted_at, posted_by, created_by)
VALUES (9001, 'RCP-9001', 'INITIAL_STOCK', 9001, 'POSTED', NOW(), 9001, 9001);

INSERT INTO wms.posting (id, command_id, ordinal, movement_type, document_type, document_id, created_by)
VALUES (9001, '00000000-0000-0000-0000-000000009001', 0, 'RECEIPT', 'RECEIPT', 9001, 9001);

INSERT INTO wms.leg (posting_id, position_id, delta) VALUES (9001, 9001, 10.0000);
INSERT INTO wms.balance (position_id, physical_qty, reserved_qty) VALUES (9001, 10.0000, 3.0000);
INSERT INTO wms.reservations (id, number, reason_type, nomenclature_id, warehouse_id, location_id, quantity, issued_quantity, status, owner_id, created_by)
VALUES (9001, 'RES-9001', 'STOCKPILE', 9001, 9001, 9001, 3.0000, 0, 'ACTIVE', 9001, 9001);
INSERT INTO wms.allocation (reservation_id, position_id, remaining) VALUES (9001, 9001, 3.0000);
COMMIT;

-- 11. Verify valid INTERNAL TRANSFER posting with 2 opposite-sign legs summing to 0.
BEGIN;
INSERT INTO wms.transfers (
    id, number, transfer_kind, from_warehouse_id, from_location_id, to_warehouse_id, to_location_id,
    nomenclature_id, quantity, received_quantity, status, received_at, received_by, created_by
) VALUES (
    9001, 'TRF-9001', 'INTERNAL', 9001, 9001, 9001, 9002,
    9001, 2.0000, 2.0000, 'RECEIVED', NOW(), 9001, 9001
);
INSERT INTO wms.posting (id, command_id, ordinal, movement_type, document_type, document_id, created_by)
VALUES (9002, '00000000-0000-0000-0000-000000009001', 1, 'TRANSFER', 'TRANSFER', 9001, 9001);
INSERT INTO wms.leg (posting_id, position_id, delta) VALUES
    (9002, 9001, -2.0000),
    (9002, 9002, 2.0000);
UPDATE wms.balance SET physical_qty = 8.0000, version = version + 1 WHERE position_id = 9001;
INSERT INTO wms.balance (position_id, physical_qty, reserved_qty) VALUES (9002, 2.0000, 0.0000);
COMMIT;

-- 12. Verify serial balance = 1 + serial_location match at COMMIT.
BEGIN;
INSERT INTO wms.balance (position_id, physical_qty, reserved_qty) VALUES (9003, 1.0000, 0.0000);
INSERT INTO wms.serial_location (serial_id, position_id) VALUES (9001, 9003);
COMMIT;

-- 13. Verify guards that forbid unit change, warehouse move, posting/leg mutation, and document deletion.
DO $$
BEGIN
    BEGIN
        UPDATE catalog.nomenclature SET unit = 'кг' WHERE id = 9001;
        RAISE EXCEPTION 'Expected restrict_violation on nomenclature.unit change after movement';
    EXCEPTION WHEN restrict_violation THEN
        RAISE NOTICE '[PASS] catalog.nomenclature.unit change blocked after movements';
    END;

    BEGIN
        UPDATE wms.storage_locations SET warehouse_id = 9002 WHERE id = 9001;
        RAISE EXCEPTION 'Expected restrict_violation on storage_locations.warehouse_id change after movement';
    EXCEPTION WHEN restrict_violation THEN
        RAISE NOTICE '[PASS] wms.storage_locations.warehouse_id change blocked after movements';
    END;

    BEGIN
        UPDATE wms.leg SET delta = 99 WHERE posting_id = 9001 AND position_id = 9001;
        RAISE EXCEPTION 'Expected restrict_violation on wms.leg UPDATE';
    EXCEPTION WHEN restrict_violation THEN
        RAISE NOTICE '[PASS] wms.leg is append-only';
    END;

    BEGIN
        DELETE FROM wms.receipts WHERE id = 9001;
        RAISE EXCEPTION 'Expected restrict_violation on wms.receipts DELETE';
    EXCEPTION WHEN restrict_violation THEN
        RAISE NOTICE '[PASS] wms.receipts physical deletion blocked';
    END;

    BEGIN
        UPDATE wms.balance SET physical_qty = 2.0000 WHERE position_id = 9003;
        RAISE EXCEPTION 'Expected check_violation on serial balance > 1';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE '[PASS] wms.balance serial qty restricted to 0 or 1';
    END;
END $$;

-- 14. Verify deferred commit failures rollback cleanly (allocation mismatch, invalid transfer shape, missing serial_location, missing posting basis).
\set ON_ERROR_STOP off

-- 14a. Missing serial_location when serial balance = 1
BEGIN;
INSERT INTO wms.balance (position_id, physical_qty, reserved_qty) VALUES (9004, 1.0000, 0.0000);
COMMIT;
-- Above COMMIT must have failed and rolled back automatically.

-- 14b. Posting basis does not exist
BEGIN;
INSERT INTO wms.posting (id, command_id, ordinal, movement_type, document_type, document_id, created_by)
VALUES (9991, NULL, 0, 'RECEIPT', 'RECEIPT', 9999999, 9001);
INSERT INTO wms.leg (posting_id, position_id, delta) VALUES (9991, 9001, 1.0000);
COMMIT;

-- 14c. TRANSFER with only 1 leg
BEGIN;
INSERT INTO wms.posting (id, command_id, ordinal, movement_type, document_type, document_id, created_by)
VALUES (9992, NULL, 0, 'TRANSFER', 'TRANSFER', 9001, 9001);
INSERT INTO wms.leg (posting_id, position_id, delta) VALUES (9992, 9001, -1.0000);
COMMIT;

-- 14d. Allocation sum mismatch with balance.reserved_qty
BEGIN;
UPDATE wms.balance SET reserved_qty = 4.0000 WHERE position_id = 9001;
COMMIT;

\set ON_ERROR_STOP on

-- Assert none of the invalid deferred transactions persisted.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM wms.balance WHERE position_id = 9004) THEN
        RAISE EXCEPTION 'FAIL: 14a invalid serial balance persisted!';
    END IF;
    IF EXISTS (SELECT 1 FROM wms.posting WHERE id IN (9991, 9992)) THEN
        RAISE EXCEPTION 'FAIL: 14b/14c invalid posting persisted!';
    END IF;
    IF (SELECT reserved_qty FROM wms.balance WHERE position_id = 9001) <> 3.0000 THEN
        RAISE EXCEPTION 'FAIL: 14d invalid reserved_qty persisted!';
    END IF;
    RAISE NOTICE '[PASS] All deferred commit constraint failures rolled back cleanly';
END $$;

SELECT 'ALL_MIGRATION_TESTS_PASSED' AS result;
