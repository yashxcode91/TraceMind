package com.aiops.orderservice.service;

import com.aiops.orderservice.client.InventoryClient;
import com.aiops.orderservice.client.PaymentClient;
import com.aiops.orderservice.config.RuntimeConfig;
import com.aiops.orderservice.dto.InventoryRequest;
import com.aiops.orderservice.dto.InventoryResponse;
import com.aiops.orderservice.dto.OrderRequest;
import com.aiops.orderservice.dto.OrderResponse;
import com.aiops.orderservice.dto.PaymentRequest;
import com.aiops.orderservice.dto.PaymentResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderServiceTest {

    @Test
    void rejectsZeroAmountBeforeCallingDownstreamWhenRuntimeGuardIsEnabled() {
        PaymentClient payment = mock(PaymentClient.class);
        InventoryClient inventory = mock(InventoryClient.class);
        RuntimeConfig runtimeConfig = new RuntimeConfig();
        runtimeConfig.setRejectZeroAmount(true);
        OrderService service = new OrderService(payment, inventory, runtimeConfig);

        OrderResponse response = service.placeOrder(new OrderRequest("demo-user", "PROD-1", 1, 0.0));

        assertEquals("REJECTED_AT_GATEWAY", response.status());
        verify(payment, never()).charge(any(PaymentRequest.class));
        verify(inventory, never()).reserve(any(InventoryRequest.class));
    }

    @Test
    void evictsOldestOrdersWhenTheInMemoryCacheReachesItsLimit() {
        PaymentClient payment = mock(PaymentClient.class);
        InventoryClient inventory = mock(InventoryClient.class);
        when(payment.charge(any(PaymentRequest.class)))
                .thenReturn(new PaymentResponse("payment", "order", "SUCCESS"));
        when(inventory.reserve(any(InventoryRequest.class)))
                .thenReturn(new InventoryResponse("reservation", "order", "RESERVED"));
        OrderService service = new OrderService(payment, inventory, new RuntimeConfig());

        String oldestOrderId = null;
        String latestOrderId = null;
        for (int i = 0; i < 10_001; i++) {
            OrderResponse response = service.placeOrder(new OrderRequest("demo-user", "PROD-1", 1, 10.0));
            if (i == 0) {
                oldestOrderId = response.orderId();
            }
            latestOrderId = response.orderId();
        }

        assertNull(service.getOrder(oldestOrderId));
        assertNotNull(service.getOrder(latestOrderId));
    }
}
