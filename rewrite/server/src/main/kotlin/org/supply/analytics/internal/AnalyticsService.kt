package org.supply.analytics.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.analytics.api.AnalyticsSummaryDto
import org.supply.analytics.api.CalendarEventDto
import org.supply.analytics.api.CsvImportRequest
import org.supply.analytics.api.CsvImportResultDto
import org.supply.analytics.api.DepartmentQueueDto
import org.supply.analytics.api.ImportBatchDto
import org.supply.analytics.api.SearchGroupDto
import org.supply.analytics.api.SearchResponse
import org.supply.analytics.api.SearchResultType
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.HexFormat

@Service
class AnalyticsService(
    private val repository: AnalyticsRepository,
    private val auditPort: AuditPort,
    private val clock: Clock
) {

    // --- F001: GET /api/v1/analytics/summary ---

    @Transactional(readOnly = true)
    fun summary(principal: SubjectPrincipal): AnalyticsSummaryDto {
        val today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
        val canTasks = principal.hasPermission("tasks", "read_any")
        val canProjects = principal.hasPermission("projects", "read_any")
        val canDemands = principal.hasPermission("demands", "read_any")
        val canSuppliers = principal.hasPermission("suppliers", "read_any")
        val canProd = principal.hasPermission("production", "read")
        val canWms = principal.hasPermission("wms", "read")

        return AnalyticsSummaryDto(
            totalTasks = if (canTasks) repository.countTasks() else 0,
            openTasks = if (canTasks) repository.countOpenTasks() else 0,
            overdueTasks = if (canTasks) repository.countOverdueTasks(today) else 0,
            totalProjects = if (canProjects) repository.countProjects() else 0,
            activeProjects = if (canProjects) repository.countActiveProjects() else 0,
            totalDemands = if (canDemands) repository.countDemandsIfPresent() else 0,
            pendingDemands = if (canDemands) repository.countPendingDemandsIfPresent() else 0,
            totalPurchaseOrders = if (canSuppliers) repository.countPurchaseOrdersIfPresent() else 0,
            activeProductionOrders = if (canProd) repository.countActiveProductionOrders() else 0,
            lowStockCount = if (canWms) repository.countLowStockNomenclature() else 0
        )
    }

    // --- F002: GET /api/v1/analytics/calendar ---

    @Transactional(readOnly = true)
    fun calendar(principal: SubjectPrincipal): List<CalendarEventDto> {
        val events = mutableListOf<CalendarEventDto>()
        events += repository.fetchTaskCalendarEvents(
            userId = principal.userId,
            canReadAny = principal.hasPermission("tasks", "read_any"),
            limit = 200
        )
        if (principal.hasPermission("projects", "read_any")) {
            events += repository.fetchProjectCalendarEvents(limit = 100)
            events += repository.fetchMilestoneCalendarEvents(limit = 100)
        }
        return events.sortedBy { it.date }
    }

    // --- F003: GET /api/v1/analytics/export/{domain}.csv ---

    @Transactional
    fun exportCsv(domain: String, principal: SubjectPrincipal, traceId: String): String {
        val normalized = domain.trim().lowercase()
        val sb = StringBuilder()
        val rowCount: Int
        when (normalized) {
            "tasks" -> {
                requirePermission(principal, "tasks", "read_any")
                sb.appendLine("id,number,area,status,priority,title,due_date")
                val rows = repository.fetchTasksForExport(1000)
                rowCount = rows.size
                rows.forEach { cols ->
                    sb.appendLine(
                        "${cols[0] ?: ""},${csvCell(cols[1])},${csvCell(cols[2])},${csvCell(cols[3])},${csvCell(cols[4])},${csvCell(cols[5])},${cols[6] ?: ""}"
                    )
                }
            }
            "projects" -> {
                requirePermission(principal, "projects", "read_any")
                sb.appendLine("id,number,status,type,name,planned_start,planned_end")
                val rows = repository.fetchProjectsForExport(1000)
                rowCount = rows.size
                rows.forEach { cols ->
                    sb.appendLine(
                        "${cols[0] ?: ""},${csvCell(cols[1])},${csvCell(cols[2])},${csvCell(cols[3])},${csvCell(cols[4])},${cols[5] ?: ""},${cols[6] ?: ""}"
                    )
                }
            }
            "stock" -> {
                requirePermission(principal, "wms", "read")
                sb.appendLine("warehouse_id,location_id,nomenclature_id,code,name,physical_qty,reserved_qty")
                val rows = repository.fetchStockForExport(2000)
                rowCount = rows.size
                rows.forEach { cols ->
                    sb.appendLine(
                        "${cols[0] ?: ""},${cols[1] ?: ""},${cols[2] ?: ""},${csvCell(cols[3])},${csvCell(cols[4])},${cols[5] ?: ""},${cols[6] ?: ""}"
                    )
                }
            }
            else -> throw ValidationException(
                message = "Неподдерживаемый домен экспорта: $domain",
                code = "UNSUPPORTED_EXPORT_DOMAIN",
                details = mapOf("domain" to domain)
            )
        }

        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        repository.recordExportLog(normalized, "CSV", principal.userId, rowCount, now)
        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "EXPORT_CSV",
                entityType = "ANALYTICS",
                entityId = 0L,
                traceId = traceId,
                details = mapOf("domain" to normalized, "rowCount" to rowCount)
            )
        )
        return sb.toString()
    }

    // --- F165: GET /api/v1/analytics/print/production-order/{id} ---

    @Transactional
    fun renderProductionOrderPrintHtml(orderId: Long, principal: SubjectPrincipal, traceId: String): String {
        requirePermission(principal, "production", "read")
        val order = repository.fetchProductionOrderForPrint(orderId)
            ?: throw NotFoundException(
                message = "Производственный заказ $orderId не найден",
                code = "PRODUCTION_ORDER_NOT_FOUND",
                details = mapOf("id" to orderId)
            )

        val escapedNumber = escapeHtml(order.number)
        val escapedStatus = escapeHtml(order.status)
        val rowsHtml = order.materials.joinToString("\n") { m ->
            "<tr><td>${escapeHtml(m.code)}</td><td>${escapeHtml(m.name)}</td><td>${escapeHtml(m.requiredQuantity)}</td><td>${escapeHtml(m.consumedQuantity)}</td><td>${escapeHtml(m.unit)}</td></tr>"
        }

        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        repository.recordExportLog("production-order:$orderId", "HTML", principal.userId, order.materials.size, now)
        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRINT_PRODUCTION_ORDER",
                entityType = "PRODUCTION_ORDER",
                entityId = orderId,
                traceId = traceId,
                details = mapOf("orderNumber" to order.number)
            )
        )

        return """
            <!DOCTYPE html>
            <html lang="ru"><head><meta charset="utf-8"><title>Заказ $escapedNumber</title>
            <style>body{font-family:sans-serif;padding:24px}table{border-collapse:collapse;width:100%}th,td{border:1px solid #ccc;padding:6px;text-align:left}</style>
            </head><body>
            <h1>Производственный заказ № $escapedNumber</h1>
            <p>Статус: $escapedStatus | План: ${order.plannedQuantity} | Факт: ${order.actualQuantity ?: 0}</p>
            <table><thead><tr><th>Код</th><th>Наименование</th><th>План</th><th>Факт</th><th>Ед.</th></tr></thead>
            <tbody>$rowsHtml</tbody></table>
            <script>window.print && setTimeout(()=>window.print(), 300);</script>
            </body></html>
        """.trimIndent()
    }

    // --- F166: POST /api/v1/analytics/import/nomenclature ---

    @Transactional
    fun importNomenclatureCsv(
        request: CsvImportRequest,
        principal: SubjectPrincipal,
        clientKey: String?,
        traceId: String
    ): CsvImportResultDto {
        requirePermission(principal, "wms", "manage")
        val normalizedKey = clientKey?.trim()?.takeIf { it.isNotEmpty() }
        val contentHash = sha256(request.csvContent)

        if (normalizedKey != null) {
            val existing = repository.findImportBatchByClientKey(principal.userId, DOMAIN_NOMENCLATURE, normalizedKey)
            if (existing != null) {
                if (existing.contentHash != contentHash) {
                    throw ConflictException(
                        message = "Ключ идемпотентности уже использован с другим содержимым CSV",
                        code = "IDEMPOTENCY_CONFLICT"
                    )
                }
                return CsvImportResultDto(
                    importedCount = existing.importedCount,
                    skippedCount = existing.skippedCount,
                    errors = existing.errors
                )
            }
        }

        val lines = request.csvContent.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) {
            return CsvImportResultDto(importedCount = 0, skippedCount = 0, errors = emptyList())
        }

        val delimiter = detectDelimiter(lines.first())
        var imported = 0
        var skipped = 0
        val errors = mutableListOf<String>()

        for ((idx, line) in lines.withIndex()) {
            if (idx == 0 && line.lowercase().startsWith("code")) continue
            val parts = parseCsvRow(line, delimiter)
            if (parts.size < 2 || parts[0].isBlank() || parts[1].isBlank()) {
                errors += "Строка ${idx + 1}: ожидается минимум code${delimiter}name"
                skipped++
                continue
            }
            val code = parts[0]
            val name = parts[1]
            val rawType = parts.getOrNull(2)?.uppercase()?.takeIf { it.isNotBlank() }
            val type = when {
                rawType == null -> "MATERIAL"
                rawType in VALID_NOMENCLATURE_TYPES -> rawType
                else -> {
                    errors += "Строка ${idx + 1}: неизвестный тип '$rawType', использован MATERIAL"
                    "MATERIAL"
                }
            }
            val unit = parts.getOrNull(3)?.ifBlank { "шт" } ?: "шт"
            if (repository.nomenclatureCodeExists(code)) {
                skipped++
                continue
            }
            repository.insertNomenclature(code = code, name = name, type = type, unit = unit, createdBy = principal.userId)
            imported++
        }

        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        repository.recordImportBatch(
            domain = DOMAIN_NOMENCLATURE,
            actorId = principal.userId,
            clientKey = normalizedKey,
            contentHash = contentHash,
            importedCount = imported,
            skippedCount = skipped,
            errors = errors,
            now = now
        )
        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "NOMENCLATURE_CSV_IMPORT",
                entityType = "NOMENCLATURE",
                entityId = 0L,
                traceId = traceId,
                details = mapOf("imported" to imported, "skipped" to skipped, "errors" to errors.size)
            )
        )

        return CsvImportResultDto(importedCount = imported, skippedCount = skipped, errors = errors)
    }

    @Transactional(readOnly = true)
    fun listImportBatches(domain: String?, principal: SubjectPrincipal, limit: Int): List<ImportBatchDto> {
        requirePermission(principal, "wms", "read")
        return repository.listImportBatches(domain, limit)
    }

    // --- F167: GET /api/v1/analytics/executive-queues ---

    @Transactional(readOnly = true)
    fun getExecutiveQueues(principal: SubjectPrincipal): List<DepartmentQueueDto> {
        requirePermission(principal, "tasks", "read")
        val today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
        return repository.fetchExecutiveQueues(today)
    }

    // --- F292: GET /api/v1/search ---

    @Transactional(readOnly = true)
    fun search(query: String, limit: Int, principal: SubjectPrincipal): SearchResponse {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            throw ValidationException(
                message = "Поисковый запрос обязателен",
                code = "VALIDATION_ERROR",
                details = mapOf("q" to "required")
            )
        }
        if (trimmed.length > 200) {
            throw ValidationException(
                message = "Поисковый запрос слишком длинный (максимум 200 символов)",
                code = "VALIDATION_ERROR",
                details = mapOf("q" to "too_long")
            )
        }
        val effectiveLimit = limit.coerceIn(1, 50)
        val fetchLimit = effectiveLimit + 1
        val pattern = "%${escapeLike(trimmed)}%"
        val deptId = repository.findUserDepartmentId(principal.userId)
        val groups = mutableListOf<SearchGroupDto>()

        val projects = repository.searchProjects(
            pattern = pattern,
            userId = principal.userId,
            canReadAny = principal.hasPermission("projects", "read_any"),
            fetchLimit = fetchLimit
        )
        groups += SearchGroupDto(SearchResultType.PROJECT, projects.take(effectiveLimit), projects.size > effectiveLimit)

        val tasks = repository.searchTasks(
            pattern = pattern,
            userId = principal.userId,
            departmentId = deptId,
            canReadAny = principal.hasPermission("tasks", "read_any"),
            fetchLimit = fetchLimit
        )
        groups += SearchGroupDto(SearchResultType.TASK, tasks.take(effectiveLimit), tasks.size > effectiveLimit)

        if (principal.hasPermission("users", "read_any")) {
            val users = repository.searchUsers(pattern, fetchLimit)
            groups += SearchGroupDto(SearchResultType.USER, users.take(effectiveLimit), users.size > effectiveLimit)
        }

        if (principal.hasPermission("documents", "read") || principal.hasPermission("documents", "read_any")) {
            val docs = repository.searchDocuments(
                pattern = pattern,
                userId = principal.userId,
                canReadAny = principal.hasPermission("documents", "read_any"),
                fetchLimit = fetchLimit
            )
            groups += SearchGroupDto(SearchResultType.DOCUMENT, docs.take(effectiveLimit), docs.size > effectiveLimit)
        }

        if (principal.hasPermission("wms", "read") || principal.hasPermission("bom", "read_any")) {
            val nom = repository.searchNomenclature(pattern, fetchLimit)
            groups += SearchGroupDto(SearchResultType.NOMENCLATURE, nom.take(effectiveLimit), nom.size > effectiveLimit)
        }

        val messages = repository.searchTaskMessages(
            pattern = pattern,
            userId = principal.userId,
            departmentId = deptId,
            canReadAny = principal.hasPermission("tasks", "read_any"),
            fetchLimit = fetchLimit
        )
        groups += SearchGroupDto(SearchResultType.MESSAGE, messages.take(effectiveLimit), messages.size > effectiveLimit)

        if (principal.hasPermission("suppliers", "read")) {
            val pos = repository.searchPurchaseOrdersIfPresent(pattern, fetchLimit)
            groups += SearchGroupDto(SearchResultType.PURCHASE_ORDER, pos.take(effectiveLimit), pos.size > effectiveLimit)

            val suppliers = repository.searchSuppliersIfPresent(pattern, fetchLimit)
            groups += SearchGroupDto(SearchResultType.SUPPLIER, suppliers.take(effectiveLimit), suppliers.size > effectiveLimit)
        }

        if (principal.hasPermission("demands", "read")) {
            val demands = repository.searchDemandsIfPresent(pattern, fetchLimit)
            groups += SearchGroupDto(SearchResultType.DEMAND, demands.take(effectiveLimit), demands.size > effectiveLimit)
        }

        if (principal.hasPermission("wms", "read")) {
            val receipts = repository.searchReceipts(pattern, fetchLimit)
            groups += SearchGroupDto(SearchResultType.RECEIPT, receipts.take(effectiveLimit), receipts.size > effectiveLimit)
        }

        if (principal.hasPermission("production", "read")) {
            val prodOrders = repository.searchProductionOrders(pattern, fetchLimit)
            groups += SearchGroupDto(SearchResultType.PRODUCTION_ORDER, prodOrders.take(effectiveLimit), prodOrders.size > effectiveLimit)
        }

        return SearchResponse(query = trimmed, limit = effectiveLimit, groups = groups)
    }

    private fun requirePermission(principal: SubjectPrincipal, resource: String, action: String) {
        if (!principal.hasPermission(resource, action)) {
            throw ForbiddenException(
                message = "Недостаточно прав: $resource:$action",
                details = mapOf("resource" to resource, "action" to action)
            )
        }
    }

    companion object {
        const val DOMAIN_NOMENCLATURE = "NOMENCLATURE"

        val VALID_NOMENCLATURE_TYPES: Set<String> = setOf(
            "RAW_MATERIAL", "MATERIAL", "PURCHASED_COMPONENT", "STANDARD_PRODUCT",
            "OWN_UNIT", "ASSEMBLY", "FINISHED_PRODUCT", "TOOL",
            "EQUIPMENT", "CONSUMABLE", "SERVICE", "KIT"
        )

        private val CSV_FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r')

        fun csvCell(value: String?): String {
            if (value == null) return ""
            val neutralized = if (value.isNotEmpty() && value[0] in CSV_FORMULA_PREFIXES) "'$value" else value
            val escaped = neutralized.replace("\"", "\"\"")
            return "\"$escaped\""
        }

        fun escapeHtml(value: String): String =
            value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;")

        fun escapeLike(value: String): String =
            value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")

        fun detectDelimiter(sampleLine: String): Char = when {
            sampleLine.contains(';') -> ';'
            sampleLine.contains('\t') -> '\t'
            else -> ','
        }

        fun parseCsvRow(line: String, delimiter: Char): List<String> {
            val result = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' -> {
                        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                            current.append('"')
                            i++
                        } else {
                            inQuotes = !inQuotes
                        }
                    }
                    ch == delimiter && !inQuotes -> {
                        result += current.toString().trim()
                        current.clear()
                    }
                    else -> current.append(ch)
                }
                i++
            }
            result += current.toString().trim()
            return result
        }

        fun sha256(input: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            return HexFormat.of().formatHex(md.digest(input.toByteArray(StandardCharsets.UTF_8)))
        }
    }
}
