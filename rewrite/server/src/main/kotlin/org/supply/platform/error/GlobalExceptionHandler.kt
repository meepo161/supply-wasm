package org.supply.platform.error

import com.fasterxml.jackson.databind.exc.MismatchedInputException
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.dao.DataAccessException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.multipart.MaxUploadSizeExceededException
import org.springframework.web.servlet.resource.NoResourceFoundException
import org.supply.platform.api.ApiError
import org.supply.platform.api.ApiErrorResponse
import java.util.UUID

@RestControllerAdvice
class GlobalExceptionHandler {

    private val logger = LoggerFactory.getLogger(GlobalExceptionHandler::class.java)

    @ExceptionHandler(AppException::class)
    fun handleAppException(ex: AppException, request: HttpServletRequest): ResponseEntity<ApiErrorResponse> {
        val builder = ResponseEntity.status(ex.status)
        if (ex.retryAfterSeconds != null) {
            builder.header(HttpHeaders.RETRY_AFTER, maxOf(1L, ex.retryAfterSeconds).toString())
        }
        return builder.body(
            ApiErrorResponse(
                error = ApiError(
                    code = ex.code,
                    message = ex.message,
                    details = ex.details
                ),
                traceId = currentTraceId(request)
            )
        )
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(
        ex: MethodArgumentNotValidException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> {
        val fieldErrors = ex.bindingResult.fieldErrors.associate { err ->
            err.field to (err.defaultMessage ?: "некорректное значение")
        }
        return errorResponse(
            status = HttpStatus.BAD_REQUEST,
            code = "VALIDATION_ERROR",
            message = "Ошибка проверки входных данных",
            details = mapOf("fields" to fieldErrors),
            request = request
        )
    }

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleUnreadable(
        ex: HttpMessageNotReadableException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> {
        val root = ex.cause
        val (code, message, details) = when (root) {
            is UnrecognizedPropertyException -> Triple(
                "UNKNOWN_FIELD",
                "Передано неизвестное поле: ${root.propertyName}",
                mapOf("field" to root.propertyName)
            )
            is MismatchedInputException -> {
                val field = root.path.joinToString(".") { it.fieldName ?: "[${it.index}]" }.ifBlank { "body" }
                Triple(
                    "VALIDATION_ERROR",
                    "Некорректный формат поля: $field",
                    mapOf("field" to field)
                )
            }
            else -> Triple("INVALID_JSON", "Некорректное тело запроса JSON", emptyMap<String, Any?>())
        }
        return errorResponse(HttpStatus.BAD_REQUEST, code, message, details, request)
    }

    @ExceptionHandler(MissingServletRequestParameterException::class)
    fun handleMissingParam(
        ex: MissingServletRequestParameterException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = errorResponse(
        status = HttpStatus.BAD_REQUEST,
        code = "VALIDATION_ERROR",
        message = "Отсутствует обязательный параметр: ${ex.parameterName}",
        details = mapOf("parameter" to ex.parameterName),
        request = request
    )

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun handleTypeMismatch(
        ex: MethodArgumentTypeMismatchException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = errorResponse(
        status = HttpStatus.BAD_REQUEST,
        code = "VALIDATION_ERROR",
        message = "Некорректное значение параметра: ${ex.name}",
        details = mapOf("parameter" to ex.name),
        request = request
    )

    @ExceptionHandler(HttpMediaTypeNotSupportedException::class)
    fun handleUnsupportedMedia(
        ex: HttpMediaTypeNotSupportedException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = errorResponse(
        status = HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        code = "UNSUPPORTED_MEDIA_TYPE",
        message = "Неподдерживаемый формат содержимого",
        request = request
    )

    @ExceptionHandler(HttpRequestMethodNotSupportedException::class)
    fun handleMethodNotAllowed(
        ex: HttpRequestMethodNotSupportedException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = errorResponse(
        status = HttpStatus.METHOD_NOT_ALLOWED,
        code = "METHOD_NOT_ALLOWED",
        message = "Метод не поддерживается",
        request = request
    )

    @ExceptionHandler(MaxUploadSizeExceededException::class)
    fun handlePayloadTooLarge(
        ex: MaxUploadSizeExceededException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = errorResponse(
        status = HttpStatus.PAYLOAD_TOO_LARGE,
        code = "PAYLOAD_TOO_LARGE",
        message = "Превышен допустимый размер запроса",
        request = request
    )

    @ExceptionHandler(NoResourceFoundException::class)
    fun handleNotFoundResource(
        ex: NoResourceFoundException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = errorResponse(
        status = HttpStatus.NOT_FOUND,
        code = "NOT_FOUND",
        message = "Ресурс не найден",
        request = request
    )

    @ExceptionHandler(AuthenticationException::class)
    fun handleAuthentication(
        ex: AuthenticationException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = errorResponse(
        status = HttpStatus.UNAUTHORIZED,
        code = "UNAUTHENTICATED",
        message = "Требуется аутентификация",
        request = request
    )

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(
        ex: AccessDeniedException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = errorResponse(
        status = HttpStatus.FORBIDDEN,
        code = "FORBIDDEN",
        message = "Недостаточно прав для выполнения операции",
        request = request
    )

    @ExceptionHandler(DataAccessException::class)
    fun handleDatabaseError(
        ex: DataAccessException,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> {
        val traceId = currentTraceId(request)
        logger.error("Database error traceId={} path={}", traceId, request.requestURI, ex)
        return errorResponse(
            status = HttpStatus.SERVICE_UNAVAILABLE,
            code = "DATABASE_UNAVAILABLE",
            message = "База данных временно недоступна",
            request = request
        )
    }

    @ExceptionHandler(Throwable::class)
    fun handleUnexpected(
        ex: Throwable,
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> {
        val traceId = currentTraceId(request)
        logger.error("Unexpected error traceId={} path={}", traceId, request.requestURI, ex)
        return errorResponse(
            status = HttpStatus.INTERNAL_SERVER_ERROR,
            code = "INTERNAL_ERROR",
            message = "Внутренняя ошибка сервера",
            request = request
        )
    }

    private fun errorResponse(
        status: HttpStatus,
        code: String,
        message: String,
        details: Map<String, Any?> = emptyMap(),
        request: HttpServletRequest
    ): ResponseEntity<ApiErrorResponse> = ResponseEntity.status(status).body(
        ApiErrorResponse(
            error = ApiError(code = code, message = message, details = details),
            traceId = currentTraceId(request)
        )
    )

    companion object {
        const val TRACE_ID_ATTRIBUTE = "supply.traceId"
        const val TRACE_ID_MDC_KEY = "traceId"

        fun currentTraceId(request: HttpServletRequest): String =
            (request.getAttribute(TRACE_ID_ATTRIBUTE) as? String)
                ?: MDC.get(TRACE_ID_MDC_KEY)
                ?: UUID.randomUUID().toString()
    }
}
