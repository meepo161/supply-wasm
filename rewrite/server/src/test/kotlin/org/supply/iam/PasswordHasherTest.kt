package org.supply.iam

import org.junit.jupiter.api.Test
import org.supply.iam.internal.PasswordHasher
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PasswordHasherTest {

    private val hasher = PasswordHasher(cost = 4) // Fast cost for unit tests; production defaults to 12.

    @Test
    fun `default cost is 12`() {
        val defaultHasher = PasswordHasher()
        val hash = defaultHasher.hash("StrongPass123!")
        assertTrue(hash.startsWith("\$2a\$12\$") || hash.startsWith("\$2b\$12\$"))
        assertTrue(defaultHasher.verify("StrongPass123!", hash))
        assertFalse(defaultHasher.verify("WrongPass123!", hash))
    }

    @Test
    fun `verify rejects blank or malformed hashes`() {
        assertFalse(hasher.verify("password", ""))
        assertFalse(hasher.verify("password", "not-a-bcrypt-hash"))
    }

    @Test
    fun `needsRehash detects lower bcrypt cost`() {
        val lowCostHash = hasher.hash("StrongPass123!")
        val prodHasher = PasswordHasher(cost = 12)
        assertTrue(prodHasher.needsRehash(lowCostHash))
        assertFalse(hasher.needsRehash(lowCostHash))
    }
}
