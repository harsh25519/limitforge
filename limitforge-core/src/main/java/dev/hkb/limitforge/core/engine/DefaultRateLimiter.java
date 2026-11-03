package dev.hkb.limitforge.core.engine;

import dev.hkb.limitforge.core.algorithm.RateLimitStrategy;
import dev.hkb.limitforge.core.model.RateLimitContext;
import dev.hkb.limitforge.core.model.RateLimitDecision;
import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.model.RateLimitRequest;
import dev.hkb.limitforge.core.policy.PolicyLoader;
import dev.hkb.limitforge.core.resolver.KeyResolver;
import dev.hkb.limitforge.core.factory.AlgorithmFactory;

import java.util.Comparator;
import java.util.List;

public class DefaultRateLimiter implements RateLimiter {

    private final KeyResolver keyResolver;
    private final AlgorithmFactory algorithmFactory;
    private final PolicyLoader policyLoader;

    public DefaultRateLimiter(
            KeyResolver keyResolver,
            AlgorithmFactory algorithmFactory,
            PolicyLoader policyLoader
    ) {
        if (keyResolver == null || algorithmFactory == null || policyLoader == null) {
            throw new IllegalArgumentException("Dependencies cannot be null");
        }

        this.keyResolver = keyResolver;
        this.algorithmFactory = algorithmFactory;
        this.policyLoader = policyLoader;
    }

    @Override
    public RateLimitDecision check(RateLimitRequest request) {

        if (request == null) {
            throw new IllegalArgumentException("RateLimitRequest cannot be null");
        }

        RateLimitPolicy policy = findMatchingPolicy(request);

        if (policy == null) {
            throw new IllegalStateException(
                    "No matching rate limit policy found for path: " + request.path()
            );
        }

        String resolvedKey = keyResolver.resolve(request, policy);

        RateLimitContext context = new RateLimitContext(
                resolvedKey,
                policy.id(),
                request.path(),
                request.cost(),
                policy.metadata()
        );

        RateLimitStrategy strategy = algorithmFactory.getStrategy(policy);

        return strategy.evaluate(context);
    }

    private RateLimitPolicy findMatchingPolicy(RateLimitRequest request) {

        List<RateLimitPolicy> policies = policyLoader.loadPolicies();

        return policies.stream()
                .filter(policy -> matchesPath(request.path(), policy.paths()))
                .filter(policy -> matchesMethod(request.method(), policy.methods()))
                .max(Comparator.comparingInt(RateLimitPolicy::priority))
                .orElse(null);
    }

    private boolean matchesPath(String requestPath, List<String> configuredPaths) {

        if (requestPath == null || requestPath.isBlank()) {
            return false;
        }

        if (configuredPaths == null || configuredPaths.isEmpty()) {
            return true;
        }

        return configuredPaths.stream()
                .filter(path -> path != null && !path.isBlank())
                .anyMatch(pattern -> {
                    if (pattern.equals("/**") || pattern.equals("*")) {
                        return true;
                    }

                    if (pattern.endsWith("/**")) {
                        String prefix = pattern.substring(0, pattern.length() - 3);

                        return requestPath.equals(prefix)
                                || requestPath.startsWith(
                                prefix.endsWith("/") ? prefix : prefix + "/"
                        );
                    }

                    return requestPath.equals(pattern);
                });
    }

    private boolean matchesMethod(String requestMethod, List<String> configuredMethods) {

        if (configuredMethods == null || configuredMethods.isEmpty()) {
            return true;
        }

        if (requestMethod == null || requestMethod.isBlank()) {
            return false;
        }

        return configuredMethods.stream()
                .filter(method -> method != null && !method.isBlank())
                .anyMatch(method -> method.equalsIgnoreCase(requestMethod));
    }
}