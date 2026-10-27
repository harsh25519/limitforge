package dev.hkb.limitforge.core.model;

public record StoreDecisionDTO(
        boolean allowed,
        long remaining,
        long retryAfterMs
) {
}
