package com.tcs.sms.callbackservice.service;

import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.util.CorrelationIdHolder;
import com.tcs.sms.callbackservice.util.InputSanitizer;
import com.tcs.sms.callbackservice.util.TimestampParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service
public class SmsDeliveryCallbackService {

    private final SmsDeliveryProcessor processor;
    private final Executor updateExecutor;
    private final long processingTimeoutMs;

    public SmsDeliveryCallbackService(
            @NonNull SmsDeliveryProcessor processor,
            @Qualifier("updateExecutor")
            @NonNull Executor updateExecutor,
            @Value("${sms.callback.processing-timeout-ms}")
            long processingTimeoutMs) {

        this.processor = processor;
        this.updateExecutor = updateExecutor;
        this.processingTimeoutMs = processingTimeoutMs;
    }

    public void processCallback(
            @NonNull DeliveryCallbackRequest request) {

        Objects.requireNonNull(
                request,
                "Delivery callback request must not be null"
        );

        sanitizeRequest(request);

        String correlationId =
                CorrelationIdHolder.get();

        Timestamp receivedAt =
                TimestampParser.now();

        log.info(
                "Callback received umid={} status={} correlationId={} receivedAt={}",
                request.getUmid(),
                request.getNormalizedSmsStatus(),
                correlationId,
                receivedAt
        );

        CompletableFuture<Void> processingFuture =
                CompletableFuture.runAsync(
                        () -> processor.process(
                                request,
                                correlationId,
                                receivedAt
                        ),
                        updateExecutor
                );

        try {

            processingFuture.get(
                    processingTimeoutMs,
                    TimeUnit.MILLISECONDS
            );

        } catch (TimeoutException ex) {

            log.warn(
                    "Callback processing exceeded timeout={}ms " +
                    "umid={} correlationId={}",
                    processingTimeoutMs,
                    request.getUmid(),
                    correlationId
            );

        } catch (Exception ex) {

            log.error(
                    "Callback processing failed " +
                    "umid={} correlationId={}",
                    request.getUmid(),
                    correlationId,
                    ex
            );

            throw new IllegalStateException(
                    "Callback processing failed",
                    ex
            );
        }
    }

    private void sanitizeRequest(
            @NonNull DeliveryCallbackRequest request) {

        request.setUmid(
                InputSanitizer.sanitize(
                        request.getUmid()
                )
        );

        request.setMobile(
                InputSanitizer.sanitize(
                        request.getMobile()
                )
        );

        request.setSmsStatus(
                InputSanitizer.sanitize(
                        request.getSmsStatus()
                )
        );

        request.setErrorCode(
                InputSanitizer.sanitize(
                        request.getErrorCode()
                )
        );

        request.setErrorDesc(
                InputSanitizer.sanitize(
                        request.getErrorDesc()
                )
        );

        request.setDeliveryTime(
                InputSanitizer.sanitize(
                        request.getDeliveryTime()
                )
        );
    }
}
