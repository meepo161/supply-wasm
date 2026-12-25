-- V100: Catalog vertical slice enhancements (docs/rewrite/06_DATABASE_DESIGN.md, 07_TECHNICAL_SPECIFICATION.md)
-- Additive, idempotent indexes and case-insensitive uniqueness for catalog.nomenclature_attributes.
-- Core catalog tables (nomenclature_categories, nomenclature, nomenclature_barcodes,
-- nomenclature_unit_conversions, nomenclature_analogs, nomenclature_attributes,
-- nomenclature_allowed_warehouses) are created in V3 and V5.

CREATE UNIQUE INDEX IF NOT EXISTS uq_catalog_nomenclature_attributes_nom_name_ci
    ON catalog.nomenclature_attributes (nomenclature_id, lower(btrim(name)));

CREATE INDEX IF NOT EXISTS idx_catalog_nomenclature_categories_parent_name
    ON catalog.nomenclature_categories (parent_id, lower(name));

CREATE INDEX IF NOT EXISTS idx_catalog_nomenclature_lower_name
    ON catalog.nomenclature (lower(name));

CREATE INDEX IF NOT EXISTS idx_catalog_nomenclature_lower_code
    ON catalog.nomenclature (lower(code));

CREATE INDEX IF NOT EXISTS idx_catalog_nomenclature_analogs_nom_priority
    ON catalog.nomenclature_analogs (nomenclature_id, priority, id);
