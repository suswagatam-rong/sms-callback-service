package com.tcs.sms.callbackservice.dto;

import org.junit.Test;

import javax.validation.ConstraintViolation;
import javax.validation.Validation;
import javax.validation.Validator;
import javax.validation.ValidatorFactory;
import java.util.Set;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DeliveryCallbackRequestValidationTest {

    private final Validator validator;

    public DeliveryCallbackRequestValidationTest() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        this.validator = factory.getValidator();
    }

    @Test
    public void shouldRejectNonIndianMobileNumbers() {
        DeliveryCallbackRequest request = new DeliveryCallbackRequest();
        request.setUmid("ABC123");
        request.setMobile("+911234567890");
        request.setSmsStatus("DELIVERED");
        request.setErrorCode("0");
        request.setErrorDesc("No Error");
        request.setDeliveryTime("2024-01-01 12:00:00");

        Set<ConstraintViolation<DeliveryCallbackRequest>> violations = validator.validate(request);

        assertTrue("Invalid Indian mobile number should be rejected",
                violations.stream().anyMatch(v -> "mobile".equals(v.getPropertyPath().toString())));
    }

    @Test
    public void shouldAcceptValidIndianMobileNumbers() {
        DeliveryCallbackRequest request = new DeliveryCallbackRequest();
        request.setUmid("ABC123");
        request.setMobile("+91 9876543210");
        request.setSmsStatus("DELIVERED");
        request.setErrorCode("0");
        request.setErrorDesc("No Error");
        request.setDeliveryTime("2024-01-01 12:00:00");

        Set<ConstraintViolation<DeliveryCallbackRequest>> violations = validator.validate(request);

        assertTrue("Valid Indian mobile number should be accepted",
                violations.stream().noneMatch(v -> "mobile".equals(v.getPropertyPath().toString())));
    }
}
