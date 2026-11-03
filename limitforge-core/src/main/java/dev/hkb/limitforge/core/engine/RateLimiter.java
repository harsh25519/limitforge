package dev.hkb.limitforge.core.engine;

import dev.hkb.limitforge.core.model.RateLimitDecision;
import dev.hkb.limitforge.core.model.RateLimitRequest;

public interface RateLimiter {
    RateLimitDecision check(RateLimitRequest request);
}
