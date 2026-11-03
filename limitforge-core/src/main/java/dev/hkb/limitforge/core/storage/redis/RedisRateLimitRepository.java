package dev.hkb.limitforge.core.storage.redis;

import dev.hkb.limitforge.core.model.StoreDecisionDTO;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import dev.hkb.limitforge.core.storage.redis.dto.RedisScriptResult;
import dev.hkb.limitforge.core.storage.redis.script.RedisScriptExecutor;
import dev.hkb.limitforge.core.storage.redis.script.RedisScriptLoader;
import dev.hkb.limitforge.exceptionHandler.RateLimitStorageException;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.exceptions.JedisException;

import java.math.BigInteger;
import java.util.List;
import java.util.UUID;

import static dev.hkb.limitforge.core.storage.redis.util.RedisUtils.*;

public class RedisRateLimitRepository implements RateLimitRepository {

    private final JedisPool jedisPool;

    private final RedisScriptLoader scriptLoader;
    private final RedisScriptExecutor scriptExecutor;

    private volatile String tokenBucketScriptSha;
    private volatile String slidingWindowScriptSha;

    private static final BigInteger MAX_SAFE = BigInteger.valueOf(MAX_SAFE_INTEGER);

    private String tokenBucketLua;

    private String slidingWindowLua;

    private static final String TOKEN_BUCKET_SCRIPT = "redis/scripts/token_bucket.lua";

    private static final String SLIDING_WINDOW_SCRIPT = "redis/scripts/sliding_window.lua";

    public RedisRateLimitRepository(JedisPool jedisPool) {

        if (jedisPool == null) {
            throw new IllegalArgumentException("JedisPool cannot be null");
        }

        this.jedisPool = jedisPool;

        this.scriptLoader = new RedisScriptLoader();
        this.scriptExecutor = new RedisScriptExecutor();

        this.tokenBucketLua = scriptLoader.loadScript(TOKEN_BUCKET_SCRIPT);
        this.slidingWindowLua = scriptLoader.loadScript(SLIDING_WINDOW_SCRIPT);

        preloadScripts();


    }

    private synchronized void preloadScripts() {

        try (Jedis jedis = jedisPool.getResource()) {

            tokenBucketScriptSha = scriptLoader.load(jedis, tokenBucketLua);
            slidingWindowScriptSha = scriptLoader.load(jedis, slidingWindowLua);

        } catch (JedisException e) {
            throw new IllegalStateException(
                    "Failed to preload Redis Lua scripts",
                    e
            );
        }
    }

    @Override
    public StoreDecisionDTO atomicTokenBucket(String key, long capacity, long refillRate, long requestedTokens, long windowMillis) {

        validateKey(key);

        if (capacity <= 0 || refillRate <= 0 || requestedTokens <= 0 || windowMillis <= 0) {

            throw new IllegalArgumentException("Capacity, refill rate, requested tokens and window must be positive");
        }

        if (requestedTokens > capacity) {
            return new StoreDecisionDTO(false, 0, windowMillis);
        }

        long capacityScaled = scale(capacity, "Capacity");
        long refillRateScaled = scale(refillRate, "Refill rate");
        long requestedScaled = scale(requestedTokens, "Requested tokens");

        BigInteger refillProduct = BigInteger.valueOf(capacityScaled).multiply(BigInteger.valueOf(windowMillis));

        if (refillProduct.compareTo(MAX_SAFE) > 0) {
            throw new IllegalArgumentException("Capacity and window exceed safe Lua arithmetic range");
        }

        BigInteger[] division = refillProduct.divideAndRemainder(BigInteger.valueOf(refillRateScaled));

        BigInteger ttl = division[0];

        if (division[1].signum() > 0) {
            ttl = ttl.add(BigInteger.ONE);
        }

        ttl = ttl.add(BigInteger.ONE);

        if (ttl.compareTo(MAX_SAFE) > 0) {
            throw new IllegalArgumentException("Token bucket TTL exceeds supported range");
        }

        long ttlMillis = Math.max(1, ttl.longValueExact());

        List<String> keys = List.of(key);

        List<String> args = List.of(
                String.valueOf(capacityScaled),
                String.valueOf(refillRateScaled),
                String.valueOf(requestedScaled),
                String.valueOf(windowMillis),
                String.valueOf(ttlMillis)
        );

        try (Jedis jedis = jedisPool.getResource()) {

            RedisScriptResult scriptResult = scriptExecutor.execute(jedis, tokenBucketLua, tokenBucketScriptSha, keys, args);

            tokenBucketScriptSha = scriptResult.sha();
            List<?> result = validateResult(scriptResult.result());

            boolean allowed = number(result.get(0)) == 1;

            long remainingScaled = number(result.get(1));
            long retryAfterMs = number(result.get(2));

            long remaining = Math.max(0, remainingScaled / SCALE_FACTOR);

            return new StoreDecisionDTO(
                    allowed,
                    remaining,
                    retryAfterMs
            );

        } catch (Exception e) {

            if (e instanceof RateLimitStorageException storageException) {
                throw storageException;
            }

            throw new RateLimitStorageException("Redis execution failed for atomicTokenBucket", e);
        }
    }

    @Override
    public StoreDecisionDTO atomicSlidingWindow(String key, long limit, long windowMillis, long requestedTokens, long currentTimeMillis) {

        validateKey(key);

        if (limit <= 0 || windowMillis <= 0 || requestedTokens <= 0) {
            throw new IllegalArgumentException("Limit, window and requested tokens must be positive");
        }

        if (limit > MAX_SAFE_INTEGER || requestedTokens > MAX_SAFE_INTEGER) {
            throw new IllegalArgumentException("Limit or requested tokens exceed Redis Lua safe integer range");
        }

        if (windowMillis > MAX_SAFE_INTEGER / 2) {
            throw new IllegalArgumentException("Window exceeds supported Redis TTL range");
        }

        if (requestedTokens > limit) {
            return new StoreDecisionDTO(false, 0, 0);
        }

        String redisKey = key + ":sliding-window";

        String requestId = UUID.randomUUID().toString();

        List<String> keys = List.of(redisKey);

        List<String> args = List.of(
                String.valueOf(limit),
                String.valueOf(windowMillis),
                String.valueOf(requestedTokens),
                requestId
        );

        try (Jedis jedis = jedisPool.getResource()) {

            RedisScriptResult scriptResult = scriptExecutor.execute(jedis, slidingWindowLua, slidingWindowScriptSha, keys, args);

            slidingWindowScriptSha = scriptResult.sha();

            List<?> result = validateResult(scriptResult.result());

            boolean allowed = number(result.get(0)) == 1;

            long remaining = number(result.get(1));
            long retryAfterMs = number(result.get(2));

            return new StoreDecisionDTO(
                    allowed,
                    remaining,
                    retryAfterMs
            );

        } catch (Exception e) {

            if (e instanceof RateLimitStorageException storageException) {
                throw storageException;
            }

            throw new RateLimitStorageException("Redis execution failed for atomicSlidingWindow", e);
        }
    }


    @Override
    public boolean isHealthy() {

        try (Jedis jedis = jedisPool.getResource()) {
            return "PONG".equalsIgnoreCase(jedis.ping());
        } catch (Exception e) {
            return false;
        }
    }
}