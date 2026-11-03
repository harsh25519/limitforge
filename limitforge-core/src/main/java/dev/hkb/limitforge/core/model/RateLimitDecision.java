package dev.hkb.limitforge.core.model;

import dev.hkb.limitforge.constants.DecisionStatus;

public record RateLimitDecision(
        boolean allowed,
        DecisionStatus status,
        long remaining,
        long retryAfterSeconds,
        String policyName,
        String message
) {
    public static RateLimitDecision allow(long remaining, String policyName){
        return new RateLimitDecision(
                true, DecisionStatus.ALLOWED, remaining, 0, policyName, "Request Permitted"
        );
    }

    public static RateLimitDecision deny(long remaining, long retryAfterSeconds, String policyName){
        return new RateLimitDecision(
                false, DecisionStatus.REJECTED, remaining, retryAfterSeconds, policyName, "Rate limit exceeded"
        );
    }
}
