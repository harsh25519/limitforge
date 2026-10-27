package dev.hkb.limitforge.core.storage.inMemory;

import dev.hkb.limitforge.core.model.StoreDecisionDTO;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import dev.hkb.limitforge.core.storage.inMemory.dto.SlidingWindowState;
import dev.hkb.limitforge.core.storage.inMemory.dto.TokenBucketState;

import java.util.concurrent.ConcurrentHashMap;

public class InMemoryRateLimitRepository implements RateLimitRepository {

    private final ConcurrentHashMap<String, TokenBucketState> tokenBucketStore = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, SlidingWindowState> slidingWindowStore = new ConcurrentHashMap<>();

    @Override
    public StoreDecisionDTO atomicTokenBucket(String key, long capacity, long refillRate, long requestedTokens, long windowMillis) {
        if(key == null || key.isEmpty() || capacity <= 0 || refillRate <= 0 || requestedTokens <= 0 || windowMillis <= 0) {
            throw new IllegalArgumentException("Invalid arguments provided for atomicTokenBucket");
        }

        long now = System.currentTimeMillis();

        TokenBucketState updatedState = tokenBucketStore.compute(key, (k, state) -> {
            if (state == null) {
                long initialTokens = Math.min(capacity, requestedTokens);
                boolean allowed = initialTokens >= requestedTokens;
                return new TokenBucketState(initialTokens - requestedTokens, now, allowed);
            } else {
                long elapsedTime = Math.max(0, now - state.lastRefillTime());
                long tokensToAdd = (elapsedTime / windowMillis) * refillRate;
                long newTokenCount = Math.min(capacity, state.tokens() + tokensToAdd);
                boolean allowed = newTokenCount >= requestedTokens;
                return new TokenBucketState(newTokenCount - requestedTokens, now, allowed);
            }
        });

        long remaining = Math.max(0, updatedState.tokens());
        long retryAfterSeconds = 0;

        if (!updatedState.allowed()) {
            long deficit = requestedTokens - updatedState.tokens();
            retryAfterSeconds = refillRate > 0 ? (deficit + refillRate - 1) / refillRate : windowMillis / 1000;
            retryAfterSeconds = Math.max(1, retryAfterSeconds);
        }

        return new StoreDecisionDTO(updatedState.allowed(), remaining, retryAfterSeconds * 1000);
    }

    @Override
    public StoreDecisionDTO atomicSlidingWindow(String key, long limit, long windowMillis, long requestedTokens, long currentTimeMillis) {
        if(key == null || key.isEmpty() || limit <= 0 || windowMillis <= 0 || requestedTokens <= 0) {
            throw new IllegalArgumentException("Invalid arguments provided for atomicSlidingWindow");
        }

        SlidingWindowState updatedState = slidingWindowStore.compute(key, (k, state) -> {
            if (state == null) {
                boolean allowed = requestedTokens <= limit;
                return new SlidingWindowState(requestedTokens, currentTimeMillis, allowed);
            } else {
                long elapsedTime = Math.max(0, currentTimeMillis - state.windowStartTime());
                if (elapsedTime >= windowMillis) {
                    boolean allowed = requestedTokens <= limit;
                    return new SlidingWindowState(requestedTokens, currentTimeMillis, allowed);
                } else {
                    long newCount = state.currentCount() + requestedTokens;
                    boolean allowed = newCount <= limit;
                    return new SlidingWindowState(newCount, state.windowStartTime(), allowed);
                }
            }
        });

        long remaining = Math.max(0, limit - updatedState.currentCount());
        long retryAfterSeconds = 0;

        if (!updatedState.allowed()) {
            retryAfterSeconds = (windowMillis - (currentTimeMillis - updatedState.windowStartTime())) / 1000;
            retryAfterSeconds = Math.max(1, retryAfterSeconds);
        }

        return new StoreDecisionDTO(updatedState.allowed(), remaining, retryAfterSeconds * 1000);
    }

    @Override
    public boolean isHealthy() {
        return true;
    }
}
