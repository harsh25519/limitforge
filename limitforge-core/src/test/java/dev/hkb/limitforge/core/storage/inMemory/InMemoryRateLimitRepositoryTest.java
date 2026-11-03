package dev.hkb.limitforge.core.storage.inMemory;

import dev.hkb.limitforge.core.model.StoreDecisionDTO;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryRateLimitRepositoryTest {

    private final InMemoryRateLimitRepository repository = new InMemoryRateLimitRepository();

    @Test
    void atomicTokenBucket_allows_first_request() {
        StoreDecisionDTO decision = repository.atomicTokenBucket("user:1", 2, 100, 2, 1000);

        assertTrue(decision.allowed());
        assertEquals(0L, decision.remaining());
        assertEquals(0L, decision.retryAfterMs());
    }

    @Test
    void atomicTokenBucket_denies_when_capacity_is_exhausted() {
        repository.atomicTokenBucket("user:1", 2, 100, 2, 1000);

        StoreDecisionDTO decision = repository.atomicTokenBucket("user:1", 2, 100, 1, 1000);

        assertFalse(decision.allowed());
        assertEquals(0L, decision.remaining());
        assertEquals(10L, decision.retryAfterMs());
    }

    @Test
    void atomicTokenBucket_rejects_invalid_arguments() {
        assertThrows(IllegalArgumentException.class,
                () -> repository.atomicTokenBucket(null, 2, 100, 1, 1000));

        assertThrows(IllegalArgumentException.class,
                () -> repository.atomicTokenBucket("user:1", 0, 100, 1, 1000));

        assertThrows(IllegalArgumentException.class,
                () -> repository.atomicTokenBucket("user:1", 2, 0, 1, 1000));
    }

    @Test
    void atomicTokenBucket_refills_after_window_has_elapsed() throws InterruptedException {
        repository.atomicTokenBucket("refill-token", 5, 5, 5, 1000);

        Thread.sleep(250);

        StoreDecisionDTO decision = repository.atomicTokenBucket("refill-token", 5, 5, 1, 1000);

        assertTrue(decision.allowed());
        assertEquals(0L, decision.remaining());
    }

    @Test
    void atomicTokenBucket_is_thread_safe_under_concurrency() throws Exception {
        int threads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);

        try {
            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    try {
                        start.await();
                        repository.atomicTokenBucket("concurrent-token", 10, 100, 1, 1000);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            }

            start.countDown();

            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

            StoreDecisionDTO finalDecision = repository.atomicTokenBucket("concurrent-token", 10, 100, 1, 1000);
            assertTrue(finalDecision.remaining() >= 0);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void atomicTokenBucket_concurrent_requests_never_exceed_capacity() throws Exception {
        int threads = 40;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger allowed = new AtomicInteger();

        try {
            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    try {
                        start.await();
                        StoreDecisionDTO decision = repository.atomicTokenBucket("concurrent-capacity", 10, 100, 1, 1000);
                        if (decision.allowed()) {
                            allowed.incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            }

            start.countDown();
            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }

        assertTrue(allowed.get() <= 10, "No more than the configured token capacity should be granted");
    }

    @Test
    void atomicSlidingWindow_allows_when_request_is_within_limit() {
        StoreDecisionDTO decision = repository.atomicSlidingWindow("tenant:42", 3, 1000, 3, 1000L);

        assertTrue(decision.allowed());
        assertEquals(0L, decision.remaining());
        assertEquals(0L, decision.retryAfterMs());
    }

    @Test
    void atomicSlidingWindow_denies_when_limit_is_exceeded() {
        repository.atomicSlidingWindow("tenant:42", 3, 1000, 3, 1000L);

        StoreDecisionDTO decision = repository.atomicSlidingWindow("tenant:42", 3, 1000, 1, 1000L);

        assertFalse(decision.allowed());
        assertEquals(0L, decision.remaining());
        assertEquals(1000L, decision.retryAfterMs());
    }

    @Test
    void atomicSlidingWindow_expires_events_exactly_at_cutoff() {
        repository.atomicSlidingWindow("cutoff-window", 3, 1000, 1, 0L);

        StoreDecisionDTO decision = repository.atomicSlidingWindow("cutoff-window", 3, 1000, 3, 1000L);

        assertTrue(decision.allowed());
        assertEquals(0L, decision.remaining());
        assertEquals(0L, decision.retryAfterMs());
    }

    @Test
    void atomicSlidingWindow_rejects_invalid_arguments() {
        assertThrows(IllegalArgumentException.class,
                () -> repository.atomicSlidingWindow(null, 3, 1000, 1, 1000L));

        assertThrows(IllegalArgumentException.class,
                () -> repository.atomicSlidingWindow("tenant:42", 0, 1000, 1, 1000L));

        assertThrows(IllegalArgumentException.class,
                () -> repository.atomicSlidingWindow("tenant:42", 3, 0, 1, 1000L));
    }

    @Test
    void atomicSlidingWindow_is_thread_safe_under_concurrency() throws Exception {
        int threads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);

        try {
            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    try {
                        start.await();
                        repository.atomicSlidingWindow("concurrent-window", 10, 1000, 1, System.currentTimeMillis());
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            }

            start.countDown();

            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

            StoreDecisionDTO finalDecision = repository.atomicSlidingWindow("concurrent-window", 10, 1000, 1, System.currentTimeMillis());
            assertTrue(finalDecision.remaining() >= 0);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void atomicSlidingWindow_concurrent_requests_never_exceed_limit() throws Exception {
        int threads = 30;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger allowed = new AtomicInteger();

        try {
            for (int i = 0; i < threads; i++) {
                executor.submit(() -> {
                    try {
                        start.await();
                        StoreDecisionDTO decision = repository.atomicSlidingWindow("concurrent-window-limit", 5, 1000, 1, System.currentTimeMillis());
                        if (decision.allowed()) {
                            allowed.incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    }
                });
            }

            start.countDown();
            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }

        assertTrue(allowed.get() <= 5, "Sliding-window requests should never exceed the configured limit");
    }

    @Test
    void isHealthy_returns_true() {
        assertTrue(repository.isHealthy());
    }
}
