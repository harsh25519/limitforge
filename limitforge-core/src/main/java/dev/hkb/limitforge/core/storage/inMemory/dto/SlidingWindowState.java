package dev.hkb.limitforge.core.storage.inMemory.dto;

public record SlidingWindowState(
        long currentCount,
        long windowStartTime,
        boolean allowed) {

}
