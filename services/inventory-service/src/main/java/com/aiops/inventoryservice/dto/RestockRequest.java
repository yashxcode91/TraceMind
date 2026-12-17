package com.aiops.inventoryservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Body of POST /admin/restock. */
public record RestockRequest(
        @NotBlank @Pattern(regexp = "PROD-[123]") String productId,
        @Min(1) @Max(10_000) int quantity) {
}
