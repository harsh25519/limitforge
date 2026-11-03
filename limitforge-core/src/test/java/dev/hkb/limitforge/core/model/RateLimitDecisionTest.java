package dev.hkb.limitforge.core.model;

import dev.hkb.limitforge.constants.DecisionStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitDecisionTest {

    @Test
    void allow_buildsAllowedDecision() {
        RateLimitDecision decision = RateLimitDecision.allow(7L, "orders-policy");

        assertTrue(decision.allowed());
        assertEquals(DecisionStatus.ALLOWED, decision.status());
        assertEquals(7L, decision.remaining());
        assertEquals(0L, decision.retryAfterSeconds());
        assertEquals("orders-policy", decision.policyName());
        assertEquals("Request Permitted", decision.message());
    }

    @Test
    void deny_buildsRejectedDecision() {
        RateLimitDecision decision = RateLimitDecision.deny(2L, 9L, "orders-policy");

        assertFalse(decision.allowed());
        assertEquals(DecisionStatus.REJECTED, decision.status());
        assertEquals(2L, decision.remaining());
        assertEquals(9L, decision.retryAfterSeconds());
        assertEquals("orders-policy", decision.policyName());
        assertEquals("Rate limit exceeded", decision.message());
    }
}
