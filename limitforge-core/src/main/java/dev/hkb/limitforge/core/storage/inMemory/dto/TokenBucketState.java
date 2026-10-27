package dev.hkb.limitforge.core.storage.inMemory.dto;

public record TokenBucketState(
        long tokens,
        long lastRefillTime,
        boolean allowed) {

}
