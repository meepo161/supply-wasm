package org.supply.platform.security

import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import java.util.UUID

data class SubjectPrincipal(
    val userId: Long,
    val login: String,
    val fullName: String,
    val email: String?,
    val departmentId: Long?,
    val active: Boolean,
    val version: Long,
    val roleIds: Set<Long>,
    val permissions: Set<String>,
    val sessionId: UUID,
    val csrfToken: String
) : UserDetails {

    fun hasPermission(resource: String, action: String): Boolean {
        if (!active) return false
        val exact = "$resource:$action"
        val resourceWildcard = "$resource:*"
        val actionWildcard = "*:$action"
        return "*:*" in permissions ||
            "*" in permissions ||
            exact in permissions ||
            resourceWildcard in permissions ||
            actionWildcard in permissions
    }

    override fun getAuthorities(): Collection<GrantedAuthority> =
        permissions.map { SimpleGrantedAuthority("PERM_$it") }

    override fun getPassword(): String = ""

    override fun getUsername(): String = login

    override fun isAccountNonExpired(): Boolean = active

    override fun isAccountNonLocked(): Boolean = active

    override fun isCredentialsNonExpired(): Boolean = active

    override fun isEnabled(): Boolean = active
}
