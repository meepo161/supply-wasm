package org.supply.assistant.api

import org.supply.platform.security.SubjectPrincipal

data class AssistantStepResult(
    val status: String,
    val entityType: String? = null,
    val entityId: String? = null,
    val message: String,
    val navigationTarget: String? = null
)

/**
 * Port for executing confirmed assistant draft steps against real ERP domains.
 * Keeps org.supply.assistant decoupled from internal packages of other modules.
 */
interface AssistantDomainPort {
    fun findSupplierByInnOrName(inn: String?, name: String): Long?
    fun createSupplier(actor: SubjectPrincipal, supplier: AssistantDraftSupplierDto): Long
    fun findNomenclatureByCode(code: String): Long?
    fun createNomenclature(actor: SubjectPrincipal, line: AssistantDraftLineDto): Long
    fun executeAction(actor: SubjectPrincipal, action: AssistantActionDto): AssistantStepResult
    fun searchEntities(actor: SubjectPrincipal, query: String): List<String>
}
