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
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;

@Slf4j
@Service
public class SmsDeliveryProcessor {

    private final CersaiBulkSearchEnquiryRepository cersaiRepository;
    private final SmsTransactionRepository transactionRepository;
    private final CallbackAuditRepository auditRepository;

    public SmsDeliveryProcessor(CersaiBulkSearchEnquiryRepository cersaiRepository,
            SmsTransactionRepository transactionRepository,
            CallbackAuditRepository auditRepository) {
        this.cersaiRepository = cersaiRepository;
        this.transactionRepository = transactionRepository;
        this.auditRepository = auditRepository;
    }

    @Transactional
    public void process(DeliveryCallbackRequest request, String correlationId, Timestamp receivedAt) {

        log.info("Processing SMS delivery callback started smsRefId={} status={} correlationId={}",
                request.getUmid(), request.getSmsStatusEnum(), correlationId);

        String smsRefId = request.getUmid();
        SmsStatus status = request.getSmsStatusEnum();

        Timestamp deliveryTime = TimestampParser.parseDeliveryTime(request.getDeliveryTime());

        CersaiBulkSearchEnquiry enquiry = cersaiRepository.findBySmsRefId(smsRefId);

        if (enquiry == null) {
            log.warn("Unknown SMS reference smsRefId={} correlationId={}", smsRefId, correlationId);
            saveAudit(request, null, deliveryTime, "UNKNOWN_REFERENCE", false, false, false, correlationId, receivedAt);
            return;
        }

        boolean sentStatusMismatch = !"Y".equalsIgnoreCase(enquiry.getSmsSentStatus());

        if (sentStatusMismatch) {
            log.warn("SMS sent status mismatch smsRefId={} cersaiSmsSentStatus={} gatewayStatus={} correlationId={}",
                    smsRefId, enquiry.getSmsSentStatus(), status, correlationId);
        }

        String registeredMobile = enquiry.getMobileNo();
        String callbackMobile = request.getMobile();

        boolean mobileNumberMismatch = !StringUtils.equalsIgnoreCase(registeredMobile, callbackMobile);

        if (mobileNumberMismatch) {
            log.warn("Mobile number mismatch smsRefId={} registeredMobile={} callbackMobile={} correlationId={}",
                    smsRefId, registeredMobile, callbackMobile, correlationId);
        }

        SmsTransaction transaction = SmsTransaction.builder()
                .smsRefId(smsRefId)
                .registeredMobileNumber(registeredMobile)
                .mobileNumberReceivedAtCallback(callbackMobile)
                .mobileNumberMismatch(mobileNumberMismatch)
                .smsStatus(status)
                .errorCode(request.getErrorCode())
                .errorDesc(request.getErrorDesc())
                .deliveryTime(deliveryTime)
                .callbackReceivedTime(receivedAt)
                .lastUpdatedTimestamp(TimestampParser.now())
                .build();

        log.debug("Attempting to upsert transaction record smsRefId={} status={} correlationId={}",
                smsRefId, status, correlationId);

        boolean transactionUpdated = transactionRepository.upsertLatest(transaction);

        String eventType;
        if (sentStatusMismatch) {
            eventType = "SENT_STATUS_MISMATCH";
        } else if (transactionUpdated) {
            eventType = "DELIVERY_REPORT_PROCESSED";
        } else {
            eventType = "DELIVERY_REPORT_OUT_OF_ORDER";
        }

        log.debug("Saving audit record smsRefId={} eventType={} transactionUpdated={} sentStatusMismatch={} correlationId={}",
                smsRefId, eventType, transactionUpdated, sentStatusMismatch, correlationId);

        saveAudit(request, enquiry, deliveryTime, eventType, true, transactionUpdated, sentStatusMismatch,
                correlationId, receivedAt);

        log.info("Processing SMS delivery callback completed successfully smsRefId={} eventType={} correlationId={}",
                smsRefId, eventType, correlationId);
    }

    private void saveAudit(DeliveryCallbackRequest request, CersaiBulkSearchEnquiry enquiry,
            Timestamp deliveryTime, String eventType, boolean recordFound,
            boolean transactionUpdated, boolean sentStatusMismatch,
            String correlationId, Timestamp receivedAt) {

        String smsSentStatus = enquiry == null ? null : enquiry.getSmsSentStatus();
        String registeredMobile = (enquiry != null) ? enquiry.getMobileNo() : null;
        String callbackMobile = (request != null) ? request.getMobile() : null;
        boolean mobileNumberMismatch = !StringUtils.equalsIgnoreCase(registeredMobile, callbackMobile);

        CallbackAuditEvent auditEvent = CallbackAuditEvent.builder()
                .smsRefId(request.getUmid())
                .registeredMobileNumber(registeredMobile)
                .mobileNumberReceivedAtCallback(callbackMobile)
                .mobileNumberMismatch(mobileNumberMismatch)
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
}
