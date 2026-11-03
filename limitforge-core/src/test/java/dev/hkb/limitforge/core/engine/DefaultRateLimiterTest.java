package dev.hkb.limitforge.core.engine;

import dev.hkb.limitforge.constants.KeyType;
import dev.hkb.limitforge.core.model.RateLimitDecision;
import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.model.RateLimitRequest;
import dev.hkb.limitforge.core.policy.PolicyLoader;
import dev.hkb.limitforge.core.resolver.KeyResolver;
import dev.hkb.limitforge.core.storage.inMemory.InMemoryRateLimitRepository;
import dev.hkb.limitforge.core.factory.AlgorithmFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultRateLimiterTest {

    private final AlgorithmFactory algorithmFactory = new AlgorithmFactory(new InMemoryRateLimitRepository());

    @Test
    void constructor_rejects_null_dependencies() {
        assertThrows(IllegalArgumentException.class,
                () -> new DefaultRateLimiter(null, algorithmFactory, new StubPolicyLoader(List.of())));

        assertThrows(IllegalArgumentException.class,
                () -> new DefaultRateLimiter(new StubKeyResolver("user:1"), null, new StubPolicyLoader(List.of())));

        assertThrows(IllegalArgumentException.class,
                () -> new DefaultRateLimiter(new StubKeyResolver("user:1"), algorithmFactory, null));
    }

    @Test
    void check_rejects_null_request() {
        DefaultRateLimiter limiter = new DefaultRateLimiter(new StubKeyResolver("user:1"), algorithmFactory,
                new StubPolicyLoader(List.of(policy("default", "TOKEN_BUCKET", 10, 1000, List.of("/orders"), List.of("POST"), 1))));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> limiter.check(null));

        assertEquals("RateLimitRequest cannot be null", exception.getMessage());
    }

    @Test
    void check_throws_when_no_policy_matches_request() {
        DefaultRateLimiter limiter = new DefaultRateLimiter(new StubKeyResolver("user:1"), algorithmFactory,
                new StubPolicyLoader(List.of(policy("default", "TOKEN_BUCKET", 10, 1000, List.of("/login"), List.of("GET"), 1))));

        RateLimitRequest request = new RateLimitRequest("/orders", "POST", Map.of(), "127.0.0.1", "user-42", "checkout", 2);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> limiter.check(request));

        assertEquals("No matching rate limit policy found for path: /orders", exception.getMessage());
    }

    @Test
    void check_uses_highest_priority_matching_policy() {
        RateLimitPolicy lowerPriority = policy("low-priority", "TOKEN_BUCKET", 10, 1000, List.of("/orders"), List.of("POST"), 1);
        RateLimitPolicy higherPriority = policy("high-priority", "TOKEN_BUCKET", 10, 1000, List.of("/orders"), List.of("POST"), 5);

        DefaultRateLimiter limiter = new DefaultRateLimiter(new StubKeyResolver("tenant-42"), algorithmFactory,
                new StubPolicyLoader(List.of(lowerPriority, higherPriority)));

        RateLimitDecision decision = limiter.check(new RateLimitRequest("/orders", "POST", Map.of(), "127.0.0.1", "user-42", "checkout", 2));

        assertTrue(decision.allowed());
        assertEquals("high-priority", decision.policyName());
    }

    @Test
    void check_supports_wildcard_paths_and_methods() {
        RateLimitPolicy policy = policy("wildcard-policy", "TOKEN_BUCKET", 10, 1000, List.of("/api/**"), List.of("GET"), 1);
        DefaultRateLimiter limiter = new DefaultRateLimiter(new StubKeyResolver("wildcard-user"), algorithmFactory,
                new StubPolicyLoader(List.of(policy)));

        RateLimitDecision decision = limiter.check(new RateLimitRequest("/api/orders/42", "GET", Map.of(), "127.0.0.1", "user-7", "checkout", 1));

        assertTrue(decision.allowed());
        assertEquals("wildcard-policy", decision.policyName());
    }

    @Test
    void check_uses_case_insensitive_methods_and_matches_empty_policy_configurations() {
        RateLimitPolicy policy = policy("case-policy", "TOKEN_BUCKET", 2, 1000, List.of(), List.of("post"), 1);
        DefaultRateLimiter limiter = new DefaultRateLimiter(new StubKeyResolver("case-user"), algorithmFactory,
                new StubPolicyLoader(List.of(policy)));

        RateLimitDecision decision = limiter.check(new RateLimitRequest("/orders", "POST", Map.of(), "127.0.0.1", "user-7", "checkout", 1));

        assertTrue(decision.allowed());
        assertEquals("case-policy", decision.policyName());
    }

    @Test
    void check_rejects_blank_request_paths_and_methods() {
        DefaultRateLimiter limiter = new DefaultRateLimiter(new StubKeyResolver("blank-user"), algorithmFactory,
                new StubPolicyLoader(List.of(policy("blank-policy", "TOKEN_BUCKET", 2, 1000, List.of("/orders"), List.of("POST"), 1))));

        IllegalStateException missingPath = assertThrows(IllegalStateException.class,
                () -> limiter.check(new RateLimitRequest(" ", "POST", Map.of(), "127.0.0.1", "user-7", "checkout", 1)));
        IllegalStateException missingMethod = assertThrows(IllegalStateException.class,
                () -> limiter.check(new RateLimitRequest("/orders", " ", Map.of(), "127.0.0.1", "user-7", "checkout", 1)));

        assertTrue(missingPath.getMessage().startsWith("No matching rate limit policy found for path:"));
        assertTrue(missingMethod.getMessage().startsWith("No matching rate limit policy found for path: /orders"));
    }

    @Test
    void check_rejects_duplicate_requests_for_same_key_after_limit_is_hit() {
        RateLimitPolicy policy = policy("duplicate-policy", "TOKEN_BUCKET", 1, 1000, List.of("/checkout"), List.of("POST"), 1);
        DefaultRateLimiter limiter = new DefaultRateLimiter(new StubKeyResolver("duplicate-key"), algorithmFactory,
                new StubPolicyLoader(List.of(policy)));

        RateLimitRequest request = new RateLimitRequest("/checkout", "POST", Map.of(), "127.0.0.1", "user-42", "checkout", 1);

        RateLimitDecision first = limiter.check(request);
        RateLimitDecision second = limiter.check(request);

        assertTrue(first.allowed());
        assertFalse(second.allowed());
        assertEquals("duplicate-policy", second.policyName());
    }

    @Test
    void check_handles_concurrent_duplicate_requests_without_exceeding_policy_limit() throws Exception {
        RateLimitPolicy policy = policy("burst-policy", "TOKEN_BUCKET", 2, 1000, List.of("/burst"), List.of("POST"), 1);
        DefaultRateLimiter limiter = new DefaultRateLimiter(new StubKeyResolver("burst-key"), algorithmFactory,
                new StubPolicyLoader(List.of(policy)));

        RateLimitRequest request = new RateLimitRequest("/burst", "POST", Map.of(), "127.0.0.1", "user-99", "burst", 1);

        int threads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger allowed = new AtomicInteger();
        AtomicInteger denied = new AtomicInteger();

        try {
            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    try {
                        start.await();
                        RateLimitDecision decision = limiter.check(request);
                        if (decision.allowed()) {
                            allowed.incrementAndGet();
                        } else {
                            denied.incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            }

            start.countDown();
            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }

        assertTrue(allowed.get() <= 2, "Expected no more than the configured burst size to be allowed");
        assertTrue(denied.get() >= threads - 2, "Expected the remainder of concurrent requests to be denied");
    }

    private RateLimitPolicy policy(String id, String algorithm, long limit, long windowMillis, List<String> paths, List<String> methods, int priority) {
        return new RateLimitPolicy(id, algorithm, windowMillis, limit, KeyType.USER, paths, Map.of("source", "test"), methods, priority, null);
    }

    private static class StubKeyResolver implements KeyResolver {
        private final String resolvedKey;

        private StubKeyResolver(String resolvedKey) {
            this.resolvedKey = resolvedKey;
        }

        @Override
        public String resolve(RateLimitRequest request, RateLimitPolicy policy) {
            return resolvedKey;
        }
    }

    private static class StubPolicyLoader implements PolicyLoader {
        private final List<RateLimitPolicy> policies;

        private StubPolicyLoader(List<RateLimitPolicy> policies) {
            this.policies = policies;
        }

        @Override
        public List<RateLimitPolicy> loadPolicies() {
            return policies;
        }

        @Override
        public void refresh() {
        }
    }
}
