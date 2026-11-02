package dev.hkb.limitforge.core.model;

import dev.hkb.limitforge.constants.FailureMode;
import dev.hkb.limitforge.constants.KeyType;

import java.util.List;
import java.util.Map;

public record RateLimitPolicy(
        String id,
        String algorithm,
        long windowMillis,
        long limit,
        KeyType keyType,
        List<String> paths,
        Map<String, String> metadata,
        List<String> methods,
        int priority,
        FailureMode failureMode
) {
}
