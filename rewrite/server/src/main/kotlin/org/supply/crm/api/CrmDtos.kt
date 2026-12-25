package org.supply.crm.api

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

/**
 * Контракты вертикального среза crm: контрагенты и контакты (F149–F152).
 * Идентификаторы bigint передаются десятичными строками без локального форматирования
 * (docs/rewrite/09_API_SPECIFICATION.md).
 */

enum class CounterpartyKind {
    CUSTOMER,
    PARTNER,
    SUPPLIER,
    OTHER
}

data class CounterpartyContactDto(
    val id: String,
    val counterpartyId: String,
    val fullName: String,
    val position: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val isPrimary: Boolean = false,
    val notes: String? = null
)

data class CounterpartyDto(
    val id: String,
    val name: String,
    val kind: CounterpartyKind = CounterpartyKind.CUSTOMER,
    val inn: String? = null,
    val kpp: String? = null,
    val ogrn: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val notes: String? = null,
    val archived: Boolean = false,
    val createdBy: String,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val version: Long = 0,
    val contacts: List<CounterpartyContactDto> = emptyList()
)

data class CreateCounterpartyRequest(
    @field:NotBlank(message = "Наименование контрагента обязательно")
    @field:Size(max = 255, message = "Наименование не должно превышать 255 символов")
    val name: String,
    val kind: CounterpartyKind = CounterpartyKind.CUSTOMER,
    @field:Size(max = 20, message = "ИНН не должен превышать 20 символов")
    val inn: String? = null,
    @field:Size(max = 20, message = "КПП не должен превышать 20 символов")
    val kpp: String? = null,
    @field:Size(max = 20, message = "ОГРН не должен превышать 20 символов")
    val ogrn: String? = null,
    @field:Size(max = 255, message = "Email не должен превышать 255 символов")
    val email: String? = null,
    @field:Size(max = 64, message = "Телефон не должен превышать 64 символа")
    val phone: String? = null,
    val address: String? = null,
    val notes: String? = null
)

data class UpdateCounterpartyRequest(
    @field:NotBlank(message = "Наименование контрагента обязательно")
    @field:Size(max = 255, message = "Наименование не должно превышать 255 символов")
    val name: String,
    @field:NotNull(message = "Вид контрагента обязателен")
    val kind: CounterpartyKind,
    @field:Size(max = 20, message = "ИНН не должен превышать 20 символов")
    val inn: String? = null,
    @field:Size(max = 20, message = "КПП не должен превышать 20 символов")
    val kpp: String? = null,
    @field:Size(max = 20, message = "ОГРН не должен превышать 20 символов")
    val ogrn: String? = null,
    @field:Size(max = 255, message = "Email не должен превышать 255 символов")
    val email: String? = null,
    @field:Size(max = 64, message = "Телефон не должен превышать 64 символа")
    val phone: String? = null,
    val address: String? = null,
    val notes: String? = null,
    val archived: Boolean = false,
    @field:NotNull(message = "Версия обязательна")
    val version: Long
)

data class CreateCounterpartyContactRequest(
    @field:NotBlank(message = "ФИО контакта обязательно")
    @field:Size(max = 255, message = "ФИО не должно превышать 255 символов")
    val fullName: String,
    @field:Size(max = 128, message = "Должность не должна превышать 128 символов")
    val position: String? = null,
    @field:Size(max = 255, message = "Email не должен превышать 255 символов")
    val email: String? = null,
    @field:Size(max = 64, message = "Телефон не должен превышать 64 символа")
    val phone: String? = null,
    val isPrimary: Boolean = false,
    val notes: String? = null
)
