
package dev.hkb.limitforge.core.resolver;

import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.model.RateLimitRequest;

public class DefaultKeyResolver implements KeyResolver {

    @Override
    public String resolve(RateLimitRequest request, RateLimitPolicy policy) {
        if (request == null) {
            throw new IllegalArgumentException("RateLimitRequest cannot be null");
        }

        if (policy == null) {
            throw new IllegalArgumentException("RateLimitPolicy cannot be null");
        }

        if (policy.id() == null || policy.id().isBlank()) {
            throw new IllegalArgumentException("RateLimitPolicy ID cannot be null or blank");
        }

        String policyId = policy.id();

        if (policy.keyType() == null) {
            return policyId + ":default";
        }

        String identifier = switch (policy.keyType()) {
            case IP -> (request.remoteAddress() != null && !request.remoteAddress().isBlank())
                    ? request.remoteAddress()
                    : "unknown-ip";
            case USER -> (request.userId() != null && !request.userId().isBlank())
                    ? request.userId()
                    : "anonymous";
            case TENANT -> {
                String tenantId = request.headers() != null
                        ? request.headers().get("X-Tenant-Id")
                        : null;

                yield (tenantId != null && !tenantId.isBlank())
                        ? tenantId
                        : "default-tenant";
            }
            case CUSTOM -> (request.userId() != null && !request.userId().isBlank())
                    ? request.userId()
                    : "custom-anonymous";
            default -> "default-key";
        };

        return policyId + ":" + identifier;
    }
}
