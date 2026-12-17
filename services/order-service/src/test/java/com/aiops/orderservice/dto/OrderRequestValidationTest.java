package com.aiops.orderservice.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void acceptsKnownProductAndExplicitZeroAmountForFailureDemo() {
        OrderRequest request = new OrderRequest("demo-user", "PROD-1", 1, 0.0);
        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void rejectsNegativeOrExcessiveQuantities() {
        assertFalse(validator.validate(new OrderRequest("demo-user", "PROD-1", -1, 10.0)).isEmpty());
        assertFalse(validator.validate(new OrderRequest("demo-user", "PROD-1", 10_001, 10.0)).isEmpty());
    }

    @Test
    void rejectsUnknownProductsAndUnsafeCustomerIdentifiers() {
        assertFalse(validator.validate(new OrderRequest("demo-user", "PROD-999", 1, 10.0)).isEmpty());
        assertFalse(validator.validate(new OrderRequest("bad\ncustomer", "PROD-1", 1, 10.0)).isEmpty());
    }

    @Test
    void rejectsNullNegativeOversizedAndOverprecisionAmounts() {
        assertFalse(validator.validate(new OrderRequest("demo-user", "PROD-1", 1, null)).isEmpty());
        assertFalse(validator.validate(new OrderRequest("demo-user", "PROD-1", 1, -0.01)).isEmpty());
        assertFalse(validator.validate(new OrderRequest("demo-user", "PROD-1", 1, 1_000_000.01)).isEmpty());
        assertFalse(validator.validate(new OrderRequest("demo-user", "PROD-1", 1, 1.234)).isEmpty());
    }
}
