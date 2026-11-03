package dev.hkb.limitforge.core.factory;

import dev.hkb.limitforge.constants.KeyType;
import dev.hkb.limitforge.core.algorithm.RateLimitStrategy;
import dev.hkb.limitforge.core.algorithm.SlidingWindowRateLimitStrategy;
import dev.hkb.limitforge.core.algorithm.TokenBucketRateLimitStrategy;
import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import dev.hkb.limitforge.core.storage.inMemory.InMemoryRateLimitRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AlgorithmFactoryTest {

    private final RateLimitRepository repository = new InMemoryRateLimitRepository();

    @Test
    void constructor_rejects_null_repository() {
        assertThrows(IllegalArgumentException.class, () -> new AlgorithmFactory(null));
    }

    @Test
    void getStrategy_rejects_invalid_policy() {
        AlgorithmFactory factory = new AlgorithmFactory(repository);

        assertThrows(IllegalArgumentException.class, () -> factory.getStrategy(null));
        assertThrows(IllegalArgumentException.class, () -> factory.getStrategy(policy(null, "TOKEN_BUCKET", 10, 1000)));
        assertThrows(IllegalArgumentException.class, () -> factory.getStrategy(policy("policy-1", "TOKEN_BUCKET", 0, 1000)));
        assertThrows(IllegalArgumentException.class, () -> factory.getStrategy(policy("policy-1", "TOKEN_BUCKET", 10, -1)));
    }

    @Test
    void getStrategy_uses_token_bucket_by_default_when_algorithm_is_missing() {
        AlgorithmFactory factory = new AlgorithmFactory(repository);

        RateLimitStrategy strategy = factory.getStrategy(policy("policy-1", null, 10, 0));

        assertInstanceOf(TokenBucketRateLimitStrategy.class, strategy);
    }

    @Test
    void getStrategy_normalizes_algorithm_names_and_defaults_window_when_zero() {
        AlgorithmFactory factory = new AlgorithmFactory(repository);

        RateLimitStrategy strategy = factory.getStrategy(policy("policy-1a", " token_bucket ", 12, 0));

        assertInstanceOf(TokenBucketRateLimitStrategy.class, strategy);
    }

    @Test
    void getStrategy_creates_token_bucket_strategy_for_matching_policy() {
        AlgorithmFactory factory = new AlgorithmFactory(repository);

        RateLimitStrategy strategy = factory.getStrategy(policy("policy-2", "TOKEN_BUCKET", 25, 2000));

        assertInstanceOf(TokenBucketRateLimitStrategy.class, strategy);
    }

    @Test
    void getStrategy_creates_sliding_window_strategy_for_matching_policy() {
        AlgorithmFactory factory = new AlgorithmFactory(repository);

        RateLimitStrategy strategy = factory.getStrategy(policy("policy-3", "SLIDING_WINDOW", 30, 3000));

        assertInstanceOf(SlidingWindowRateLimitStrategy.class, strategy);
    }

    @Test
    void getStrategy_reuses_cached_strategy_for_same_config() {
        AlgorithmFactory factory = new AlgorithmFactory(repository);

        RateLimitStrategy first = factory.getStrategy(policy("policy-4", "TOKEN_BUCKET", 40, 4000));
        RateLimitStrategy second = factory.getStrategy(policy("policy-4", "TOKEN_BUCKET", 40, 4000));

        assertSame(first, second);
    }

    @Test
    void getStrategy_builds_new_strategy_when_policy_config_changes() {
        AlgorithmFactory factory = new AlgorithmFactory(repository);

        RateLimitStrategy first = factory.getStrategy(policy("policy-5", "TOKEN_BUCKET", 50, 5000));
        RateLimitStrategy second = factory.getStrategy(policy("policy-5", "TOKEN_BUCKET", 60, 5000));

        assertNotSame(first, second);
    }

    @Test
    void getStrategy_rejects_unsupported_algorithm() {
        AlgorithmFactory factory = new AlgorithmFactory(repository);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> factory.getStrategy(policy("policy-6", "FIXED_WINDOW", 10, 1000)));

        assertEquals("Unsupported algorithm type: FIXED_WINDOW", exception.getMessage());
    }

    private RateLimitPolicy policy(String id, String algorithm, long limit, long windowMillis) {
        return new RateLimitPolicy(id, algorithm, windowMillis, limit, KeyType.USER, List.of("/orders"), Map.of("source", "test"), List.of("POST"), 1, null);
    }
}
