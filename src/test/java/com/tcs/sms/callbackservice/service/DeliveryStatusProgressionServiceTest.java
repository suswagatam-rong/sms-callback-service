package com.tcs.sms.callbackservice.service;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliveryStatusProgressionServiceTest {

    private final DeliveryStatusProgressionService progressionService = new DeliveryStatusProgressionService();

    @Test
    void shouldUpdateWhenStatusProgresses() {
        SmsTransaction existing = SmsTransaction.builder()
                .umid("UMID1")
                .deliveryStatus(SmsStatus.SENT)
                .errorCode("000")
                .errorDesc("SUCCESS")
                .build();

        DeliveryCallbackRequest request = buildRequest(SmsStatus.DELIVERED.name(), "000", "SUCCESS");

        assertTrue(progressionService.shouldUpdate(existing, request));
    }

    @Test
    void shouldNotUpdateDuplicateStatusWithSameErrorDetails() {
        SmsTransaction existing = SmsTransaction.builder()
                .umid("UMID1")
                .deliveryStatus(SmsStatus.DELIVERED)
                .errorCode("000")
                .errorDesc("SUCCESS")
                .build();

        DeliveryCallbackRequest request = buildRequest(SmsStatus.DELIVERED.name(), "000", "SUCCESS");

        assertFalse(progressionService.shouldUpdate(existing, request));
    }

    @Test
    void shouldUpdateDuplicateStatusWhenErrorDetailsChange() {
        SmsTransaction existing = SmsTransaction.builder()
                .umid("UMID1")
                .deliveryStatus(SmsStatus.FAILED)
                .errorCode("001")
                .errorDesc("TEMP")
                .build();

        DeliveryCallbackRequest request = buildRequest(SmsStatus.FAILED.name(), "002", "FINAL");

        assertTrue(progressionService.shouldUpdate(existing, request));
    }

    @Test
    void shouldUpdateWhenCurrentStatusIsNull() {
        SmsTransaction existing = SmsTransaction.builder()
                .umid("UMID1")
                .deliveryStatus(null)
                .errorCode("000")
                .errorDesc("SUCCESS")
                .build();

        DeliveryCallbackRequest request = buildRequest(SmsStatus.SUBMITTED.name(), "000", "SUCCESS");

        assertTrue(progressionService.shouldUpdate(existing, request));
    }

    @Test
    void shouldNotUpdateWhenStatusRegresses() {
        SmsTransaction existing = SmsTransaction.builder()
                .umid("UMID1")
                .deliveryStatus(SmsStatus.SENT)
                .errorCode("000")
                .errorDesc("SUCCESS")
                .build();

        DeliveryCallbackRequest request = buildRequest(SmsStatus.SUBMITTED.name(), "000", "SUCCESS");

        assertFalse(progressionService.shouldUpdate(existing, request));
    }

    @Test
    void shouldNotUpdateForInvalidSmsStatus() {
        SmsTransaction existing = SmsTransaction.builder()
                .umid("UMID1")
                .deliveryStatus(SmsStatus.SENT)
                .errorCode("000")
                .errorDesc("SUCCESS")
                .build();

        DeliveryCallbackRequest request = buildRequest("INVALID", "000", "SUCCESS");

        assertFalse(progressionService.shouldUpdate(existing, request));
    }

    private DeliveryCallbackRequest buildRequest(String status, String errorCode, String errorDesc) {
        DeliveryCallbackRequest request = new DeliveryCallbackRequest();
        request.setUmid("UMID1");
        request.setSmsStatus(status);
        request.setErrorCode(errorCode);
        request.setErrorDesc(errorDesc);
        request.setDeliveryTime("2026-07-31 11:30:54");
        return request;
    }
}
