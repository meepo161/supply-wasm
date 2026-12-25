package org.supply.approval.api

import org.supply.platform.security.SubjectPrincipal

/**
 * Порт адаптера целевого объекта согласования (06, 07, APPR-001).
 * Другие модули (procurement, production, wms, dms) регистрируют реализацию как Spring bean.
 */
interface ApprovalTargetPort {
    val targetType: String

    /** Проверяет право запуска маршрута и возвращает текущую версию объекта. */
    fun ensureStartAllowed(targetId: Long, principal: SubjectPrincipal): Long

    /** Проверяет право чтения целевого объекта и маршрута. */
    fun ensureReadAllowed(targetId: Long, principal: SubjectPrincipal)

    /** Возвращает актуальную версию целевого объекта для защиты от устаревших решений. */
    fun currentTargetVersion(targetId: Long): Long

    /** Атомарно применяет результат полного одобрения с проверкой версии. */
    fun completeApproval(targetId: Long, expectedVersion: Long, decidedBy: Long)
}
