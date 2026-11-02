package dev.hkb.limitforge.core.policy;

import dev.hkb.limitforge.core.model.RateLimitPolicy;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class InMemoryPolicyLoader implements PolicyLoader {

    private final List<RateLimitPolicy> policies;

    public InMemoryPolicyLoader(List<RateLimitPolicy> initialPolicies) {
        this.policies = new CopyOnWriteArrayList<>(initialPolicies != null ? initialPolicies : Collections.emptyList());
    }

    @Override
    public List<RateLimitPolicy> loadPolicies() {
        return Collections.unmodifiableList(policies);
    }

    @Override
    public void refresh() {

    }

    public void addPolicy(RateLimitPolicy policy) {
        if (policy != null) {
            policies.add(policy);
        }
    }
}
