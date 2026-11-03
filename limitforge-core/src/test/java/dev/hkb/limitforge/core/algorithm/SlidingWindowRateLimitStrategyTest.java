package dev.hkb.limitforge.core.algorithm;

import dev.hkb.limitforge.constants.DecisionStatus;
import dev.hkb.limitforge.core.model.RateLimitContext;
import dev.hkb.limitforge.core.model.RateLimitDecision;
import dev.hkb.limitforge.core.model.StoreDecisionDTO;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlidingWindowRateLimitStrategyTest {

    @Test
    void constructor_rejects_invalid_arguments() {
        assertThrows(IllegalArgumentException.class,
                () -> new SlidingWindowRateLimitStrategy(null, 10, 1000));

        assertThrows(IllegalArgumentException.class,
                () -> new SlidingWindowRateLimitStrategy(repositoryReturning(true, 0, 0), 0, 1000));

        assertThrows(IllegalArgumentException.class,
                () -> new SlidingWindowRateLimitStrategy(repositoryReturning(true, 0, 0), 10, 0));
    }

    @Test
    void getAlgorithmType_returns_sliding_window() {
        SlidingWindowRateLimitStrategy strategy = new SlidingWindowRateLimitStrategy(repositoryReturning(true, 0, 0), 10, 1000);

        assertEquals("SLIDING_WINDOW", strategy.getAlgorithmType());
    }

    @Test
    void evaluate_allows_request_when_repository_accepts_it() {
        RateLimitRepository repository = repositoryReturning(true, 3, 0);
        SlidingWindowRateLimitStrategy strategy = new SlidingWindowRateLimitStrategy(repository, 10, 1000);
        RateLimitContext context = new RateLimitContext("tenant-1", "window-policy", "/api/orders", 4, Map.of("client", "web"));

        RateLimitDecision decision = strategy.evaluate(context);

        assertTrue(decision.allowed());
        assertEquals(DecisionStatus.ALLOWED, decision.status());
        assertEquals(3L, decision.remaining());
        assertEquals(0L, decision.retryAfterSeconds());
        assertEquals("window-policy", decision.policyName());
        assertEquals("Request allowed", decision.message());
    }

    @Test
    void evaluate_denies_request_when_repository_rejects_it() {
        RateLimitRepository repository = repositoryReturning(false, 0, 1500);
        SlidingWindowRateLimitStrategy strategy = new SlidingWindowRateLimitStrategy(repository, 10, 1000);
        RateLimitContext context = new RateLimitContext("tenant-1", "window-policy", "/api/orders", 7, Map.of());

        RateLimitDecision decision = strategy.evaluate(context);

        assertFalse(decision.allowed());
        assertEquals(DecisionStatus.EXCEEDED, decision.status());
        assertEquals(0L, decision.remaining());
        assertEquals(2L, decision.retryAfterSeconds());
        assertEquals("window-policy", decision.policyName());
        assertEquals("Sliding window limit exceeded", decision.message());
    }

    @Test
    void evaluate_rejects_request_when_cost_exceeds_limit() {
        RateLimitRepository repository = new RateLimitRepository() {
            @Override
            public StoreDecisionDTO atomicTokenBucket(String key, long capacity, long refillRate, long requestedTokens, long windowMillis) {
                throw new AssertionError("repository should not be called when request exceeds limit");
            }

            @Override
            public StoreDecisionDTO atomicSlidingWindow(String key, long limit, long windowMillis, long requestedTokens, long currentTimeMillis) {
                throw new AssertionError("repository should not be called when request exceeds limit");
            }

            @Override
            public boolean isHealthy() {
                return true;
            }
        };

        SlidingWindowRateLimitStrategy strategy = new SlidingWindowRateLimitStrategy(repository, 10, 1000);
        RateLimitContext context = new RateLimitContext("tenant-1", "window-policy", "/api/orders", 11, Map.of());

        RateLimitDecision decision = strategy.evaluate(context);

        assertFalse(decision.allowed());
        assertEquals(DecisionStatus.EXCEEDED, decision.status());
        assertEquals(0L, decision.remaining());
        assertEquals(0L, decision.retryAfterSeconds());
        assertEquals("Request cost exceeds the sliding window limit", decision.message());
    }

    private RateLimitRepository repositoryReturning(boolean allowed, long remaining, long retryAfterMs) {
        return new RateLimitRepository() {
            @Override
            public StoreDecisionDTO atomicTokenBucket(String key, long capacity, long refillRate, long requestedTokens, long windowMillis) {
                throw new AssertionError("Token bucket repository path should not be used in sliding window tests");
            }

            @Override
            public StoreDecisionDTO atomicSlidingWindow(String key, long limit, long windowMillis, long requestedTokens, long currentTimeMillis) {
                return new StoreDecisionDTO(allowed, remaining, retryAfterMs);
            }

            @Override
            public boolean isHealthy() {
                return true;
            }
        };
    }
}
