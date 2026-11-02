package dev.hkb.limitforge.core.resolver;

import dev.hkb.limitforge.constants.FailureMode;
import dev.hkb.limitforge.constants.KeyType;
import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.model.RateLimitRequest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DefaultKeyResolverTest {

    private final DefaultKeyResolver resolver = new DefaultKeyResolver();

    @Test
    void resolve_rejectsNullRequest() {
        RateLimitPolicy policy = buildPolicy("policy-1", KeyType.IP);

        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(null, policy));
    }

    @Test
    void resolve_rejectsNullPolicy() {
        RateLimitRequest request = buildRequest("127.0.0.1", "user-42");

        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(request, null));
    }

    @Test
    void resolve_rejectsBlankPolicyId() {
        RateLimitRequest request = buildRequest("127.0.0.1", "user-42");
        RateLimitPolicy policy = buildPolicy("   ", KeyType.IP);

        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesDefaultWhenKeyTypeIsNull() {
        RateLimitPolicy policy = buildPolicy("policy-default", null);
        RateLimitRequest request = buildRequest("127.0.0.1", "user-42");

        assertEquals("policy-default:default", resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesRemoteAddressForIpKeys() {
        RateLimitPolicy policy = buildPolicy("policy-ip", KeyType.IP);
        RateLimitRequest request = buildRequest("203.0.113.8", "user-42");

        assertEquals("policy-ip:203.0.113.8", resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesUnknownIpFallbackForIpKeys() {
        RateLimitPolicy policy = buildPolicy("policy-ip", KeyType.IP);
        RateLimitRequest request = new RateLimitRequest(
                "/api/test",
                "GET",
                Map.of(),
                "   ",
                "user-42",
                "policy-name",
                1L
        );

        assertEquals("policy-ip:unknown-ip", resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesUserIdForUserKeys() {
        RateLimitPolicy policy = buildPolicy("policy-user", KeyType.USER);
        RateLimitRequest request = buildRequest("127.0.0.1", "user-42");

        assertEquals("policy-user:user-42", resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesAnonymousFallbackForUserKeys() {
        RateLimitPolicy policy = buildPolicy("policy-user", KeyType.USER);
        RateLimitRequest request = new RateLimitRequest(
                "/api/test",
                "GET",
                Map.of(),
                "127.0.0.1",
                "   ",
                "policy-name",
                1L
        );

        assertEquals("policy-user:anonymous", resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesTenantHeaderForTenantKeys() {
        RateLimitPolicy policy = buildPolicy("policy-tenant", KeyType.TENANT);
        RateLimitRequest request = new RateLimitRequest(
                "/api/test",
                "GET",
                Map.of("X-Tenant-Id", "tenant-77"),
                "127.0.0.1",
                "user-42",
                "policy-name",
                1L
        );

        assertEquals("policy-tenant:tenant-77", resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesDefaultTenantFallbackForTenantKeys() {
        RateLimitPolicy policy = buildPolicy("policy-tenant", KeyType.TENANT);
        RateLimitRequest request = new RateLimitRequest(
                "/api/test",
                "GET",
                Map.of(),
                "127.0.0.1",
                "user-42",
                "policy-name",
                1L
        );

        assertEquals("policy-tenant:default-tenant", resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesUserIdForCustomKeys() {
        RateLimitPolicy policy = buildPolicy("policy-custom", KeyType.CUSTOM);
        RateLimitRequest request = buildRequest("127.0.0.1", "user-42");

        assertEquals("policy-custom:user-42", resolver.resolve(request, policy));
    }

    @Test
    void resolve_usesDefaultKeyFallbackForUnknownKeyTypes() {
        RateLimitPolicy policy = buildPolicy("policy-unknown", KeyType.CLIENT);
        RateLimitRequest request = buildRequest("127.0.0.1", "user-42");

        assertEquals("policy-unknown:default-key", resolver.resolve(request, policy));
    }

    private RateLimitPolicy buildPolicy(String id, KeyType keyType) {
        return new RateLimitPolicy(
                id,
                "fixed-window",
                60_000L,
                100L,
                keyType,
                List.of("/api/test"),
                Map.of(),
                List.of("GET"),
                1,
                FailureMode.FAIL_OPEN
        );
    }

    private RateLimitRequest buildRequest(String remoteAddress, String userId) {
        return new RateLimitRequest(
                "/api/test",
                "GET",
                Map.of(),
                remoteAddress,
                userId,
                "policy-name",
                1L
        );
    }
}
