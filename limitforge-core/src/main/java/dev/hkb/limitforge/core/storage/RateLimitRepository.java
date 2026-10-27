package dev.hkb.limitforge.core.storage;

import dev.hkb.limitforge.core.model.StoreDecisionDTO;

public interface RateLimitRepository {

    StoreDecisionDTO atomicTokenBucket(String key, long capacity, long refillRate, long requestedTokens, long windowMillis);

    StoreDecisionDTO atomicSlidingWindow(String key, long limit, long windowMillis, long requestedTokens, long currentTimeMillis);

    boolean isHealthy();
}
