package org.supply.platform.error

import org.springframework.http.HttpStatus

open class AppException(
    val status: HttpStatus,
    val code: String,
    override val message: String,
    val details: Map<String, Any?> = emptyMap(),
    val retryAfterSeconds: Long? = null,
    cause: Throwable? = null
) : RuntimeException(message, cause)

class ValidationException(
    message: String,
    code: String = "VALIDATION_ERROR",
    details: Map<String, Any?> = emptyMap()
) : AppException(HttpStatus.BAD_REQUEST, code, message, details)

class UnauthenticatedException(
    message: String = "Требуется аутентификация",
    code: String = "UNAUTHENTICATED",
    details: Map<String, Any?> = emptyMap()
) : AppException(HttpStatus.UNAUTHORIZED, code, message, details)

class ForbiddenException(
    message: String = "Недостаточно прав для выполнения операции",
    code: String = "FORBIDDEN",
    details: Map<String, Any?> = emptyMap()
) : AppException(HttpStatus.FORBIDDEN, code, message, details)

class NotFoundException(
    message: String = "Объект не найден",
    code: String = "NOT_FOUND",
    details: Map<String, Any?> = emptyMap()
) : AppException(HttpStatus.NOT_FOUND, code, message, details)

class ConflictException(
    message: String,
    code: String = "CONFLICT",
    details: Map<String, Any?> = emptyMap()
) : AppException(HttpStatus.CONFLICT, code, message, details)

class RateLimitException(
    message: String = "Превышен лимит запросов. Повторите попытку позже",
    retryAfterSeconds: Long,
    code: String = "RATE_LIMITED",
    details: Map<String, Any?> = emptyMap()
) : AppException(HttpStatus.TOO_MANY_REQUESTS, code, message, details, retryAfterSeconds = retryAfterSeconds)

class ServiceUnavailableException(
    message: String = "Сервис временно недоступен",
    code: String = "SERVICE_UNAVAILABLE",
    details: Map<String, Any?> = emptyMap(),
    cause: Throwable? = null
) : AppException(HttpStatus.SERVICE_UNAVAILABLE, code, message, details, cause = cause)
