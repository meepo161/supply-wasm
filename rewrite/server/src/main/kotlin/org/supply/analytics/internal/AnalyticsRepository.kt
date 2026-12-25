package org.supply.analytics.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import org.supply.analytics.api.CalendarEventDto
import org.supply.analytics.api.CalendarEventKind
import org.supply.analytics.api.DepartmentQueueDto
import org.supply.analytics.api.ImportBatchDto
import org.supply.analytics.api.ProductionOrderPrintData
import org.supply.analytics.api.ProductionOrderPrintMaterial
import org.supply.analytics.api.SearchResultItemDto
import org.supply.analytics.api.SearchResultType
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

data class SavedImportBatch(
    val id: Long,
    val contentHash: String,
    val importedCount: Int,
    val skippedCount: Int,
    val errors: List<String>
)

@Repository
class AnalyticsRepository(
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper
) {

    fun tableExists(schema: String, table: String): Boolean {
        val count = dsl.fetchOne(
            "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = ? AND table_name = ?",
            schema,
            table
        )?.get(0, Int::class.java) ?: 0
        return count > 0
    }

    // --- F001: Summary counters ---

    fun countTasks(): Int = dsl.fetchCount(TASKS)

    fun countOpenTasks(): Int =
        dsl.fetchCount(
            dsl.selectOne().from(TASKS)
                .where(TASK_STATUS.notIn("CLOSED", "CANCELLED"))
        )

    fun countOverdueTasks(today: LocalDate): Int =
        dsl.fetchCount(
            dsl.selectOne().from(TASKS)
                .where(TASK_STATUS.notIn("CLOSED", "CANCELLED"))
                .and(TASK_DUE_DATE.isNotNull)
                .and(TASK_DUE_DATE.lt(today))
        )

    fun countProjects(): Int = dsl.fetchCount(PROJECTS)

    fun countActiveProjects(): Int =
        dsl.fetchCount(
            dsl.selectOne().from(PROJECTS)
                .where(PROJECT_STATUS.eq("IN_PROGRESS"))
        )

    fun countDemandsIfPresent(): Int =
        if (tableExists("procurement", "demands")) {
            dsl.fetchOne("SELECT COUNT(*) FROM procurement.demands")?.get(0, Int::class.java) ?: 0
        } else 0

    fun countPendingDemandsIfPresent(): Int =
        if (tableExists("procurement", "demands")) {
            dsl.fetchOne(
                "SELECT COUNT(*) FROM procurement.demands WHERE status IN ('DRAFT', 'PENDING_APPROVAL', 'IN_PROCUREMENT')"
            )?.get(0, Int::class.java) ?: 0
        } else 0

    fun countPurchaseOrdersIfPresent(): Int =
        if (tableExists("procurement", "purchase_orders")) {
            dsl.fetchOne("SELECT COUNT(*) FROM procurement.purchase_orders")?.get(0, Int::class.java) ?: 0
        } else 0

    fun countActiveProductionOrders(): Int =
        dsl.fetchCount(
            dsl.selectOne().from(PRODUCTION_ORDERS)
                .where(PROD_ORDER_STATUS.`in`("PLANNED", "IN_PROGRESS", "ON_HOLD"))
        )

    fun countLowStockNomenclature(): Int {
        val stockMap = dsl.select(
            POS_NOM_ID,
            DSL.sum(BAL_PHYSICAL_QTY.minus(BAL_RESERVED_QTY)).`as`("avail")
        )
            .from(WMS_BALANCE)
            .join(WMS_POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .groupBy(POS_NOM_ID)
            .fetch()
            .associate { (it.get(POS_NOM_ID) ?: 0L) to (it.get("avail", BigDecimal::class.java) ?: BigDecimal.ZERO) }

        return dsl.select(NOM_ID, NOM_MIN_STOCK)
            .from(NOMENCLATURE)
            .where(NOM_ARCHIVED.eq(false))
            .and(NOM_MIN_STOCK.gt(BigDecimal.ZERO))
            .fetch()
            .count { r ->
                val id = r.get(NOM_ID) ?: return@count false
                val minStock = r.get(NOM_MIN_STOCK) ?: BigDecimal.ZERO
                (stockMap[id] ?: BigDecimal.ZERO) < minStock
            }
    }

    // --- F002: Calendar events ---

    fun fetchTaskCalendarEvents(userId: Long, canReadAny: Boolean, limit: Int = 200): List<CalendarEventDto> {
        val accessCondition = if (canReadAny) {
            DSL.trueCondition()
        } else {
            TASK_INITIATOR_ID.eq(userId)
                .or(TASK_ASSIGNEE_ID.eq(userId))
                .or(TASK_REVIEWER_ID.eq(userId))
                .orExists(
                    dsl.selectOne().from(TASK_PARTICIPANTS)
                        .where(TP_TASK_ID.eq(TASK_ID))
                        .and(TP_USER_ID.eq(userId))
                )
        }
        return dsl.select(TASK_ID, TASK_NUMBER, TASK_TITLE, TASK_DUE_DATE, TASK_STATUS)
            .from(TASKS)
            .where(TASK_DUE_DATE.isNotNull)
            .and(accessCondition)
            .orderBy(TASK_DUE_DATE.asc(), TASK_ID.asc())
            .limit(limit)
            .fetch { r ->
                CalendarEventDto(
                    kind = CalendarEventKind.TASK_DUE,
                    entityId = r.get(TASK_ID)!!,
                    number = r.get(TASK_NUMBER)!!,
                    title = r.get(TASK_TITLE)!!,
                    date = r.get(TASK_DUE_DATE)!!.toString(),
                    status = r.get(TASK_STATUS)!!
                )
            }
    }

    fun fetchProjectCalendarEvents(limit: Int = 100): List<CalendarEventDto> =
        dsl.select(PROJECT_ID, PROJECT_NUMBER, PROJECT_NAME, PROJECT_PLANNED_END, PROJECT_STATUS)
            .from(PROJECTS)
            .where(PROJECT_PLANNED_END.isNotNull)
            .orderBy(PROJECT_PLANNED_END.asc(), PROJECT_ID.asc())
            .limit(limit)
            .fetch { r ->
                CalendarEventDto(
                    kind = CalendarEventKind.PROJECT_DEADLINE,
                    entityId = r.get(PROJECT_ID)!!,
                    number = r.get(PROJECT_NUMBER)!!,
                    title = r.get(PROJECT_NAME)!!,
                    date = r.get(PROJECT_PLANNED_END)!!.toString(),
                    status = r.get(PROJECT_STATUS)!!
                )
            }

    fun fetchMilestoneCalendarEvents(limit: Int = 100): List<CalendarEventDto> =
        dsl.select(MS_ID, PROJECT_NUMBER, MS_NAME, MS_PLANNED_AT, MS_STATUS)
            .from(PROJECT_MILESTONES)
            .join(PROJECTS).on(PROJECT_ID.eq(MS_PROJECT_ID))
            .where(MS_PLANNED_AT.isNotNull)
            .orderBy(MS_PLANNED_AT.asc(), MS_ID.asc())
            .limit(limit)
            .fetch { r ->
                CalendarEventDto(
                    kind = CalendarEventKind.MILESTONE,
                    entityId = r.get(MS_ID)!!,
                    number = r.get(PROJECT_NUMBER)!!,
                    title = r.get(MS_NAME)!!,
                    date = r.get(MS_PLANNED_AT)!!.toString(),
                    status = r.get(MS_STATUS)!!
                )
            }

    // --- F003: CSV Export raw rows ---

    fun fetchTasksForExport(limit: Int = 1000): List<List<String?>> =
        dsl.select(TASK_ID, TASK_NUMBER, TASK_AREA, TASK_STATUS, TASK_PRIORITY, TASK_TITLE, TASK_DUE_DATE)
            .from(TASKS)
            .orderBy(TASK_ID.desc())
            .limit(limit)
            .fetch { r ->
                listOf(
                    r.get(TASK_ID)?.toString(),
                    r.get(TASK_NUMBER),
                    r.get(TASK_AREA),
                    r.get(TASK_STATUS),
                    r.get(TASK_PRIORITY),
                    r.get(TASK_TITLE),
                    r.get(TASK_DUE_DATE)?.toString()
                )
            }

    fun fetchProjectsForExport(limit: Int = 1000): List<List<String?>> =
        dsl.select(
            PROJECT_ID,
            PROJECT_NUMBER,
            PROJECT_STATUS,
            PROJECT_TYPE,
            PROJECT_NAME,
            PROJECT_PLANNED_START,
            PROJECT_PLANNED_END
        )
            .from(PROJECTS)
            .orderBy(PROJECT_ID.desc())
            .limit(limit)
            .fetch { r ->
                listOf(
                    r.get(PROJECT_ID)?.toString(),
                    r.get(PROJECT_NUMBER),
                    r.get(PROJECT_STATUS),
                    r.get(PROJECT_TYPE),
                    r.get(PROJECT_NAME),
                    r.get(PROJECT_PLANNED_START)?.toString(),
                    r.get(PROJECT_PLANNED_END)?.toString()
                )
            }

    fun fetchStockForExport(limit: Int = 2000): List<List<String?>> =
        dsl.select(
            LOC_WAREHOUSE_ID,
            POS_LOCATION_ID,
            POS_NOM_ID,
            NOM_CODE,
            NOM_NAME,
            BAL_PHYSICAL_QTY,
            BAL_RESERVED_QTY
        )
            .from(WMS_BALANCE)
            .join(WMS_POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .join(STORAGE_LOCATIONS).on(LOC_ID.eq(POS_LOCATION_ID))
            .join(NOMENCLATURE).on(NOM_ID.eq(POS_NOM_ID))
            .orderBy(LOC_WAREHOUSE_ID.asc(), POS_LOCATION_ID.asc(), NOM_CODE.asc())
            .limit(limit)
            .fetch { r ->
                listOf(
                    r.get(LOC_WAREHOUSE_ID)?.toString(),
                    r.get(POS_LOCATION_ID)?.toString(),
                    r.get(POS_NOM_ID)?.toString(),
                    r.get(NOM_CODE),
                    r.get(NOM_NAME),
                    r.get(BAL_PHYSICAL_QTY)?.stripTrailingZeros()?.toPlainString(),
                    r.get(BAL_RESERVED_QTY)?.stripTrailingZeros()?.toPlainString()
                )
            }

    fun recordExportLog(domain: String, format: String, actorId: Long, rowCount: Int, now: OffsetDateTime) {
        if (!tableExists("analytics", "export_log")) return
        dsl.insertInto(EXPORT_LOG)
            .set(EXP_DOMAIN, domain)
            .set(EXP_FORMAT, format)
            .set(EXP_ACTOR_ID, actorId)
            .set(EXP_ROW_COUNT, rowCount.coerceAtLeast(0))
            .set(EXP_CREATED_AT, now)
            .execute()
    }

    // --- F165: Production order print data ---

    fun fetchProductionOrderForPrint(orderId: Long): ProductionOrderPrintData? {
        val order = dsl.select(
            PROD_ORDER_ID,
            PROD_ORDER_NUMBER,
            PROD_ORDER_STATUS,
            PROD_ORDER_PLANNED_QTY,
            PROD_ORDER_ACTUAL_QTY
        )
            .from(PRODUCTION_ORDERS)
            .where(PROD_ORDER_ID.eq(orderId))
            .fetchOne() ?: return null

        val materials = dsl.select(
            NOM_CODE,
            NOM_NAME,
            POM_REQUIRED_QTY,
            POM_CONSUMED_QTY,
            POM_UNIT
        )
            .from(PRODUCTION_ORDER_MATERIALS)
            .join(NOMENCLATURE).on(NOM_ID.eq(POM_NOM_ID))
            .where(POM_ORDER_ID.eq(orderId))
            .orderBy(POM_ID.asc())
            .fetch { r ->
                ProductionOrderPrintMaterial(
                    code = r.get(NOM_CODE) ?: "",
                    name = r.get(NOM_NAME) ?: "",
                    requiredQuantity = (r.get(POM_REQUIRED_QTY) ?: BigDecimal.ZERO).stripTrailingZeros().toPlainString(),
                    consumedQuantity = (r.get(POM_CONSUMED_QTY) ?: BigDecimal.ZERO).stripTrailingZeros().toPlainString(),
                    unit = r.get(POM_UNIT) ?: ""
                )
            }

        return ProductionOrderPrintData(
            id = order.get(PROD_ORDER_ID)!!,
            number = order.get(PROD_ORDER_NUMBER) ?: "",
            status = order.get(PROD_ORDER_STATUS) ?: "",
            plannedQuantity = order.get(PROD_ORDER_PLANNED_QTY) ?: 0,
            actualQuantity = order.get(PROD_ORDER_ACTUAL_QTY),
            materials = materials
        )
    }

    // --- F166: Nomenclature CSV import ---

    fun nomenclatureCodeExists(code: String): Boolean =
        dsl.fetchExists(
            dsl.selectOne().from(NOMENCLATURE).where(NOM_CODE.eq(code))
        )

    fun insertNomenclature(code: String, name: String, type: String, unit: String, createdBy: Long) {
        dsl.insertInto(NOMENCLATURE)
            .set(NOM_CODE, code)
            .set(NOM_NAME, name)
            .set(NOM_TYPE, type)
            .set(NOM_UNIT, unit)
            .set(NOM_CREATED_BY, createdBy)
            .execute()
    }

    fun findImportBatchByClientKey(actorId: Long, domain: String, clientKey: String): SavedImportBatch? {
        if (!tableExists("analytics", "import_batches")) return null
        val row = dsl.select(
            IMP_ID, IMP_CONTENT_HASH, IMP_IMPORTED_COUNT, IMP_SKIPPED_COUNT, IMP_ERRORS_JSON
        )
            .from(IMPORT_BATCHES)
            .where(IMP_ACTOR_ID.eq(actorId))
            .and(IMP_DOMAIN.eq(domain))
            .and(IMP_CLIENT_KEY.eq(clientKey))
            .fetchOne() ?: return null

        val rawJson = row.get(IMP_ERRORS_JSON)?.data() ?: "[]"
        val errors = runCatching {
            objectMapper.readValue(rawJson, Array<String>::class.java).toList()
        }.getOrDefault(emptyList())

        return SavedImportBatch(
            id = row.get(IMP_ID)!!,
            contentHash = row.get(IMP_CONTENT_HASH) ?: "",
            importedCount = row.get(IMP_IMPORTED_COUNT) ?: 0,
            skippedCount = row.get(IMP_SKIPPED_COUNT) ?: 0,
            errors = errors
        )
    }

    fun recordImportBatch(
        domain: String,
        actorId: Long,
        clientKey: String?,
        contentHash: String,
        importedCount: Int,
        skippedCount: Int,
        errors: List<String>,
        now: OffsetDateTime
    ) {
        if (!tableExists("analytics", "import_batches")) return
        dsl.insertInto(IMPORT_BATCHES)
            .set(IMP_DOMAIN, domain)
            .set(IMP_ACTOR_ID, actorId)
            .set(IMP_CLIENT_KEY, clientKey)
            .set(IMP_CONTENT_HASH, contentHash)
            .set(IMP_IMPORTED_COUNT, importedCount)
            .set(IMP_SKIPPED_COUNT, skippedCount)
            .set(IMP_ERROR_COUNT, errors.size)
            .set(IMP_ERRORS_JSON, JSONB.valueOf(objectMapper.writeValueAsString(errors)))
            .set(IMP_CREATED_AT, now)
            .execute()
    }

    fun listImportBatches(domain: String?, limit: Int = 50): List<ImportBatchDto> {
        if (!tableExists("analytics", "import_batches")) return emptyList()
        val condition = if (domain.isNullOrBlank()) DSL.trueCondition() else IMP_DOMAIN.eq(domain.trim().uppercase())
        return dsl.select(IMP_ID, IMP_DOMAIN, IMP_ACTOR_ID, IMP_IMPORTED_COUNT, IMP_SKIPPED_COUNT, IMP_ERROR_COUNT, IMP_CREATED_AT)
            .from(IMPORT_BATCHES)
            .where(condition)
            .orderBy(IMP_ID.desc())
            .limit(limit.coerceIn(1, 200))
            .fetch { r ->
                ImportBatchDto(
                    id = r.get(IMP_ID)!!,
                    domain = r.get(IMP_DOMAIN) ?: "",
                    actorId = r.get(IMP_ACTOR_ID) ?: 0L,
                    importedCount = r.get(IMP_IMPORTED_COUNT) ?: 0,
                    skippedCount = r.get(IMP_SKIPPED_COUNT) ?: 0,
                    errorCount = r.get(IMP_ERROR_COUNT) ?: 0,
                    createdAt = r.get(IMP_CREATED_AT)?.withOffsetSameInstant(ZoneOffset.UTC)?.toString() ?: ""
                )
            }
    }

    // --- F167: Executive department queues ---

    fun fetchExecutiveQueues(today: LocalDate): List<DepartmentQueueDto> {
        val depts = dsl.select(DEPT_ID, DEPT_NAME)
            .from(DEPARTMENTS)
            .orderBy(DEPT_NAME.asc(), DEPT_ID.asc())
            .fetch()
        if (depts.isEmpty()) return emptyList()

        val openByDept = dsl.select(TASK_DEPARTMENT_ID, DSL.count())
            .from(TASKS)
            .where(TASK_DEPARTMENT_ID.isNotNull)
            .and(TASK_STATUS.notIn("CLOSED", "CANCELLED"))
            .groupBy(TASK_DEPARTMENT_ID)
            .fetchMap({ it.value1()!! }, { it.value2() })

        val overdueByDept = dsl.select(TASK_DEPARTMENT_ID, DSL.count())
            .from(TASKS)
            .where(TASK_DEPARTMENT_ID.isNotNull)
            .and(TASK_STATUS.notIn("CLOSED", "CANCELLED"))
            .and(TASK_DUE_DATE.isNotNull)
            .and(TASK_DUE_DATE.lt(today))
            .groupBy(TASK_DEPARTMENT_ID)
            .fetchMap({ it.value1()!! }, { it.value2() })

        val ordersByDept = dsl.select(PROD_ORDER_DEPT_ID, DSL.count())
            .from(PRODUCTION_ORDERS)
            .where(PROD_ORDER_DEPT_ID.isNotNull)
            .and(PROD_ORDER_STATUS.eq("IN_PROGRESS"))
            .groupBy(PROD_ORDER_DEPT_ID)
            .fetchMap({ it.value1()!! }, { it.value2() })

        return depts.map { d ->
            val deptId = d.get(DEPT_ID)!!
            DepartmentQueueDto(
                departmentId = deptId,
                departmentName = d.get(DEPT_NAME) ?: "",
                openTasks = openByDept[deptId] ?: 0,
                overdueTasks = overdueByDept[deptId] ?: 0,
                inProgressOrders = ordersByDept[deptId] ?: 0
            )
        }
    }

    // --- F292: Global search ---

    fun findUserDepartmentId(userId: Long): Long? =
        dsl.select(USER_DEPT_ID)
            .from(USERS)
            .where(USER_ID.eq(userId))
            .fetchOne(USER_DEPT_ID)

    fun searchProjects(
        pattern: String,
        userId: Long,
        canReadAny: Boolean,
        fetchLimit: Int
    ): List<SearchResultItemDto> {
        val access = if (canReadAny) {
            DSL.trueCondition()
        } else {
            PROJECT_OWNER_ID.eq(userId).orExists(
                dsl.selectOne().from(PROJECT_MEMBERS)
                    .where(PM_PROJECT_ID.eq(PROJECT_ID))
                    .and(PM_USER_ID.eq(userId))
            )
        }
        return dsl.select(PROJECT_ID, PROJECT_NUMBER, PROJECT_NAME, PROJECT_DESC, PROJECT_STATUS)
            .from(PROJECTS)
            .where(access)
            .and(
                likeIgnoreCase(PROJECT_NUMBER, pattern)
                    .or(likeIgnoreCase(PROJECT_NAME, pattern))
                    .or(likeIgnoreCase(PROJECT_DESC, pattern))
            )
            .orderBy(PROJECT_ID.desc())
            .limit(fetchLimit)
            .fetch { r ->
                SearchResultItemDto(
                    type = SearchResultType.PROJECT,
                    id = r.get(PROJECT_ID)!!,
                    number = r.get(PROJECT_NUMBER),
                    title = r.get(PROJECT_NAME) ?: "",
                    subtitle = truncate(r.get(PROJECT_DESC)),
                    status = r.get(PROJECT_STATUS)
                )
            }
    }

    fun searchTasks(
        pattern: String,
        userId: Long,
        departmentId: Long?,
        canReadAny: Boolean,
        fetchLimit: Int
    ): List<SearchResultItemDto> {
        val access = taskAccessCondition(userId, departmentId, canReadAny)
        return dsl.select(TASK_ID, TASK_NUMBER, TASK_TITLE, TASK_DESC, TASK_STATUS)
            .from(TASKS)
            .where(access)
            .and(
                likeIgnoreCase(TASK_NUMBER, pattern)
                    .or(likeIgnoreCase(TASK_TITLE, pattern))
                    .or(likeIgnoreCase(TASK_DESC, pattern))
            )
            .orderBy(TASK_ID.desc())
            .limit(fetchLimit)
            .fetch { r ->
                SearchResultItemDto(
                    type = SearchResultType.TASK,
                    id = r.get(TASK_ID)!!,
                    number = r.get(TASK_NUMBER),
                    title = r.get(TASK_TITLE) ?: "",
                    subtitle = truncate(r.get(TASK_DESC)),
                    status = r.get(TASK_STATUS)
                )
            }
    }

    fun searchUsers(pattern: String, fetchLimit: Int): List<SearchResultItemDto> =
        dsl.select(USER_ID, USER_FULL_NAME, USER_LOGIN)
            .from(USERS)
            .where(
                likeIgnoreCase(USER_FULL_NAME, pattern)
                    .or(likeIgnoreCase(USER_LOGIN, pattern))
                    .or(likeIgnoreCase(USER_EMAIL, pattern))
            )
            .orderBy(USER_FULL_NAME.asc(), USER_ID.asc())
            .limit(fetchLimit)
            .fetch { r ->
                SearchResultItemDto(
                    type = SearchResultType.USER,
                    id = r.get(USER_ID)!!,
                    title = r.get(USER_FULL_NAME) ?: "",
                    subtitle = r.get(USER_LOGIN)
                )
            }

    fun searchDocuments(
        pattern: String,
        userId: Long,
        canReadAny: Boolean,
        fetchLimit: Int
    ): List<SearchResultItemDto> {
        val access = if (canReadAny) {
            DSL.trueCondition()
        } else {
            DOC_OWNER_ID.eq(userId).or(DOC_CONFIDENTIALITY.eq("PUBLIC"))
        }
        return dsl.select(DOC_ID, DOC_NUMBER, DOC_NAME, DOC_TYPE, DOC_CONFIDENTIALITY)
            .from(DOCUMENTS)
            .where(access)
            .and(
                likeIgnoreCase(DOC_NUMBER, pattern)
                    .or(likeIgnoreCase(DOC_NAME, pattern))
                    .or(likeIgnoreCase(DOC_DESC, pattern))
            )
            .orderBy(DOC_ID.desc())
            .limit(fetchLimit)
            .fetch { r ->
                SearchResultItemDto(
                    type = SearchResultType.DOCUMENT,
                    id = r.get(DOC_ID)!!,
                    number = r.get(DOC_NUMBER),
                    title = r.get(DOC_NAME) ?: "",
                    subtitle = r.get(DOC_TYPE),
                    status = r.get(DOC_CONFIDENTIALITY)
                )
            }
    }

    fun searchNomenclature(pattern: String, fetchLimit: Int): List<SearchResultItemDto> =
        dsl.select(NOM_ID, NOM_CODE, NOM_NAME, NOM_TYPE)
            .from(NOMENCLATURE)
            .where(
                likeIgnoreCase(NOM_CODE, pattern)
                    .or(likeIgnoreCase(NOM_NAME, pattern))
                    .or(likeIgnoreCase(NOM_ARTICLE, pattern))
            )
            .orderBy(NOM_CODE.asc(), NOM_ID.asc())
            .limit(fetchLimit)
            .fetch { r ->
                SearchResultItemDto(
                    type = SearchResultType.NOMENCLATURE,
                    id = r.get(NOM_ID)!!,
                    number = r.get(NOM_CODE),
                    title = r.get(NOM_NAME) ?: "",
                    subtitle = r.get(NOM_TYPE)
                )
            }

    fun searchTaskMessages(
        pattern: String,
        userId: Long,
        departmentId: Long?,
        canReadAny: Boolean,
        fetchLimit: Int
    ): List<SearchResultItemDto> {
        val access = taskAccessCondition(userId, departmentId, canReadAny)
        return dsl.select(MSG_ID, MSG_TASK_ID, MSG_CONTENT, TASK_NUMBER, TASK_TITLE)
            .from(TASK_CHAT_MESSAGES)
            .join(TASKS).on(TASK_ID.eq(MSG_TASK_ID))
            .where(access)
            .and(MSG_REVOKED_AT.isNull)
            .and(likeIgnoreCase(MSG_CONTENT, pattern))
            .orderBy(MSG_ID.desc())
            .limit(fetchLimit)
            .fetch { r ->
                SearchResultItemDto(
                    type = SearchResultType.MESSAGE,
                    id = r.get(MSG_ID)!!,
                    number = r.get(TASK_NUMBER),
                    title = truncate(r.get(MSG_CONTENT)) ?: "",
                    subtitle = r.get(TASK_TITLE),
                    parentId = r.get(MSG_TASK_ID)
                )
            }
    }

    fun searchReceipts(pattern: String, fetchLimit: Int): List<SearchResultItemDto> =
        dsl.select(RCPT_ID, RCPT_NUMBER, RCPT_SOURCE_REF, RCPT_STATUS, RCPT_NOTE)
            .from(RECEIPTS)
            .where(
                likeIgnoreCase(RCPT_NUMBER, pattern)
                    .or(likeIgnoreCase(RCPT_SOURCE_REF, pattern))
                    .or(likeIgnoreCase(RCPT_NOTE, pattern))
            )
            .orderBy(RCPT_ID.desc())
            .limit(fetchLimit)
            .fetch { r ->
                SearchResultItemDto(
                    type = SearchResultType.RECEIPT,
                    id = r.get(RCPT_ID)!!,
                    number = r.get(RCPT_NUMBER),
                    title = r.get(RCPT_SOURCE_REF)?.takeIf { it.isNotBlank() } ?: (r.get(RCPT_NUMBER) ?: ""),
                    subtitle = truncate(r.get(RCPT_NOTE)),
                    status = r.get(RCPT_STATUS)
                )
            }

    fun searchProductionOrders(pattern: String, fetchLimit: Int): List<SearchResultItemDto> =
        dsl.select(PROD_ORDER_ID, PROD_ORDER_NUMBER, PROD_ORDER_NOTES, PROD_ORDER_STATUS)
            .from(PRODUCTION_ORDERS)
            .where(
                likeIgnoreCase(PROD_ORDER_NUMBER, pattern)
                    .or(likeIgnoreCase(PROD_ORDER_NOTES, pattern))
            )
            .orderBy(PROD_ORDER_ID.desc())
            .limit(fetchLimit)
            .fetch { r ->
                SearchResultItemDto(
                    type = SearchResultType.PRODUCTION_ORDER,
                    id = r.get(PROD_ORDER_ID)!!,
                    number = r.get(PROD_ORDER_NUMBER),
                    title = r.get(PROD_ORDER_NUMBER) ?: "",
                    subtitle = truncate(r.get(PROD_ORDER_NOTES)),
                    status = r.get(PROD_ORDER_STATUS)
                )
            }

    fun searchPurchaseOrdersIfPresent(pattern: String, fetchLimit: Int): List<SearchResultItemDto> {
        if (!tableExists("procurement", "purchase_orders")) return emptyList()
        return dsl.fetch(
            "SELECT id, number, status FROM procurement.purchase_orders WHERE number ILIKE ? ESCAPE '\\' ORDER BY id DESC LIMIT ?",
            pattern,
            fetchLimit
        ).map { r ->
            val num = r.get("number", String::class.java) ?: ""
            SearchResultItemDto(
                type = SearchResultType.PURCHASE_ORDER,
                id = r.get("id", Long::class.javaObjectType)!!,
                number = num,
                title = num,
                status = r.get("status", String::class.java)
            )
        }
    }

    fun searchSuppliersIfPresent(pattern: String, fetchLimit: Int): List<SearchResultItemDto> {
        if (!tableExists("procurement", "suppliers")) return emptyList()
        return dsl.fetch(
            "SELECT id, code, name, status FROM procurement.suppliers WHERE code ILIKE ? ESCAPE '\\' OR name ILIKE ? ESCAPE '\\' ORDER BY id DESC LIMIT ?",
            pattern,
            pattern,
            fetchLimit
        ).map { r ->
            SearchResultItemDto(
                type = SearchResultType.SUPPLIER,
                id = r.get("id", Long::class.javaObjectType)!!,
                number = r.get("code", String::class.java),
                title = r.get("name", String::class.java) ?: "",
                status = r.get("status", String::class.java)
            )
        }
    }

    fun searchDemandsIfPresent(pattern: String, fetchLimit: Int): List<SearchResultItemDto> {
        if (!tableExists("procurement", "demands")) return emptyList()
        return dsl.fetch(
            "SELECT id, number, title, status FROM procurement.demands WHERE number ILIKE ? ESCAPE '\\' OR title ILIKE ? ESCAPE '\\' ORDER BY id DESC LIMIT ?",
            pattern,
            pattern,
            fetchLimit
        ).map { r ->
            SearchResultItemDto(
                type = SearchResultType.DEMAND,
                id = r.get("id", Long::class.javaObjectType)!!,
                number = r.get("number", String::class.java),
                title = r.get("title", String::class.java) ?: "",
                status = r.get("status", String::class.java)
            )
        }
    }

    private fun taskAccessCondition(userId: Long, departmentId: Long?, canReadAny: Boolean) =
        if (canReadAny) {
            DSL.trueCondition()
        } else {
            val base = TASK_INITIATOR_ID.eq(userId)
                .or(TASK_ASSIGNEE_ID.eq(userId))
                .or(TASK_REVIEWER_ID.eq(userId))
                .orExists(
                    dsl.selectOne().from(TASK_PARTICIPANTS)
                        .where(TP_TASK_ID.eq(TASK_ID))
                        .and(TP_USER_ID.eq(userId))
                )
            if (departmentId != null) base.or(TASK_DEPARTMENT_ID.eq(departmentId)) else base
        }

    private fun likeIgnoreCase(field: org.jooq.Field<String>, pattern: String) =
        DSL.condition("{0} ILIKE {1} ESCAPE '\\'", field, DSL.inline(pattern))

    private fun truncate(value: String?): String? {
        if (value == null) return null
        return if (value.length > 200) value.substring(0, 200) else value
    }

    companion object {
        // planning.tasks
        private val TASKS = DSL.table(DSL.name("planning", "tasks"))
        private val TASK_ID = DSL.field(DSL.name("planning", "tasks", "id"), Long::class.javaObjectType)
        private val TASK_NUMBER = DSL.field(DSL.name("planning", "tasks", "number"), String::class.java)
        private val TASK_AREA = DSL.field(DSL.name("planning", "tasks", "area"), String::class.java)
        private val TASK_STATUS = DSL.field(DSL.name("planning", "tasks", "status"), String::class.java)
        private val TASK_PRIORITY = DSL.field(DSL.name("planning", "tasks", "priority"), String::class.java)
        private val TASK_TITLE = DSL.field(DSL.name("planning", "tasks", "title"), String::class.java)
        private val TASK_DESC = DSL.field(DSL.name("planning", "tasks", "description"), String::class.java)
        private val TASK_DUE_DATE = DSL.field(DSL.name("planning", "tasks", "due_date"), LocalDate::class.java)
        private val TASK_INITIATOR_ID = DSL.field(DSL.name("planning", "tasks", "initiator_id"), Long::class.javaObjectType)
        private val TASK_ASSIGNEE_ID = DSL.field(DSL.name("planning", "tasks", "assignee_id"), Long::class.javaObjectType)
        private val TASK_REVIEWER_ID = DSL.field(DSL.name("planning", "tasks", "reviewer_id"), Long::class.javaObjectType)
        private val TASK_DEPARTMENT_ID = DSL.field(DSL.name("planning", "tasks", "department_id"), Long::class.javaObjectType)

        // planning.task_participants
        private val TASK_PARTICIPANTS = DSL.table(DSL.name("planning", "task_participants"))
        private val TP_TASK_ID = DSL.field(DSL.name("planning", "task_participants", "task_id"), Long::class.javaObjectType)
        private val TP_USER_ID = DSL.field(DSL.name("planning", "task_participants", "user_id"), Long::class.javaObjectType)

        // planning.projects
        private val PROJECTS = DSL.table(DSL.name("planning", "projects"))
        private val PROJECT_ID = DSL.field(DSL.name("planning", "projects", "id"), Long::class.javaObjectType)
        private val PROJECT_NUMBER = DSL.field(DSL.name("planning", "projects", "number"), String::class.java)
        private val PROJECT_NAME = DSL.field(DSL.name("planning", "projects", "name"), String::class.java)
        private val PROJECT_DESC = DSL.field(DSL.name("planning", "projects", "description"), String::class.java)
        private val PROJECT_TYPE = DSL.field(DSL.name("planning", "projects", "project_type"), String::class.java)
        private val PROJECT_STATUS = DSL.field(DSL.name("planning", "projects", "status"), String::class.java)
        private val PROJECT_OWNER_ID = DSL.field(DSL.name("planning", "projects", "owner_id"), Long::class.javaObjectType)
        private val PROJECT_PLANNED_START = DSL.field(DSL.name("planning", "projects", "planned_start"), LocalDate::class.java)
        private val PROJECT_PLANNED_END = DSL.field(DSL.name("planning", "projects", "planned_end"), LocalDate::class.java)

        // planning.project_members
        private val PROJECT_MEMBERS = DSL.table(DSL.name("planning", "project_members"))
        private val PM_PROJECT_ID = DSL.field(DSL.name("planning", "project_members", "project_id"), Long::class.javaObjectType)
        private val PM_USER_ID = DSL.field(DSL.name("planning", "project_members", "user_id"), Long::class.javaObjectType)

        // planning.project_milestones
        private val PROJECT_MILESTONES = DSL.table(DSL.name("planning", "project_milestones"))
        private val MS_ID = DSL.field(DSL.name("planning", "project_milestones", "id"), Long::class.javaObjectType)
        private val MS_PROJECT_ID = DSL.field(DSL.name("planning", "project_milestones", "project_id"), Long::class.javaObjectType)
        private val MS_NAME = DSL.field(DSL.name("planning", "project_milestones", "name"), String::class.java)
        private val MS_PLANNED_AT = DSL.field(DSL.name("planning", "project_milestones", "planned_at"), LocalDate::class.java)
        private val MS_STATUS = DSL.field(DSL.name("planning", "project_milestones", "status"), String::class.java)

        // production.production_orders & materials
        private val PRODUCTION_ORDERS = DSL.table(DSL.name("production", "production_orders"))
        private val PROD_ORDER_ID = DSL.field(DSL.name("production", "production_orders", "id"), Long::class.javaObjectType)
        private val PROD_ORDER_NUMBER = DSL.field(DSL.name("production", "production_orders", "number"), String::class.java)
        private val PROD_ORDER_STATUS = DSL.field(DSL.name("production", "production_orders", "status"), String::class.java)
        private val PROD_ORDER_PLANNED_QTY = DSL.field(DSL.name("production", "production_orders", "planned_quantity"), Int::class.javaObjectType)
        private val PROD_ORDER_ACTUAL_QTY = DSL.field(DSL.name("production", "production_orders", "actual_quantity"), Int::class.javaObjectType)
        private val PROD_ORDER_DEPT_ID = DSL.field(DSL.name("production", "production_orders", "department_id"), Long::class.javaObjectType)
        private val PROD_ORDER_NOTES = DSL.field(DSL.name("production", "production_orders", "notes"), String::class.java)

        private val PRODUCTION_ORDER_MATERIALS = DSL.table(DSL.name("production", "production_order_materials"))
        private val POM_ID = DSL.field(DSL.name("production", "production_order_materials", "id"), Long::class.javaObjectType)
        private val POM_ORDER_ID = DSL.field(DSL.name("production", "production_order_materials", "order_id"), Long::class.javaObjectType)
        private val POM_NOM_ID = DSL.field(DSL.name("production", "production_order_materials", "nomenclature_id"), Long::class.javaObjectType)
        private val POM_REQUIRED_QTY = DSL.field(DSL.name("production", "production_order_materials", "required_quantity"), BigDecimal::class.java)
        private val POM_CONSUMED_QTY = DSL.field(DSL.name("production", "production_order_materials", "consumed_quantity"), BigDecimal::class.java)
        private val POM_UNIT = DSL.field(DSL.name("production", "production_order_materials", "unit"), String::class.java)

        // catalog.nomenclature
        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
        private val NOM_TYPE = DSL.field(DSL.name("catalog", "nomenclature", "type"), String::class.java)
        private val NOM_UNIT = DSL.field(DSL.name("catalog", "nomenclature", "unit"), String::class.java)
        private val NOM_ARTICLE = DSL.field(DSL.name("catalog", "nomenclature", "article"), String::class.java)
        private val NOM_ARCHIVED = DSL.field(DSL.name("catalog", "nomenclature", "archived"), Boolean::class.javaObjectType)
        private val NOM_MIN_STOCK = DSL.field(DSL.name("catalog", "nomenclature", "min_stock"), BigDecimal::class.java)
        private val NOM_CREATED_BY = DSL.field(DSL.name("catalog", "nomenclature", "created_by"), Long::class.javaObjectType)

        // wms.balance / position / storage_locations / receipts
        private val WMS_BALANCE = DSL.table(DSL.name("wms", "balance"))
        private val BAL_POSITION_ID = DSL.field(DSL.name("wms", "balance", "position_id"), Long::class.javaObjectType)
        private val BAL_PHYSICAL_QTY = DSL.field(DSL.name("wms", "balance", "physical_qty"), BigDecimal::class.java)
        private val BAL_RESERVED_QTY = DSL.field(DSL.name("wms", "balance", "reserved_qty"), BigDecimal::class.java)

        private val WMS_POSITION = DSL.table(DSL.name("wms", "position"))
        private val POS_ID = DSL.field(DSL.name("wms", "position", "id"), Long::class.javaObjectType)
        private val POS_LOCATION_ID = DSL.field(DSL.name("wms", "position", "location_id"), Long::class.javaObjectType)
        private val POS_NOM_ID = DSL.field(DSL.name("wms", "position", "nomenclature_id"), Long::class.javaObjectType)

        private val STORAGE_LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val LOC_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        private val LOC_WAREHOUSE_ID = DSL.field(DSL.name("wms", "storage_locations", "warehouse_id"), Long::class.javaObjectType)

        private val RECEIPTS = DSL.table(DSL.name("wms", "receipts"))
        private val RCPT_ID = DSL.field(DSL.name("wms", "receipts", "id"), Long::class.javaObjectType)
        private val RCPT_NUMBER = DSL.field(DSL.name("wms", "receipts", "number"), String::class.java)
        private val RCPT_SOURCE_REF = DSL.field(DSL.name("wms", "receipts", "source_ref"), String::class.java)
        private val RCPT_STATUS = DSL.field(DSL.name("wms", "receipts", "status"), String::class.java)
        private val RCPT_NOTE = DSL.field(DSL.name("wms", "receipts", "note"), String::class.java)

        // iam.users & iam.departments
        private val USERS = DSL.table(DSL.name("iam", "users"))
        private val USER_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        private val USER_LOGIN = DSL.field(DSL.name("iam", "users", "login"), String::class.java)
        private val USER_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)
        private val USER_EMAIL = DSL.field(DSL.name("iam", "users", "email"), String::class.java)
        private val USER_DEPT_ID = DSL.field(DSL.name("iam", "users", "department_id"), Long::class.javaObjectType)

        private val DEPARTMENTS = DSL.table(DSL.name("iam", "departments"))
        private val DEPT_ID = DSL.field(DSL.name("iam", "departments", "id"), Long::class.javaObjectType)
        private val DEPT_NAME = DSL.field(DSL.name("iam", "departments", "name"), String::class.java)

        // dms.documents
        private val DOCUMENTS = DSL.table(DSL.name("dms", "documents"))
        private val DOC_ID = DSL.field(DSL.name("dms", "documents", "id"), Long::class.javaObjectType)
        private val DOC_NUMBER = DSL.field(DSL.name("dms", "documents", "number"), String::class.java)
        private val DOC_NAME = DSL.field(DSL.name("dms", "documents", "name"), String::class.java)
        private val DOC_TYPE = DSL.field(DSL.name("dms", "documents", "doc_type"), String::class.java)
        private val DOC_DESC = DSL.field(DSL.name("dms", "documents", "description"), String::class.java)
        private val DOC_OWNER_ID = DSL.field(DSL.name("dms", "documents", "owner_id"), Long::class.javaObjectType)
        private val DOC_CONFIDENTIALITY = DSL.field(DSL.name("dms", "documents", "confidentiality"), String::class.java)

        // chat.task_chat_messages
        private val TASK_CHAT_MESSAGES = DSL.table(DSL.name("chat", "task_chat_messages"))
        private val MSG_ID = DSL.field(DSL.name("chat", "task_chat_messages", "id"), Long::class.javaObjectType)
        private val MSG_TASK_ID = DSL.field(DSL.name("chat", "task_chat_messages", "task_id"), Long::class.javaObjectType)
        private val MSG_CONTENT = DSL.field(DSL.name("chat", "task_chat_messages", "content"), String::class.java)
        private val MSG_REVOKED_AT = DSL.field(DSL.name("chat", "task_chat_messages", "revoked_at"), OffsetDateTime::class.java)

        // analytics.import_batches & export_log
        private val IMPORT_BATCHES = DSL.table(DSL.name("analytics", "import_batches"))
        private val IMP_ID = DSL.field(DSL.name("analytics", "import_batches", "id"), Long::class.javaObjectType)
        private val IMP_DOMAIN = DSL.field(DSL.name("analytics", "import_batches", "domain"), String::class.java)
        private val IMP_ACTOR_ID = DSL.field(DSL.name("analytics", "import_batches", "actor_id"), Long::class.javaObjectType)
        private val IMP_CLIENT_KEY = DSL.field(DSL.name("analytics", "import_batches", "client_key"), String::class.java)
        private val IMP_CONTENT_HASH = DSL.field(DSL.name("analytics", "import_batches", "content_hash"), String::class.java)
        private val IMP_IMPORTED_COUNT = DSL.field(DSL.name("analytics", "import_batches", "imported_count"), Int::class.javaObjectType)
        private val IMP_SKIPPED_COUNT = DSL.field(DSL.name("analytics", "import_batches", "skipped_count"), Int::class.javaObjectType)
        private val IMP_ERROR_COUNT = DSL.field(DSL.name("analytics", "import_batches", "error_count"), Int::class.javaObjectType)
        private val IMP_ERRORS_JSON = DSL.field(DSL.name("analytics", "import_batches", "errors_json"), JSONB::class.java)
        private val IMP_CREATED_AT = DSL.field(DSL.name("analytics", "import_batches", "created_at"), OffsetDateTime::class.java)

        private val EXPORT_LOG = DSL.table(DSL.name("analytics", "export_log"))
        private val EXP_DOMAIN = DSL.field(DSL.name("analytics", "export_log", "domain"), String::class.java)
        private val EXP_FORMAT = DSL.field(DSL.name("analytics", "export_log", "format"), String::class.java)
        private val EXP_ACTOR_ID = DSL.field(DSL.name("analytics", "export_log", "actor_id"), Long::class.javaObjectType)
        private val EXP_ROW_COUNT = DSL.field(DSL.name("analytics", "export_log", "row_count"), Int::class.javaObjectType)
        private val EXP_CREATED_AT = DSL.field(DSL.name("analytics", "export_log", "created_at"), OffsetDateTime::class.java)
    }
}
