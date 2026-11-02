package dev.hkb.limitforge.core.policy;

import dev.hkb.limitforge.constants.FailureMode;
import dev.hkb.limitforge.constants.KeyType;
import dev.hkb.limitforge.core.model.RateLimitPolicy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryPolicyLoaderTest {

    @Test
    void loadPolicies_returnsPoliciesFromConstructor() {
        RateLimitPolicy policy = buildPolicy("policy-1");
        InMemoryPolicyLoader loader = new InMemoryPolicyLoader(List.of(policy));

        assertEquals(1, loader.loadPolicies().size());
        assertEquals(policy, loader.loadPolicies().get(0));
    }

    @Test
    void constructor_handlesNullInitialPolicies() {
        InMemoryPolicyLoader loader = new InMemoryPolicyLoader(null);

        assertTrue(loader.loadPolicies().isEmpty());
    }

    @Test
    void addPolicy_appendsNewPolicy() {
        RateLimitPolicy first = buildPolicy("policy-1");
        RateLimitPolicy second = buildPolicy("policy-2");
        InMemoryPolicyLoader loader = new InMemoryPolicyLoader(List.of(first));

        loader.addPolicy(second);

        assertEquals(2, loader.loadPolicies().size());
        assertEquals(second, loader.loadPolicies().get(1));
    }

    @Test
    void loadPolicies_returnsUnmodifiableList() {
        InMemoryPolicyLoader loader = new InMemoryPolicyLoader(List.of(buildPolicy("policy-1")));

        assertThrows(UnsupportedOperationException.class, () -> loader.loadPolicies().add(buildPolicy("policy-2")));
    }

    @Test
    void refresh_isNoop() {
        RateLimitPolicy policy = buildPolicy("policy-1");
        InMemoryPolicyLoader loader = new InMemoryPolicyLoader(List.of(policy));

        loader.refresh();

        assertEquals(1, loader.loadPolicies().size());
    }

    private RateLimitPolicy buildPolicy(String id) {
        return new RateLimitPolicy(
                id,
                "fixed-window",
                60_000L,
                100L,
                KeyType.IP,
                List.of("/api/test"),
                Map.of(),
                List.of("GET"),
                1,
                FailureMode.FAIL_CLOSED
        );
    }
}
