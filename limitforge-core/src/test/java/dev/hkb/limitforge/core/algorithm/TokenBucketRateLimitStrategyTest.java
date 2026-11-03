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

class TokenBucketRateLimitStrategyTest {

    @Test
    void constructor_rejects_invalid_arguments() {
        assertThrows(IllegalArgumentException.class,
                () -> new TokenBucketRateLimitStrategy(null, 10, 5, 1000));

        assertThrows(IllegalArgumentException.class,
                () -> new TokenBucketRateLimitStrategy(repositoryReturning(true, 0, 0), 0, 5, 1000));

        assertThrows(IllegalArgumentException.class,
                () -> new TokenBucketRateLimitStrategy(repositoryReturning(true, 0, 0), 10, 0, 1000));

        assertThrows(IllegalArgumentException.class,
                () -> new TokenBucketRateLimitStrategy(repositoryReturning(true, 0, 0), 10, 5, 0));
    }

    @Test
    void getAlgorithmType_returns_token_bucket() {
        TokenBucketRateLimitStrategy strategy = new TokenBucketRateLimitStrategy(repositoryReturning(true, 5, 0), 10, 5, 1000);

        assertEquals("TOKEN_BUCKET", strategy.getAlgorithmType());
    }

    @Test
    void evaluate_allows_request_when_repository_accepts_it() {
        RateLimitRepository repository = repositoryReturning(true, 4, 0);
        TokenBucketRateLimitStrategy strategy = new TokenBucketRateLimitStrategy(repository, 10, 5, 1000);
        RateLimitContext context = new RateLimitContext("user-1", "bucket-policy", "/orders", 2, Map.of("source", "api"));

        RateLimitDecision decision = strategy.evaluate(context);

        assertTrue(decision.allowed());
        assertEquals(DecisionStatus.ALLOWED, decision.status());
        assertEquals(4L, decision.remaining());
        assertEquals(0L, decision.retryAfterSeconds());
        assertEquals("bucket-policy", decision.policyName());
        assertEquals("Request allowed", decision.message());
    }

    @Test
    void evaluate_denies_request_when_repository_rejects_it() {
        RateLimitRepository repository = repositoryReturning(false, 1, 1500);
        TokenBucketRateLimitStrategy strategy = new TokenBucketRateLimitStrategy(repository, 10, 5, 1000);
        RateLimitContext context = new RateLimitContext("user-1", "bucket-policy", "/orders", 6, Map.of());

        RateLimitDecision decision = strategy.evaluate(context);

        assertFalse(decision.allowed());
        assertEquals(DecisionStatus.EXCEEDED, decision.status());
        assertEquals(1L, decision.remaining());
        assertEquals(2L, decision.retryAfterSeconds());
        assertEquals("bucket-policy", decision.policyName());
        assertEquals("Rate limit exceeded", decision.message());
    }

    @Test
    void evaluate_rejects_request_when_cost_exceeds_capacity() {
        RateLimitRepository repository = new RateLimitRepository() {
            @Override
            public StoreDecisionDTO atomicTokenBucket(String key, long capacity, long refillRate, long requestedTokens, long windowMillis) {
                throw new AssertionError("repository should not be called when request exceeds capacity");
            }

            @Override
            public StoreDecisionDTO atomicSlidingWindow(String key, long limit, long windowMillis, long requestedTokens, long currentTimeMillis) {
                throw new AssertionError("repository should not be called when request exceeds capacity");
            }

            @Override
            public boolean isHealthy() {
                return true;
            }
        };

        TokenBucketRateLimitStrategy strategy = new TokenBucketRateLimitStrategy(repository, 10, 5, 1000);
        RateLimitContext context = new RateLimitContext("user-1", "bucket-policy", "/orders", 11, Map.of());

        RateLimitDecision decision = strategy.evaluate(context);

        assertFalse(decision.allowed());
        assertEquals(DecisionStatus.EXCEEDED, decision.status());
        assertEquals(0L, decision.remaining());
        assertEquals(0L, decision.retryAfterSeconds());
        assertEquals("Request cost exceeds bucket capacity", decision.message());
    }

    private RateLimitRepository repositoryReturning(boolean allowed, long remaining, long retryAfterMs) {
        return new RateLimitRepository() {
            @Override
            public StoreDecisionDTO atomicTokenBucket(String key, long capacity, long refillRate, long requestedTokens, long windowMillis) {
                return new StoreDecisionDTO(allowed, remaining, retryAfterMs);
            }

            @Override
            public StoreDecisionDTO atomicSlidingWindow(String key, long limit, long windowMillis, long requestedTokens, long currentTimeMillis) {
                throw new AssertionError("Sliding window repository path should not be used in token bucket tests");
            }

            @Override
            public boolean isHealthy() {
                return true;
            }
        };
    }
}
