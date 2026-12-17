package com.aiops.paymentservice.filter;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentServiceKeyFilterTest {

    @Test
    void protectsPaymentEndpointAndLeavesOnlyHealthOpen() {
        ServiceKeyFilter filter = new ServiceKeyFilter("payment-service-test-key-0123456789");
        assertFalse(filter.shouldNotFilter(new MockHttpServletRequest("POST", "/payments")));
        assertTrue(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/actuator/health")));
    }

    @Test
    void deniesRequestsWithoutTheServiceKey() throws Exception {
        ServiceKeyFilter filter = new ServiceKeyFilter("payment-service-test-key-0123456789");
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/payments");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean();
        FilterChain chain = (req, res) -> reached.set(true);

        filter.doFilterInternal(request, response, chain);

        assertEquals(401, response.getStatus());
        assertFalse(reached.get());
    }
}
