package dev.hkb.limitforge.core.resolver;

import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.model.RateLimitRequest;

public interface KeyResolver {

    String resolve(RateLimitRequest request, RateLimitPolicy policy);
}
