package dev.hkb.limitforge.core.factory;

import dev.hkb.limitforge.core.algorithm.RateLimitStrategy;
import dev.hkb.limitforge.core.algorithm.SlidingWindowRateLimitStrategy;
import dev.hkb.limitforge.core.algorithm.TokenBucketRateLimitStrategy;
import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.storage.RateLimitRepository;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class AlgorithmFactory {

    private static final long DEFAULT_WINDOW_MILLIS = 60_000;

    private final RateLimitRepository repository;
    private final ConcurrentMap<String, CachedStrategy> strategyCache =
            new ConcurrentHashMap<>();

    public AlgorithmFactory(RateLimitRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("RateLimitRepository cannot be null");
        }
        this.repository = repository;
    }

    public RateLimitStrategy getStrategy(RateLimitPolicy policy) {
        if (policy == null) {
            throw new IllegalArgumentException("RateLimitPolicy cannot be null");
        }

        String policyId = policy.id();
        if (policyId == null || policyId.isBlank()) {
            throw new IllegalArgumentException("Policy ID cannot be null or blank");
        }

        StrategyConfig config = resolveConfig(policy);

        return strategyCache.compute(policyId, (id, cached) -> {
            if (cached != null && cached.config().equals(config)) {
                return cached;
            }

            return new CachedStrategy(config, createStrategy(config));
        }).strategy();
    }

    private StrategyConfig resolveConfig(RateLimitPolicy policy) {
        String algorithm = policy.algorithm() == null
                ? "TOKEN_BUCKET"
                : policy.algorithm().trim().toUpperCase(Locale.ROOT);

        long limit = policy.limit();
        if (limit <= 0) {
            throw new IllegalArgumentException("Policy limit must be greater than zero");
        }

        long windowMillis = policy.windowMillis();
        if (windowMillis < 0) {
            throw new IllegalArgumentException("Window millis cannot be negative");
        }
        if (windowMillis == 0) {
            windowMillis = DEFAULT_WINDOW_MILLIS;
        }

        return new StrategyConfig(algorithm, limit, windowMillis);
    }

    private RateLimitStrategy createStrategy(StrategyConfig config) {
        return switch (config.algorithm()) {
            case "TOKEN_BUCKET" -> new TokenBucketRateLimitStrategy(
                    repository,
                    config.limit(),
                    config.limit(),
                    config.windowMillis()
            );

            case "SLIDING_WINDOW" -> new SlidingWindowRateLimitStrategy(
                    repository,
                    config.limit(),
                    config.windowMillis()
            );

            default -> throw new IllegalArgumentException(
                    "Unsupported algorithm type: " + config.algorithm()
            );
        };
    }

    private record StrategyConfig(
            String algorithm,
            long limit,
            long windowMillis
    ) {}

    private record CachedStrategy(
            StrategyConfig config,
            RateLimitStrategy strategy
    ) {}
}
