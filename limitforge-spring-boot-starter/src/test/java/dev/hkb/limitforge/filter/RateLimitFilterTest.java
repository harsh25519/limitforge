package dev.hkb.limitforge.filter;

import dev.hkb.limitforge.constants.DecisionStatus;
import dev.hkb.limitforge.core.engine.RateLimiter;
import dev.hkb.limitforge.core.model.RateLimitDecision;
import dev.hkb.limitforge.core.model.RateLimitRequest;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitFilterTest {

    @Test
    void allowed_requests_pass_through_and_include_rate_limit_headers() throws ServletException, IOException {
        AtomicReference<RateLimitRequest> capturedRequest = new AtomicReference<>();
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        RateLimiter rateLimiter = request -> {
            capturedRequest.set(request);
            return RateLimitDecision.allow(12L, "default");
        };

        RateLimitFilter filter = new RateLimitFilter(rateLimiter);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("GET");
        request.setRequestURI("/api/orders");
        request.addHeader("X-Forwarded-For", "203.0.113.10, 10.0.0.1");
        request.addHeader("X-Trace-Id", "trace-42");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (servletRequest, servletResponse) -> chainCalled.set(true);

        filter.doFilter(request, response, chain);

        assertTrue(chainCalled.get());
        assertEquals("203.0.113.10", capturedRequest.get().remoteAddress());
        assertEquals("/api/orders", capturedRequest.get().path());
        assertEquals("GET", capturedRequest.get().method());
        assertEquals("trace-42", capturedRequest.get().headers().get("X-Trace-Id"));
        assertEquals("12", response.getHeader("X-RateLimit-Remaining"));
        assertEquals("default", response.getHeader("X-RateLimit-Policy"));
        assertNull(response.getHeader("Retry-After"));
    }

    @Test
    void denied_requests_return_429_and_stop_filter_chain() throws ServletException, IOException {
        RateLimiter rateLimiter = request -> new RateLimitDecision(
                false,
                DecisionStatus.REJECTED,
                0,
                60,
                "default",
                "Too many requests"
        );

        RateLimitFilter filter = new RateLimitFilter(rateLimiter);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("POST");
        request.setRequestURI("/checkout");
        request.setRemoteAddr("198.51.100.7");

        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        FilterChain chain = (servletRequest, servletResponse) -> chainCalled.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(chainCalled.get());
        assertEquals(429, response.getStatus());
        assertEquals("60", response.getHeader("Retry-After"));
        assertEquals("default", response.getHeader("X-RateLimit-Policy"));
        assertEquals("0", response.getHeader("X-RateLimit-Remaining"));
        assertEquals("Too many requests", response.getContentAsString());
    }

    @Test
    void fallback_message_is_used_when_no_decision_message_exists() throws ServletException, IOException {
        RateLimiter rateLimiter = request -> new RateLimitDecision(
                false,
                DecisionStatus.REJECTED,
                0,
                30,
                "default",
                null
        );

        RateLimitFilter filter = new RateLimitFilter(rateLimiter);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod("GET");
        request.setRequestURI("/api/test");
        request.setRemoteAddr("203.0.113.99");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (servletRequest, servletResponse) -> {
            throw new AssertionError("The chain should not continue when the request is rejected");
        });

        assertEquals(429, response.getStatus());
        assertEquals("Rate limit exceeded. Try again later.", response.getContentAsString());
    }
}
