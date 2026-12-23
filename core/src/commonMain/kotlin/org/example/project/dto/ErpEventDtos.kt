package org.example.project.dto

import kotlinx.serialization.Serializable

@Serializable
enum class ErpEventDomain {
    TASK,
    PROJECT,
    WMS,
    DEMAND,
    SUPPLIER,
    PRODUCTION,
    BOM,
    DOCUMENT,
    APPROVAL,
    ADMIN,
    PRESENCE,
    CHAT,
    NOTIFICATION
}

@Serializable
data class ErpEventDto(
    val domain: ErpEventDomain,
    val action: String,
    val entityId: Long? = null,
    val version: String? = null
)

@Serializable
data class OnlineUserDto(
    val id: Long,
    val login: String,
    val fullName: String
)

@Serializable
data class PresenceSnapshotDto(
    val onlineUserIds: List<Long> = emptyList(),
    val onlineUsers: List<OnlineUserDto> = emptyList()
)
