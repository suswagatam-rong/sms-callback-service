package com.tcs.sms.callbackservice.service;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.util.CorrelationIdHolder;
import com.tcs.sms.callbackservice.util.InputSanitizer;
import com.tcs.sms.callbackservice.util.TimestampParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Slf4j
@Service
public class SmsDeliveryCallbackService {

    private final SmsDeliveryProcessor processor;
    private final Executor updateExecutor;
    @SuppressWarnings("unused")
    private final long processingTimeoutMs;

    public SmsDeliveryCallbackService(SmsDeliveryProcessor processor,
            @Qualifier("updateExecutor") Executor updateExecutor,
            @Value("${sms.callback.processing-timeout-ms}") long processingTimeoutMs) {

        this.processor = processor;
        this.updateExecutor = updateExecutor;
        this.processingTimeoutMs = processingTimeoutMs;
    }

    public void processCallback(DeliveryCallbackRequest request) {

        Objects.requireNonNull(request, "Delivery callback request must not be null");

        sanitizeRequest(request);

        if (!isPrecheckPassed(request)) {
            throw new IllegalArgumentException("Pre-check failed");
        }

        String correlationId = CorrelationIdHolder.get();
        Timestamp receivedAt = TimestampParser.now();

        log.info("Callback received umid={} status={} correlationId={} receivedAt={}",
                request.getUmid(), request.getNormalizedSmsStatus(), correlationId, receivedAt);

        CompletableFuture.runAsync(() -> {
            try {
                processor.process(request, correlationId, receivedAt);
            } catch (Exception ex) {
                log.error("Async processing failed umid={} correlationId={}",
                        request.getUmid(), correlationId, ex);
            }
        }, updateExecutor);
    }

    private void sanitizeRequest(DeliveryCallbackRequest request) {
        request.setUmid(InputSanitizer.sanitize(request.getUmid()));
        request.setMobile(InputSanitizer.sanitize(request.getMobile()));
        request.setSmsStatus(InputSanitizer.sanitize(request.getSmsStatus()));
        request.setErrorCode(InputSanitizer.sanitize(request.getErrorCode()));
        request.setErrorDesc(InputSanitizer.sanitize(request.getErrorDesc()));
        request.setDeliveryTime(InputSanitizer.sanitize(request.getDeliveryTime()));
    }

    private boolean isPrecheckPassed(DeliveryCallbackRequest request) {
        if (SmsStatus.fromValue(request.getNormalizedSmsStatus()) == null) {
            log.warn("Invalid sms_status enum value: {}", request.getSmsStatus());
            return false;
        }

        if (TimestampParser.isFuture(request.getDeliveryTime())) {
            log.warn("delivery_time is in the future: {}", request.getDeliveryTime());
            return false;
        }

        if ("DELIVERED".equals(request.getNormalizedSmsStatus())
                && !"0".equals(request.getErrorCode())) {
            log.warn("DELIVERED status with non-zero error_code: {}", request.getErrorCode());
            return false;
        }

        return true;
    }
}
