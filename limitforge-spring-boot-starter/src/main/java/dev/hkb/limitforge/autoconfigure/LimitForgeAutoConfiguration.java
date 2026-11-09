package dev.hkb.limitforge.autoconfigure;

import dev.hkb.limitforge.config.LimitForgeProperties;
import dev.hkb.limitforge.core.engine.DefaultRateLimiter;
import dev.hkb.limitforge.core.engine.RateLimiter;
import dev.hkb.limitforge.core.factory.AlgorithmFactory;
import dev.hkb.limitforge.core.model.RateLimitPolicy;
import dev.hkb.limitforge.core.policy.PolicyLoader;
import dev.hkb.limitforge.core.resolver.DefaultKeyResolver;
import dev.hkb.limitforge.core.resolver.KeyResolver;
import dev.hkb.limitforge.core.storage.RateLimitRepository;
import dev.hkb.limitforge.core.storage.inMemory.InMemoryRateLimitRepository;
import dev.hkb.limitforge.core.storage.redis.RedisRateLimitRepository;
import dev.hkb.limitforge.filter.RateLimitFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@AutoConfiguration
@EnableConfigurationProperties(LimitForgeProperties.class)
@ConditionalOnProperty(prefix = "limitforge", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LimitForgeAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "limitforge", name = "storage", havingValue = "IN_MEMORY", matchIfMissing = true)
    public RateLimitRepository inMemoryRateLimitRepository() {
        return new InMemoryRateLimitRepository();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "limitforge", name = "storage", havingValue = "REDIS")
    public JedisPool jedisPool(LimitForgeProperties properties) {
        LimitForgeProperties.Redis redisProps = properties.getRedis();
        if (redisProps.getPassword() != null && !redisProps.getPassword().isBlank()) {
            return new JedisPool(new JedisPoolConfig(), redisProps.getHost(), redisProps.getPort(), redisProps.getTimeoutMs(), redisProps.getPassword());
        }
        return new JedisPool(new JedisPoolConfig(), redisProps.getHost(), redisProps.getPort(), redisProps.getTimeoutMs());
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "limitforge", name = "storage", havingValue = "REDIS")
    public RateLimitRepository redisRateLimitRepository(JedisPool jedisPool) {
        return new RedisRateLimitRepository(jedisPool);
    }

    @Bean
    @ConditionalOnMissingBean
    public AlgorithmFactory algorithmFactory(RateLimitRepository repository) {
        return new AlgorithmFactory(repository);
    }

    @Bean
    @ConditionalOnMissingBean
    public KeyResolver keyResolver() {
        return new DefaultKeyResolver();
    }

    @Bean
    @ConditionalOnMissingBean
    public PolicyLoader policyLoader(LimitForgeProperties properties) {
        return new PolicyLoader() {
            @Override
            public List<RateLimitPolicy> loadPolicies() {
                List<RateLimitPolicy> resolvedPolicies = new ArrayList<>();

                LimitForgeProperties.Policy defaults = properties.getDefaults();
                RateLimitPolicy defaultPolicy = new RateLimitPolicy(
                        "default",
                        defaults.getAlgorithm().name(),
                        defaults.getWindow().toMillis(),
                        defaults.getLimit(),
                        defaults.getKeyType(),
                        defaults.getPaths() != null ? defaults.getPaths() : List.of("/**"),
                        defaults.getMetadata() != null ? defaults.getMetadata() : Map.of(),
                        defaults.getMethods() != null ? defaults.getMethods() : List.of(),
                        0,
                        defaults.getFailureMode()
                );
                resolvedPolicies.add(defaultPolicy);

                if (properties.getPolicies() != null) {
                    for (Map.Entry<String, LimitForgeProperties.Policy> entry : properties.getPolicies().entrySet()) {
                        String policyName = entry.getKey();
                        LimitForgeProperties.Policy p = entry.getValue();

                        RateLimitPolicy customPolicy = new RateLimitPolicy(
                                policyName,
                                p.getAlgorithm().name(),
                                p.getWindow().toMillis(),
                                p.getLimit(),
                                p.getKeyType(),
                                p.getPaths() != null ? p.getPaths() : List.of("/**"),
                                p.getMetadata() != null ? p.getMetadata() : Map.of(),
                                p.getMethods() != null ? p.getMethods() : List.of(),
                                p.getPriority(),
                                p.getFailureMode()
                        );
                        resolvedPolicies.add(customPolicy);
                    }
                }

                return resolvedPolicies;
            }

            @Override
            public void refresh() {
                // No-op or reload implementation if dynamic refresh is supported
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean
    public RateLimiter rateLimiter(
            KeyResolver keyResolver,
            AlgorithmFactory algorithmFactory,
            PolicyLoader policyLoader
    ) {
        return new DefaultRateLimiter(keyResolver, algorithmFactory, policyLoader);
    }

    @Bean
    @ConditionalOnMissingBean
    public RateLimitFilter rateLimitFilter(RateLimiter rateLimiter) {
        return new RateLimitFilter(rateLimiter);
    }

    @Bean
    @ConditionalOnMissingBean
    public FilterRegistrationBean<RateLimitFilter> rateLimitFilterRegistration(RateLimitFilter filter) {
        FilterRegistrationBean<RateLimitFilter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(filter);
        registrationBean.addUrlPatterns("/api/*");
        registrationBean.setOrder(1);
        return registrationBean;
    }
}
