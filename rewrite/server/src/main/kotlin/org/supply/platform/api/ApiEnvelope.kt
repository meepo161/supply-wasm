package org.supply.platform.api

import com.fasterxml.jackson.annotation.JsonInclude

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ApiResponse<T>(
    val success: Boolean = true,
    val data: T
)

data class PageResponse<T>(
    val items: List<T>,
    val nextCursor: String? = null
)

data class ApiError(
    val code: String,
    val message: String,
    val details: Map<String, Any?> = emptyMap()
)

data class ApiErrorResponse(
    val success: Boolean = false,
    val error: ApiError,
    val traceId: String
)
