package dev.hkb.limitforge.core.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RateLimitUtilsTest {

    @Test
    void calculateRetryAfterSeconds_returnsZeroForNonPositiveValues() {
        assertEquals(0L, RateLimitUtils.calculateRetryAfterSeconds(0));
        assertEquals(0L, RateLimitUtils.calculateRetryAfterSeconds(-1));
    }

    @Test
    void calculateRetryAfterSeconds_roundsUpToNextWholeSecond() {
        assertEquals(1L, RateLimitUtils.calculateRetryAfterSeconds(1));
        assertEquals(1L, RateLimitUtils.calculateRetryAfterSeconds(999));
        assertEquals(1L, RateLimitUtils.calculateRetryAfterSeconds(1000));
        assertEquals(2L, RateLimitUtils.calculateRetryAfterSeconds(1001));
        assertEquals(5L, RateLimitUtils.calculateRetryAfterSeconds(4500));
    }
}
