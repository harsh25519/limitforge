package dev.hkb.limitforge.core.model;

import java.util.Map;

public record RateLimitContext(
        String key,
        String policyName,
        String path,
        long cost,
        Map<String, String> metadata
) {


}
