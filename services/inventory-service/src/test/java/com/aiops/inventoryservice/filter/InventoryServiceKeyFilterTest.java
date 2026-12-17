package com.aiops.inventoryservice.filter;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryServiceKeyFilterTest {

    @Test
    void protectsReservationAndAdminPathsButLeavesHealthCheckOpen() {
        ServiceKeyFilter filter = new ServiceKeyFilter("inventory-service-test-key-0123456789");
        assertFalse(filter.shouldNotFilter(new MockHttpServletRequest("POST", "/inventory/reserve")));
        assertFalse(filter.shouldNotFilter(new MockHttpServletRequest("POST", "/admin/restock")));
        assertTrue(filter.shouldNotFilter(new MockHttpServletRequest("GET", "/actuator/health")));
    }

    @Test
    void rejectsMissingKeyAndAllowsTheConfiguredKey() throws Exception {
        String key = "inventory-service-test-key-0123456789";
        ServiceKeyFilter filter = new ServiceKeyFilter(key);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/inventory/reserve");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean reached = new AtomicBoolean();
        FilterChain chain = (req, res) -> reached.set(true);

        filter.doFilterInternal(request, response, chain);
        assertEquals(401, response.getStatus());
        assertFalse(reached.get());

        request.addHeader(ServiceKeyFilter.HEADER, key);
        response = new MockHttpServletResponse();
        filter.doFilterInternal(request, response, chain);
        assertEquals(200, response.getStatus());
        assertTrue(reached.get());
    }
}
