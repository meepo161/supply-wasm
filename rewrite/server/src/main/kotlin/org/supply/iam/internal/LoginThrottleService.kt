package org.supply.iam.internal

import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.OffsetDateTime
import java.time.ZoneOffset

data class ThrottleDecision(
    val blocked: Boolean,
    val retryAfterSeconds: Long = 0L
)

@Service
class LoginThrottleService(
    private val dsl: DSLContext,
    private val clock: Clock
) {
    fun isBlocked(normalizedLogin: String, ipAddress: String): ThrottleDecision {
        return dsl.transactionResult { configuration ->
            val ctx = DSL.using(configuration)
            val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
            val cutoff = now.minusMinutes(WINDOW_MINUTES)
            val account = evaluate(ctx, NORMALIZED_LOGIN.eq(normalizedLogin), MAX_FAILED_ATTEMPTS, cutoff, now)
            if (account.blocked) {
                account
            } else {
                evaluate(ctx, IP_ADDRESS.eq(ipAddress), MAX_FAILED_ATTEMPTS_PER_IP, cutoff, now)
            }
        }
    }

    fun recordFailure(normalizedLogin: String, ipAddress: String) {
        dsl.transactionResult { configuration ->
            val ctx = DSL.using(configuration)
            val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
            val cutoff = now.minusMinutes(WINDOW_MINUTES)
            ctx.deleteFrom(LOGIN_ATTEMPTS)
                .where(NORMALIZED_LOGIN.eq(normalizedLogin))
                .and(IP_ADDRESS.eq(ipAddress))
                .and(ATTEMPTED_AT.lessThan(cutoff))
                .execute()
            ctx.insertInto(LOGIN_ATTEMPTS)
                .set(NORMALIZED_LOGIN, normalizedLogin)
                .set(IP_ADDRESS, ipAddress)
                .set(ATTEMPTED_AT, now)
                .execute()
        }
    }

    fun clearAccountFailures(normalizedLogin: String) {
        dsl.deleteFrom(LOGIN_ATTEMPTS)
            .where(NORMALIZED_LOGIN.eq(normalizedLogin))
            .execute()
    }

    private fun evaluate(
        ctx: DSLContext,
        condition: Condition,
        threshold: Int,
        cutoff: OffsetDateTime,
        now: OffsetDateTime
    ): ThrottleDecision {
        val count = ctx.fetchCount(
            ctx.selectFrom(LOGIN_ATTEMPTS)
                .where(condition)
                .and(ATTEMPTED_AT.greaterOrEqual(cutoff))
        )
        if (count < threshold) {
            return ThrottleDecision(blocked = false)
        }
        val lastAttempt = ctx.select(DSL.max(ATTEMPTED_AT))
            .from(LOGIN_ATTEMPTS)
            .where(condition)
            .and(ATTEMPTED_AT.greaterOrEqual(cutoff))
            .fetchOneInto(OffsetDateTime::class.java)
        val retryAfter = if (lastAttempt != null) {
            val elapsed = Duration.between(lastAttempt, now).seconds
            maxOf(1L, LOCKOUT_SECONDS - elapsed)
        } else {
            LOCKOUT_SECONDS
        }
        return ThrottleDecision(blocked = true, retryAfterSeconds = retryAfter)
    }

    companion object {
        const val MAX_FAILED_ATTEMPTS = 5
        const val MAX_FAILED_ATTEMPTS_PER_IP = 30
        const val WINDOW_MINUTES = 15L
        const val LOCKOUT_MINUTES = 15L
        private val LOCKOUT_SECONDS = LOCKOUT_MINUTES * 60

        private val LOGIN_ATTEMPTS = DSL.table(DSL.name("iam", "login_attempts"))
        private val NORMALIZED_LOGIN = DSL.field(DSL.name("normalized_login"), String::class.java)
        private val IP_ADDRESS = DSL.field(DSL.name("ip_address"), String::class.java)
        private val ATTEMPTED_AT = DSL.field(DSL.name("attempted_at"), OffsetDateTime::class.java)
    }
}
