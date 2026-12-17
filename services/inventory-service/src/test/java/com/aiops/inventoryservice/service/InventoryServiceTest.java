package com.aiops.inventoryservice.service;

import com.aiops.inventoryservice.dto.InventoryRequest;
import com.aiops.inventoryservice.dto.InventoryResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InventoryServiceTest {

    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService();
        service.seedStock();
    }

    @Test
    void rejectsNegativeZeroAndExcessiveReservationQuantities() {
        for (int quantity : new int[]{-1, 0, 10_001}) {
            ResponseStatusException error = assertThrows(
                    ResponseStatusException.class,
                    () -> service.reserve(new InventoryRequest(UUID.randomUUID().toString(), "PROD-1", quantity)));
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        }
    }

    @Test
    void rejectsProductsOutsideTheConfiguredCatalog() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.reserve(new InventoryRequest(UUID.randomUUID().toString(), "PROD-999", 1)));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(0, service.currentStock().getOrDefault("PROD-999", 0));
    }

    @Test
    void validReservationDecreasesStockAndInsufficientStockDoesNotChangeIt() {
        InventoryResponse reserved = service.reserve(new InventoryRequest(UUID.randomUUID().toString(), "PROD-3", 1));
        assertEquals("RESERVED", reserved.status());
        assertEquals(1, service.currentStock().get("PROD-3"));

        InventoryResponse rejected = service.reserve(new InventoryRequest(UUID.randomUUID().toString(), "PROD-3", 2));
        assertEquals("OUT_OF_STOCK", rejected.status());
        assertEquals(1, service.currentStock().get("PROD-3"));
    }

    @Test
    void restockIsRestrictedToKnownProductsAndBoundedAmountsAndTotalStock() {
        ResponseStatusException unknown = assertThrows(
                ResponseStatusException.class, () -> service.restock("PROD-999", 1));
        assertEquals(HttpStatus.BAD_REQUEST, unknown.getStatusCode());

        ResponseStatusException tooLarge = assertThrows(
                ResponseStatusException.class, () -> service.restock("PROD-1", 10_001));
        assertEquals(HttpStatus.BAD_REQUEST, tooLarge.getStatusCode());

        for (int i = 0; i < 90; i++) {
            service.restock("PROD-1", 10_000);
        }
        assertEquals(1_000_000, service.currentStock().get("PROD-1"));

        ResponseStatusException overflow = assertThrows(
                ResponseStatusException.class, () -> service.restock("PROD-1", 1));
        assertEquals(HttpStatus.CONFLICT, overflow.getStatusCode());
    }

    @Test
    void concurrentReservationsCannotOversellTheScarceProduct() throws Exception {
        int callers = 12;
        ExecutorService executor = Executors.newFixedThreadPool(callers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();
        try {
            for (int i = 0; i < callers; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    return service.reserve(new InventoryRequest(UUID.randomUUID().toString(), "PROD-3", 1)).status();
                }));
            }
            start.countDown();
            int reserved = 0;
            for (Future<String> result : results) {
                if ("RESERVED".equals(result.get())) {
                    reserved++;
                }
            }
            assertEquals(2, reserved);
            assertEquals(0, service.currentStock().get("PROD-3"));
        } finally {
            executor.shutdownNow();
        }
    }
}
