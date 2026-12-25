-- V5: Cross-schema links between catalog and wms (docs/rewrite/06_DATABASE_DESIGN.md, 06A_DATA_MAP.md)
--   * catalog.nomenclature_allowed_warehouses referencing wms.warehouses(id) ON DELETE RESTRICT.
--   * Guard forbidding base unit change on catalog.nomenclature once stock movements exist in wms.leg.

CREATE TABLE catalog.nomenclature_allowed_warehouses
(
    nomenclature_id BIGINT NOT NULL,
    warehouse_id    BIGINT NOT NULL,
    CONSTRAINT pk_catalog_nomenclature_allowed_warehouses PRIMARY KEY (nomenclature_id, warehouse_id),
    CONSTRAINT fk_catalog_nom_allowed_wh_nom FOREIGN KEY (nomenclature_id)
        REFERENCES catalog.nomenclature (id) ON DELETE RESTRICT,
    CONSTRAINT fk_catalog_nom_allowed_wh_wh FOREIGN KEY (warehouse_id)
        REFERENCES wms.warehouses (id) ON DELETE RESTRICT
);

CREATE INDEX idx_catalog_nom_allowed_wh_warehouse
    ON catalog.nomenclature_allowed_warehouses (warehouse_id);

CREATE OR REPLACE FUNCTION catalog.guard_nomenclature_unit_change() RETURNS trigger AS $$
BEGIN
    IF NEW.unit IS DISTINCT FROM OLD.unit THEN
        IF EXISTS (
            SELECT 1
            FROM wms.leg l
                     JOIN wms.position p ON p.id = l.position_id
            WHERE p.nomenclature_id = OLD.id
        ) THEN
            RAISE EXCEPTION 'catalog.nomenclature: cannot change base unit of nomenclature % after stock movements exist', OLD.id
                USING ERRCODE = 'restrict_violation';
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_catalog_nomenclature_unit_change
    BEFORE UPDATE OF unit ON catalog.nomenclature
    FOR EACH ROW EXECUTE FUNCTION catalog.guard_nomenclature_unit_change();
