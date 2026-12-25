package org.supply.iam.internal

import at.favre.lib.crypto.bcrypt.BCrypt
import org.springframework.stereotype.Component

@Component
class PasswordHasher(
    private val cost: Int = DEFAULT_COST
) {
    private val dummyHash: String by lazy {
        hash("dummy-timing-equalization-password-never-matches")
    }

    fun hash(password: String): String =
        BCrypt.withDefaults().hashToString(cost, password.toCharArray())

    fun verify(password: String, hash: String): Boolean {
        if (hash.isBlank()) return false
        return try {
            BCrypt.verifyer().verify(password.toCharArray(), hash).verified
        } catch (_: Exception) {
            false
        }
    }

    fun verifyDummy(password: String) {
        verify(password, dummyHash)
    }

    fun needsRehash(hash: String): Boolean {
        val parts = hash.split('$')
        if (parts.size < 4) return false
        val currentCost = parts[2].toIntOrNull() ?: return false
        return currentCost < cost
    }

    companion object {
        const val DEFAULT_COST = 12
    }
}
