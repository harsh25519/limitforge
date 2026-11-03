
package dev.hkb.limitforge.core.storage.inMemory;

import dev.hkb.limitforge.core.model.StoreDecisionDTO;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import dev.hkb.limitforge.core.storage.inMemory.dto.TokenBucketState;

import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

public class InMemoryRateLimitRepository implements RateLimitRepository {

    private final ConcurrentHashMap<String, TokenBucketState> tokenBucketStore = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, NavigableMap<Long, Long>> slidingWindowStore = new ConcurrentHashMap<>();

    @Override
    public StoreDecisionDTO atomicTokenBucket(String key, long capacity, long refillRate, long requestedTokens, long windowMillis) {

        if (key == null || key.isBlank() || capacity <= 0 || refillRate <= 0 || requestedTokens <= 0 || windowMillis <= 0) {
            throw new IllegalArgumentException("Invalid rate limit arguments");
        }

        if (requestedTokens > capacity) {
            return new StoreDecisionDTO(false, 0, -1);
        }

        long now = System.currentTimeMillis();

        TokenBucketState state = tokenBucketStore.compute(key, (k, old) -> {
            long tokens = old == null ? capacity : old.tokens();
            long lastRefill = old == null ? now : old.lastRefillTime();
            long remainder = old == null ? 0 : old.remainder();

            if (tokens < capacity) {
                long elapsed = Math.max(0, now - lastRefill);
                long refill = elapsed * refillRate + remainder;

                tokens = Math.min(capacity, tokens + refill / windowMillis);
                remainder = tokens == capacity ? 0 : refill % windowMillis;
                lastRefill = now;
            }

            if (tokens >= requestedTokens) {
                return new TokenBucketState(
                        tokens - requestedTokens, lastRefill,
                        remainder, true, 0
                );
            }

            long deficit = requestedTokens - tokens;
            long wait = Math.max(1, (deficit * windowMillis - remainder + refillRate - 1) / refillRate);

            return new TokenBucketState(
                    tokens, lastRefill, remainder, false, wait
            );
        });

        return new StoreDecisionDTO(
                state.allowed(), state.tokens(), state.retryAfterMs()
        );
    }

    @Override
    public StoreDecisionDTO atomicSlidingWindow(String key, long limit, long windowMillis, long requestedTokens, long currentTimeMillis) {

        if (key == null || key.isBlank() || limit <= 0 || windowMillis <= 0 || requestedTokens <= 0) {
            throw new IllegalArgumentException("Invalid rate limit arguments");
        }

        if (requestedTokens > limit) {
            return new StoreDecisionDTO(false, 0, -1);
        }

        AtomicReference<StoreDecisionDTO> decision = new AtomicReference<>();

        slidingWindowStore.compute(key, (k, events) -> {
            NavigableMap<Long, Long> window = events == null ? new TreeMap<>() : events;

            long cutoff = currentTimeMillis - windowMillis;
            window.headMap(cutoff, true).clear();

            long usage = 0;
            for (long cost : window.values()) {
                usage = Math.addExact(usage, cost);
            }

            long newUsage = Math.addExact(usage, requestedTokens);
            long remaining = limit - usage;

            if (newUsage <= limit) {
                window.merge(currentTimeMillis, requestedTokens, Math::addExact);
                decision.set(new StoreDecisionDTO(true, limit - newUsage, 0));
            } else {
                long needed = newUsage - limit;
                long expired = 0;
                long retry = 0;

                for (Map.Entry<Long, Long> event : window.entrySet()) {
                    expired += event.getValue();

                    if (expired >= needed) {
                        retry = Math.max(0, event.getKey() + windowMillis - currentTimeMillis);
                        break;
                    }
                }

                decision.set(new StoreDecisionDTO(false, remaining, retry));
            }

            return window.isEmpty() ? null : window;
        });

        return decision.get();
    }

    @Override
    public boolean isHealthy() {
        return true;
    }
}
