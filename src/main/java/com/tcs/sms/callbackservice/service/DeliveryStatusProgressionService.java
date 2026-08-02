package com.tcs.sms.callbackservice.service;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Slf4j
@Service
public class DeliveryStatusProgressionService {

    public boolean shouldUpdate(@NonNull SmsTransaction existing, @NonNull DeliveryCallbackRequest request) {
        Objects.requireNonNull(existing, "Existing SMS transaction must not be null");
        Objects.requireNonNull(request, "Delivery callback request must not be null");

        SmsStatus incomingStatus = request.getSmsStatusEnum();
        SmsStatus currentStatus = existing.getDeliveryStatus();

        log.debug("Evaluating status progression umid={} currentStatus={} incomingStatus={}",
                existing.getUmid(),
                currentStatus == null ? "NONE" : currentStatus.name(),
                incomingStatus == null ? "NONE" : incomingStatus.name());

        if (incomingStatus == null) {
            log.debug("Rejecting update because incoming status is null umid={}", existing.getUmid());
            return false;
        }

        if (currentStatus == null) {
            log.debug("Allowing update because current status is null umid={}", existing.getUmid());
            return true;
        }

        if (incomingStatus.shouldOverwrite(currentStatus)) {
            log.debug("Allowing update due to status progression umid={} {} -> {}",
                    existing.getUmid(), currentStatus.name(), incomingStatus.name());
            return true;
        }

        if (incomingStatus == currentStatus) {
            boolean errorDetailsChanged = hasErrorDetailsChanged(existing, request);
            log.debug("Duplicate status received umid={} status={} errorDetailsChanged={}",
                    existing.getUmid(), incomingStatus.name(), errorDetailsChanged);
            return errorDetailsChanged;
        }

        log.debug("Rejecting non-progressive status change umid={} {} -> {}",
                existing.getUmid(), currentStatus.name(), incomingStatus.name());
        return false;
    }

    private boolean hasErrorDetailsChanged(@NonNull SmsTransaction existing, @NonNull DeliveryCallbackRequest request) {
        return !safeEquals(existing.getErrorCode(), request.getErrorCode())
                || !safeEquals(existing.getErrorDesc(), request.getErrorDesc());
    }

    private boolean safeEquals(String left, String right) {
        if (left == null) {
            return right == null;
        }
        return left.equals(right);
    }
}
