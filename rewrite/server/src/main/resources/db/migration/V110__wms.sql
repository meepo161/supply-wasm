-- V110: WMS vertical slice additive indexes (docs/rewrite/06_DATABASE_DESIGN.md, 07_TECHNICAL_SPECIFICATION.md)
-- Core WMS tables, constraints, triggers, and ledger invariants are created in V4__wms_schema.sql.
-- This migration is strictly additive and idempotent within the wms schema.

-- Cursor/filter performance indexes for list endpoints (/api/v1/wms/*)
CREATE INDEX IF NOT EXISTS idx_wms_warehouses_active_id
    ON wms.warehouses (active, id);

CREATE INDEX IF NOT EXISTS idx_wms_storage_locations_wh_kind_purpose
    ON wms.storage_locations (warehouse_id, kind, purpose, id);

CREATE INDEX IF NOT EXISTS idx_wms_lots_nom_expiry_id
    ON wms.lots (nomenclature_id, expiry_date, id);

CREATE INDEX IF NOT EXISTS idx_wms_serial_items_nom_id
    ON wms.serial_items (nomenclature_id, id);

CREATE INDEX IF NOT EXISTS idx_wms_balance_physical_positive
    ON wms.balance (position_id)
    WHERE physical_qty > 0;

CREATE INDEX IF NOT EXISTS idx_wms_receipts_wh_status_id
    ON wms.receipts (warehouse_id, status, id DESC);

CREATE INDEX IF NOT EXISTS idx_wms_receipts_status_id
    ON wms.receipts (status, id DESC);

CREATE INDEX IF NOT EXISTS idx_wms_reservations_wh_status_id
    ON wms.reservations (warehouse_id, status, id DESC);

CREATE INDEX IF NOT EXISTS idx_wms_transfers_from_to_id
    ON wms.transfers (from_warehouse_id, to_warehouse_id, status, id DESC);

CREATE INDEX IF NOT EXISTS idx_wms_issue_orders_wh_status_id
    ON wms.issue_orders (warehouse_id, status, id DESC);

CREATE INDEX IF NOT EXISTS idx_wms_return_orders_wh_status_id
    ON wms.return_orders (warehouse_id, status, id DESC);

CREATE INDEX IF NOT EXISTS idx_wms_write_off_orders_wh_status_id
    ON wms.write_off_orders (warehouse_id, status, id DESC);

CREATE INDEX IF NOT EXISTS idx_wms_inventory_orders_wh_status_id
    ON wms.inventory_orders (warehouse_id, status, id DESC);
