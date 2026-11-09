package dev.hkb.limitforge.autoconfigure;

import dev.hkb.limitforge.config.LimitForgeProperties;
import dev.hkb.limitforge.constants.AlgorithmType;
import dev.hkb.limitforge.constants.FailureMode;
import dev.hkb.limitforge.constants.KeyType;
import dev.hkb.limitforge.constants.StorageType;
import dev.hkb.limitforge.core.engine.RateLimiter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import dev.hkb.limitforge.core.factory.AlgorithmFactory;
import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.policy.PolicyLoader;
import dev.hkb.limitforge.core.resolver.DefaultKeyResolver;
import dev.hkb.limitforge.core.resolver.KeyResolver;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import dev.hkb.limitforge.core.storage.inMemory.InMemoryRateLimitRepository;
import dev.hkb.limitforge.core.storage.redis.RedisRateLimitRepository;
import dev.hkb.limitforge.filter.RateLimitFilter;
import org.junit.jupiter.api.Test;
import redis.clients.jedis.JedisPool;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimitForgeAutoConfigurationTest {

    @Test
    void creates_standard_in_memory_components_by_default() {
        LimitForgeAutoConfiguration configuration = new LimitForgeAutoConfiguration();
        LimitForgeProperties properties = new LimitForgeProperties();

        RateLimitRepository repository = configuration.inMemoryRateLimitRepository();
        assertInstanceOf(InMemoryRateLimitRepository.class, repository);

        AlgorithmFactory algorithmFactory = configuration.algorithmFactory(repository);
        assertNotNull(algorithmFactory);

        KeyResolver keyResolver = configuration.keyResolver();
        assertInstanceOf(DefaultKeyResolver.class, keyResolver);

        PolicyLoader policyLoader = configuration.policyLoader(properties);
        List<RateLimitPolicy> policies = policyLoader.loadPolicies();
        assertEquals(1, policies.size());
        assertEquals("default", policies.get(0).id());
        assertEquals("TOKEN_BUCKET", policies.get(0).algorithm());

        RateLimiter rateLimiter = configuration.rateLimiter(keyResolver, algorithmFactory, policyLoader);
        assertNotNull(rateLimiter);

        RateLimitFilter filter = configuration.rateLimitFilter(rateLimiter);
        assertNotNull(filter);
    }

    @Test
    void auto_configuration_class_is_registered_with_spring_boot() throws IOException {
        assertTrue(LimitForgeAutoConfiguration.class.isAnnotationPresent(AutoConfiguration.class));

        try (InputStream inputStream = getClass().getClassLoader()
                .getResourceAsStream("META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports")) {
            assertNotNull(inputStream);
            String content = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(content.contains(LimitForgeAutoConfiguration.class.getName()));
        }
    }

    @Test
    void redis_repository_creation_fails_fast_when_redis_is_unavailable() {
        LimitForgeAutoConfiguration configuration = new LimitForgeAutoConfiguration();
        LimitForgeProperties properties = new LimitForgeProperties();
        properties.setStorage(StorageType.REDIS);

        JedisPool jedisPool = configuration.jedisPool(properties);

        assertNotNull(jedisPool);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> configuration.redisRateLimitRepository(jedisPool)
        );

        assertTrue(exception.getMessage().contains("Failed to preload Redis Lua scripts"));
    }

    @Test
    void policy_loader_builds_default_and_custom_policies_from_properties() {
        LimitForgeAutoConfiguration configuration = new LimitForgeAutoConfiguration();
        LimitForgeProperties properties = new LimitForgeProperties();

        LimitForgeProperties.Policy defaults = new LimitForgeProperties.Policy();
        defaults.setAlgorithm(AlgorithmType.SLIDING_WINDOW);
        defaults.setLimit(40L);
        defaults.setRefillRate(4L);
        defaults.setWindow(Duration.ofSeconds(20));
        defaults.setKeyType(KeyType.USER);
        defaults.setPaths(List.of("/api/**"));
        defaults.setMethods(List.of("GET"));
        defaults.setFailureMode(FailureMode.FAIL_CLOSED);
        properties.setDefaults(defaults);

        LimitForgeProperties.Policy custom = new LimitForgeProperties.Policy();
        custom.setAlgorithm(AlgorithmType.TOKEN_BUCKET);
        custom.setLimit(9L);
        custom.setRefillRate(3L);
        custom.setWindow(Duration.ofSeconds(5));
        custom.setKeyType(KeyType.IP);
        custom.setPaths(List.of("/checkout"));
        custom.setMethods(List.of("POST"));
        custom.setPriority(9);
        custom.setFailureMode(FailureMode.FAIL_OPEN);

        Map<String, LimitForgeProperties.Policy> policyMap = new HashMap<>();
        policyMap.put("checkout", custom);
        properties.setPolicies(policyMap);

        List<RateLimitPolicy> policies = configuration.policyLoader(properties).loadPolicies();

        assertEquals(2, policies.size());
        assertEquals("default", policies.get(0).id());
        assertEquals("SLIDING_WINDOW", policies.get(0).algorithm());
        assertEquals(40L, policies.get(0).limit());
        assertEquals(KeyType.USER, policies.get(0).keyType());
        assertEquals(List.of("/api/**"), policies.get(0).paths());
        assertEquals(List.of("GET"), policies.get(0).methods());
        assertEquals(FailureMode.FAIL_CLOSED, policies.get(0).failureMode());

        assertEquals("checkout", policies.get(1).id());
        assertEquals("TOKEN_BUCKET", policies.get(1).algorithm());
        assertEquals(9L, policies.get(1).limit());
        assertEquals(9, policies.get(1).priority());
        assertEquals(FailureMode.FAIL_OPEN, policies.get(1).failureMode());
    }
}
