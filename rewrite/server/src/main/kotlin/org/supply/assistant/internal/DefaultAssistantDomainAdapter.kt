package org.supply.assistant.internal

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Component
import org.supply.assistant.api.AssistantActionDto
import org.supply.assistant.api.AssistantActionKind
import org.supply.assistant.api.AssistantDomainPort
import org.supply.assistant.api.AssistantDraftLineDto
import org.supply.assistant.api.AssistantDraftSupplierDto
import org.supply.assistant.api.AssistantStepResult
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/**
 * Default jOOQ-backed adapter executing confirmed assistant actions against existing schemas
 * without importing internal packages of sibling modules.
 */
@Component
class DefaultAssistantDomainAdapter(
    private val dsl: DSLContext,
    private val clock: Clock
) : AssistantDomainPort {

    override fun findSupplierByInnOrName(inn: String?, name: String): Long? {
        val cleanInn = inn?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanInn != null) {
            val byInn = dsl.select(CP_ID)
                .from(COUNTERPARTIES)
                .where(CP_INN.eq(cleanInn).and(CP_ARCHIVED.eq(false)))
                .orderBy(CP_ID.asc())
                .limit(1)
                .fetchOne(CP_ID)
            if (byInn != null) return byInn
        }
        return dsl.select(CP_ID)
            .from(COUNTERPARTIES)
            .where(DSL.lower(CP_NAME).eq(name.trim().lowercase()).and(CP_ARCHIVED.eq(false)))
            .orderBy(CP_ID.asc())
            .limit(1)
            .fetchOne(CP_ID)
    }

    override fun createSupplier(actor: SubjectPrincipal, supplier: AssistantDraftSupplierDto): Long {
        requireAny(actor, "suppliers" to "create", "crm" to "create")
        val name = supplier.name.trim()
        if (name.isEmpty()) throw ValidationException("Наименование поставщика обязательно")
        val now = nowUtc()
        return dsl.insertInto(COUNTERPARTIES)
            .set(CP_NAME, name)
            .set(CP_KIND, "SUPPLIER")
            .set(CP_INN, supplier.inn?.trim()?.takeIf { it.isNotEmpty() })
            .set(CP_KPP, supplier.kpp?.trim()?.takeIf { it.isNotEmpty() })
            .set(CP_CREATED_BY, actor.userId)
            .set(CP_CREATED_AT, now)
            .set(CP_UPDATED_AT, now)
            .returning(CP_ID)
            .fetchOne()!!
            .get(CP_ID)!!
    }

    override fun findNomenclatureByCode(code: String): Long? =
        dsl.select(NOM_ID)
            .from(NOMENCLATURE)
            .where(DSL.lower(NOM_CODE).eq(code.trim().lowercase()))
            .limit(1)
            .fetchOne(NOM_ID)

    override fun createNomenclature(actor: SubjectPrincipal, line: AssistantDraftLineDto): Long {
        requireAny(actor, "wms" to "create", "catalog" to "create")
        val code = line.code.trim()
        val name = line.name.trim()
        val unit = line.unit.trim().ifEmpty { "шт" }
        if (code.isEmpty() || name.isEmpty()) {
            throw ValidationException("Код и наименование позиции номенклатуры обязательны")
        }
        val now = nowUtc()
        return dsl.insertInto(NOMENCLATURE)
            .set(NOM_CODE, code)
            .set(NOM_NAME, name)
            .set(NOM_TYPE, "MATERIAL")
            .set(NOM_UNIT, unit)
            .set(NOM_CREATED_BY, actor.userId)
            .set(NOM_CREATED_AT, now)
            .returning(NOM_ID)
            .fetchOne()!!
            .get(NOM_ID)!!
    }

    override fun executeAction(actor: SubjectPrincipal, action: AssistantActionDto): AssistantStepResult {
        return when (action.kind) {
            AssistantActionKind.CREATE_TASK -> createTask(actor, action)
            AssistantActionKind.CREATE_PROJECT -> createProject(actor, action)
            AssistantActionKind.CREATE_WAREHOUSE -> createWarehouse(actor, action)
            AssistantActionKind.CREATE_LOCATION -> createLocation(actor, action)
            AssistantActionKind.CREATE_DOCUMENT -> createDocument(actor, action)
            AssistantActionKind.APPROVAL_DECISION -> {
                requireAny(actor, "approvals" to "decide")
                val decision = action.params["decision"]?.trim()?.uppercase().orEmpty()
                val comment = action.params["comment"]?.trim().orEmpty()
                if ((decision == "REJECT" || decision == "RETURN") && comment.isEmpty()) {
                    throw ValidationException("Для решения $decision требуется комментарий")
                }
                AssistantStepResult(
                    status = "SKIPPED",
                    entityType = "APPROVAL_ROUTE",
                    entityId = action.params["routeId"],
                    message = "Решение согласующего требует прямого вызова /api/v1/approvals/routes/{id}/decisions"
                )
            }
            AssistantActionKind.CREATE_RESERVATION,
            AssistantActionKind.CREATE_RECEIPT,
            AssistantActionKind.CREATE_ISSUE,
            AssistantActionKind.CREATE_TRANSFER,
            AssistantActionKind.CREATE_SUPPLIER_CLAIM,
            AssistantActionKind.CREATE_PRODUCTION_ORDER -> {
                val perm = requiredPermissionFor(action.kind)
                requireAny(actor, perm)
                AssistantStepResult(
                    status = "SKIPPED",
                    entityType = action.kind.name,
                    message = "Действие ${action.kind.name} проверено по правам, но отложено до интеграции доменного порта"
                )
            }
        }
    }

    override fun searchEntities(actor: SubjectPrincipal, query: String): List<String> {
        val pattern = "%${escapeLike(query.trim().lowercase())}%"
        val found = mutableListOf<String>()

        if (actor.hasPermission("wms", "read") || actor.hasPermission("catalog", "read")) {
            val noms = dsl.select(NOM_CODE, NOM_NAME)
                .from(NOMENCLATURE)
                .where(DSL.lower(NOM_NAME).like(pattern, '\\').or(DSL.lower(NOM_CODE).like(pattern, '\\')))
                .limit(5)
                .fetch()
            noms.forEach { found += "Номенклатура: ${it.get(NOM_CODE)} — ${it.get(NOM_NAME)}" }
        }

        if (actor.hasPermission("suppliers", "read") || actor.hasPermission("crm", "read")) {
            val cps = dsl.select(CP_NAME, CP_INN)
                .from(COUNTERPARTIES)
                .where(
                    CP_ARCHIVED.eq(false).and(
                        DSL.lower(CP_NAME).like(pattern, '\\')
                            .or(CP_INN.like(pattern, '\\'))
                    )
                )
                .limit(5)
                .fetch()
            cps.forEach {
                val inn = it.get(CP_INN)?.let { v -> " (ИНН $v)" } ?: ""
                found += "Контрагент: ${it.get(CP_NAME)}$inn"
            }
        }

        if (actor.hasPermission("projects", "read") || actor.hasPermission("projects", "read_any")) {
            val projs = dsl.select(PRJ_NUMBER, PRJ_NAME)
                .from(PROJECTS)
                .where(DSL.lower(PRJ_NAME).like(pattern, '\\').or(DSL.lower(PRJ_NUMBER).like(pattern, '\\')))
                .limit(5)
                .fetch()
            projs.forEach { found += "Проект: ${it.get(PRJ_NUMBER)} — ${it.get(PRJ_NAME)}" }
        }

        return found
    }

    private fun createTask(actor: SubjectPrincipal, action: AssistantActionDto): AssistantStepResult {
        requireAny(actor, "tasks" to "create")
        val title = action.params["title"]?.trim().orEmpty()
        if (title.isEmpty()) throw ValidationException("Для создания задачи требуется title")
        val area = action.params["area"]?.trim()?.uppercase()?.takeIf {
            it in setOf("PERSONAL", "PROJECT", "DEPARTMENT")
        } ?: "PERSONAL"
        val workType = action.params["workType"]?.trim()?.uppercase()?.takeIf {
            it in setOf("GENERAL", "REVIEWED")
        } ?: "GENERAL"
        val number = "TSK-AI-${shortId()}"
        val id = dsl.insertInto(TASKS)
            .set(TASK_NUMBER, number)
            .set(TASK_AREA, area)
            .set(TASK_STATUS, "NEW")
            .set(TASK_WORK_TYPE, workType)
            .set(TASK_TITLE, title)
            .set(TASK_DESCRIPTION, action.params["description"])
            .set(TASK_INITIATOR_ID, actor.userId)
            .set(TASK_CREATED_BY, actor.userId)
            .set(TASK_CREATED_AT, nowUtc())
            .returning(TASK_ID)
            .fetchOne()!!
            .get(TASK_ID)!!
        return AssistantStepResult(
            status = "SUCCEEDED",
            entityType = "TASK",
            entityId = id.toString(),
            message = "Создана задача $number: $title",
            navigationTarget = "/tasks/$id"
        )
    }

    private fun createProject(actor: SubjectPrincipal, action: AssistantActionDto): AssistantStepResult {
        requireAny(actor, "projects" to "create")
        val name = action.params["name"]?.trim().orEmpty()
        if (name.isEmpty()) throw ValidationException("Для создания проекта требуется name")
        val number = "PRJ-AI-${shortId()}"
        val id = dsl.insertInto(PROJECTS)
            .set(PRJ_NUMBER, number)
            .set(PRJ_NAME, name)
            .set(PRJ_DESCRIPTION, action.params["description"])
            .set(PRJ_OWNER_ID, actor.userId)
            .set(PRJ_STATUS, "DRAFT")
            .set(PRJ_CREATED_BY, actor.userId)
            .set(PRJ_CREATED_AT, nowUtc())
            .returning(PRJ_ID)
            .fetchOne()!!
            .get(PRJ_ID)!!
        return AssistantStepResult(
            status = "SUCCEEDED",
            entityType = "PROJECT",
            entityId = id.toString(),
            message = "Создан проект $number: $name",
            navigationTarget = "/projects/$id"
        )
    }

    private fun createWarehouse(actor: SubjectPrincipal, action: AssistantActionDto): AssistantStepResult {
        requireAny(actor, "wms" to "create")
        val name = action.params["name"]?.trim().orEmpty()
        val code = action.params["code"]?.trim()?.takeIf { it.isNotEmpty() } ?: "WH-AI-${shortId()}"
        if (name.isEmpty()) throw ValidationException("Для создания склада требуется name")
        val id = dsl.insertInto(WAREHOUSES)
            .set(WH_CODE, code)
            .set(WH_NAME, name)
            .set(WH_ADDRESS, action.params["address"])
            .set(WH_ACTIVE, true)
            .set(WH_CREATED_BY, actor.userId)
            .set(WH_CREATED_AT, nowUtc())
            .returning(WH_ID)
            .fetchOne()!!
            .get(WH_ID)!!
        return AssistantStepResult(
            status = "SUCCEEDED",
            entityType = "WAREHOUSE",
            entityId = id.toString(),
            message = "Создан склад $code: $name",
            navigationTarget = "/wms"
        )
    }

    private fun createLocation(actor: SubjectPrincipal, action: AssistantActionDto): AssistantStepResult {
        requireAny(actor, "wms" to "create")
        val warehouseId = action.params["warehouseId"]?.toLongOrNull()
            ?: throw ValidationException("Для создания ячейки требуется warehouseId")
        val name = action.params["name"]?.trim().orEmpty()
        val code = action.params["code"]?.trim()?.takeIf { it.isNotEmpty() } ?: "LOC-AI-${shortId()}"
        val kind = action.params["kind"]?.trim()?.uppercase()?.takeIf { it in setOf("ZONE", "CELL") } ?: "CELL"
        if (name.isEmpty()) throw ValidationException("Для создания ячейки требуется name")
        val id = dsl.insertInto(LOCATIONS)
            .set(LOC_WAREHOUSE_ID, warehouseId)
            .set(LOC_CODE, code)
            .set(LOC_NAME, name)
            .set(LOC_KIND, kind)
            .set(LOC_PURPOSE, "STORAGE")
            .set(LOC_ACTIVE, true)
            .set(LOC_CREATED_BY, actor.userId)
            .set(LOC_CREATED_AT, nowUtc())
            .returning(LOC_ID)
            .fetchOne()!!
            .get(LOC_ID)!!
        return AssistantStepResult(
            status = "SUCCEEDED",
            entityType = "STORAGE_LOCATION",
            entityId = id.toString(),
            message = "Создана ячейка $code: $name",
            navigationTarget = "/wms"
        )
    }

    private fun createDocument(actor: SubjectPrincipal, action: AssistantActionDto): AssistantStepResult {
        requireAny(actor, "documents" to "create")
        val name = action.params["name"]?.trim().orEmpty()
        if (name.isEmpty()) throw ValidationException("Для создания документа требуется name")
        val docType = action.params["docType"]?.trim()?.takeIf { it.isNotEmpty() } ?: "OTHER"
        val number = "DOC-AI-${shortId()}"
        val now = nowUtc()
        val id = dsl.insertInto(DOCUMENTS)
            .set(DOC_NUMBER, number)
            .set(DOC_NAME, name)
            .set(DOC_TYPE, docType)
            .set(DOC_DESCRIPTION, action.params["description"])
            .set(DOC_OWNER_ID, actor.userId)
            .set(DOC_AUTHOR_ID, actor.userId)
            .set(DOC_STATUS, "DRAFT")
            .set(DOC_CONFIDENTIALITY, "INTERNAL")
            .set(DOC_CREATED_BY, actor.userId)
            .set(DOC_CREATED_AT, now)
            .set(DOC_UPDATED_AT, now)
            .returning(DOC_ID)
            .fetchOne()!!
            .get(DOC_ID)!!
        return AssistantStepResult(
            status = "SUCCEEDED",
            entityType = "DOCUMENT",
            entityId = id.toString(),
            message = "Создан документ $number: $name",
            navigationTarget = "/documents"
        )
    }

    private fun requiredPermissionFor(kind: AssistantActionKind): Pair<String, String> = when (kind) {
        AssistantActionKind.CREATE_TASK -> "tasks" to "create"
        AssistantActionKind.CREATE_PROJECT -> "projects" to "create"
        AssistantActionKind.CREATE_WAREHOUSE,
        AssistantActionKind.CREATE_LOCATION -> "wms" to "create"
        AssistantActionKind.CREATE_RESERVATION -> "wms" to "reserve"
        AssistantActionKind.CREATE_RECEIPT -> "wms" to "receive"
        AssistantActionKind.CREATE_ISSUE -> "wms" to "issue"
        AssistantActionKind.CREATE_TRANSFER -> "wms" to "transfer"
        AssistantActionKind.CREATE_SUPPLIER_CLAIM -> "suppliers" to "update"
        AssistantActionKind.CREATE_DOCUMENT -> "documents" to "create"
        AssistantActionKind.CREATE_PRODUCTION_ORDER -> "production" to "create"
        AssistantActionKind.APPROVAL_DECISION -> "approvals" to "decide"
    }

    private fun requireAny(actor: SubjectPrincipal, vararg perms: Pair<String, String>) {
        if (perms.none { (r, a) -> actor.hasPermission(r, a) }) {
            val label = perms.joinToString(" или ") { "${it.first}:${it.second}" }
            throw ForbiddenException(
                message = "Недостаточно прав: требуется $label",
                details = mapOf("required" to label)
            )
        }
    }

    private fun escapeLike(raw: String): String =
        raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun shortId(): String = UUID.randomUUID().toString().substring(0, 8).uppercase()

    private fun nowUtc(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    companion object {
        private val COUNTERPARTIES = DSL.table(DSL.name("crm", "counterparties"))
        private val CP_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val CP_NAME = DSL.field(DSL.name("name"), String::class.java)
        private val CP_KIND = DSL.field(DSL.name("kind"), String::class.java)
        private val CP_INN = DSL.field(DSL.name("inn"), String::class.java)
        private val CP_KPP = DSL.field(DSL.name("kpp"), String::class.java)
        private val CP_ARCHIVED = DSL.field(DSL.name("archived"), Boolean::class.javaObjectType)
        private val CP_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val CP_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val CP_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("name"), String::class.java)
        private val NOM_TYPE = DSL.field(DSL.name("type"), String::class.java)
        private val NOM_UNIT = DSL.field(DSL.name("unit"), String::class.java)
        private val NOM_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val NOM_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val PROJECTS = DSL.table(DSL.name("planning", "projects"))
        private val PRJ_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val PRJ_NUMBER = DSL.field(DSL.name("number"), String::class.java)
        private val PRJ_NAME = DSL.field(DSL.name("name"), String::class.java)
        private val PRJ_DESCRIPTION = DSL.field(DSL.name("description"), String::class.java)
        private val PRJ_OWNER_ID = DSL.field(DSL.name("owner_id"), Long::class.javaObjectType)
        private val PRJ_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val PRJ_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val PRJ_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val TASKS = DSL.table(DSL.name("planning", "tasks"))
        private val TASK_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val TASK_NUMBER = DSL.field(DSL.name("number"), String::class.java)
        private val TASK_AREA = DSL.field(DSL.name("area"), String::class.java)
        private val TASK_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val TASK_WORK_TYPE = DSL.field(DSL.name("work_type"), String::class.java)
        private val TASK_TITLE = DSL.field(DSL.name("title"), String::class.java)
        private val TASK_DESCRIPTION = DSL.field(DSL.name("description"), String::class.java)
        private val TASK_INITIATOR_ID = DSL.field(DSL.name("initiator_id"), Long::class.javaObjectType)
        private val TASK_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val TASK_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val WAREHOUSES = DSL.table(DSL.name("wms", "warehouses"))
        private val WH_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val WH_CODE = DSL.field(DSL.name("code"), String::class.java)
        private val WH_NAME = DSL.field(DSL.name("name"), String::class.java)
        private val WH_ADDRESS = DSL.field(DSL.name("address"), String::class.java)
        private val WH_ACTIVE = DSL.field(DSL.name("active"), Boolean::class.javaObjectType)
        private val WH_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val WH_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val LOC_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val LOC_WAREHOUSE_ID = DSL.field(DSL.name("warehouse_id"), Long::class.javaObjectType)
        private val LOC_CODE = DSL.field(DSL.name("code"), String::class.java)
        private val LOC_NAME = DSL.field(DSL.name("name"), String::class.java)
        private val LOC_KIND = DSL.field(DSL.name("kind"), String::class.java)
        private val LOC_PURPOSE = DSL.field(DSL.name("purpose"), String::class.java)
        private val LOC_ACTIVE = DSL.field(DSL.name("active"), Boolean::class.javaObjectType)
        private val LOC_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val LOC_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val DOCUMENTS = DSL.table(DSL.name("dms", "documents"))
        private val DOC_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val DOC_NUMBER = DSL.field(DSL.name("number"), String::class.java)
        private val DOC_NAME = DSL.field(DSL.name("name"), String::class.java)
        private val DOC_TYPE = DSL.field(DSL.name("doc_type"), String::class.java)
        private val DOC_DESCRIPTION = DSL.field(DSL.name("description"), String::class.java)
        private val DOC_AUTHOR_ID = DSL.field(DSL.name("author_id"), Long::class.javaObjectType)
        private val DOC_OWNER_ID = DSL.field(DSL.name("owner_id"), Long::class.javaObjectType)
        private val DOC_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val DOC_CONFIDENTIALITY = DSL.field(DSL.name("confidentiality"), String::class.java)
        private val DOC_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val DOC_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val DOC_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)
    }
}
