package com.aiops.notificationservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body of POST /notifications, sent by payment-service. */
public record NotificationRequest(
        @NotBlank @Pattern(regexp = "[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}") String orderId,
        @NotBlank @Size(max = 80) @Pattern(regexp = "[A-Za-z0-9._@-]+") String customerId,
        @NotBlank @Size(max = 256) String message) {
}
