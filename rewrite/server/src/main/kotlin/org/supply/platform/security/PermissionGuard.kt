package org.supply.platform.security

import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.UnauthenticatedException

@Component
class PermissionGuard {

    fun currentSubject(): SubjectPrincipal {
        val authentication = SecurityContextHolder.getContext().authentication
        val principal = authentication?.principal as? SubjectPrincipal
            ?: throw UnauthenticatedException()
        if (!principal.active) {
            throw UnauthenticatedException("Учётная запись деактивирована", code = "ACCOUNT_DISABLED")
        }
        return principal
    }

    fun requirePermission(resource: String, action: String): SubjectPrincipal {
        val subject = currentSubject()
        if (!subject.hasPermission(resource, action)) {
            throw ForbiddenException(
                message = "Недостаточно прав: $resource:$action",
                details = mapOf("resource" to resource, "action" to action)
            )
        }
        return subject
    }

    fun requireAnyPermission(vararg required: Pair<String, String>): SubjectPrincipal {
        val subject = currentSubject()
        if (required.none { (resource, action) -> subject.hasPermission(resource, action) }) {
            throw ForbiddenException(
                message = "Недостаточно прав для выполнения операции"
            )
        }
        return subject
    }
}
