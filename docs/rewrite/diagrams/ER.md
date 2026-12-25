# ER. Целевая схема

Для читаемости показаны ключевые связи. Полный состав атрибутов в [паспорте](../06A_DATA_MAP.md), приоритет имеют [изменения модели](../06_DATABASE_DESIGN.md). Диаграммы модулей показывают FK со стороны дочерних сущностей. Общие ссылки на авторов за пределами iam опущены. Правая кратность 0..много задаёт верхнюю границу, дополнительные UNIQUE и правила статусов её уточняют.

## Проведение и хранение

```mermaid
erDiagram
    storage_locations ||--o{ position : location_id
    nomenclature ||--o{ position : nomenclature_id
    lots |o--o{ position : lot_id
    serial_items |o--o{ position : serial_id
    serial_items ||--o| serial_location : serial_id
    position ||--o| serial_location : position_id
    position ||--|| balance : position_id
    position ||--o{ allocation : position_id
    reservations ||--o{ allocation : reservation_id
    command |o--o{ posting : command_id
    command ||--o{ outbox : command_id
    posting ||--|{ leg : posting_id
    position ||--o{ leg : position_id
    blob ||--o{ attachments : blob_id
    blob ||--o{ document_files : blob_id
```

## approval · 1

```mermaid
erDiagram
    approval_templates ||--o{ approval_template_stages : template_id
    approval_template_stages ||--o{ approval_template_assignees : stage_id
    users |o--o{ approval_template_assignees : user_id
    roles |o--o{ approval_template_assignees : role_id
    approval_templates ||--o{ approval_routes : template_id
    approval_routes ||--o{ approval_route_stages : route_id
    approval_route_stages ||--o{ approval_route_assignees : route_stage_id
    users |o--o{ approval_route_assignees : user_id
    roles |o--o{ approval_route_assignees : role_id
    approval_routes ||--o{ approval_decisions : route_id
    approval_route_stages ||--o{ approval_decisions : route_stage_id
    approval_route_assignees |o--o{ approval_decisions : assignee_id
```

## catalog · 1

```mermaid
erDiagram
    nomenclature_categories |o--o{ nomenclature : category_id
    product_models |o--o{ nomenclature : product_model_id
    nomenclature ||--o{ nomenclature_barcodes : nomenclature_id
    nomenclature ||--o{ nomenclature_unit_conversions : nomenclature_id
    nomenclature ||--o{ nomenclature_analogs : nomenclature_id
    nomenclature ||--o{ nomenclature_analogs : analog_nomenclature_id
    nomenclature_categories |o--o{ nomenclature_categories : parent_id
    nomenclature ||--o{ nomenclature_attributes : nomenclature_id
    nomenclature ||--o{ nomenclature_allowed_warehouses : nomenclature_id
    warehouses ||--o{ nomenclature_allowed_warehouses : warehouse_id
```

## chat · 1

```mermaid
erDiagram
    tasks ||--o{ task_chat_messages : task_id
    task_chat_messages |o--o{ task_chat_messages : reply_to_id
    projects |o--o{ conversations : project_id
    conversations ||--o{ conversation_participants : conversation_id
    users ||--o{ conversation_participants : user_id
    conversations ||--o{ conversation_messages : conversation_id
    conversation_messages |o--o{ conversation_messages : reply_to_id
    conversation_messages |o--o{ conversation_messages : thread_root_id
    tasks ||--o{ task_chat_read_states : task_id
    users ||--o{ task_chat_read_states : user_id
    task_chat_messages ||--o{ task_chat_mentions : message_id
    task_chat_messages ||--o{ task_chat_reactions : message_id
    users ||--o{ task_chat_reactions : user_id
    tasks ||--o{ task_chat_dialog_pins : task_id
    users ||--o{ task_chat_dialog_pins : user_id
    conversation_messages ||--o{ conversation_message_revisions : message_id
    conversation_messages ||--o{ conversation_reactions : message_id
    users ||--o{ conversation_reactions : user_id
    conversation_messages ||--o{ conversation_mentions : message_id
    conversations ||--o{ conversation_read_states : conversation_id
    users ||--o{ conversation_read_states : user_id
    conversations ||--o{ conversation_dialog_states : conversation_id
    users ||--o{ conversation_dialog_states : user_id
```

