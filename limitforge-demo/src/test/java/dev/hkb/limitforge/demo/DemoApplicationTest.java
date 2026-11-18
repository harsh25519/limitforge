package dev.hkb.limitforge.demo;

import dev.hkb.limitforge.filter.RateLimitFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class DemoApplicationTest {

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
    void rateLimit_is_enforced_for_api_calls() throws Exception {
        String clientIp = "192.168.1.100";

        mockMvc.perform(get("/api/demo").with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                }))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/demo").with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                }))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/demo").with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }
}