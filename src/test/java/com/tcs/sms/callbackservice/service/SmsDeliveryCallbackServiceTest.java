package com.tcs.sms.callbackservice.service;

import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.util.CorrelationIdHolder;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class SmsDeliveryCallbackServiceTest {

    @Mock
    private SmsDeliveryProcessor processor;

    @AfterEach
    void tearDown() {
        CorrelationIdHolder.clear();
    }

    @Test
    void shouldSanitizeRequestAndDelegateToProcessor() {

        Executor executor = Runnable::run;

        SmsDeliveryCallbackService service =
                new SmsDeliveryCallbackService(
                        processor,
                        executor,
                        950
                );

        CorrelationIdHolder.set("CORR-123");

        DeliveryCallbackRequest request =
                request(
                        "  UMID-123\t",
                        "9876543210\r\n",
                        " delivered ",
                        " 000 ",
                        " success\t",
                        "2026-08-12 18:00:00"
                );

        service.processCallback(request);

        ArgumentCaptor<DeliveryCallbackRequest> captor =
                ArgumentCaptor.forClass(
                        DeliveryCallbackRequest.class
                );

        verify(processor)
                .process(
                        captor.capture(),
                        org.mockito.ArgumentMatchers.eq(
                                "CORR-123"
                        ),
                        org.mockito.ArgumentMatchers.any()
                );

        DeliveryCallbackRequest processed =
                captor.getValue();

        assertEquals(
                "UMID-123",
                processed.getUmid()
        );

        assertEquals(
                "9876543210",
                processed.getMobile()
        );

        assertEquals(
                "delivered",
                processed.getSmsStatus()
        );

        assertEquals(
                "000",
                processed.getErrorCode()
        );

        assertEquals(
                "success",
                processed.getErrorDesc()
        );
    }

    @Test
    void shouldPropagateProcessorFailureAsIllegalStateException() {

        Executor executor = Runnable::run;

        SmsDeliveryCallbackService service =
                new SmsDeliveryCallbackService(
                        processor,
                        executor,
                        950
                );

        doThrow(
                new RuntimeException("DB failure")
        )
                .when(processor)
                .process(
                        org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.any()
                );

        DeliveryCallbackRequest request =
                request(
                        "UMID-123",
                        "9876543210",
                        "DELIVERED",
                        "000",
                        "SUCCESS",
                        "2026-08-12 18:00:00"
                );

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () -> service.processCallback(request)
                );

        assertEquals(
                "Callback processing failed",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectNullRequest() {

        Executor executor = Runnable::run;

        SmsDeliveryCallbackService service =
                new SmsDeliveryCallbackService(
                        processor,
                        executor,
                        950
                );

        assertThrows(
                NullPointerException.class,
                () -> service.processCallback(null)
        );
    }

    @Test
    void shouldReturnAfterProcessingTimeout() {

        Executor executor = command -> {
            Thread thread = new Thread(() -> {
                try {
                    TimeUnit.MILLISECONDS.sleep(300);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            });

            thread.start();
        };

        SmsDeliveryCallbackService service =
                new SmsDeliveryCallbackService(
                        processor,
                        executor,
                        10
                );

        DeliveryCallbackRequest request =
                request(
                        "UMID-123",
                        "9876543210",
                        "DELIVERED",
                        "000",
                        "SUCCESS",
                        "2026-08-12 18:00:00"
                );

        service.processCallback(request);
    }

    private DeliveryCallbackRequest request(
            String umid,
            String mobile,
            String status,
            String errorCode,
            String errorDesc,
            String deliveryTime) {

        DeliveryCallbackRequest request =
                new DeliveryCallbackRequest();

        request.setUmid(umid);
        request.setMobile(mobile);
        request.setSmsStatus(status);
        request.setErrorCode(errorCode);
        request.setErrorDesc(errorDesc);
        request.setDeliveryTime(deliveryTime);

        return request;
    }
}