## chat · 2

```mermaid
erDiagram
    task_chat_messages ||--o{ task_chat_message_revisions : message_id
    conversations ||--o{ conversation_event_log : conversation_id
    conversation_messages |o--o{ conversation_event_log : message_id
    tasks ||--o{ task_chat_event_log : task_id
    task_chat_messages |o--o{ task_chat_event_log : message_id
    tasks ||--o{ task_chat_dialog_states : task_id
    users ||--o{ task_chat_dialog_states : user_id
    conversations ||--o{ conversation_pinned_messages : conversation_id
    conversation_messages ||--o{ conversation_pinned_messages : message_id
    conversations ||--o{ conversation_polls : conversation_id
    conversation_messages ||--o{ conversation_polls : message_id
    conversation_polls ||--o{ conversation_poll_options : poll_id
    conversation_polls ||--o{ conversation_poll_votes : poll_id
    conversation_poll_options ||--o{ conversation_poll_votes : option_id
    users ||--o{ conversation_poll_votes : user_id
```

## crm · 1

```mermaid
erDiagram
    counterparties ||--o{ counterparty_contacts : counterparty_id
```

## dms · 1

```mermaid
erDiagram
    document_versions |o--o{ documents : current_version_id
    documents ||--o{ document_versions : document_id
    document_files |o--o{ document_versions : file_id
    documents ||--o{ document_links : document_id
    projects |o--o{ document_links : project_id
    tasks |o--o{ document_links : task_id
    product_models |o--o{ document_links : product_model_id
    product_revisions |o--o{ document_links : bom_revision_id
    demands |o--o{ document_links : demand_id
    nomenclature |o--o{ document_links : nomenclature_id
    document_versions ||--o{ document_version_history : version_id
    document_versions ||--o{ document_download_log : version_id
    users ||--o{ document_download_log : user_id
```

## iam · 1

```mermaid
erDiagram
    departments |o--o{ departments : parent_id
    users |o--o{ departments : head_id
    departments |o--o{ users : department_id
    users |o--o{ users : created_by
    users ||--o{ user_roles : user_id
    roles ||--o{ user_roles : role_id
    roles ||--o{ permissions : role_id
```

## planning · 1

```mermaid
erDiagram
    departments |o--o{ projects : department_id
    projects ||--o{ project_members : project_id
    users ||--o{ project_members : user_id
    projects |o--o{ tasks : project_id
    departments |o--o{ tasks : department_id
    task_work_types ||--o{ tasks : type
    tasks ||--o{ task_participants : task_id
    users ||--o{ task_participants : user_id
    tasks ||--o{ task_status_history : task_id
    projects ||--o{ project_stages : project_id
    projects ||--o{ project_milestones : project_id
    project_stages |o--o{ project_milestones : stage_id
    projects ||--o{ project_risks : project_id
    project_stages |o--o{ project_risks : stage_id
    tasks |o--o{ project_risks : task_id
    projects ||--o{ project_products : project_id
    product_models ||--o{ project_products : product_model_id
    project_products ||--o{ project_bom_revisions : project_product_id
    product_revisions ||--o{ project_bom_revisions : bom_revision_id
    tasks ||--o{ task_dependencies : predecessor_task_id
    tasks ||--o{ task_dependencies : successor_task_id
    tasks ||--o{ task_object_links : task_id
    projects ||--o{ project_change_requests : project_id
```

## planning · 2

```mermaid
erDiagram
    projects ||--o{ contract_schedules : project_id
    contract_schedules ||--o{ contract_points : project_id
    project_milestones ||--o{ contract_points : milestone_id
    contract_schedules ||--o{ contract_history : project_id
    contract_points ||--o{ contract_reminders : milestone_id
```

## platform · 1

