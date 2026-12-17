package com.aiops.inventoryservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of POST /inventory/reserve, sent by order-service. */
public record InventoryRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9-]+") String orderId,
        @NotBlank @Pattern(regexp = "PROD-[123]") String productId,
        @Min(1) @Max(10_000) int quantity) {
}
