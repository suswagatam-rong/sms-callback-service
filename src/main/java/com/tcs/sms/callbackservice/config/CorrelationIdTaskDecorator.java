package com.tcs.sms.callbackservice.config;

import com.tcs.sms.callbackservice.constants.AppConstants;
import com.tcs.sms.callbackservice.util.CorrelationIdHolder;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;
import org.springframework.lang.NonNull;

public class CorrelationIdTaskDecorator implements TaskDecorator {

    @Override
    @NonNull
    public Runnable decorate(@NonNull Runnable runnable) {
        String correlationId = CorrelationIdHolder.get();
        return () -> {
            if (correlationId != null) {
                CorrelationIdHolder.set(correlationId);
                MDC.put(AppConstants.CORRELATION_ID_MDC_KEY, correlationId);
            }
            try {
                runnable.run();
            } finally {
                CorrelationIdHolder.clear();
                MDC.remove(AppConstants.CORRELATION_ID_MDC_KEY);
            }
        };
    }
}
