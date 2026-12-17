package com.aiops.orderservice.filter;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderSecurityFilterTest {

    private static final String SERVICE_KEY = "order-service-test-key-0123456789";

    @Test
    void publicOrderSubmissionIsOpenButAdminAndOrderReadsAreProtected() {
        ServiceKeyFilter filter = new ServiceKeyFilter(SERVICE_KEY);
        MockHttpServletRequest postOrder = new MockHttpServletRequest("POST", "/orders");
        MockHttpServletRequest getOrder = new MockHttpServletRequest("GET", "/orders/abc");
        MockHttpServletRequest admin = new MockHttpServletRequest("POST", "/admin/config");

        assertTrue(filter.shouldNotFilter(postOrder));
        assertFalse(filter.shouldNotFilter(getOrder));
        assertFalse(filter.shouldNotFilter(admin));
    }

    @Test
    void protectedOrderLookupRejectsMissingKeyAndAcceptsCorrectKey() throws Exception {
        ServiceKeyFilter filter = new ServiceKeyFilter(SERVICE_KEY);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/orders/abc");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean();
        FilterChain chain = (req, res) -> reached.set(true);

        filter.doFilterInternal(request, response, chain);
        assertEquals(401, response.getStatus());
        assertFalse(reached.get());

        request.addHeader(ServiceKeyFilter.HEADER, SERVICE_KEY);
        response = new MockHttpServletResponse();
        filter.doFilterInternal(request, response, chain);
        assertEquals(200, response.getStatus());
        assertTrue(reached.get());
    }

    @Test
    void gatewayIgnoresClientTraceIdsAndGeneratesFreshUuids() throws Exception {
        TraceIdFilter filter = new TraceIdFilter();
        String first = invokeWithSpoofedTraceId(filter, "reused-client-value");
        String second = invokeWithSpoofedTraceId(filter, "reused-client-value");

        UUID.fromString(first);
        UUID.fromString(second);
        assertNotEquals("reused-client-value", first);
        assertNotEquals(first, second);
    }

    private static String invokeWithSpoofedTraceId(TraceIdFilter filter, String clientTraceId) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/orders");
        request.addHeader(TraceIdFilter.TRACE_ID_HEADER, clientTraceId);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilterInternal(request, response, (req, res) -> { });
        return response.getHeader(TraceIdFilter.TRACE_ID_HEADER);
    }
}