```mermaid
erDiagram
    users |o--o{ audit_log : user_id
    users ||--o{ notifications : user_id
    users ||--o{ assistant_conversations : user_id
    assistant_conversations ||--o{ assistant_messages : conversation_id
```

## procurement · 1

```mermaid
erDiagram
    projects |o--o{ demands : project_id
    product_revisions |o--o{ demands : source_bom_revision_id
    demands ||--o{ demand_procurements : demand_id
    demands ||--o{ demand_lines : demand_id
    nomenclature ||--o{ demand_lines : nomenclature_id
    product_revisions |o--o{ demand_lines : source_bom_revision_id
    demands ||--o{ demand_history : demand_id
    demand_lines ||--o{ demand_line_history : demand_line_id
    suppliers ||--o{ supplier_contacts : supplier_id
    suppliers ||--o{ supplier_addresses : supplier_id
    suppliers ||--o{ supplier_category_links : supplier_id
    supplier_categories ||--o{ supplier_category_links : category_id
    suppliers ||--o{ supplier_documents : supplier_id
    attachments |o--o{ supplier_documents : attachment_id
    demands ||--o{ supplier_offers : demand_id
    suppliers ||--o{ supplier_offers : supplier_id
    documents |o--o{ supplier_offers : invoice_document_id
    supplier_offers ||--o{ supplier_offer_lines : offer_id
    demand_lines ||--o{ supplier_offer_lines : demand_line_id
    nomenclature ||--o{ supplier_offer_lines : nomenclature_id
    supplier_offers ||--o{ supplier_offer_history : offer_id
    users ||--o{ supplier_idempotency_keys : user_id
    suppliers ||--o{ purchase_orders : supplier_id
```

## procurement · 2

```mermaid
erDiagram
    supplier_offers ||--o{ purchase_orders : offer_id
    purchase_orders ||--o{ purchase_order_lines : order_id
    nomenclature ||--o{ purchase_order_lines : nomenclature_id
    supplier_offer_lines |o--o{ purchase_order_lines : offer_line_id
    purchase_orders ||--o{ purchase_order_demands : purchase_order_id
    demands ||--o{ purchase_order_demands : demand_id
    purchase_orders ||--o{ purchase_order_history : order_id
    purchase_orders ||--o{ purchase_deliveries : order_id
    purchase_deliveries ||--o{ purchase_delivery_lines : delivery_id
    purchase_order_lines ||--o{ purchase_delivery_lines : order_line_id
    users ||--o{ purchase_idempotency_keys : user_id
    suppliers ||--o{ supplier_claims : supplier_id
    purchase_orders |o--o{ supplier_claims : purchase_order_id
    purchase_deliveries |o--o{ supplier_claims : purchase_delivery_id
    receipts |o--o{ supplier_claims : receipt_id
    suppliers ||--o{ supplier_invoices : supplier_id
    purchase_orders |o--o{ supplier_invoices : purchase_order_id
    documents ||--o{ supplier_invoices : document_id
    supplier_invoices ||--o{ supplier_invoice_lines : invoice_id
    nomenclature |o--o{ supplier_invoice_lines : nomenclature_id
    purchase_order_lines |o--o{ supplier_invoice_lines : purchase_order_line_id
    supplier_invoices ||--o{ supplier_invoice_history : invoice_id
```

## production · 1

```mermaid
erDiagram
    product_models ||--o{ product_revisions : product_model_id
    product_revisions ||--o{ bom_lines : revision_id
    bom_lines |o--o{ bom_lines : parent_line_id
    nomenclature ||--o{ bom_lines : parent_nomenclature_id
    nomenclature ||--o{ bom_lines : child_nomenclature_id
    bom_lines |o--o{ bom_lines : substitute_of_line_id
    projects ||--o{ production_orders : project_id
    product_models ||--o{ production_orders : product_model_id
    product_revisions ||--o{ production_orders : bom_revision_id
    departments |o--o{ production_orders : department_id
    production_orders ||--o{ production_order_stages : order_id
    production_order_stages ||--o{ production_stage_assignees : stage_id
    users ||--o{ production_stage_assignees : user_id
    production_orders ||--o{ product_instances : order_id
    projects ||--o{ product_instances : project_id
    product_models ||--o{ product_instances : product_model_id
    product_revisions ||--o{ product_instances : bom_revision_id
    product_instances ||--o{ instance_components : instance_id
    nomenclature ||--o{ instance_components : nomenclature_id
    lots |o--o{ instance_components : lot_id
    serial_items |o--o{ instance_components : serial_id
    bom_lines |o--o{ instance_components : source_bom_line_id
    product_instances ||--o{ instance_documents : instance_id
```

