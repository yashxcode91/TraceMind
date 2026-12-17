package com.aiops.notificationservice.filter;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationServiceKeyFilterTest {

    @Test
    void protectsNotificationEndpointAndLeavesOnlyHealthOpen() {
        ServiceKeyFilter filter = new ServiceKeyFilter("notification-service-test-key-0123456789");
        assertFalse(filter.shouldNotFilter(new MockHttpServletRequest("POST", "/notifications")));
        assertTrue(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/actuator/health")));
    }

    @Test
    void deniesRequestsWithoutTheServiceKey() throws Exception {
        ServiceKeyFilter filter = new ServiceKeyFilter("notification-service-test-key-0123456789");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/notifications");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean();
        FilterChain chain = (req, res) -> reached.set(true);

        filter.doFilterInternal(request, response, chain);

        assertEquals(401, response.getStatus());
        assertFalse(reached.get());
    }
}
