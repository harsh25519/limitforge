package dev.hkb.limitforge.core.algorithm;

import dev.hkb.limitforge.core.model.RateLimitContext;
import dev.hkb.limitforge.core.model.RateLimitDecision;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateLimitStrategyTest {

    private final RateLimitStrategy strategy = new RateLimitStrategy() {
        @Override
        public RateLimitDecision evaluate(RateLimitContext context) {
            return null;
        }

        @Override
        public String getAlgorithmType() {
            return "TEST";
        }
    };

    @Test
    void validateContext_accepts_valid_context() {
        RateLimitContext context = new RateLimitContext("user-1", "policy-a", "/orders", 2, Map.of("source", "api"));

        strategy.validateContext(context);
    }

    @Test
    void validateContext_rejects_null_context() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> strategy.validateContext(null));

        assertEquals("RateLimitContext cannot be null", exception.getMessage());
    }

    @Test
    void validateContext_rejects_blank_key() {
        RateLimitContext context = new RateLimitContext("   ", "policy-a", "/orders", 2, Map.of());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> strategy.validateContext(context));

        assertEquals("Rate limit key cannot be null or blank", exception.getMessage());
    }

    @Test
    void validateContext_rejects_non_positive_cost() {
        RateLimitContext context = new RateLimitContext("user-1", "policy-a", "/orders", 0, Map.of());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> strategy.validateContext(context));

        assertEquals("Request cost must be greater than zero", exception.getMessage());
    }
}