## production · 2

```mermaid
erDiagram
    document_versions ||--o{ instance_documents : document_version_id
    product_instances ||--o{ instance_software : instance_id
    product_instances ||--o{ instance_tests : instance_id
    production_orders |o--o{ instance_tests : order_id
    document_versions |o--o{ instance_tests : protocol_document_version_id
    instance_tests |o--o{ instance_tests : supersedes_test_id
    product_instances ||--o{ instance_remarks : instance_id
    instance_tests |o--o{ instance_remarks : test_id
    document_versions |o--o{ instance_remarks : allowance_document_version_id
    document_versions |o--o{ instance_remarks : customer_consent_document_version_id
    tasks |o--o{ instance_remarks : corrective_task_id
    instance_remarks ||--o{ instance_remark_history : remark_id
    lots |o--o{ nonconformities : lot_id
    serial_items |o--o{ nonconformities : serial_id
    tasks |o--o{ nonconformities : corrective_task_id
    nonconformities ||--o{ nonconformity_history : nonconformity_id
    production_orders ||--o{ production_order_materials : production_order_id
    nomenclature ||--o{ production_order_materials : nomenclature_id
    warehouses |o--o{ production_order_materials : warehouse_id
    reservations |o--o{ production_order_materials : reservation_id
    issue_orders |o--o{ production_order_materials : issue_order_id
    production_orders ||--o{ engineering_change_impacts : production_order_id
    product_revisions ||--o{ engineering_change_impacts : old_bom_revision_id
```

## production · 3

```mermaid
erDiagram
    product_revisions ||--o{ engineering_change_impacts : new_bom_revision_id
```

## wms · 1

```mermaid
erDiagram
    warehouses ||--o{ storage_locations : warehouse_id
    storage_locations |o--o{ storage_locations : parent_id
    nomenclature ||--o{ lots : nomenclature_id
    nomenclature ||--o{ serial_items : nomenclature_id
    lots |o--o{ serial_items : lot_id
    projects |o--o{ reservations : project_id
    tasks |o--o{ reservations : task_id
    nomenclature ||--o{ reservations : nomenclature_id
    lots |o--o{ reservations : lot_id
    serial_items |o--o{ reservations : serial_id
    storage_locations |o--o{ reservations : location_id
    reservations ||--o{ reservation_history : reservation_id
    warehouses ||--o{ receipts : warehouse_id
    purchase_orders |o--o{ receipts : purchase_order_id
    purchase_deliveries |o--o{ receipts : purchase_delivery_id
    supplier_invoices |o--o{ receipts : supplier_invoice_id
    receipts ||--o{ receipt_lines : receipt_id
    nomenclature ||--o{ receipt_lines : nomenclature_id
    lots |o--o{ receipt_lines : lot_id
    storage_locations |o--o{ receipt_lines : location_id
    purchase_order_lines |o--o{ receipt_lines : purchase_order_line_id
    purchase_delivery_lines |o--o{ receipt_lines : purchase_delivery_line_id
    receipt_lines ||--o{ receipt_line_serials : receipt_line_id
```

## wms · 2

