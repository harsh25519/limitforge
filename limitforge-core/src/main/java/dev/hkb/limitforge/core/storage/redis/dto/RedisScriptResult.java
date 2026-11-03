package dev.hkb.limitforge.core.storage.redis.dto;

public record RedisScriptResult(
        Object result,
        String sha
) {
}
