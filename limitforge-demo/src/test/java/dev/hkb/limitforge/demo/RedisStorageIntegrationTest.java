package dev.hkb.limitforge.demo;

import dev.hkb.limitforge.filter.RateLimitFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Testcontainers
class RedisStorageIntegrationTest {

    @Container
    static final GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        registry.add("limitforge.enabled", () -> "true");
        registry.add("limitforge.storage", () -> "REDIS");
        registry.add("limitforge.redis.host", () -> redis.getHost());
        registry.add("limitforge.redis.port", () -> redis.getMappedPort(6379));
        registry.add("limitforge.redis.timeout-ms", () -> 2000);
        registry.add("limitforge.defaults.limit", () -> "2");
        registry.add("limitforge.defaults.window", () -> "PT10S");
    }

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private RateLimitFilter rateLimitFilter;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(rateLimitFilter)
                .build();
    }

    @Test
    void redis_storage_enforces_the_rate_limit_for_the_same_client() throws Exception {
        String remoteAddress = "203.0.113.22";

        mockMvc.perform(get("/api/demo").with(request -> {
                    request.setRemoteAddr(remoteAddress);
                    return request;
                }))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/demo").with(request -> {
                    request.setRemoteAddr(remoteAddress);
                    return request;
                }))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/demo").with(request -> {
                    request.setRemoteAddr(remoteAddress);
                    return request;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }
}
