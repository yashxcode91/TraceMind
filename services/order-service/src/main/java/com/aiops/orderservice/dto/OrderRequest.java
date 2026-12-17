package com.aiops.orderservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of POST /orders - what a client sends to place an order. */
public record OrderRequest(
        @NotBlank
        @Size(max = 80)
        @Pattern(regexp = "[A-Za-z0-9._@-]+")
        String customerId,
        @NotBlank
        @Pattern(regexp = "PROD-[123]")
        String productId,
        @Min(1)
        @Max(10_000)
        int quantity,
        // Zero remains accepted for the deliberate payment_failure demo path.
        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("1000000.00")
        @Digits(integer = 7, fraction = 2)
        Double amount) {
}
