package com.tcs.sms.callbackservice.service;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.model.CallbackAuditEvent;
import com.tcs.sms.callbackservice.model.CersaiBulkSearchEnquiry;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import com.tcs.sms.callbackservice.repository.CallbackAuditRepository;
import com.tcs.sms.callbackservice.repository.CersaiBulkSearchEnquiryRepository;
import com.tcs.sms.callbackservice.repository.SmsTransactionRepository;
import com.tcs.sms.callbackservice.util.TimestampParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;

@Slf4j
@Service
public class SmsDeliveryProcessor {

    private final CersaiBulkSearchEnquiryRepository cersaiRepository;
    private final SmsTransactionRepository transactionRepository;
    private final CallbackAuditRepository auditRepository;

    public SmsDeliveryProcessor(
            CersaiBulkSearchEnquiryRepository cersaiRepository,
            SmsTransactionRepository transactionRepository,
            CallbackAuditRepository auditRepository) {
        this.cersaiRepository = cersaiRepository;
        this.transactionRepository = transactionRepository;
        this.auditRepository = auditRepository;
    }

    @Transactional
    public void process(
            @NonNull DeliveryCallbackRequest request,
            String correlationId,
            @NonNull Timestamp receivedAt) {

        String smsRefId = request.getUmid();
        SmsStatus status = request.getSmsStatusEnum();

        Timestamp deliveryTime =
                TimestampParser.parseDeliveryTime(request.getDeliveryTime());

        CersaiBulkSearchEnquiry enquiry =
                cersaiRepository.findBySmsRefId(smsRefId);

        if (enquiry == null) {
            log.warn(
                    "Unknown SMS reference smsRefId={} correlationId={}",
                    smsRefId,
                    correlationId
            );

            saveAudit(
                    request,
                    null,
                    deliveryTime,
                    "UNKNOWN_REFERENCE",
                    false,
                    false,
                    false,
                    correlationId,
                    receivedAt
            );
            return;
        }

        boolean sentStatusMismatch =
                !"Y".equalsIgnoreCase(enquiry.getSmsSentStatus());

        if (sentStatusMismatch) {
            log.warn(
                    "SMS sent status mismatch smsRefId={} cersaiSmsSentStatus={} " +
                    "gatewayStatus={} correlationId={}",
                    smsRefId,
                    enquiry.getSmsSentStatus(),
                    status,
                    correlationId
            );
        }

        String mobileNo =
                resolveMobile(request.getMobile(), enquiry.getMobileNo());

        SmsTransaction transaction =
                SmsTransaction.builder()
                        .smsRefId(smsRefId)
                        .mobileNo(mobileNo)
                        .smsStatus(status)
                        .errorCode(request.getErrorCode())
                        .errorDesc(request.getErrorDesc())
                        .deliveryTime(deliveryTime)
                        .callbackReceivedTime(receivedAt)
                        .lastUpdatedTimestamp(TimestampParser.now())
                        .build();

        boolean transactionUpdated =
                transactionRepository.upsertLatest(transaction);

        String eventType;

        if (sentStatusMismatch) {
            eventType = "SENT_STATUS_MISMATCH";
        } else if (transactionUpdated) {
            eventType = "DELIVERY_REPORT_PROCESSED";
        } else {
            eventType = "DELIVERY_REPORT_OUT_OF_ORDER";
        }

        saveAudit(
                request,
                enquiry,
                deliveryTime,
                eventType,
                true,
                transactionUpdated,
                sentStatusMismatch,
                correlationId,
                receivedAt
        );
    }

    private void saveAudit(
            DeliveryCallbackRequest request,
            CersaiBulkSearchEnquiry enquiry,
            Timestamp deliveryTime,
            String eventType,
            boolean recordFound,
            boolean transactionUpdated,
            boolean sentStatusMismatch,
            String correlationId,
            Timestamp receivedAt) {

        String mobileNo =
                enquiry == null
                        ? request.getMobile()
                        : resolveMobile(
                                request.getMobile(),
                                enquiry.getMobileNo()
                        );

        String smsSentStatus =
                enquiry == null
                        ? null
                        : enquiry.getSmsSentStatus();

        CallbackAuditEvent auditEvent =
                CallbackAuditEvent.builder()
                        .smsRefId(request.getUmid())
                        .mobileNo(mobileNo)
                        .smsStatus(request.getNormalizedSmsStatus())
                        .errorCode(request.getErrorCode())
                        .errorDesc(request.getErrorDesc())
                        .deliveryTime(deliveryTime)
                        .smsSentStatusAtCallback(smsSentStatus)
                        .sentStatusMismatch(sentStatusMismatch)
                        .eventType(eventType)
                        .recordFound(recordFound)
                        .transactionUpdated(transactionUpdated)
                        .correlationId(correlationId)
                        .receivedAt(receivedAt)
                        .build();

        auditRepository.save(auditEvent);
    }

    private String resolveMobile(
            String callbackMobile,
            String cersaiMobile) {

        if (callbackMobile != null &&
                !callbackMobile.trim().isEmpty()) {
            return callbackMobile;
        }

        return cersaiMobile;
    }
}
