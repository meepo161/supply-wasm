# Паспорт преобразований V1–V51

Приложение к [модели](06_DATABASE_DESIGN.md) и [переносу](11_DATA_MIGRATION.md). Статическая выборка из SQL. На входе 152 таблицы. В графе полей указаны физические типы источника, ! означает обязательность по NOT NULL или PK, стрелка указывает FK. Составные FK вынесены отдельно. Отображение по умолчанию одноимённое, исключения и дополнительные ключи описаны в §06. Номера после ссылки обозначают последующие ALTER TABLE. Ограничения CHECK, триггеры и индексы здесь не развёрнуты.

## approval

Источник | Цель или действие | PK | Миграции
---|---|---|---
approval_templates | approval.approval_templates | id | [V18](../../server/src/main/resources/db/migration/V18__approval_core.sql#L24) V23 V40
approval_template_stages | approval.approval_template_stages | id | [V18](../../server/src/main/resources/db/migration/V18__approval_core.sql#L40)
approval_template_assignees | approval.approval_template_assignees | id | [V18](../../server/src/main/resources/db/migration/V18__approval_core.sql#L50)
approval_routes | approval.approval_routes | id | [V18](../../server/src/main/resources/db/migration/V18__approval_core.sql#L68) V23 V40
approval_route_stages | approval.approval_route_stages | id | [V18](../../server/src/main/resources/db/migration/V18__approval_core.sql#L100)
approval_route_assignees | approval.approval_route_assignees | id | [V18](../../server/src/main/resources/db/migration/V18__approval_core.sql#L118)
approval_decisions | approval.approval_decisions | id | [V18](../../server/src/main/resources/db/migration/V18__approval_core.sql#L137)
delegations | approval.delegations | id | [V42](../../server/src/main/resources/db/migration/V42__delegations_and_project_changes.sql#L2)

Таблица | Состав исходной записи
---|---
approval_templates | `id BIGSERIAL!`, `code VARCHAR(64)!`, `name VARCHAR(500)!`, `target_type VARCHAR(32)!`, `active BOOLEAN!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
approval_template_stages | `id BIGSERIAL!`, `template_id BIGINT! → approval_templates.id`, `stage_no INTEGER!`, `name VARCHAR(255)!`, `decision_policy VARCHAR(8)!`
approval_template_assignees | `id BIGSERIAL!`, `stage_id BIGINT! → approval_template_stages.id`, `assignee_type VARCHAR(8)!`, `user_id BIGINT → users.id`, `role_id BIGINT → roles.id`
approval_routes | `id BIGSERIAL!`, `template_id BIGINT! → approval_templates.id`, `target_type VARCHAR(32)!`, `target_id BIGINT!`, `target_version BIGINT!`, `status VARCHAR(16)!`, `current_stage_no INTEGER!`, `idempotency_key VARCHAR(64)`, `idempotency_request_hash VARCHAR(64)`, `started_by BIGINT! → users.id`, `started_at TIMESTAMPTZ!`, `completed_at TIMESTAMPTZ`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
approval_route_stages | `id BIGSERIAL!`, `route_id BIGINT! → approval_routes.id`, `stage_no INTEGER!`, `name VARCHAR(255)!`, `decision_policy VARCHAR(8)!`, `status VARCHAR(16)!`, `started_at TIMESTAMPTZ`, `completed_at TIMESTAMPTZ`
approval_route_assignees | `id BIGSERIAL!`, `route_stage_id BIGINT! → approval_route_stages.id`, `assignee_type VARCHAR(8)!`, `user_id BIGINT → users.id`, `role_id BIGINT → roles.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
approval_decisions | `id BIGSERIAL!`, `route_id BIGINT! → approval_routes.id`, `route_stage_id BIGINT! → approval_route_stages.id`, `assignee_id BIGINT → approval_route_assignees.id`, `decided_by BIGINT! → users.id`, `decision VARCHAR(8)!`, `comment TEXT`, `created_at TIMESTAMPTZ!`
delegations | `id BIGSERIAL!`, `delegator_id BIGINT! → users.id`, `delegate_id BIGINT! → users.id`, `starts_at TIMESTAMPTZ!`, `ends_at TIMESTAMPTZ!`, `reason TEXT`, `active BOOLEAN!`, `created_at TIMESTAMPTZ!`

## catalog

Источник | Цель или действие | PK | Миграции
---|---|---|---
nomenclature | catalog.nomenclature | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L54) V37 V41 V44
nomenclature_barcodes | catalog.nomenclature_barcodes | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L80)
nomenclature_unit_conversions | catalog.nomenclature_unit_conversions | id | [V37](../../server/src/main/resources/db/migration/V37__bom_nomenclature_enhancements.sql#L8)
nomenclature_analogs | catalog.nomenclature_analogs | id | [V37](../../server/src/main/resources/db/migration/V37__bom_nomenclature_enhancements.sql#L20) V44
nomenclature_categories | catalog.nomenclature_categories | id | [V44](../../server/src/main/resources/db/migration/V44__nomenclature_card.sql#L10)
nomenclature_attributes | catalog.nomenclature_attributes | id | [V44](../../server/src/main/resources/db/migration/V44__nomenclature_card.sql#L47)
nomenclature_allowed_warehouses | catalog.nomenclature_allowed_warehouses | nomenclature_id, warehouse_id | [V44](../../server/src/main/resources/db/migration/V44__nomenclature_card.sql#L62)

Таблица | Состав исходной записи
---|---
nomenclature | `id BIGSERIAL!`, `code VARCHAR(64)!`, `name VARCHAR(500)!`, `description TEXT`, `type VARCHAR(32)!`, `unit VARCHAR(32)!`, `lot_tracked BOOLEAN!`, `serial_tracked BOOLEAN!`, `archived BOOLEAN!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `min_stock NUMERIC(19, 4)!`, `safety_stock NUMERIC(19, 4)!`, `lead_time_days INTEGER!`, `min_order_qty NUMERIC(19, 4)!`, `order_multiple NUMERIC(19, 4)!`, `category_id BIGINT → nomenclature_categories.id`, `article VARCHAR(128)`, `manufacturer VARCHAR(255)`, `manufacturer_model VARCHAR(255)`, `weight_kg NUMERIC(19, 4)`, `length_mm NUMERIC(19, 2)`, `width_mm NUMERIC(19, 2)`, `height_mm NUMERIC(19, 2)`, `storage_conditions TEXT`, `product_model_id BIGINT → product_models.id`
nomenclature_barcodes | `id BIGSERIAL!`, `nomenclature_id BIGINT! → nomenclature.id`, `barcode VARCHAR(128)!`, `package_type VARCHAR(16)!`, `quantity_in_package NUMERIC(19, 4)!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
nomenclature_unit_conversions | `id BIGSERIAL!`, `nomenclature_id BIGINT! → nomenclature.id`, `from_unit VARCHAR(32)!`, `to_unit VARCHAR(32)!`, `factor NUMERIC(19, 6)!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
nomenclature_analogs | `id BIGSERIAL!`, `nomenclature_id BIGINT! → nomenclature.id`, `analog_nomenclature_id BIGINT! → nomenclature.id`, `conversion_factor NUMERIC(19, 6)!`, `applicability_condition TEXT`, `priority INTEGER!`, `active BOOLEAN!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `requires_approval BOOLEAN!`
nomenclature_categories | `id BIGSERIAL!`, `parent_id BIGINT → nomenclature_categories.id`, `code VARCHAR(64)!`, `name VARCHAR(255)!`, `archived BOOLEAN!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
nomenclature_attributes | `id BIGSERIAL!`, `nomenclature_id BIGINT! → nomenclature.id`, `name VARCHAR(255)!`, `value VARCHAR(1000)!`, `unit VARCHAR(32)`, `sort_order INTEGER!`
nomenclature_allowed_warehouses | `nomenclature_id BIGINT! → nomenclature.id`, `warehouse_id BIGINT! → warehouses.id`

## chat

Источник | Цель или действие | PK | Миграции
---|---|---|---
task_chat_messages | chat.task_chat_messages | id | [V4](../../server/src/main/resources/db/migration/V4__mvp_chat_notify.sql#L1) V6 V31 V33
conversations | chat.conversations | id | [V30](../../server/src/main/resources/db/migration/V30__conversations.sql#L1) V50
conversation_participants | chat.conversation_participants | conversation_id, user_id | [V30](../../server/src/main/resources/db/migration/V30__conversations.sql#L14) V50
conversation_messages | chat.conversation_messages | id | [V30](../../server/src/main/resources/db/migration/V30__conversations.sql#L24) V33 V50
task_chat_read_states | chat.task_chat_read_states | task_id, user_id | [V31](../../server/src/main/resources/db/migration/V31__task_chat_workspace.sql#L7)
task_chat_mentions | chat.task_chat_mentions | message_id, mentioned_user_id | [V31](../../server/src/main/resources/db/migration/V31__task_chat_workspace.sql#L16)
task_chat_reactions | chat.task_chat_reactions | message_id, user_id, emoji | [V31](../../server/src/main/resources/db/migration/V31__task_chat_workspace.sql#L26)
task_chat_dialog_pins | chat.task_chat_dialog_pins | task_id, user_id | [V31](../../server/src/main/resources/db/migration/V31__task_chat_workspace.sql#L37)
conversation_message_revisions | chat.conversation_message_revisions | id | [V33](../../server/src/main/resources/db/migration/V33__chat_experience.sql#L18)
conversation_reactions | chat.conversation_reactions | message_id, user_id, emoji | [V33](../../server/src/main/resources/db/migration/V33__chat_experience.sql#L29)
conversation_mentions | chat.conversation_mentions | message_id, mentioned_user_id | [V33](../../server/src/main/resources/db/migration/V33__chat_experience.sql#L40)
conversation_read_states | chat.conversation_read_states | conversation_id, user_id | [V33](../../server/src/main/resources/db/migration/V33__chat_experience.sql#L50)
conversation_dialog_states | chat.conversation_dialog_states | conversation_id, user_id | [V33](../../server/src/main/resources/db/migration/V33__chat_experience.sql#L61)
task_chat_message_revisions | chat.task_chat_message_revisions | id | [V33](../../server/src/main/resources/db/migration/V33__chat_experience.sql#L88)
chat_push_subscriptions | повторная регистрация | id | [V33](../../server/src/main/resources/db/migration/V33__chat_experience.sql#L99)
conversation_event_log | chat.conversation_event_log | id | [V34](../../server/src/main/resources/db/migration/V34__conversation_event_log.sql#L1)
task_chat_event_log | chat.task_chat_event_log | id | [V35](../../server/src/main/resources/db/migration/V35__task_chat_event_log.sql#L1)
task_chat_dialog_states | chat.task_chat_dialog_states | task_id, user_id | [V36](../../server/src/main/resources/db/migration/V36__task_chat_dialog_states.sql#L1)
conversation_pinned_messages | chat.conversation_pinned_messages | id | [V50](../../server/src/main/resources/db/migration/V50__chat_messenger_features.sql#L34)
conversation_polls | chat.conversation_polls | id | [V50](../../server/src/main/resources/db/migration/V50__chat_messenger_features.sql#L47)
conversation_poll_options | chat.conversation_poll_options | id | [V50](../../server/src/main/resources/db/migration/V50__chat_messenger_features.sql#L60)
conversation_poll_votes | chat.conversation_poll_votes | option_id, user_id | [V50](../../server/src/main/resources/db/migration/V50__chat_messenger_features.sql#L68)

Таблица | Состав исходной записи
---|---
task_chat_messages | `id BIGSERIAL!`, `task_id BIGINT! → tasks.id`, `author_id BIGINT → users.id`, `type VARCHAR(16)!`, `content TEXT!`, `created_at TIMESTAMPTZ!`, `idempotency_key VARCHAR(255)`, `reply_to_id BIGINT → task_chat_messages.id`, `edited_at TIMESTAMPTZ`, `revoked_at TIMESTAMPTZ`, `source_kind VARCHAR(16)`, `source_message_id BIGINT`, `source_author_id BIGINT → users.id`, `source_created_at TIMESTAMPTZ`, `version BIGINT!`
conversations | `id BIGSERIAL!`, `kind VARCHAR(16)!`, `title VARCHAR(500)`, `project_id BIGINT → projects.id`, `direct_key VARCHAR(80)`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `is_saved_messages BOOLEAN!`, `description VARCHAR(1000)`
conversation_participants | `conversation_id BIGINT! → conversations.id`, `user_id BIGINT! → users.id`, `joined_at TIMESTAMPTZ!`, `role VARCHAR(16)!`
conversation_messages | `id BIGSERIAL!`, `conversation_id BIGINT! → conversations.id`, `author_id BIGINT! → users.id`, `content TEXT!`, `idempotency_key VARCHAR(255)!`, `created_at TIMESTAMPTZ!`, `reply_to_id BIGINT → conversation_messages.id`, `edited_at TIMESTAMPTZ`, `revoked_at TIMESTAMPTZ`, `source_kind VARCHAR(16)`, `source_message_id BIGINT`, `source_author_id BIGINT → users.id`, `source_created_at TIMESTAMPTZ`, `version BIGINT!`, `thread_root_id BIGINT → conversation_messages.id`, `is_silent BOOLEAN!`, `scheduled_at TIMESTAMPTZ`, `delivered BOOLEAN!`
task_chat_read_states | `task_id BIGINT! → tasks.id`, `user_id BIGINT! → users.id`, `last_read_message_id BIGINT!`, `last_read_at TIMESTAMPTZ!`
task_chat_mentions | `message_id BIGINT! → task_chat_messages.id`, `mentioned_user_id BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
task_chat_reactions | `message_id BIGINT! → task_chat_messages.id`, `user_id BIGINT! → users.id`, `emoji VARCHAR(16)!`, `created_at TIMESTAMPTZ!`
task_chat_dialog_pins | `task_id BIGINT! → tasks.id`, `user_id BIGINT! → users.id`, `pinned_at TIMESTAMPTZ!`
conversation_message_revisions | `id BIGSERIAL!`, `message_id BIGINT! → conversation_messages.id`, `previous_content TEXT!`, `edited_by BIGINT! → users.id`, `edited_at TIMESTAMPTZ!`
conversation_reactions | `message_id BIGINT! → conversation_messages.id`, `user_id BIGINT! → users.id`, `emoji VARCHAR(16)!`, `created_at TIMESTAMPTZ!`
conversation_mentions | `message_id BIGINT! → conversation_messages.id`, `mentioned_user_id BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
conversation_read_states | `conversation_id BIGINT! → conversations.id`, `user_id BIGINT! → users.id`, `last_read_message_id BIGINT!`, `last_read_at TIMESTAMPTZ!`
conversation_dialog_states | `conversation_id BIGINT! → conversations.id`, `user_id BIGINT! → users.id`, `pinned BOOLEAN!`, `muted BOOLEAN!`, `archived BOOLEAN!`, `updated_at TIMESTAMPTZ!`
task_chat_message_revisions | `id BIGSERIAL!`, `message_id BIGINT! → task_chat_messages.id`, `previous_content TEXT!`, `edited_by BIGINT! → users.id`, `edited_at TIMESTAMPTZ!`
chat_push_subscriptions | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `endpoint TEXT!`, `p256dh TEXT!`, `auth TEXT!`, `created_at TIMESTAMPTZ!`
conversation_event_log | `id BIGSERIAL!`, `conversation_id BIGINT! → conversations.id`, `category VARCHAR(16)!`, `message_id BIGINT → conversation_messages.id`, `actor_user_id BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
task_chat_event_log | `id BIGSERIAL!`, `task_id BIGINT! → tasks.id`, `category VARCHAR(16)!`, `message_id BIGINT → task_chat_messages.id`, `actor_user_id BIGINT! → users.id`, `is_pinned BOOLEAN`, `created_at TIMESTAMPTZ!`
task_chat_dialog_states | `task_id BIGINT! → tasks.id`, `user_id BIGINT! → users.id`, `muted BOOLEAN!`, `archived BOOLEAN!`, `updated_at TIMESTAMPTZ!`
conversation_pinned_messages | `id BIGSERIAL!`, `conversation_id BIGINT! → conversations.id`, `message_id BIGINT! → conversation_messages.id`, `pinned_by BIGINT! → users.id`, `pinned_at TIMESTAMPTZ!`
conversation_polls | `id BIGSERIAL!`, `conversation_id BIGINT! → conversations.id`, `message_id BIGINT! → conversation_messages.id`, `question VARCHAR(500)!`, `is_anonymous BOOLEAN!`, `is_multiple BOOLEAN!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `closed_at TIMESTAMPTZ`
conversation_poll_options | `id BIGSERIAL!`, `poll_id BIGINT! → conversation_polls.id`, `label VARCHAR(300)!`, `sort_order INT!`
conversation_poll_votes | `poll_id BIGINT! → conversation_polls.id`, `option_id BIGINT! → conversation_poll_options.id`, `user_id BIGINT! → users.id`, `created_at TIMESTAMPTZ!`

## crm

Источник | Цель или действие | PK | Миграции
---|---|---|---
counterparties | crm.counterparties | id | [V41](../../server/src/main/resources/db/migration/V41__task_dependencies_crm_and_planning.sql#L24)
counterparty_contacts | crm.counterparty_contacts | id | [V41](../../server/src/main/resources/db/migration/V41__task_dependencies_crm_and_planning.sql#L44)

Таблица | Состав исходной записи
---|---
counterparties | `id BIGSERIAL!`, `name VARCHAR(255)!`, `kind VARCHAR(32)!`, `inn VARCHAR(20)`, `kpp VARCHAR(20)`, `ogrn VARCHAR(20)`, `email VARCHAR(255)`, `phone VARCHAR(64)`, `address TEXT`, `notes TEXT`, `archived BOOLEAN!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `updated_at TIMESTAMPTZ!`, `version BIGINT!`
counterparty_contacts | `id BIGSERIAL!`, `counterparty_id BIGINT! → counterparties.id`, `full_name VARCHAR(255)!`, `position VARCHAR(128)`, `email VARCHAR(255)`, `phone VARCHAR(64)`, `is_primary BOOLEAN!`, `notes TEXT`

## dms

Источник | Цель или действие | PK | Миграции
---|---|---|---
document_files | dms.document_files + platform.blob | id | [V14](../../server/src/main/resources/db/migration/V14__dms_core.sql#L20)
documents | dms.documents | id | [V14](../../server/src/main/resources/db/migration/V14__dms_core.sql#L37) V14
document_versions | dms.document_versions | id | [V14](../../server/src/main/resources/db/migration/V14__dms_core.sql#L73)
document_links | dms.document_links | id | [V14](../../server/src/main/resources/db/migration/V14__dms_core.sql#L108) V44
document_version_history | dms.document_version_history | id | [V14](../../server/src/main/resources/db/migration/V14__dms_core.sql#L144)
document_download_log | dms.document_download_log | id | [V14](../../server/src/main/resources/db/migration/V14__dms_core.sql#L164)
document_templates | dms.document_templates | id | [V40](../../server/src/main/resources/db/migration/V40__production_materials_and_approvals.sql#L38)

Таблица | Состав исходной записи
---|---
document_files | `id BIGSERIAL!`, `storage_key VARCHAR(1000)!`, `file_name VARCHAR(500)!`, `mime_type VARCHAR(255)`, `size_bytes BIGINT`, `sha256 VARCHAR(64)`, `uploaded_by BIGINT! → users.id`, `uploaded_at TIMESTAMPTZ!`
documents | `id BIGSERIAL!`, `number VARCHAR(64)!`, `name VARCHAR(500)!`, `doc_type VARCHAR(64)!`, `description TEXT`, `author_id BIGINT → users.id`, `owner_id BIGINT! → users.id`, `status VARCHAR(32)!`, `confidentiality VARCHAR(32)!`, `retention_until DATE`, `current_version_id BIGINT`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `updated_at TIMESTAMPTZ!`, `version BIGINT!`, FOREIGN KEY (current_version_id, id) REFERENCES document_versions (id, document_id)
document_versions | `id BIGSERIAL!`, `document_id BIGINT! → documents.id`, `version_number INTEGER!`, `status VARCHAR(16)!`, `change_reason TEXT`, `file_id BIGINT → document_files.id`, `file_name VARCHAR(500)!`, `mime_type VARCHAR(255)`, `size_bytes BIGINT`, `sha256 VARCHAR(64)`, `approved_by BIGINT → users.id`, `approved_at TIMESTAMPTZ`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `version BIGINT!`
document_links | `id BIGSERIAL!`, `document_id BIGINT! → documents.id`, `project_id BIGINT → projects.id`, `task_id BIGINT → tasks.id`, `product_model_id BIGINT → product_models.id`, `bom_revision_id BIGINT → product_revisions.id`, `demand_id BIGINT → demands.id`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `nomenclature_id BIGINT → nomenclature.id`
document_version_history | `id BIGSERIAL!`, `version_id BIGINT! → document_versions.id`, `action VARCHAR(32)!`, `from_status VARCHAR(16)`, `to_status VARCHAR(16)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
document_download_log | `id BIGSERIAL!`, `version_id BIGINT! → document_versions.id`, `user_id BIGINT! → users.id`, `ip_address VARCHAR(64)`, `user_agent TEXT`, `downloaded_at TIMESTAMPTZ!`
document_templates | `id BIGSERIAL!`, `code VARCHAR(64)!`, `name VARCHAR(255)!`, `doc_type VARCHAR(64)!`, `confidentiality VARCHAR(32)!`, `description TEXT`, `active BOOLEAN!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`

## iam

Источник | Цель или действие | PK | Миграции
---|---|---|---
departments | iam.departments | id | [V1](../../server/src/main/resources/db/migration/V1__mvp_identity.sql#L1) V1
users | iam.users | id | [V1](../../server/src/main/resources/db/migration/V1__mvp_identity.sql#L13) V50
roles | iam.roles | id | [V1](../../server/src/main/resources/db/migration/V1__mvp_identity.sql#L33)
user_roles | iam.user_roles | user_id, role_id | [V1](../../server/src/main/resources/db/migration/V1__mvp_identity.sql#L41)
permissions | iam.permissions | id | [V1](../../server/src/main/resources/db/migration/V1__mvp_identity.sql#L48)
sessions | истечение при переходе | id | [V1](../../server/src/main/resources/db/migration/V1__mvp_identity.sql#L61)
login_attempts | iam.login_attempts | id | [V13](../../server/src/main/resources/db/migration/V13__login_throttle.sql#L1)

Таблица | Состав исходной записи
---|---
departments | `id BIGSERIAL!`, `code VARCHAR(64)!`, `name VARCHAR(255)!`, `parent_id BIGINT → departments.id`, `head_id BIGINT`, FOREIGN KEY (head_id) REFERENCES users (id)
users | `id BIGSERIAL!`, `login VARCHAR(64)!`, `password_hash VARCHAR(255)!`, `full_name VARCHAR(255)!`, `email VARCHAR(255)`, `department_id BIGINT → departments.id`, `active BOOLEAN!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT → users.id`, `version BIGINT!`, `presence_status VARCHAR(16)!`, `last_seen_at TIMESTAMPTZ`
roles | `id BIGSERIAL!`, `code VARCHAR(64)!`, `name VARCHAR(255)!`, `description TEXT`
user_roles | `user_id BIGINT! → users.id`, `role_id BIGINT! → roles.id`
permissions | `id BIGSERIAL!`, `role_id BIGINT! → roles.id`, `resource VARCHAR(64)!`, `action VARCHAR(64)!`, `scope VARCHAR(64)`, `created_at TIMESTAMPTZ!`
sessions | `id UUID!`, `user_id BIGINT! → users.id`, `data JSONB!`, `created_at TIMESTAMPTZ!`, `expires_at TIMESTAMPTZ!`
login_attempts | `id BIGSERIAL!`, `normalized_login VARCHAR(64)!`, `ip_address VARCHAR(64)!`, `attempted_at TIMESTAMPTZ!`

## planning

Источник | Цель или действие | PK | Миграции
---|---|---|---
projects | planning.projects | id | [V2](../../server/src/main/resources/db/migration/V2__mvp_project.sql#L1) V5
project_members | planning.project_members | project_id, user_id | [V2](../../server/src/main/resources/db/migration/V2__mvp_project.sql#L19)
tasks | planning.tasks | id | [V3](../../server/src/main/resources/db/migration/V3__mvp_task.sql#L1) V5 V42
task_participants | planning.task_participants | task_id, user_id, role | [V3](../../server/src/main/resources/db/migration/V3__mvp_task.sql#L30) V9
task_status_history | planning.task_status_history | id | [V3](../../server/src/main/resources/db/migration/V3__mvp_task.sql#L40)
task_work_types | planning.task_work_types | code | [V5](../../server/src/main/resources/db/migration/V5__mvp_project_task_requirements.sql#L51)
project_stages | planning.project_stages | id | [V29](../../server/src/main/resources/db/migration/V29__project_plan.sql#L18)
project_milestones | planning.project_milestones | id | [V29](../../server/src/main/resources/db/migration/V29__project_plan.sql#L61)
project_risks | planning.project_risks | id | [V29](../../server/src/main/resources/db/migration/V29__project_plan.sql#L91)
project_products | planning.project_products | id | [V32](../../server/src/main/resources/db/migration/V32__project_product_bom_links.sql#L9)
project_bom_revisions | planning.project_bom_revisions | id | [V32](../../server/src/main/resources/db/migration/V32__project_product_bom_links.sql#L24)
task_dependencies | planning.task_dependencies | id | [V41](../../server/src/main/resources/db/migration/V41__task_dependencies_crm_and_planning.sql#L2)
task_object_links | planning.task_object_links | id | [V42](../../server/src/main/resources/db/migration/V42__delegations_and_project_changes.sql#L18)
project_change_requests | planning.project_change_requests | id | [V42](../../server/src/main/resources/db/migration/V42__delegations_and_project_changes.sql#L32)
contract_schedules | planning.contract_schedules | project_id | [V51](../../server/src/main/resources/db/migration/V51__contract_schedules.sql#L2)
contract_points | planning.contract_points | project_id, position | [V51](../../server/src/main/resources/db/migration/V51__contract_schedules.sql#L14)
contract_history | planning.contract_history | id | [V51](../../server/src/main/resources/db/migration/V51__contract_schedules.sql#L24)
contract_reminders | planning.contract_reminders | milestone_id, planned_on, recipient_id, kind | [V51](../../server/src/main/resources/db/migration/V51__contract_schedules.sql#L37)

Таблица | Состав исходной записи
---|---
projects | `id BIGSERIAL!`, `number VARCHAR(64)!`, `name VARCHAR(255)!`, `description TEXT`, `status VARCHAR(32)!`, `owner_id BIGINT! → users.id`, `department_id BIGINT → departments.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `full_name VARCHAR(500)`, `project_type VARCHAR(32)`, `customer VARCHAR(255)`, `planned_start_at TIMESTAMPTZ`, `planned_end_at TIMESTAMPTZ`, `priority VARCHAR(16)!`, `opening_reason TEXT`, `opened_by BIGINT → users.id`, `opened_at TIMESTAMPTZ`
project_members | `project_id BIGINT! → projects.id`, `user_id BIGINT! → users.id`, `added_at TIMESTAMPTZ!`, `added_by BIGINT! → users.id`
tasks | `id BIGSERIAL!`, `number VARCHAR(64)!`, `area VARCHAR(32)!`, `status VARCHAR(32)!`, `type VARCHAR(64)!`, `title VARCHAR(500)!`, `description TEXT`, `initiator_id BIGINT! → users.id`, `assignee_id BIGINT → users.id`, `reviewer_id BIGINT → users.id`, `project_id BIGINT → projects.id`, `department_id BIGINT → departments.id`, `due_date TIMESTAMPTZ`, `result TEXT`, `closed_at TIMESTAMPTZ`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `priority VARCHAR(16)!`, `acceptance_criteria TEXT`, `planned_start_at TIMESTAMPTZ`, `blocked_reason TEXT`, `blocked_by BIGINT → users.id`, `blocked_at TIMESTAMPTZ`, `unblock_responsible_id BIGINT → users.id`, `idempotency_key VARCHAR(128)`, FOREIGN KEY (type) REFERENCES task_work_types (code)
task_participants | `task_id BIGINT! → tasks.id`, `user_id BIGINT! → users.id`, `role VARCHAR(32)!`
task_status_history | `id BIGSERIAL!`, `task_id BIGINT! → tasks.id`, `status VARCHAR(32)!`, `changed_by BIGINT! → users.id`, `reason TEXT`, `created_at TIMESTAMPTZ!`
task_work_types | `code VARCHAR(64)!`, `name VARCHAR(255)!`, `requires_review BOOLEAN!`, `active BOOLEAN!`, `created_at TIMESTAMPTZ!`
project_stages | `id BIGSERIAL!`, `project_id BIGINT! → projects.id`, `name VARCHAR(255)!`, `description TEXT`, `sequence INTEGER!`, `status VARCHAR(16)!`, `planned_start_at TIMESTAMPTZ`, `planned_end_at TIMESTAMPTZ`, `actual_start_at TIMESTAMPTZ`, `actual_end_at TIMESTAMPTZ`, `responsible_id BIGINT → users.id`, `completion_criteria TEXT`, `cancel_reason TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
project_milestones | `id BIGSERIAL!`, `project_id BIGINT! → projects.id`, `stage_id BIGINT → project_stages.id`, `name VARCHAR(255)!`, `description TEXT`, `planned_at TIMESTAMPTZ`, `actual_at TIMESTAMPTZ`, `status VARCHAR(16)!`, `responsible_id BIGINT → users.id`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
project_risks | `id BIGSERIAL!`, `project_id BIGINT! → projects.id`, `title VARCHAR(255)!`, `description TEXT`, `category VARCHAR(16)!`, `probability VARCHAR(16)!`, `impact VARCHAR(16)!`, `criticality VARCHAR(16)!`, `status VARCHAR(16)!`, `responsible_id BIGINT → users.id`, `response_plan TEXT`, `due_date DATE`, `stage_id BIGINT → project_stages.id`, `task_id BIGINT → tasks.id`, `outcome TEXT`, `closed_at TIMESTAMPTZ`, `closed_by BIGINT → users.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
project_products | `id BIGSERIAL!`, `project_id BIGINT! → projects.id`, `product_model_id BIGINT! → product_models.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
project_bom_revisions | `id BIGSERIAL!`, `project_product_id BIGINT! → project_products.id`, `bom_revision_id BIGINT! → product_revisions.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
task_dependencies | `id BIGSERIAL!`, `predecessor_task_id BIGINT! → tasks.id`, `successor_task_id BIGINT! → tasks.id`, `dependency_type VARCHAR(32)!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
task_object_links | `id BIGSERIAL!`, `task_id BIGINT! → tasks.id`, `object_type VARCHAR(32)!`, `object_id BIGINT!`, `note TEXT`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
project_change_requests | `id BIGSERIAL!`, `project_id BIGINT! → projects.id`, `title VARCHAR(255)!`, `reason TEXT!`, `new_end_date DATE`, `status VARCHAR(32)!`, `requested_by BIGINT! → users.id`, `decided_by BIGINT → users.id`, `created_at TIMESTAMPTZ!`
contract_schedules | `project_id BIGINT! → projects.id`, `number VARCHAR(100)!`, `lead_id BIGINT! → users.id`, `signed_on DATE!`, `due_on DATE!`, `warning_days INTEGER!`, `automatic BOOLEAN!`, `comment TEXT!`, `version BIGINT!`
contract_points | `project_id BIGINT! → contract_schedules.project_id`, `position INTEGER!`, `milestone_id BIGINT! → project_milestones.id`, `percentage INTEGER!`, `confirmed_by BIGINT → users.id`, `automatic BOOLEAN!`
contract_history | `id BIGINT!`, `project_id BIGINT! → contract_schedules.project_id`, `position INTEGER`, `action VARCHAR(32)!`, `actor_id BIGINT → users.id`, `happened_at TIMESTAMPTZ!`, `previous_date DATE`, `new_date DATE`, `note TEXT!`
contract_reminders | `milestone_id BIGINT! → contract_points.milestone_id`, `planned_on DATE!`, `recipient_id BIGINT! → users.id`, `kind VARCHAR(32)!`

## platform

Источник | Цель или действие | PK | Миграции
---|---|---|---
audit_log | platform.audit_log | id | [V1](../../server/src/main/resources/db/migration/V1__mvp_identity.sql#L73)
notifications | platform.notifications | id | [V4](../../server/src/main/resources/db/migration/V4__mvp_chat_notify.sql#L13)
attachments | platform.attachments + platform.blob | id | [V4](../../server/src/main/resources/db/migration/V4__mvp_chat_notify.sql#L28) V6
assistant_conversations | platform.assistant_conversations | id | [V45](../../server/src/main/resources/db/migration/V45__assistant_conversations.sql#L1)
assistant_messages | platform.assistant_messages | id | [V45](../../server/src/main/resources/db/migration/V45__assistant_conversations.sql#L12)

Таблица | Состав исходной записи
---|---
audit_log | `id BIGSERIAL!`, `user_id BIGINT → users.id`, `action VARCHAR(64)!`, `entity_type VARCHAR(64)!`, `entity_id BIGINT!`, `payload JSONB`, `created_at TIMESTAMPTZ!`
notifications | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `type VARCHAR(64)!`, `entity_type VARCHAR(64)!`, `entity_id BIGINT!`, `title VARCHAR(500)!`, `is_read BOOLEAN!`, `created_at TIMESTAMPTZ!`
attachments | `id BIGSERIAL!`, `entity_type VARCHAR(64)!`, `entity_id BIGINT!`, `file_name VARCHAR(500)!`, `storage_path VARCHAR(1000)!`, `size_bytes BIGINT`, `uploaded_by BIGINT! → users.id`, `uploaded_at TIMESTAMPTZ!`, `mime_type VARCHAR(255)`, `sha256 VARCHAR(64)`
assistant_conversations | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `title TEXT!`, `created_at TIMESTAMPTZ!`, `updated_at TIMESTAMPTZ!`
assistant_messages | `id BIGSERIAL!`, `conversation_id BIGINT! → assistant_conversations.id`, `role TEXT!`, `content TEXT!`, `tool_used TEXT`, `attachments_json TEXT`, `draft_json TEXT`, `created_at TIMESTAMPTZ!`

## procurement

Источник | Цель или действие | PK | Миграции
---|---|---|---
demands | procurement.demands | id | [V10](../../server/src/main/resources/db/migration/V10__bom_demand.sql#L114) V16 V17
demand_procurements | procurement.demand_procurements | id | [V10](../../server/src/main/resources/db/migration/V10__bom_demand.sql#L154)
demand_lines | procurement.demand_lines | id | [V10](../../server/src/main/resources/db/migration/V10__bom_demand.sql#L173) V48
demand_history | procurement.demand_history | id | [V10](../../server/src/main/resources/db/migration/V10__bom_demand.sql#L200)
demand_line_history | procurement.demand_line_history | id | [V10](../../server/src/main/resources/db/migration/V10__bom_demand.sql#L217) V49
suppliers | procurement.suppliers | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L31)
supplier_contacts | procurement.supplier_contacts | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L76)
supplier_addresses | procurement.supplier_addresses | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L95)
supplier_categories | procurement.supplier_categories | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L112)
supplier_category_links | procurement.supplier_category_links | supplier_id, category_id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L122)
supplier_documents | procurement.supplier_documents | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L133)
supplier_offers | procurement.supplier_offers | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L157) V47 V48
supplier_offer_lines | procurement.supplier_offer_lines | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L208)
supplier_offer_history | procurement.supplier_offer_history | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L246)
supplier_idempotency_keys | procurement.supplier_idempotency_keys | id | [V25](../../server/src/main/resources/db/migration/V25__suppliers_offers.sql#L261)
purchase_orders | procurement.purchase_orders | id | [V26](../../server/src/main/resources/db/migration/V26__purchase_orders.sql#L22) V47
purchase_order_lines | procurement.purchase_order_lines | id | [V26](../../server/src/main/resources/db/migration/V26__purchase_orders.sql#L70)
purchase_order_demands | procurement.purchase_order_demands | purchase_order_id, demand_id | [V26](../../server/src/main/resources/db/migration/V26__purchase_orders.sql#L100)
purchase_order_history | procurement.purchase_order_history | id | [V26](../../server/src/main/resources/db/migration/V26__purchase_orders.sql#L112)
purchase_deliveries | procurement.purchase_deliveries | id | [V26](../../server/src/main/resources/db/migration/V26__purchase_orders.sql#L129)
purchase_delivery_lines | procurement.purchase_delivery_lines | id | [V26](../../server/src/main/resources/db/migration/V26__purchase_orders.sql#L151)
purchase_idempotency_keys | procurement.purchase_idempotency_keys | id | [V26](../../server/src/main/resources/db/migration/V26__purchase_orders.sql#L189)
supplier_claims | procurement.supplier_claims | id | [V39](../../server/src/main/resources/db/migration/V39__supplier_claims.sql#L3)
supplier_invoices | procurement.supplier_invoices | id | [V43](../../server/src/main/resources/db/migration/V43__supplier_invoices.sql#L9)
supplier_invoice_lines | procurement.supplier_invoice_lines | id | [V43](../../server/src/main/resources/db/migration/V43__supplier_invoices.sql#L60)
supplier_invoice_history | procurement.supplier_invoice_history | id | [V43](../../server/src/main/resources/db/migration/V43__supplier_invoices.sql#L83)

Таблица | Состав исходной записи
---|---
demands | `id BIGSERIAL!`, `number VARCHAR(64)!`, `source_type VARCHAR(16)!`, `project_id BIGINT → projects.id`, `stockpile_note TEXT`, `initiator_id BIGINT! → users.id`, `required_date DATE`, `priority VARCHAR(16)!`, `status VARCHAR(32)!`, `approved_by BIGINT → users.id`, `approved_at TIMESTAMPTZ`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `source_bom_revision_id BIGINT → product_revisions.id`, `bom_release_quantity NUMERIC(19,4)`, `bom_revision_version BIGINT`, `idempotency_key VARCHAR(64)`, `idempotency_request_hash VARCHAR(64)`
demand_procurements | `id BIGSERIAL!`, `demand_id BIGINT! → demands.id`, `procurement_ref VARCHAR(255)!`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
demand_lines | `id BIGSERIAL!`, `demand_id BIGINT! → demands.id`, `line_no INTEGER!`, `nomenclature_id BIGINT! → nomenclature.id`, `quantity NUMERIC(19, 4)!`, `unit VARCHAR(32)!`, `covered_quantity NUMERIC(19, 4)!`, `deficit_quantity NUMERIC(19, 4)`, `source_bom_revision_id BIGINT → product_revisions.id`, `status VARCHAR(32)!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `stock_reserved_quantity NUMERIC(19, 4)!`
demand_history | `id BIGSERIAL!`, `demand_id BIGINT! → demands.id`, `action VARCHAR(32)!`, `from_status VARCHAR(32)`, `to_status VARCHAR(32)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
demand_line_history | `id BIGSERIAL!`, `demand_line_id BIGINT! → demand_lines.id`, `action VARCHAR(32)!`, `quantity_before NUMERIC(19, 4)`, `quantity_after NUMERIC(19, 4)`, `from_status VARCHAR(32)`, `to_status VARCHAR(32)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
suppliers | `id BIGSERIAL!`, `number VARCHAR(64)!`, `name VARCHAR(500)!`, `full_name VARCHAR(1000)`, `kind VARCHAR(32)!`, `inn VARCHAR(12)`, `kpp VARCHAR(9)`, `ogrn VARCHAR(15)`, `okpo VARCHAR(10)`, `country VARCHAR(64)`, `legal_address VARCHAR(1000)`, `site VARCHAR(255)`, `email VARCHAR(255)`, `phone VARCHAR(64)`, `responsible_id BIGINT → users.id`, `verification_status VARCHAR(32)!`, `verification_note TEXT`, `verified_by BIGINT → users.id`, `verified_at TIMESTAMPTZ`, `note TEXT`, `archived BOOLEAN!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `updated_at TIMESTAMPTZ`, `updated_by BIGINT → users.id`, `version BIGINT!`
supplier_contacts | `id BIGSERIAL!`, `supplier_id BIGINT! → suppliers.id`, `full_name VARCHAR(255)!`, `position VARCHAR(255)`, `email VARCHAR(255)`, `phone VARCHAR(64)`, `messenger VARCHAR(255)`, `is_primary BOOLEAN!`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
supplier_addresses | `id BIGSERIAL!`, `supplier_id BIGINT! → suppliers.id`, `kind VARCHAR(32)!`, `address VARCHAR(1000)!`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
supplier_categories | `id BIGSERIAL!`, `code VARCHAR(64)!`, `name VARCHAR(255)!`, `description TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
supplier_category_links | `supplier_id BIGINT! → suppliers.id`, `category_id BIGINT! → supplier_categories.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
supplier_documents | `id BIGSERIAL!`, `supplier_id BIGINT! → suppliers.id`, `kind VARCHAR(32)!`, `title VARCHAR(500)!`, `document_no VARCHAR(128)`, `valid_from DATE`, `valid_to DATE`, `attachment_id BIGINT → attachments.id`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
supplier_offers | `id BIGSERIAL!`, `number VARCHAR(64)!`, `demand_id BIGINT! → demands.id`, `supplier_id BIGINT! → suppliers.id`, `status VARCHAR(32)!`, `currency VARCHAR(3)!`, `compliance VARCHAR(32)!`, `compliance_note TEXT`, `documents_complete BOOLEAN!`, `delivery_days INTEGER`, `delivery_terms VARCHAR(500)`, `delivery_cost NUMERIC(19, 4)`, `payment_terms VARCHAR(500)`, `warranty_months INTEGER`, `valid_until DATE!`, `supplier_contact_name VARCHAR(255)`, `supplier_contact_channel VARCHAR(255)`, `note TEXT`, `requested_by BIGINT! → users.id`, `requested_at TIMESTAMPTZ!`, `selected_by BIGINT → users.id`, `selected_at TIMESTAMPTZ`, `selection_reason TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `updated_at TIMESTAMPTZ`, `updated_by BIGINT → users.id`, `version BIGINT!`, `invoice_document_id BIGINT → documents.id`, `invoice_number VARCHAR(64)`, `invoice_date DATE`, `revision_note TEXT`
supplier_offer_lines | `id BIGSERIAL!`, `offer_id BIGINT! → supplier_offers.id`, `line_no INTEGER!`, `demand_line_id BIGINT! → demand_lines.id`, `nomenclature_id BIGINT! → nomenclature.id`, `quantity NUMERIC(19, 4)!`, `unit VARCHAR(32)!`, `unit_price NUMERIC(19, 4)!`, `vat_rate NUMERIC(5, 2)!`, `line_total NUMERIC(19, 4)`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
supplier_offer_history | `id BIGSERIAL!`, `offer_id BIGINT! → supplier_offers.id`, `action VARCHAR(32)!`, `from_status VARCHAR(32)`, `to_status VARCHAR(32)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `changed_at TIMESTAMPTZ!`
supplier_idempotency_keys | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `operation VARCHAR(64)!`, `idempotency_key VARCHAR(128)!`, `request_hash VARCHAR(64)!`, `entity_type VARCHAR(32)!`, `entity_id BIGINT!`, `response_status INTEGER!`, `response_body TEXT!`, `created_at TIMESTAMPTZ!`
purchase_orders | `id BIGSERIAL!`, `number VARCHAR(64)!`, `supplier_id BIGINT! → suppliers.id`, `offer_id BIGINT! → supplier_offers.id`, `status VARCHAR(32)!`, `currency VARCHAR(3)!`, `delivery_address VARCHAR(1000)`, `payment_terms VARCHAR(500)`, `contract_no VARCHAR(128)`, `invoice_no VARCHAR(128)`, `note TEXT`, `responsible_id BIGINT! → users.id`, `ordered_at TIMESTAMPTZ`, `expected_at DATE`, `approved_by BIGINT → users.id`, `approved_at TIMESTAMPTZ`, `approval_note TEXT`, `reapproval_required BOOLEAN!`, `reapproval_reason TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `updated_at TIMESTAMPTZ`, `updated_by BIGINT → users.id`, `version BIGINT!`, `paid_at TIMESTAMPTZ`, `paid_by BIGINT → users.id`
purchase_order_lines | `id BIGSERIAL!`, `order_id BIGINT! → purchase_orders.id`, `line_no INTEGER!`, `nomenclature_id BIGINT! → nomenclature.id`, `quantity NUMERIC(19, 4)!`, `unit VARCHAR(32)!`, `unit_price NUMERIC(19, 4)!`, `vat_rate NUMERIC(5, 2)!`, `line_total NUMERIC(19, 4)`, `delivered_quantity NUMERIC(19, 4)!`, `offer_line_id BIGINT → supplier_offer_lines.id`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
purchase_order_demands | `purchase_order_id BIGINT! → purchase_orders.id`, `demand_id BIGINT! → demands.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
purchase_order_history | `id BIGSERIAL!`, `order_id BIGINT! → purchase_orders.id`, `action VARCHAR(32)!`, `from_status VARCHAR(32)`, `to_status VARCHAR(32)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `changed_at TIMESTAMPTZ!`
purchase_deliveries | `id BIGSERIAL!`, `number VARCHAR(64)!`, `order_id BIGINT! → purchase_orders.id`, `status VARCHAR(32)!`, `delivered_at DATE!`, `delivery_note VARCHAR(255)`, `source_document VARCHAR(255)`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `updated_at TIMESTAMPTZ`, `updated_by BIGINT → users.id`, `version BIGINT!`
purchase_delivery_lines | `id BIGSERIAL!`, `delivery_id BIGINT! → purchase_deliveries.id`, `order_line_id BIGINT! → purchase_order_lines.id`, `quantity NUMERIC(19, 4)!`, `note TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
purchase_idempotency_keys | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `operation VARCHAR(64)!`, `idempotency_key VARCHAR(128)!`, `request_hash VARCHAR(64)!`, `entity_type VARCHAR(32)!`, `entity_id BIGINT!`, `response_status INTEGER!`, `response_body TEXT!`, `created_at TIMESTAMPTZ!`
supplier_claims | `id BIGSERIAL!`, `number VARCHAR(32)!`, `supplier_id BIGINT! → suppliers.id`, `purchase_order_id BIGINT → purchase_orders.id`, `purchase_delivery_id BIGINT → purchase_deliveries.id`, `receipt_id BIGINT → receipts.id`, `claim_type VARCHAR(32)!`, `status VARCHAR(32)!`, `description TEXT!`, `claim_amount NUMERIC(19, 4)!`, `currency VARCHAR(8)!`, `resolution TEXT`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `resolved_by BIGINT → users.id`, `resolved_at TIMESTAMPTZ`, `version BIGINT!`
supplier_invoices | `id BIGSERIAL!`, `number VARCHAR(64)!`, `invoice_date DATE!`, `supplier_id BIGINT! → suppliers.id`, `purchase_order_id BIGINT → purchase_orders.id`, `document_id BIGINT! → documents.id`, `supplier_inn VARCHAR(12)`, `supplier_kpp VARCHAR(9)`, `currency CHAR(3)!`, `prices_include_vat BOOLEAN!`, `net_total NUMERIC(19, 2)!`, `vat_total NUMERIC(19, 2)!`, `gross_total NUMERIC(19, 2)!`, `valid_until DATE`, `payment_terms TEXT`, `prepayment_pct NUMERIC(5, 2)`, `lead_time_days INTEGER`, `lead_time_kind VARCHAR(16)`, `delivery_terms TEXT`, `payment_purpose TEXT`, `supplier_manager TEXT`, `note TEXT`, `status VARCHAR(32)!`, `accepted_discrepancy_reason TEXT`, `checked_by BIGINT → users.id`, `checked_at TIMESTAMPTZ`, `cancel_reason TEXT`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `updated_by BIGINT → users.id`, `updated_at TIMESTAMPTZ!`, `version BIGINT!`
supplier_invoice_lines | `id BIGSERIAL!`, `invoice_id BIGINT! → supplier_invoices.id`, `line_no INTEGER!`, `supplier_item_code VARCHAR(128)`, `supplier_item_name VARCHAR(500)!`, `nomenclature_id BIGINT → nomenclature.id`, `purchase_order_line_id BIGINT → purchase_order_lines.id`, `quantity NUMERIC(19, 4)!`, `unit VARCHAR(32)!`, `unit_price NUMERIC(19, 4)!`, `vat_rate NUMERIC(5, 2)`, `vat_amount NUMERIC(19, 2)!`, `line_total NUMERIC(19, 2)!`
supplier_invoice_history | `id BIGSERIAL!`, `invoice_id BIGINT! → supplier_invoices.id`, `action VARCHAR(32)!`, `from_status VARCHAR(32)`, `to_status VARCHAR(32)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `changed_at TIMESTAMPTZ!`

## production

Источник | Цель или действие | PK | Миграции
---|---|---|---
product_models | production.product_models | id | [V10](../../server/src/main/resources/db/migration/V10__bom_demand.sql#L21)
product_revisions | production.product_revisions | id | [V10](../../server/src/main/resources/db/migration/V10__bom_demand.sql#L46)
bom_lines | production.bom_lines | id | [V10](../../server/src/main/resources/db/migration/V10__bom_demand.sql#L76)
production_orders | production.production_orders | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L18)
production_order_stages | production.production_order_stages | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L58)
production_stage_assignees | production.production_stage_assignees | stage_id, user_id, role | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L92)
product_instances | production.product_instances | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L106)
instance_components | production.instance_components | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L133)
instance_documents | production.instance_documents | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L157)
instance_software | production.instance_software | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L175)
instance_tests | production.instance_tests | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L198) V21
instance_remarks | production.instance_remarks | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L222)
instance_remark_history | production.instance_remark_history | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L249)
nonconformities | production.nonconformities | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L268)
nonconformity_history | production.nonconformity_history | id | [V20](../../server/src/main/resources/db/migration/V20__production_core.sql#L306)
production_order_materials | production.production_order_materials | id | [V40](../../server/src/main/resources/db/migration/V40__production_materials_and_approvals.sql#L4)
engineering_change_impacts | production.engineering_change_impacts | id | [V40](../../server/src/main/resources/db/migration/V40__production_materials_and_approvals.sql#L21)

Таблица | Состав исходной записи
---|---
product_models | `id BIGSERIAL!`, `code VARCHAR(64)!`, `name VARCHAR(500)!`, `description TEXT`, `development_status VARCHAR(32)!`, `designer_id BIGINT → users.id`, `technologist_id BIGINT → users.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
product_revisions | `id BIGSERIAL!`, `product_model_id BIGINT! → product_models.id`, `revision_number VARCHAR(64)!`, `status VARCHAR(16)!`, `change_reason TEXT`, `approved_by BIGINT → users.id`, `approved_at TIMESTAMPTZ`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
bom_lines | `id BIGSERIAL!`, `revision_id BIGINT! → product_revisions.id`, `parent_line_id BIGINT → bom_lines.id`, `parent_nomenclature_id BIGINT! → nomenclature.id`, `child_nomenclature_id BIGINT! → nomenclature.id`, `quantity NUMERIC(19, 4)!`, `unit VARCHAR(32)!`, `position VARCHAR(64)`, `level INTEGER!`, `mandatory BOOLEAN!`, `substitute_of_line_id BIGINT → bom_lines.id`, `consumption_rate NUMERIC(19, 4)`, `loss_pct NUMERIC(9, 4)!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
production_orders | `id BIGSERIAL!`, `number VARCHAR(64)!`, `project_id BIGINT! → projects.id`, `product_model_id BIGINT! → product_models.id`, `bom_revision_id BIGINT! → product_revisions.id`, `status VARCHAR(32)!`, `planned_quantity INTEGER!`, `actual_quantity INTEGER!`, `planned_start_at TIMESTAMPTZ`, `planned_end_at TIMESTAMPTZ`, `actual_start_at TIMESTAMPTZ`, `actual_end_at TIMESTAMPTZ`, `responsible_id BIGINT! → users.id`, `department_id BIGINT → departments.id`, `priority VARCHAR(16)!`, `version BIGINT!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `updated_at TIMESTAMPTZ!`
production_order_stages | `id BIGSERIAL!`, `order_id BIGINT! → production_orders.id`, `stage_type VARCHAR(32)!`, `name VARCHAR(255)!`, `sequence INTEGER!`, `status VARCHAR(32)!`, `planned_start_at TIMESTAMPTZ`, `planned_end_at TIMESTAMPTZ`, `actual_start_at TIMESTAMPTZ`, `actual_end_at TIMESTAMPTZ`, `responsible_id BIGINT → users.id`, `required_materials_ok BOOLEAN!`, `required_documents_ok BOOLEAN!`, `skip_reason TEXT`, `notes TEXT`, `version BIGINT!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
production_stage_assignees | `stage_id BIGINT! → production_order_stages.id`, `user_id BIGINT! → users.id`, `role VARCHAR(16)!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
product_instances | `id BIGSERIAL!`, `order_id BIGINT! → production_orders.id`, `project_id BIGINT! → projects.id`, `product_model_id BIGINT! → product_models.id`, `bom_revision_id BIGINT! → product_revisions.id`, `serial_number VARCHAR(128)!`, `status VARCHAR(32)!`, `manufactured_at TIMESTAMPTZ!`, `accepted_at TIMESTAMPTZ`, `shipped_at TIMESTAMPTZ`, `version BIGINT!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
instance_components | `id BIGSERIAL!`, `instance_id BIGINT! → product_instances.id`, `nomenclature_id BIGINT! → nomenclature.id`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `quantity NUMERIC(19, 4)!`, `source_bom_line_id BIGINT → bom_lines.id`, `substitute_reason TEXT`, `installed_by BIGINT! → users.id`, `installed_at TIMESTAMPTZ!`
instance_documents | `id BIGSERIAL!`, `instance_id BIGINT! → product_instances.id`, `document_version_id BIGINT! → document_versions.id`, `doc_kind VARCHAR(32)!`, `version BIGINT!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
instance_software | `id BIGSERIAL!`, `instance_id BIGINT! → product_instances.id`, `name VARCHAR(255)!`, `version VARCHAR(64)!`, `build VARCHAR(64)`, `installed_by BIGINT! → users.id`, `installed_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
instance_tests | `id BIGSERIAL!`, `instance_id BIGINT! → product_instances.id`, `order_id BIGINT → production_orders.id`, `protocol_document_version_id BIGINT → document_versions.id`, `performed_by BIGINT! → users.id`, `performed_at TIMESTAMPTZ!`, `result VARCHAR(16)!`, `notes TEXT`, `supersedes_test_id BIGINT → instance_tests.id`, `version BIGINT!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `technical_decision VARCHAR(16)!`, `technical_decision_by BIGINT → users.id`, `technical_decision_at TIMESTAMPTZ`
instance_remarks | `id BIGSERIAL!`, `instance_id BIGINT! → product_instances.id`, `test_id BIGINT → instance_tests.id`, `description TEXT!`, `severity VARCHAR(16)!`, `blocks_shipment BOOLEAN!`, `allowed_by BIGINT → users.id`, `allowed_at TIMESTAMPTZ`, `allowance_document_version_id BIGINT → document_versions.id`, `customer_consent_document_version_id BIGINT → document_versions.id`, `corrective_task_id BIGINT → tasks.id`, `status VARCHAR(32)!`, `version BIGINT!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
instance_remark_history | `id BIGSERIAL!`, `remark_id BIGINT! → instance_remarks.id`, `action VARCHAR(32)!`, `from_status VARCHAR(32)`, `to_status VARCHAR(32)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
nonconformities | `id BIGSERIAL!`, `number VARCHAR(64)!`, `category VARCHAR(64)!`, `description TEXT!`, `detected_at TIMESTAMPTZ!`, `author_id BIGINT! → users.id`, `detected_by_id BIGINT → users.id`, `severity VARCHAR(16)!`, `object_type VARCHAR(32)!`, `object_id BIGINT!`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `photos JSONB`, `temporary_measures TEXT`, `responsible_id BIGINT → users.id`, `status VARCHAR(32)!`, `corrective_task_id BIGINT → tasks.id`, `version BIGINT!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
nonconformity_history | `id BIGSERIAL!`, `nonconformity_id BIGINT! → nonconformities.id`, `action VARCHAR(32)!`, `from_status VARCHAR(32)`, `to_status VARCHAR(32)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
production_order_materials | `id BIGSERIAL!`, `production_order_id BIGINT! → production_orders.id`, `nomenclature_id BIGINT! → nomenclature.id`, `planned_qty NUMERIC(19, 4)!`, `allocated_qty NUMERIC(19, 4)!`, `consumed_qty NUMERIC(19, 4)!`, `unit VARCHAR(32)!`, `warehouse_id BIGINT → warehouses.id`, `reservation_id BIGINT → reservations.id`, `issue_order_id BIGINT → issue_orders.id`, `updated_at TIMESTAMPTZ!`, `version BIGINT!`
engineering_change_impacts | `id BIGSERIAL!`, `production_order_id BIGINT! → production_orders.id`, `old_bom_revision_id BIGINT! → product_revisions.id`, `new_bom_revision_id BIGINT! → product_revisions.id`, `impact_summary TEXT!`, `material_decision VARCHAR(32)!`, `decision_comment TEXT`, `status VARCHAR(32)!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`, `approved_by BIGINT → users.id`, `approved_at TIMESTAMPTZ`, `version BIGINT!`

## wms

Источник | Цель или действие | PK | Миграции
---|---|---|---
warehouses | wms.warehouses | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L13)
storage_locations | wms.storage_locations | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L30) V42
lots | wms.lots | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L94)
serial_items | wms.serial_items | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L112) V46
stock_balance | wms.position + wms.balance | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L128)
stock_movement | wms.posting + wms.leg | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L161)
reservations | wms.reservations + wms.allocation | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L206)
reservation_history | wms.reservation_history | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L249)
receipts | wms.receipts | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L272) V27 V43
receipt_lines | wms.receipt_lines | id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L304) V27 V48
receipt_line_serials | wms.receipt_line_serials | receipt_line_id, serial_id | [V8](../../server/src/main/resources/db/migration/V8__wms_core.sql#L323)
transfers | wms.transfers | id | [V15](../../server/src/main/resources/db/migration/V15__wms_transfers.sql#L16) V22 V38
transfer_events | wms.transfer_events | id | [V15](../../server/src/main/resources/db/migration/V15__wms_transfers.sql#L88)
wms_idempotency_keys | wms.wms_idempotency_keys | id | [V15](../../server/src/main/resources/db/migration/V15__wms_transfers.sql#L110)
issue_orders | wms.issue_orders | id | [V19](../../server/src/main/resources/db/migration/V19__wms_issue_return.sql#L14)
issue_lines | wms.issue_lines | id | [V19](../../server/src/main/resources/db/migration/V19__wms_issue_return.sql#L68)
issue_picks | wms.issue_picks | id | [V19](../../server/src/main/resources/db/migration/V19__wms_issue_return.sql#L86)
return_orders | wms.return_orders | id | [V19](../../server/src/main/resources/db/migration/V19__wms_issue_return.sql#L101)
return_lines | wms.return_lines | id | [V19](../../server/src/main/resources/db/migration/V19__wms_issue_return.sql#L131)
wms_issue_idempotency_keys | wms.wms_issue_idempotency_keys | id | [V19](../../server/src/main/resources/db/migration/V19__wms_issue_return.sql#L158)
write_off_orders | wms.write_off_orders | id | [V23](../../server/src/main/resources/db/migration/V23__wms_write_off.sql#L12)
write_off_lines | wms.write_off_lines | id | [V23](../../server/src/main/resources/db/migration/V23__wms_write_off.sql#L72)
wms_write_off_limits | wms.wms_write_off_limits | id | [V23](../../server/src/main/resources/db/migration/V23__wms_write_off.sql#L91)
wms_settings | wms.wms_settings | key | [V23](../../server/src/main/resources/db/migration/V23__wms_write_off.sql#L100)
wms_write_off_idempotency_keys | wms.wms_write_off_idempotency_keys | id | [V23](../../server/src/main/resources/db/migration/V23__wms_write_off.sql#L153)
inventory_orders | wms.inventory_orders | id | [V24](../../server/src/main/resources/db/migration/V24__wms_inventory.sql#L14) V46
inventory_snapshot | wms.inventory_snapshot | id | [V24](../../server/src/main/resources/db/migration/V24__wms_inventory.sql#L76)
inventory_counts | wms.inventory_counts | id | [V24](../../server/src/main/resources/db/migration/V24__wms_inventory.sql#L95)
inventory_discrepancies | wms.inventory_discrepancies | id | [V24](../../server/src/main/resources/db/migration/V24__wms_inventory.sql#L113)
wms_inventory_idempotency_keys | wms.wms_inventory_idempotency_keys | id | [V24](../../server/src/main/resources/db/migration/V24__wms_inventory.sql#L193)
receipt_links | wms.receipt_links | id | [V27](../../server/src/main/resources/db/migration/V27__wms_receipt_basis.sql#L111)
wms_receipt_qc | wms.wms_receipt_qc | id | [V38](../../server/src/main/resources/db/migration/V38__wms_qc_and_transfers.sql#L3)
wms_receipt_qc_lines | wms.wms_receipt_qc_lines | id | [V38](../../server/src/main/resources/db/migration/V38__wms_qc_and_transfers.sql#L16)

Таблица | Состав исходной записи
---|---
warehouses | `id BIGSERIAL!`, `code VARCHAR(64)!`, `name VARCHAR(255)!`, `address VARCHAR(500)`, `active BOOLEAN!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
storage_locations | `id BIGSERIAL!`, `warehouse_id BIGINT! → warehouses.id`, `parent_id BIGINT → storage_locations.id`, `code VARCHAR(64)!`, `name VARCHAR(255)!`, `kind VARCHAR(16)!`, `purpose VARCHAR(16)!`, `capacity NUMERIC(19, 4)`, `active BOOLEAN!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `max_capacity NUMERIC(19, 4)`, `allowed_type VARCHAR(32)`
lots | `id BIGSERIAL!`, `nomenclature_id BIGINT! → nomenclature.id`, `lot_number VARCHAR(128)!`, `manufacture_date DATE`, `expiry_date DATE`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`
serial_items | `id BIGSERIAL!`, `nomenclature_id BIGINT! → nomenclature.id`, `lot_id BIGINT → lots.id`, `serial_number VARCHAR(128)!`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `calibration_date DATE`, `calibration_expiry_date DATE`
stock_balance | `id BIGSERIAL!`, `warehouse_id BIGINT!`, `location_id BIGINT!`, `nomenclature_id BIGINT! → nomenclature.id`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `physical_qty NUMERIC(19, 4)!`, `reserved_qty NUMERIC(19, 4)!`, `available_qty NUMERIC(19, 4)`, `updated_at TIMESTAMPTZ!`, `version BIGINT!`, FOREIGN KEY (location_id, warehouse_id) REFERENCES storage_locations (id, warehouse_id)
stock_movement | `id BIGSERIAL!`, `movement_type VARCHAR(32)!`, `nomenclature_id BIGINT! → nomenclature.id`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `from_location_id BIGINT → storage_locations.id`, `to_location_id BIGINT → storage_locations.id`, `quantity NUMERIC(19, 4)!`, `document_type VARCHAR(64)!`, `document_id BIGINT!`, `note TEXT`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
reservations | `id BIGSERIAL!`, `number VARCHAR(64)!`, `reason_type VARCHAR(32)!`, `project_id BIGINT → projects.id`, `task_id BIGINT → tasks.id`, `reason_note TEXT`, `nomenclature_id BIGINT! → nomenclature.id`, `warehouse_id BIGINT!`, `location_id BIGINT`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `quantity NUMERIC(19, 4)!`, `issued_quantity NUMERIC(19, 4)!`, `status VARCHAR(32)!`, `owner_id BIGINT! → users.id`, `expires_at TIMESTAMPTZ`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, FOREIGN KEY (location_id, warehouse_id) REFERENCES storage_locations (id, warehouse_id)
reservation_history | `id BIGSERIAL!`, `reservation_id BIGINT! → reservations.id`, `action VARCHAR(32)!`, `from_status VARCHAR(32)`, `to_status VARCHAR(32)`, `quantity_before NUMERIC(19, 4)`, `quantity_after NUMERIC(19, 4)`, `reason TEXT`, `changed_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
receipts | `id BIGSERIAL!`, `number VARCHAR(64)!`, `source_type VARCHAR(32)!`, `source_ref VARCHAR(255)`, `warehouse_id BIGINT! → warehouses.id`, `status VARCHAR(32)!`, `expected_at TIMESTAMPTZ`, `note TEXT`, `posted_at TIMESTAMPTZ`, `posted_by BIGINT → users.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `source_document_no VARCHAR(255)`, `source_document_date DATE`, `purchase_order_id BIGINT → purchase_orders.id`, `purchase_delivery_id BIGINT → purchase_deliveries.id`, `supplier_invoice_id BIGINT → supplier_invoices.id`
receipt_lines | `id BIGSERIAL!`, `receipt_id BIGINT! → receipts.id`, `line_no INTEGER!`, `nomenclature_id BIGINT! → nomenclature.id`, `expected_quantity NUMERIC(19, 4)!`, `received_quantity NUMERIC(19, 4)!`, `lot_id BIGINT → lots.id`, `location_id BIGINT → storage_locations.id`, `note TEXT`, `discrepancy_quantity NUMERIC(19, 4)`, `discrepancy_kind VARCHAR(16)`, `discrepancy_reason TEXT`, `purchase_order_line_id BIGINT → purchase_order_lines.id`, `purchase_delivery_line_id BIGINT → purchase_delivery_lines.id`, `auto_reserved_quantity NUMERIC(19, 4)!`
receipt_line_serials | `receipt_line_id BIGINT! → receipt_lines.id`, `serial_id BIGINT! → serial_items.id`
transfers | `id BIGSERIAL!`, `number VARCHAR(64)!`, `transfer_kind VARCHAR(16)!`, `from_warehouse_id BIGINT! → warehouses.id`, `from_location_id BIGINT!`, `to_warehouse_id BIGINT! → warehouses.id`, `to_location_id BIGINT!`, `transit_location_id BIGINT → storage_locations.id`, `nomenclature_id BIGINT! → nomenclature.id`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `quantity NUMERIC(19, 4)!`, `received_quantity NUMERIC(19, 4)`, `discrepancy_quantity NUMERIC(19, 4)`, `status VARCHAR(16)!`, `note TEXT`, `shipped_at TIMESTAMPTZ`, `shipped_by BIGINT → users.id`, `received_at TIMESTAMPTZ`, `received_by BIGINT → users.id`, `cancelled_at TIMESTAMPTZ`, `cancelled_by BIGINT → users.id`, `cancel_reason TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `discrepancy_reason TEXT`, FOREIGN KEY (from_location_id, from_warehouse_id) REFERENCES storage_locations (id, warehouse_id), FOREIGN KEY (to_location_id, to_warehouse_id) REFERENCES storage_locations (id, warehouse_id)
transfer_events | `id BIGSERIAL!`, `transfer_id BIGINT! → transfers.id`, `action VARCHAR(16)!`, `from_status VARCHAR(16)`, `to_status VARCHAR(16)`, `quantity NUMERIC(19, 4)`, `discrepancy_quantity NUMERIC(19, 4)`, `note TEXT`, `changed_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
wms_idempotency_keys | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `operation VARCHAR(64)!`, `idempotency_key VARCHAR(128)!`, `request_hash VARCHAR(64)!`, `transfer_id BIGINT → transfers.id`, `response_status INTEGER!`, `response_body TEXT!`, `created_at TIMESTAMPTZ!`
issue_orders | `id BIGSERIAL!`, `number VARCHAR(64)!`, `warehouse_id BIGINT! → warehouses.id`, `reason_type VARCHAR(32)!`, `project_id BIGINT → projects.id`, `task_id BIGINT → tasks.id`, `reason_note TEXT`, `recipient_id BIGINT! → users.id`, `status VARCHAR(16)!`, `note TEXT`, `issued_at TIMESTAMPTZ`, `issued_by BIGINT → users.id`, `confirmed_at TIMESTAMPTZ`, `confirmed_by BIGINT → users.id`, `refusal_reason TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
issue_lines | `id BIGSERIAL!`, `issue_order_id BIGINT! → issue_orders.id`, `line_no INTEGER!`, `nomenclature_id BIGINT! → nomenclature.id`, `requested_quantity NUMERIC(19, 4)!`, `reservation_id BIGINT → reservations.id`, `issued_quantity NUMERIC(19, 4)!`, `note TEXT`
issue_picks | `id BIGSERIAL!`, `issue_line_id BIGINT! → issue_lines.id`, `location_id BIGINT! → storage_locations.id`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `quantity NUMERIC(19, 4)!`, `picked_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
return_orders | `id BIGSERIAL!`, `number VARCHAR(64)!`, `issue_order_id BIGINT! → issue_orders.id`, `warehouse_id BIGINT! → warehouses.id`, `quarantine_location_id BIGINT! → storage_locations.id`, `status VARCHAR(16)!`, `returned_by BIGINT! → users.id`, `reason TEXT!`, `received_at TIMESTAMPTZ`, `received_by BIGINT → users.id`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
return_lines | `id BIGSERIAL!`, `return_order_id BIGINT! → return_orders.id`, `issue_line_id BIGINT! → issue_lines.id`, `quantity NUMERIC(19, 4)!`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `inspection VARCHAR(8)!`, `inspected_at TIMESTAMPTZ`, `inspected_by BIGINT → users.id`, `target_location_id BIGINT → storage_locations.id`, `inspection_note TEXT`
wms_issue_idempotency_keys | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `operation VARCHAR(64)!`, `idempotency_key VARCHAR(128)!`, `request_hash VARCHAR(64)!`, `entity_type VARCHAR(16)!`, `entity_id BIGINT!`, `response_status INTEGER!`, `response_body TEXT!`, `created_at TIMESTAMPTZ!`
write_off_orders | `id BIGSERIAL!`, `number VARCHAR(64)!`, `warehouse_id BIGINT! → warehouses.id`, `reason_type VARCHAR(32)!`, `reason_note TEXT!`, `note TEXT`, `status VARCHAR(16)!`, `total_quantity NUMERIC(19, 4)!`, `over_limit BOOLEAN!`, `limit_quantity NUMERIC(19, 4)`, `approval_route_id BIGINT → approval_routes.id`, `approved_at TIMESTAMPTZ`, `approved_by BIGINT → users.id`, `posted_at TIMESTAMPTZ`, `posted_by BIGINT → users.id`, `cancelled_at TIMESTAMPTZ`, `cancelled_by BIGINT → users.id`, `cancel_reason TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`
write_off_lines | `id BIGSERIAL!`, `write_off_id BIGINT! → write_off_orders.id`, `line_no INTEGER!`, `nomenclature_id BIGINT! → nomenclature.id`, `location_id BIGINT! → storage_locations.id`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `quantity NUMERIC(19, 4)!`, `note TEXT`
wms_write_off_limits | `id BIGSERIAL!`, `warehouse_id BIGINT! → warehouses.id`, `limit_quantity NUMERIC(19, 4)!`, `updated_at TIMESTAMPTZ!`, `updated_by BIGINT → users.id`
wms_settings | `key VARCHAR(64)!`, `value VARCHAR(255)!`, `updated_at TIMESTAMPTZ!`, `updated_by BIGINT → users.id`
wms_write_off_idempotency_keys | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `operation VARCHAR(64)!`, `idempotency_key VARCHAR(128)!`, `request_hash VARCHAR(64)!`, `write_off_id BIGINT! → write_off_orders.id`, `response_status INTEGER!`, `response_body TEXT!`, `created_at TIMESTAMPTZ!`
inventory_orders | `id BIGSERIAL!`, `number VARCHAR(64)!`, `warehouse_id BIGINT! → warehouses.id`, `scope_type VARCHAR(16)!`, `scope_location_id BIGINT → storage_locations.id`, `scope_nomenclature_id BIGINT → nomenclature.id`, `status VARCHAR(16)!`, `note TEXT`, `booked_at TIMESTAMPTZ`, `booked_by BIGINT → users.id`, `counted_at TIMESTAMPTZ`, `counted_by BIGINT → users.id`, `approved_at TIMESTAMPTZ`, `approved_by BIGINT → users.id`, `posted_at TIMESTAMPTZ`, `posted_by BIGINT → users.id`, `cancelled_at TIMESTAMPTZ`, `cancelled_by BIGINT → users.id`, `cancel_reason TEXT`, `created_at TIMESTAMPTZ!`, `created_by BIGINT! → users.id`, `version BIGINT!`, `paused_at TIMESTAMPTZ`, `paused_by BIGINT → users.id`, `paused_from_status VARCHAR(16)`
inventory_snapshot | `id BIGSERIAL!`, `inventory_id BIGINT! → inventory_orders.id`, `location_id BIGINT! → storage_locations.id`, `nomenclature_id BIGINT! → nomenclature.id`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `book_quantity NUMERIC(19, 4)!`
inventory_counts | `id BIGSERIAL!`, `inventory_id BIGINT! → inventory_orders.id`, `snapshot_id BIGINT! → inventory_snapshot.id`, `counted_quantity NUMERIC(19, 4)!`, `recount BOOLEAN!`, `note TEXT`, `counted_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
inventory_discrepancies | `id BIGSERIAL!`, `inventory_id BIGINT! → inventory_orders.id`, `snapshot_id BIGINT! → inventory_snapshot.id`, `location_id BIGINT! → storage_locations.id`, `nomenclature_id BIGINT! → nomenclature.id`, `lot_id BIGINT → lots.id`, `serial_id BIGINT → serial_items.id`, `book_quantity NUMERIC(19, 4)!`, `counted_quantity NUMERIC(19, 4)!`, `discrepancy NUMERIC(19, 4)!`, `kind VARCHAR(16)`, `note TEXT`
wms_inventory_idempotency_keys | `id BIGSERIAL!`, `user_id BIGINT! → users.id`, `operation VARCHAR(64)!`, `idempotency_key VARCHAR(128)!`, `request_hash VARCHAR(64)!`, `inventory_id BIGINT! → inventory_orders.id`, `response_status INTEGER!`, `response_body TEXT!`, `created_at TIMESTAMPTZ!`
receipt_links | `id BIGSERIAL!`, `receipt_id BIGINT! → receipts.id`, `purchase_order_id BIGINT → purchase_orders.id`, `purchase_delivery_id BIGINT → purchase_deliveries.id`, `source_document_no VARCHAR(255)`, `reason TEXT!`, `linked_by BIGINT! → users.id`, `linked_at TIMESTAMPTZ!`
wms_receipt_qc | `id BIGSERIAL!`, `receipt_id BIGINT! → receipts.id`, `status VARCHAR(32)!`, `inspector_id BIGINT → users.id`, `inspected_at TIMESTAMPTZ`, `comment TEXT`, `version BIGINT!`, `created_by BIGINT! → users.id`, `created_at TIMESTAMPTZ!`
wms_receipt_qc_lines | `id BIGSERIAL!`, `qc_id BIGINT! → wms_receipt_qc.id`, `receipt_line_id BIGINT! → receipt_lines.id`, `accepted_qty NUMERIC(19, 4)!`, `quarantine_qty NUMERIC(19, 4)!`, `defect_qty NUMERIC(19, 4)!`, `defect_reason TEXT`
