package com.aiops.paymentservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of POST /payments, sent by order-service. */
public record PaymentRequest(
        @NotBlank @Pattern(regexp = "[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}") String orderId,
        @NotBlank @Size(max = 80) @Pattern(regexp = "[A-Za-z0-9._@-]+") String customerId,
        @NotNull @DecimalMin("0.0") @DecimalMax("1000000.00") @Digits(integer = 7, fraction = 2) Double amount) {
}
