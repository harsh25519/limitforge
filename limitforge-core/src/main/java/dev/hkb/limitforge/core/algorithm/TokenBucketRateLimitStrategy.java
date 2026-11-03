package dev.hkb.limitforge.core.algorithm;

import dev.hkb.limitforge.constants.DecisionStatus;
import dev.hkb.limitforge.core.model.RateLimitContext;
import dev.hkb.limitforge.core.model.RateLimitDecision;
import dev.hkb.limitforge.core.model.StoreDecisionDTO;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import dev.hkb.limitforge.core.util.RateLimitUtils;

public class TokenBucketRateLimitStrategy implements RateLimitStrategy {

    private final RateLimitRepository repository;
    private final long capacity;
    private final long refillTokens;
    private final long refillPeriodMillis;

    public TokenBucketRateLimitStrategy(
            RateLimitRepository repository,
            long capacity,
            long refillTokens,
            long refillPeriodMillis
    ) {
        if (repository == null) {
            throw new IllegalArgumentException("RateLimitRepository cannot be null");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be greater than zero");
        }
        if (refillTokens <= 0) {
            throw new IllegalArgumentException("Refill tokens must be greater than zero");
        }
        if (refillPeriodMillis <= 0) {
            throw new IllegalArgumentException("Refill period millis must be greater than zero");
        }

        this.repository = repository;
        this.capacity = capacity;
        this.refillTokens = refillTokens;
        this.refillPeriodMillis = refillPeriodMillis;
    }

    @Override
    public RateLimitDecision evaluate(RateLimitContext context) {

        validateContext(context);

        long requestedTokens = context.cost();
        if (requestedTokens > capacity) {
            return new RateLimitDecision(
                    false,
                    DecisionStatus.EXCEEDED,
                    0,
                    0,
                    context.policyName(),
                    "Request cost exceeds bucket capacity"
            );
        }

        StoreDecisionDTO storeDecision = repository.atomicTokenBucket(
                context.key(),
                capacity,
                refillTokens,
                requestedTokens,
                refillPeriodMillis
        );

        DecisionStatus status = storeDecision.allowed() ? DecisionStatus.ALLOWED : DecisionStatus.EXCEEDED;

        long retryAfterSeconds = storeDecision.allowed() ? 0 : RateLimitUtils.calculateRetryAfterSeconds(storeDecision.retryAfterMs());

        return new RateLimitDecision(
                storeDecision.allowed(),
                status,
                storeDecision.remaining(),
                retryAfterSeconds,
                context.policyName(),
                storeDecision.allowed() ? "Request allowed" : "Rate limit exceeded"
        );
    }

    @Override
    public String getAlgorithmType() {
        return "TOKEN_BUCKET";
    }
}
