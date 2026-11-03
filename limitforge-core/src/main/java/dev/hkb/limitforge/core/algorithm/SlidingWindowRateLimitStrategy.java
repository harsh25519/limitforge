package dev.hkb.limitforge.core.algorithm;

import dev.hkb.limitforge.constants.DecisionStatus;
import dev.hkb.limitforge.core.model.RateLimitContext;
import dev.hkb.limitforge.core.model.RateLimitDecision;
import dev.hkb.limitforge.core.model.StoreDecisionDTO;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import dev.hkb.limitforge.core.util.RateLimitUtils;

public class SlidingWindowRateLimitStrategy implements RateLimitStrategy {
    private final RateLimitRepository repository;
    private final long limit;
    private final long windowMillis;

    public SlidingWindowRateLimitStrategy(
            RateLimitRepository repository,
            long limit,
            long windowMillis
    ) {
        if (repository == null) {
            throw new IllegalArgumentException("RateLimitRepository cannot be null");
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("Limit must be greater than zero");
        }
        if (windowMillis <= 0) {
            throw new IllegalArgumentException("Window millis must be greater than zero");
        }

        this.repository = repository;
        this.limit = limit;
        this.windowMillis = windowMillis;
    }

    @Override
    public RateLimitDecision evaluate(RateLimitContext context) {

        validateContext(context);

        long requestedTokens = context.cost();

        if (requestedTokens > limit) {
            return new RateLimitDecision(
                    false,
                    DecisionStatus.EXCEEDED,
                    0,
                    0,
                    context.policyName(),
                    "Request cost exceeds the sliding window limit"
            );
        }

        long currentTimeMillis = System.currentTimeMillis();

        StoreDecisionDTO storeDecision = repository.atomicSlidingWindow(
                context.key(),
                limit,
                windowMillis,
                requestedTokens,
                currentTimeMillis
        );

        long retryAfterSeconds = storeDecision.allowed() ? 0 : RateLimitUtils.calculateRetryAfterSeconds(storeDecision.retryAfterMs());

        return new RateLimitDecision(
                storeDecision.allowed(),
                storeDecision.allowed() ? DecisionStatus.ALLOWED : DecisionStatus.EXCEEDED,
                storeDecision.remaining(),
                retryAfterSeconds,
                context.policyName(),
                storeDecision.allowed() ? "Request allowed" : "Sliding window limit exceeded"
        );
    }


    @Override
    public String getAlgorithmType() {
        return "SLIDING_WINDOW";
    }
}