```mermaid
erDiagram
    serial_items ||--o{ receipt_line_serials : serial_id
    warehouses ||--o{ transfers : from_warehouse_id
    warehouses ||--o{ transfers : to_warehouse_id
    storage_locations |o--o{ transfers : transit_location_id
    nomenclature ||--o{ transfers : nomenclature_id
    lots |o--o{ transfers : lot_id
    serial_items |o--o{ transfers : serial_id
    storage_locations ||--o{ transfers : from_location_id
    storage_locations ||--o{ transfers : to_location_id
    transfers ||--o{ transfer_events : transfer_id
    users ||--o{ wms_idempotency_keys : user_id
    transfers |o--o{ wms_idempotency_keys : transfer_id
    warehouses ||--o{ issue_orders : warehouse_id
    projects |o--o{ issue_orders : project_id
    tasks |o--o{ issue_orders : task_id
    issue_orders ||--o{ issue_lines : issue_order_id
    nomenclature ||--o{ issue_lines : nomenclature_id
    reservations |o--o{ issue_lines : reservation_id
    issue_lines ||--o{ issue_picks : issue_line_id
    storage_locations ||--o{ issue_picks : location_id
    lots |o--o{ issue_picks : lot_id
    serial_items |o--o{ issue_picks : serial_id
    issue_orders ||--o{ return_orders : issue_order_id
```

## wms · 3

```mermaid
erDiagram
    warehouses ||--o{ return_orders : warehouse_id
    storage_locations ||--o{ return_orders : quarantine_location_id
    return_orders ||--o{ return_lines : return_order_id
    issue_lines ||--o{ return_lines : issue_line_id
    lots |o--o{ return_lines : lot_id
    serial_items |o--o{ return_lines : serial_id
    storage_locations |o--o{ return_lines : target_location_id
    users ||--o{ wms_issue_idempotency_keys : user_id
    warehouses ||--o{ write_off_orders : warehouse_id
    approval_routes |o--o{ write_off_orders : approval_route_id
    write_off_orders ||--o{ write_off_lines : write_off_id
    nomenclature ||--o{ write_off_lines : nomenclature_id
    storage_locations ||--o{ write_off_lines : location_id
    lots |o--o{ write_off_lines : lot_id
    serial_items |o--o{ write_off_lines : serial_id
    warehouses ||--o{ wms_write_off_limits : warehouse_id
    users ||--o{ wms_write_off_idempotency_keys : user_id
    write_off_orders ||--o{ wms_write_off_idempotency_keys : write_off_id
    warehouses ||--o{ inventory_orders : warehouse_id
    storage_locations |o--o{ inventory_orders : scope_location_id
    nomenclature |o--o{ inventory_orders : scope_nomenclature_id
    inventory_orders ||--o{ inventory_snapshot : inventory_id
    storage_locations ||--o{ inventory_snapshot : location_id
```

## wms · 4

```mermaid
erDiagram
    nomenclature ||--o{ inventory_snapshot : nomenclature_id
    lots |o--o{ inventory_snapshot : lot_id
    serial_items |o--o{ inventory_snapshot : serial_id
    inventory_orders ||--o{ inventory_counts : inventory_id
    inventory_snapshot ||--o{ inventory_counts : snapshot_id
    inventory_orders ||--o{ inventory_discrepancies : inventory_id
    inventory_snapshot ||--o{ inventory_discrepancies : snapshot_id
    storage_locations ||--o{ inventory_discrepancies : location_id
    nomenclature ||--o{ inventory_discrepancies : nomenclature_id
    lots |o--o{ inventory_discrepancies : lot_id
    serial_items |o--o{ inventory_discrepancies : serial_id
    users ||--o{ wms_inventory_idempotency_keys : user_id
    inventory_orders ||--o{ wms_inventory_idempotency_keys : inventory_id
    receipts ||--o{ receipt_links : receipt_id
    purchase_orders |o--o{ receipt_links : purchase_order_id
    purchase_deliveries |o--o{ receipt_links : purchase_delivery_id
    receipts ||--o{ wms_receipt_qc : receipt_id
    wms_receipt_qc ||--o{ wms_receipt_qc_lines : qc_id
    receipt_lines ||--o{ wms_receipt_qc_lines : receipt_line_id
```
