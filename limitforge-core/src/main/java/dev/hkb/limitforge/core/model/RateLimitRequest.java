package dev.hkb.limitforge.core.model;

import java.util.Map;

public record RateLimitRequest(
        String path,
        String method,
        Map<String, String> headers,
        String remoteAddress,
        String userId,
        String policyName,
        long cost
) {
}
