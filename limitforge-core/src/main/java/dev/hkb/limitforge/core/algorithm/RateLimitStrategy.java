package dev.hkb.limitforge.core.algorithm;

import dev.hkb.limitforge.core.model.RateLimitContext;
import dev.hkb.limitforge.core.model.RateLimitDecision;

public interface RateLimitStrategy {
    RateLimitDecision evaluate(RateLimitContext context);

    String getAlgorithmType();

    default void validateContext(RateLimitContext context) {
        if (context == null) {
            throw new IllegalArgumentException("RateLimitContext cannot be null");
        }
        if (context.key() == null || context.key().isBlank()) {
            throw new IllegalArgumentException("Rate limit key cannot be null or blank");
        }
        if (context.cost() <= 0) {
            throw new IllegalArgumentException("Request cost must be greater than zero");
        }
    }
}
