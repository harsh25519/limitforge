package dev.hkb.limitforge.core.storage.redis.util;

import redis.clients.jedis.exceptions.JedisDataException;

import java.util.List;

public class RedisUtils {

    public static final long SCALE_FACTOR = 1_000_000L;

    public static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;

    private RedisUtils() {
    }

    public static long scale(long value, String fieldName) {

        long scaled;
        try {
            scaled = Math.multiplyExact(value, SCALE_FACTOR);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(fieldName + " exceeds supported precision range", e);
        }

        if (scaled > MAX_SAFE_INTEGER) {
            throw new IllegalArgumentException(fieldName + " exceeds Redis Lua safe integer range");
        }

        return scaled;
    }

    public static boolean isNoScriptError(JedisDataException e) {
        return e.getMessage() != null && e.getMessage().contains("NOSCRIPT");
    }

    public static long number(Object value) {

        if (!(value instanceof Number number)) {
            throw new IllegalStateException("Unexpected value in Redis Lua response");
        }
        return number.longValue();
    }

    public static void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException(
                    "Key cannot be null or blank"
            );
        }
    }

    public static List<?> validateResult(Object rawResult) {

        if (!(rawResult instanceof List<?> result) || result.size() != 3) {
            throw new IllegalStateException("Unexpected Redis Lua response");
        }

        return result;
    }

}
