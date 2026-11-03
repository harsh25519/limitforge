package dev.hkb.limitforge.core.util;

public class RateLimitUtils {

    public RateLimitUtils() {
    }

    public static long calculateRetryAfterSeconds(long retryAfterMs) {
        if (retryAfterMs <= 0) {
            return 0;
        }
        long seconds = (retryAfterMs / 1000) + (retryAfterMs % 1000 > 0 ? 1 : 0);
        return Math.max(1, seconds);
    }
}
