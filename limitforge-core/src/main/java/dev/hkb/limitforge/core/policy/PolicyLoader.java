package dev.hkb.limitforge.core.policy;

import dev.hkb.limitforge.core.model.RateLimitPolicy;

import java.util.List;

public interface PolicyLoader {

    List<RateLimitPolicy> loadPolicies();

    void refresh();

}
