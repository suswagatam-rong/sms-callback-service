package com.tcs.sms.callbackservice.service;

import com.tcs.sms.callbackservice.constants.SmsStatus;
import com.tcs.sms.callbackservice.dto.DeliveryCallbackRequest;
import com.tcs.sms.callbackservice.model.CallbackAuditEvent;
import com.tcs.sms.callbackservice.model.CersaiBulkSearchEnquiry;
import com.tcs.sms.callbackservice.model.SmsTransaction;
import com.tcs.sms.callbackservice.repository.CallbackAuditRepository;
import com.tcs.sms.callbackservice.repository.CersaiBulkSearchEnquiryRepository;
import com.tcs.sms.callbackservice.repository.SmsTransactionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Timestamp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SmsDeliveryProcessorTest {

    private static final String SMS_REF_ID =
            "SBI98374928374";

    private static final String MOBILE_NO =
            "9876543210";

    private static final String CORRELATION_ID =
            "CORR-12345";

    @Mock
    private CersaiBulkSearchEnquiryRepository cersaiRepository;

    @Mock
    private SmsTransactionRepository transactionRepository;

    @Mock
    private CallbackAuditRepository auditRepository;

    @InjectMocks
    private SmsDeliveryProcessor processor;

    private Timestamp receivedAt;

    @BeforeEach
    void setUp() {
        receivedAt =
                Timestamp.valueOf("2026-08-12 18:00:00");
    }

    @Test
    void shouldProcessDeliveryReportWhenSmsSentStatusIsY() {

        DeliveryCallbackRequest request =
                request(
                        SMS_REF_ID,
                        MOBILE_NO,
                        "DELIVERED",
                        "000",
                        "SUCCESS",
                        "2026-08-12 17:55:00"
                );

        when(cersaiRepository.findBySmsRefId(SMS_REF_ID))
                .thenReturn(
                        cersai(
                                SMS_REF_ID,
                                MOBILE_NO,
                                "Y"
                        )
                );

        when(transactionRepository.upsertLatest(any()))
                .thenReturn(true);

        processor.process(
                request,
                CORRELATION_ID,
                receivedAt
        );

        ArgumentCaptor<SmsTransaction> transactionCaptor =
                ArgumentCaptor.forClass(SmsTransaction.class);

        verify(transactionRepository)
                .upsertLatest(transactionCaptor.capture());

        SmsTransaction transaction =
                transactionCaptor.getValue();

        assertEquals(
                SMS_REF_ID,
                transaction.getSmsRefId()
        );

        assertEquals(
                MOBILE_NO,
                transaction.getMobileNo()
        );

        assertEquals(
                SmsStatus.DELIVERED,
                transaction.getSmsStatus()
        );

        assertEquals(
                Timestamp.valueOf(
                        "2026-08-12 17:55:00"
                ),
                transaction.getDeliveryTime()
        );

        ArgumentCaptor<CallbackAuditEvent> auditCaptor =
                ArgumentCaptor.forClass(
                        CallbackAuditEvent.class
                );

        verify(auditRepository)
                .save(auditCaptor.capture());

        CallbackAuditEvent audit =
                auditCaptor.getValue();

        assertEquals(
                "Y",
                audit.getSmsSentStatusAtCallback()
        );

        assertEquals(
                false,
                audit.isSentStatusMismatch()
        );

        assertEquals(
                "DELIVERY_REPORT_PROCESSED",
                audit.getEventType()
        );

        assertEquals(
                true,
                audit.isRecordFound()
        );

        assertEquals(
                true,
                audit.isTransactionUpdated()
        );
    }

    @Test
    void shouldUpdateTransactionAndAuditWhenSmsSentStatusIsN() {

        DeliveryCallbackRequest request =
                request(
                        SMS_REF_ID,
                        MOBILE_NO,
                        "DELIVERED",
                        "000",
                        "SUCCESS",
                        "2026-08-12 17:55:00"
                );

        when(cersaiRepository.findBySmsRefId(SMS_REF_ID))
                .thenReturn(
                        cersai(
                                SMS_REF_ID,
                                MOBILE_NO,
                                "N"
                        )
                );

        when(transactionRepository.upsertLatest(any()))
                .thenReturn(true);

        processor.process(
                request,
                CORRELATION_ID,
                receivedAt
        );

        verify(transactionRepository)
                .upsertLatest(any(SmsTransaction.class));

        ArgumentCaptor<CallbackAuditEvent> captor =
                ArgumentCaptor.forClass(
                        CallbackAuditEvent.class
                );

        verify(auditRepository)
                .save(captor.capture());

        CallbackAuditEvent audit =
                captor.getValue();

        assertEquals(
                "N",
                audit.getSmsSentStatusAtCallback()
        );

        assertEquals(
                true,
                audit.isSentStatusMismatch()
        );

        assertEquals(
                "SENT_STATUS_MISMATCH",
                audit.getEventType()
        );

        assertEquals(
                true,
                audit.isTransactionUpdated()
        );
    }

    @Test
    void shouldAuditUnknownReferenceWithoutCreatingTransaction() {

        DeliveryCallbackRequest request =
                request(
                        "UNKNOWN-UMID",
                        MOBILE_NO,
                        "DELIVERED",
                        "000",
                        "SUCCESS",
                        "2026-08-12 17:55:00"
                );

        when(cersaiRepository.findBySmsRefId("UNKNOWN-UMID"))
                .thenReturn(null);

        processor.process(
                request,
                CORRELATION_ID,
                receivedAt
        );

        verifyNoInteractions(transactionRepository);

        ArgumentCaptor<CallbackAuditEvent> captor =
                ArgumentCaptor.forClass(
                        CallbackAuditEvent.class
                );

        verify(auditRepository)
                .save(captor.capture());

        CallbackAuditEvent audit =
                captor.getValue();

        assertEquals(
                "UNKNOWN_REFERENCE",
                audit.getEventType()
        );

        assertEquals(
                false,
                audit.isRecordFound()
        );

        assertEquals(
                false,
                audit.isTransactionUpdated()
        );

        assertEquals(
                null,
                audit.getSmsSentStatusAtCallback()
        );
    }

    @Test
    void shouldAuditOutOfOrderCallbackWithoutUpdatingLatestState() {

        DeliveryCallbackRequest request =
                request(
                        SMS_REF_ID,
                        MOBILE_NO,
                        "SENT",
                        "000",
                        "SUCCESS",
                        "2026-08-12 17:00:00"
                );

        when(cersaiRepository.findBySmsRefId(SMS_REF_ID))
                .thenReturn(
                        cersai(
                                SMS_REF_ID,
                                MOBILE_NO,
                                "Y"
                        )
                );

        when(transactionRepository.upsertLatest(any()))
                .thenReturn(false);

        processor.process(
                request,
                CORRELATION_ID,
                receivedAt
        );

        verify(transactionRepository)
                .upsertLatest(any(SmsTransaction.class));

        ArgumentCaptor<CallbackAuditEvent> captor =
                ArgumentCaptor.forClass(
                        CallbackAuditEvent.class
                );

        verify(auditRepository)
                .save(captor.capture());

        CallbackAuditEvent audit =
                captor.getValue();

        assertEquals(
                "DELIVERY_REPORT_OUT_OF_ORDER",
                audit.getEventType()
        );

        assertEquals(
                false,
                audit.isTransactionUpdated()
        );
    }

    @ParameterizedTest
    @EnumSource(SmsStatus.class)
    void shouldSupportEverySmsStatus(SmsStatus status) {

        DeliveryCallbackRequest request =
                request(
                        SMS_REF_ID,
                        MOBILE_NO,
                        status.name(),
                        "000",
                        "STATUS",
                        "2026-08-12 17:55:00"
                );

        when(cersaiRepository.findBySmsRefId(SMS_REF_ID))
                .thenReturn(
                        cersai(
                                SMS_REF_ID,
                                MOBILE_NO,
                                "Y"
                        )
                );

        when(transactionRepository.upsertLatest(any()))
                .thenReturn(true);

        processor.process(
                request,
                CORRELATION_ID,
                receivedAt
        );

        ArgumentCaptor<SmsTransaction> captor =
                ArgumentCaptor.forClass(
                        SmsTransaction.class
                );

        verify(transactionRepository)
                .upsertLatest(captor.capture());

        assertEquals(
                status,
                captor.getValue().getSmsStatus()
        );
    }

    @Test
    void shouldPreferCallbackMobileOverCersaiMobile() {

        DeliveryCallbackRequest request =
                request(
                        SMS_REF_ID,
                        "9123456789",
                        "DELIVERED",
                        "000",
                        "SUCCESS",
                        "2026-08-12 17:55:00"
                );

        when(cersaiRepository.findBySmsRefId(SMS_REF_ID))
                .thenReturn(
                        cersai(
                                SMS_REF_ID,
                                MOBILE_NO,
                                "Y"
                        )
                );

        when(transactionRepository.upsertLatest(any()))
                .thenReturn(true);

        processor.process(
                request,
                CORRELATION_ID,
                receivedAt
        );

        ArgumentCaptor<SmsTransaction> captor =
                ArgumentCaptor.forClass(
                        SmsTransaction.class
                );

        verify(transactionRepository)
                .upsertLatest(captor.capture());

        assertEquals(
                "9123456789",
                captor.getValue().getMobileNo()
        );
    }

    @Test
    void shouldUseCersaiMobileWhenCallbackMobileIsAbsent() {

        DeliveryCallbackRequest request =
                request(
                        SMS_REF_ID,
                        null,
                        "DELIVERED",
                        "000",
                        "SUCCESS",
                        "2026-08-12 17:55:00"
                );

        when(cersaiRepository.findBySmsRefId(SMS_REF_ID))
                .thenReturn(
                        cersai(
                                SMS_REF_ID,
                                MOBILE_NO,
                                "Y"
                        )
                );

        when(transactionRepository.upsertLatest(any()))
                .thenReturn(true);

        processor.process(
                request,
                CORRELATION_ID,
                receivedAt
        );

        ArgumentCaptor<SmsTransaction> captor =
                ArgumentCaptor.forClass(
                        SmsTransaction.class
                );

        verify(transactionRepository)
                .upsertLatest(captor.capture());

        assertEquals(
                MOBILE_NO,
                captor.getValue().getMobileNo()
        );
    }

    @Test
    void shouldNotWriteAuditWhenTransactionUpdateFails() {

        DeliveryCallbackRequest request =
                request(
                        SMS_REF_ID,
                        MOBILE_NO,
                        "DELIVERED",
                        "000",
                        "SUCCESS",
                        "2026-08-12 17:55:00"
                );

        when(cersaiRepository.findBySmsRefId(SMS_REF_ID))
                .thenReturn(
                        cersai(
                                SMS_REF_ID,
                                MOBILE_NO,
                                "Y"
                        )
                );

        when(transactionRepository.upsertLatest(any()))
                .thenThrow(
                        new RuntimeException(
                                "Database failure"
                        )
                );

        assertThrows(
                RuntimeException.class,
                () -> processor.process(
                        request,
                        CORRELATION_ID,
                        receivedAt
                )
        );

        verify(auditRepository, never())
                .save(any());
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

    private CersaiBulkSearchEnquiry cersai(
            String smsRefId,
            String mobile,
            String smsSentStatus) {

        return CersaiBulkSearchEnquiry.builder()
                .smsRefId(smsRefId)
                .mobileNo(mobile)
                .smsSentStatus(smsSentStatus)
                .build();
    }
}
